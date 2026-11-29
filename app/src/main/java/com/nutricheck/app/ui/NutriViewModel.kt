package com.nutricheck.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nutricheck.app.data.FoodCatalogSeed
import com.nutricheck.app.data.NutriRepository
import com.nutricheck.app.data.local.FoodCatalogEntity
import com.nutricheck.app.data.local.MealWithIngredients
import com.nutricheck.app.data.local.NutriDatabase
import com.nutricheck.app.data.local.RecipeWithIngredients
import com.nutricheck.app.data.local.UserProfileEntity
import com.nutricheck.app.data.remote.PhotoAnalysisResult
import com.nutricheck.app.data.remote.PhotoFoodAnalyzer
import com.nutricheck.app.domain.DayMetricPoint
import com.nutricheck.app.domain.OptimalCheckEngine
import com.nutricheck.app.domain.PlausibilityChecker
import com.nutricheck.app.model.DailyTargets
import com.nutricheck.app.model.DraftIngredient
import com.nutricheck.app.model.HonestyMetrics
import com.nutricheck.app.model.MealSource
import com.nutricheck.app.model.MealType
import com.nutricheck.app.model.NutrientProfile
import com.nutricheck.app.model.OptimalReport
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class DaySummary(
    val date: LocalDate,
    val totals: NutrientProfile,
    val waterMl: Int,
    val report: OptimalReport,
    val mealCount: Int,
    val honesty: HonestyMetrics = PlausibilityChecker.evaluateHonestyMetrics(emptyList())
) {
    fun toMetricPoint(): DayMetricPoint = DayMetricPoint(
        date = date,
        totals = totals,
        waterMl = waterMl,
        score = report.score,
        mealCount = mealCount
    )
}

data class PeriodBundle(
    val currentDays: List<DaySummary> = emptyList(),
    val previousDays: List<DaySummary> = emptyList(),
    val honesty: HonestyMetrics = PlausibilityChecker.evaluateHonestyMetrics(emptyList())
)

data class MealDraftState(
    val existingMealId: Long = 0L,
    val date: String = LocalDate.now().toString(),
    val mealType: MealType = MealType.LUNCH,
    val title: String = "",
    val originalTitle: String? = null,
    val originalFiber: Double? = null,
    val photoPath: String? = null,
    val source: MealSource = MealSource.MANUAL,
    val ingredients: List<DraftIngredient> = emptyList(),
    val integrityWarning: String? = null,
    val portionWarnings: List<String> = emptyList(),
    val duplicateMealWarning: String? = null
) {
    val totalNutrients: NutrientProfile
        get() = ingredients.fold(NutrientProfile()) { acc, item -> acc + item.totalNutrients }
}

@OptIn(ExperimentalCoroutinesApi::class)
class NutriViewModel(application: Application) : AndroidViewModel(application) {

    private val db = NutriDatabase.getInstance(application)
    val repository = NutriRepository(db.nutriDao())
    private val photoAnalyzer = PhotoFoodAnalyzer(application)

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    private val _statusAnnouncement = MutableStateFlow<String?>(null)
    val statusAnnouncement: StateFlow<String?> = _statusAnnouncement.asStateFlow()

    val profile: StateFlow<UserProfileEntity> = repository.observeProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserProfileEntity())

    val dailyTargets: StateFlow<DailyTargets> = profile
        .map { OptimalCheckEngine.calculateDailyTargets(it) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            OptimalCheckEngine.calculateDailyTargets(UserProfileEntity())
        )

    val catalog: StateFlow<List<FoodCatalogEntity>> = repository.observeCatalog()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FoodCatalogSeed.items)

    val recipes: StateFlow<List<RecipeWithIngredients>> = repository.observeRecipes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mealsForSelectedDate: StateFlow<List<MealWithIngredients>> = _selectedDate
        .flatMapLatest { d -> repository.observeMealsForDate(d.toString()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val waterForSelectedDate: StateFlow<Int> = _selectedDate
        .flatMapLatest { d -> repository.observeWaterForDate(d.toString()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /**
     * Letzte gespeicherte Mahlzeit pro Tageszeit (für 1-Tipp „Letzte Mahlzeit kopieren“).
     */
    val latestMealsByType: StateFlow<Map<MealType, MealWithIngredients>> = repository.observeRecentMeals()
        .map { recent ->
            val result = mutableMapOf<MealType, MealWithIngredients>()
            for (m in recent) {
                val type = m.meal.mealTypeEnum()
                if (type !in result && m.ingredients.isNotEmpty()) {
                    result[type] = m
                }
            }
            result
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val todaySummary: StateFlow<DaySummary> = combine(
        _selectedDate,
        mealsForSelectedDate,
        waterForSelectedDate,
        dailyTargets,
        combine(catalog, profile) { c, p -> c to p }
    ) { date, meals, water, targets, (cat, prof) ->
        val totals = meals.fold(NutrientProfile()) { acc, m -> acc + m.totalNutrients }
        val report = OptimalCheckEngine.evaluate(
            actual = totals,
            waterMl = water,
            targets = targets,
            catalog = cat,
            simpleLanguage = prof.simpleLanguage
        )
        val honesty = PlausibilityChecker.evaluateHonestyMetrics(meals)
        DaySummary(
            date = date,
            totals = totals,
            waterMl = water,
            report = report,
            mealCount = meals.size,
            honesty = honesty
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        DaySummary(
            LocalDate.now(),
            NutrientProfile(),
            0,
            OptimalCheckEngine.evaluate(
                NutrientProfile(),
                0,
                OptimalCheckEngine.calculateDailyTargets(UserProfileEntity())
            ),
            0
        )
    )

    // Letzte 7 Tage + Vorwoche (14 Tage gesamt) für Trendvergleich & Muster
    val weekBundle: StateFlow<PeriodBundle> = _selectedDate.flatMapLatest { endDate ->
        val currentStart = endDate.minusDays(6)
        val prevStart = endDate.minusDays(13)
        combine(
            repository.observeMealsBetween(prevStart.toString(), endDate.toString()),
            repository.observeWaterBetween(prevStart.toString(), endDate.toString()),
            dailyTargets,
            combine(catalog, profile) { c, p -> c to p }
        ) { meals, waterMap, targets, (cat, prof) ->
            val byDate = meals.groupBy { it.meal.date }
            fun buildDays(start: LocalDate, count: Int): List<DaySummary> = (0L until count.toLong()).map { offset ->
                val d = start.plusDays(offset)
                val ds = d.toString()
                val dayMeals = byDate[ds].orEmpty()
                val totals = dayMeals.fold(NutrientProfile()) { acc, m -> acc + m.totalNutrients }
                val w = waterMap[ds] ?: 0
                DaySummary(
                    date = d,
                    totals = totals,
                    waterMl = w,
                    report = OptimalCheckEngine.evaluate(totals, w, targets, cat, prof.simpleLanguage),
                    mealCount = dayMeals.size,
                    honesty = PlausibilityChecker.evaluateHonestyMetrics(dayMeals)
                )
            }
            val currentMeals = meals.filter { it.meal.date >= currentStart.toString() }
            PeriodBundle(
                currentDays = buildDays(currentStart, 7),
                previousDays = buildDays(prevStart, 7),
                honesty = PlausibilityChecker.evaluateHonestyMetrics(currentMeals)
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PeriodBundle())

    // Aktueller Monat + Vormonat für Monats-Coach & Trendvergleich
    val monthBundle: StateFlow<PeriodBundle> = _selectedDate.flatMapLatest { refDate ->
        val ym = YearMonth.from(refDate)
        val prevYm = ym.minusMonths(1)
        val start = prevYm.atDay(1)
        val end = ym.atEndOfMonth()
        combine(
            repository.observeMealsBetween(start.toString(), end.toString()),
            repository.observeWaterBetween(start.toString(), end.toString()),
            dailyTargets,
            combine(catalog, profile) { c, p -> c to p }
        ) { meals, waterMap, targets, (cat, prof) ->
            val byDate = meals.groupBy { it.meal.date }
            fun buildMonth(targetYm: YearMonth): List<DaySummary> = (1..targetYm.lengthOfMonth()).map { dayNum ->
                val d = targetYm.atDay(dayNum)
                val ds = d.toString()
                val dayMeals = byDate[ds].orEmpty()
                val totals = dayMeals.fold(NutrientProfile()) { acc, m -> acc + m.totalNutrients }
                val w = waterMap[ds] ?: 0
                DaySummary(
                    date = d,
                    totals = totals,
                    waterMl = w,
                    report = OptimalCheckEngine.evaluate(totals, w, targets, cat, prof.simpleLanguage),
                    mealCount = dayMeals.size,
                    honesty = PlausibilityChecker.evaluateHonestyMetrics(dayMeals)
                )
            }
            val currentMonthPrefix = ym.toString() // YYYY-MM
            val currentMeals = meals.filter { it.meal.date.startsWith(currentMonthPrefix) }
            PeriodBundle(
                currentDays = buildMonth(ym),
                previousDays = buildMonth(prevYm),
                honesty = PlausibilityChecker.evaluateHonestyMetrics(currentMeals)
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PeriodBundle())

    // Meal Draft State (für Neu & Bearbeiten)
    private val _draft = MutableStateFlow(MealDraftState())
    val draft: StateFlow<MealDraftState> = _draft.asStateFlow()

    // Photo Analysis State
    private val _photoAnalysis = MutableStateFlow<PhotoAnalysisResult?>(null)
    val photoAnalysis: StateFlow<PhotoAnalysisResult?> = _photoAnalysis.asStateFlow()
    private val _isAnalyzingPhoto = MutableStateFlow(false)
    val isAnalyzingPhoto: StateFlow<Boolean> = _isAnalyzingPhoto.asStateFlow()

    // Barcode & Online Search State
    private val _onlineSearchResults = MutableStateFlow<List<FoodCatalogEntity>>(emptyList())
    val onlineSearchResults: StateFlow<List<FoodCatalogEntity>> = _onlineSearchResults.asStateFlow()
    private val _isSearchingOnline = MutableStateFlow(false)
    val isSearchingOnline: StateFlow<Boolean> = _isSearchingOnline.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
        }
    }

    fun announce(message: String, shortMessage: String? = null) {
        val text = if (profile.value.simpleLanguage && shortMessage != null) shortMessage else message
        _statusAnnouncement.value = text
    }

    fun clearAnnouncement() {
        _statusAnnouncement.value = null
    }

    fun shiftDate(days: Long) {
        _selectedDate.update { it.plusDays(days) }
    }

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
    }

    fun addWater(deltaMl: Int) {
        viewModelScope.launch {
            val current = waterForSelectedDate.value
            val dateStr = _selectedDate.value.toString()
            repository.addWater(dateStr, deltaMl, current)
            val newTotal = (current + deltaMl).coerceIn(0, 10000)
            announce(
                message = "Wasser aktualisiert: $newTotal Milliliter.",
                shortMessage = "Wasser: $newTotal ml."
            )
        }
    }

    fun buildSpokenDailyStatus(): String {
        val s = todaySummary.value
        val t = dailyTargets.value
        return OptimalCheckEngine.buildSpokenDailyReport(
            totals = s.totals,
            waterMl = s.waterMl,
            targets = t,
            report = s.report,
            honesty = s.honesty,
            simpleLanguage = profile.value.simpleLanguage
        )
    }

    fun startNewDraft(
        mealType: MealType = MealType.LUNCH,
        source: MealSource = MealSource.MANUAL,
        title: String = "",
        photoPath: String? = null,
        ingredients: List<DraftIngredient> = emptyList()
    ) {
        val portionWarnings = PlausibilityChecker.checkDraftIngredients(ingredients)
        val totalKcal = ingredients.sumOf { it.totalNutrients.calories }
        val dupWarning = PlausibilityChecker.checkDuplicateMeal(
            existingMealId = 0L,
            newTitle = title,
            newMealType = mealType,
            newCalories = totalKcal,
            existingMealsSameDay = mealsForSelectedDate.value
        )
        _draft.value = MealDraftState(
            existingMealId = 0L,
            date = _selectedDate.value.toString(),
            mealType = mealType,
            title = title,
            originalTitle = null,
            originalFiber = if (source == MealSource.PHOTO) ingredients.sumOf { it.totalNutrients.fiber } else null,
            photoPath = photoPath,
            source = source,
            ingredients = ingredients,
            integrityWarning = null,
            portionWarnings = portionWarnings,
            duplicateMealWarning = dupWarning
        )
    }

    fun loadMealForEditing(mealId: Long, onLoaded: () -> Unit) {
        viewModelScope.launch {
            val mealWith = repository.getMealById(mealId) ?: return@launch
            val draftIngredients = mealWith.ingredients.map { ing ->
                DraftIngredient(
                    name = ing.name,
                    grams = ing.grams,
                    per100g = ing.per100gProfile(),
                    fromDatabase = ing.fromDatabase
                )
            }
            _draft.value = MealDraftState(
                existingMealId = mealWith.meal.id,
                date = mealWith.meal.date,
                mealType = mealWith.meal.mealTypeEnum(),
                title = mealWith.meal.title,
                originalTitle = mealWith.meal.title,
                originalFiber = mealWith.totalNutrients.fiber,
                photoPath = mealWith.meal.photoPath,
                source = mealWith.meal.sourceEnum(),
                ingredients = draftIngredients,
                integrityWarning = mealWith.meal.integrityNote,
                portionWarnings = PlausibilityChecker.checkDraftIngredients(draftIngredients),
                duplicateMealWarning = null
            )
            onLoaded()
        }
    }

    /**
     * „Letzte Mahlzeit kopieren“: Übernimmt alle echten Zutaten & Mengen der letzten Mahlzeit
     * in den Editor für den aktuell gewählten Tag (jederzeit vor dem Speichern anpassbar).
     */
    fun copyMealIntoDraft(sourceMeal: MealWithIngredients, targetMealType: MealType = sourceMeal.meal.mealTypeEnum()) {
        val copiedIngredients = sourceMeal.ingredients.map { ing ->
            DraftIngredient(
                name = ing.name,
                grams = ing.grams,
                per100g = ing.per100gProfile(),
                fromDatabase = ing.fromDatabase
            )
        }
        startNewDraft(
            mealType = targetMealType,
            source = MealSource.MANUAL,
            title = sourceMeal.meal.title,
            photoPath = null,
            ingredients = copiedIngredients
        )
        announce(
            message = "„${sourceMeal.meal.title}“ mit ${copiedIngredients.size} Zutaten übernommen. Du kannst Mengen jetzt anpassen oder direkt speichern.",
            shortMessage = "${sourceMeal.meal.title} kopiert."
        )
    }

    fun loadRecipeIntoDraft(recipe: RecipeWithIngredients, portionFactor: Double, mealType: MealType = recipe.recipe.mealTypeEnum()) {
        val ingredients = recipe.toDraftIngredients(portionFactor)
        val portionSuffix = when (portionFactor) {
            0.5 -> " (½ Portion)"
            1.5 -> " (1½ Portionen)"
            2.0 -> " (2 Portionen)"
            else -> ""
        }
        startNewDraft(
            mealType = mealType,
            source = MealSource.RECIPE,
            title = "${recipe.recipe.name}$portionSuffix",
            photoPath = null,
            ingredients = ingredients
        )
        announce(
            message = "Rezept „${recipe.recipe.name}“ geladen. Prüfe die Mengen oder speichere direkt.",
            shortMessage = "Rezept geladen."
        )
    }

    fun logRecipeDirectly(
        recipe: RecipeWithIngredients,
        portionFactor: Double,
        mealType: MealType = recipe.recipe.mealTypeEnum(),
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val ingredients = recipe.toDraftIngredients(portionFactor)
            if (ingredients.isEmpty()) return@launch
            val portionSuffix = when (portionFactor) {
                0.5 -> " (½ Portion)"
                1.5 -> " (1½ Portionen)"
                2.0 -> " (2 Portionen)"
                else -> ""
            }
            repository.saveMeal(
                existingId = 0L,
                date = _selectedDate.value.toString(),
                mealType = mealType,
                title = "${recipe.recipe.name}$portionSuffix",
                photoPath = null,
                source = MealSource.RECIPE,
                integrityNote = null,
                ingredients = ingredients
            )
            announce(
                message = "Rezept „${recipe.recipe.name}$portionSuffix“ zu ${mealType.label} hinzugefügt.",
                shortMessage = "${recipe.recipe.name} gespeichert."
            )
            onSaved()
        }
    }

    fun saveDraftAsRecipe(name: String, servings: Int, onSaved: () -> Unit = {}) {
        val d = _draft.value
        if (d.ingredients.isEmpty()) {
            announce("Bitte zuerst Zutaten hinzufügen.")
            return
        }
        viewModelScope.launch {
            repository.saveRecipe(
                existingId = 0L,
                name = name.trim().ifBlank { d.title.ifBlank { "Mein Rezept" } },
                servings = servings.coerceIn(1, 50),
                defaultMealType = d.mealType,
                isFavorite = true,
                ingredients = d.ingredients
            )
            announce(
                message = "Rezept „$name“ für $servings Portionen gespeichert.",
                shortMessage = "Rezept gespeichert."
            )
            onSaved()
        }
    }

    fun saveRecipe(
        existingId: Long,
        name: String,
        servings: Int,
        defaultMealType: MealType,
        ingredients: List<DraftIngredient>,
        onSaved: () -> Unit = {}
    ) {
        if (ingredients.isEmpty()) {
            announce("Ein Rezept braucht mindestens eine Zutat.")
            return
        }
        viewModelScope.launch {
            repository.saveRecipe(
                existingId = existingId,
                name = name,
                servings = servings,
                defaultMealType = defaultMealType,
                isFavorite = true,
                ingredients = ingredients
            )
            announce(
                message = "Rezept „$name“ gespeichert.",
                shortMessage = "Rezept gespeichert."
            )
            onSaved()
        }
    }

    fun deleteRecipe(recipeId: Long) {
        viewModelScope.launch {
            repository.deleteRecipe(recipeId)
            announce("Rezept gelöscht.")
        }
    }

    private fun refreshDraftChecks(d: MealDraftState): MealDraftState {
        val newFiber = d.totalNutrients.fiber
        val integrity = PlausibilityChecker.checkEditIntegrity(
            originalTitle = d.originalTitle,
            newTitle = d.title,
            originalFiber = d.originalFiber,
            newFiber = newFiber,
            isFromPhoto = d.source == MealSource.PHOTO
        )
        val portionWarnings = PlausibilityChecker.checkDraftIngredients(d.ingredients)
        val dupWarning = PlausibilityChecker.checkDuplicateMeal(
            existingMealId = d.existingMealId,
            newTitle = d.title,
            newMealType = d.mealType,
            newCalories = d.totalNutrients.calories,
            existingMealsSameDay = mealsForSelectedDate.value
        )
        return d.copy(
            integrityWarning = integrity,
            portionWarnings = portionWarnings,
            duplicateMealWarning = dupWarning
        )
    }

    fun updateDraftTitle(newTitle: String) {
        _draft.update { d -> refreshDraftChecks(d.copy(title = newTitle)) }
    }

    fun updateDraftMealType(type: MealType) {
        _draft.update { d -> refreshDraftChecks(d.copy(mealType = type)) }
    }

    fun addIngredientToDraft(item: FoodCatalogEntity, grams: Double = item.defaultPortionGrams) {
        _draft.update { d ->
            val updated = d.ingredients + DraftIngredient(
                name = item.name,
                grams = grams.coerceAtLeast(1.0),
                per100g = item.per100gProfile(),
                fromDatabase = true
            )
            refreshDraftChecks(d.copy(ingredients = updated))
        }
        announce("${item.name} hinzugefügt.")
    }

    fun addCustomIngredientToDraft(name: String, grams: Double, per100g: NutrientProfile) {
        _draft.update { d ->
            val updated = d.ingredients + DraftIngredient(
                name = name.trim(),
                grams = grams.coerceAtLeast(1.0),
                per100g = per100g,
                fromDatabase = false
            )
            refreshDraftChecks(d.copy(ingredients = updated))
        }
        viewModelScope.launch {
            repository.addCustomFoodToCatalog(
                FoodCatalogEntity(
                    name = name.trim(),
                    category = "Eigene Zutaten",
                    defaultPortionGrams = grams.coerceAtLeast(1.0),
                    calPer100g = per100g.calories,
                    proteinPer100g = per100g.protein,
                    carbsPer100g = per100g.carbs,
                    fatPer100g = per100g.fat,
                    satFatPer100g = per100g.saturatedFat,
                    fiberPer100g = per100g.fiber,
                    sugarPer100g = per100g.sugar,
                    saltPer100g = per100g.salt,
                    vitCPer100g = per100g.vitaminC,
                    vitDPer100g = per100g.vitaminD,
                    vitB12Per100g = per100g.vitaminB12,
                    folatePer100g = per100g.folate,
                    ironPer100g = per100g.iron,
                    calciumPer100g = per100g.calcium,
                    magnesiumPer100g = per100g.magnesium,
                    potassiumPer100g = per100g.potassium,
                    fiberKnown = true
                )
            )
        }
        announce("Eigene Zutat $name hinzugefügt.")
    }

    fun updateIngredientGrams(localId: String, newGrams: Double) {
        _draft.update { d ->
            val updated = d.ingredients.map { ing ->
                if (ing.localId == localId) ing.copy(grams = newGrams.coerceIn(1.0, 3000.0)) else ing
            }
            refreshDraftChecks(d.copy(ingredients = updated))
        }
    }

    fun removeIngredientFromDraft(localId: String) {
        _draft.update { d ->
            refreshDraftChecks(d.copy(ingredients = d.ingredients.filterNot { it.localId == localId }))
        }
    }

    fun saveCurrentDraft(onSaved: () -> Unit) {
        val d = _draft.value
        if (d.ingredients.isEmpty()) {
            announce("Bitte mindestens eine Zutat hinzufügen.")
            return
        }
        viewModelScope.launch {
            val combinedNote = listOfNotNull(
                d.integrityWarning,
                d.portionWarnings.firstOrNull()
            ).joinToString(" | ").ifBlank { null }

            repository.saveMeal(
                existingId = d.existingMealId,
                date = d.date,
                mealType = d.mealType,
                title = d.title.ifBlank { d.ingredients.first().name },
                photoPath = d.photoPath,
                source = d.source,
                integrityNote = combinedNote,
                ingredients = d.ingredients
            )
            announce(
                message = "Mahlzeit „${d.title.ifBlank { d.ingredients.first().name }}“ gespeichert.",
                shortMessage = "Mahlzeit gespeichert."
            )
            onSaved()
        }
    }

    fun saveVoiceMealDirectly(
        title: String,
        mealType: MealType,
        ingredients: List<DraftIngredient>,
        onSaved: () -> Unit
    ) {
        saveMealDirectly(title, mealType, MealSource.MANUAL, null, ingredients, onSaved)
    }

    fun saveMealDirectly(
        title: String,
        mealType: MealType,
        source: MealSource,
        photoPath: String?,
        ingredients: List<DraftIngredient>,
        onSaved: () -> Unit
    ) {
        if (ingredients.isEmpty()) {
            announce("Bitte mindestens eine Zutat auswählen.")
            return
        }
        viewModelScope.launch {
            val warnings = PlausibilityChecker.checkDraftIngredients(ingredients)
            val finalTitle = title.trim().ifBlank { ingredients.first().name }
            repository.saveMeal(
                existingId = 0L,
                date = _selectedDate.value.toString(),
                mealType = mealType,
                title = finalTitle,
                photoPath = photoPath,
                source = source,
                integrityNote = warnings.firstOrNull(),
                ingredients = ingredients
            )
            announce(
                message = "„$finalTitle“ mit ${ingredients.size} Zutaten in ${mealType.label} übernommen und gespeichert.",
                shortMessage = "$finalTitle übernommen."
            )
            onSaved()
        }
    }

    fun deleteMeal(mealId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteMeal(mealId)
            announce("Mahlzeit gelöscht.")
            onDeleted()
        }
    }

    private val prefs = application.getSharedPreferences("nutricheck_prefs", android.content.Context.MODE_PRIVATE)
    private val _dietaryPreferences = MutableStateFlow(prefs.getString("dietary_preferences", "").orEmpty())
    val dietaryPreferences: StateFlow<String> = _dietaryPreferences.asStateFlow()

    private var lastPhotoUri: Uri? = null
    private var lastPhotoPath: String? = null

    fun saveDietaryPreferences(value: String) {
        val cleaned = value.trim()
        prefs.edit().putString("dietary_preferences", cleaned).apply()
        _dietaryPreferences.value = cleaned
        announce("Allergien und Vorlieben gespeichert.")
    }

    fun analyzePhoto(uri: Uri, localFilePath: String? = null) {
        lastPhotoUri = uri
        lastPhotoPath = localFilePath
        viewModelScope.launch {
            _isAnalyzingPhoto.value = true
            _photoAnalysis.value = null
            // Immer direkt frisch aus der Datenbank lesen, damit der gespeicherte API-Key garantiert ankommt
            val freshKey = repository.getProfileOnce().geminiApiKey
            val res = photoAnalyzer.analyzePhoto(uri, freshKey, catalog.value, localFilePath)
            _photoAnalysis.value = res
            _isAnalyzingPhoto.value = false
            val msg = if (res.usedModel != null) {
                "Foto mit KI (${res.usedModel}) ausgewertet. Bitte prüfe die Zutaten."
            } else {
                "Foto ausgewertet. Bitte prüfe die Zutaten."
            }
            announce(message = msg, shortMessage = msg)
        }
    }

    fun refinePhotoWithCorrection(userCorrection: String) {
        val uri = lastPhotoUri ?: return
        val cleaned = userCorrection.trim()
        if (cleaned.isBlank()) return
        viewModelScope.launch {
            _isAnalyzingPhoto.value = true
            val freshKey = repository.getProfileOnce().geminiApiKey
            val prev = _photoAnalysis.value
            val prevDish = prev?.smartPlan?.title ?: prev?.structuredAiResult?.dishName ?: "Mahlzeit"
            val prevItems = prev?.smartPlan?.recognizedItems
                ?.joinToString(", ") { "${it.displayName} (${it.defaultGrams.toInt()} g)" }
                .orEmpty()
            val refined = photoAnalyzer.refinePhotoWithUserCorrection(
                uri = uri,
                localFilePath = lastPhotoPath,
                previousDish = prevDish,
                previousIngredientsSummary = prevItems,
                userCorrection = cleaned,
                apiKey = freshKey,
                catalog = catalog.value
            )
            _isAnalyzingPhoto.value = false
            if (refined != null) {
                _photoAnalysis.value = refined
                announce("KI hat deine Korrektur mit dem Foto abgeglichen und alle Zutaten aktualisiert.")
            } else {
                announce("KI-Abgleich nicht möglich (prüfe Internetverbindung oder KI-API-Key im Profil).")
            }
        }
    }

    fun testGeminiConnection(apiKey: String, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val result = photoAnalyzer.testApiKey(apiKey)
            announce(result)
            onResult(result)
        }
    }

    fun parseVoiceMealSmart(
        userText: String,
        simpleLanguage: Boolean,
        onResult: (com.nutricheck.app.domain.ParsedMealInput, String?) -> Unit
    ) {
        viewModelScope.launch {
            val freshKey = repository.getProfileOnce().geminiApiKey
            val currentCatalog = catalog.value
            if (freshKey.isNotBlank()) {
                val (aiParsed, modelName) = photoAnalyzer.parseVoiceMealWithAi(
                    userText = userText,
                    apiKey = freshKey,
                    catalog = currentCatalog,
                    simpleLanguage = simpleLanguage
                )
                if (aiParsed != null) {
                    onResult(aiParsed, modelName)
                    return@launch
                }
            }
            val offline = com.nutricheck.app.domain.NaturalLanguageMealParser.parse(userText, currentCatalog, simpleLanguage)
            onResult(offline, null)
        }
    }

    fun parseVoiceAudioSmart(
        audioFile: java.io.File,
        simpleLanguage: Boolean,
        onResult: (com.nutricheck.app.domain.ParsedMealInput?, String?, String?) -> Unit
    ) {
        viewModelScope.launch {
            val freshKey = repository.getProfileOnce().geminiApiKey
            val currentCatalog = catalog.value
            val (parsed, modelName, err) = photoAnalyzer.parseVoiceAudioWithAi(
                audioFile = audioFile,
                apiKey = freshKey,
                catalog = currentCatalog,
                simpleLanguage = simpleLanguage
            )
            onResult(parsed, modelName, err)
        }
    }

    fun refineVoiceAudioSmart(
        audioFile: java.io.File,
        previousTitle: String,
        previousIngredientsSummary: String,
        simpleLanguage: Boolean,
        onResult: (com.nutricheck.app.domain.ParsedMealInput?, String?, String?) -> Unit
    ) {
        viewModelScope.launch {
            val freshKey = repository.getProfileOnce().geminiApiKey
            val currentCatalog = catalog.value
            val (parsed, modelName, err) = photoAnalyzer.refineVoiceAudioWithAi(
                audioFile = audioFile,
                previousTitle = previousTitle,
                previousIngredientsSummary = previousIngredientsSummary,
                apiKey = freshKey,
                catalog = currentCatalog,
                simpleLanguage = simpleLanguage
            )
            onResult(parsed, modelName, err)
        }
    }

    fun refineVoiceTextSmart(
        previousTitle: String,
        previousIngredientsSummary: String,
        correctionText: String,
        simpleLanguage: Boolean,
        onResult: (com.nutricheck.app.domain.ParsedMealInput?, String?, String?) -> Unit
    ) {
        viewModelScope.launch {
            val freshKey = repository.getProfileOnce().geminiApiKey
            val currentCatalog = catalog.value
            val (parsed, modelName, err) = photoAnalyzer.refineVoiceTextWithAi(
                previousTitle = previousTitle,
                previousIngredientsSummary = previousIngredientsSummary,
                correctionText = correctionText,
                apiKey = freshKey,
                catalog = currentCatalog,
                simpleLanguage = simpleLanguage
            )
            onResult(parsed, modelName, err)
        }
    }

    fun scanNutritionLabel(
        uri: Uri,
        localFilePath: String?,
        onResult: (com.nutricheck.app.domain.NutritionLabelScanResult?, String?) -> Unit
    ) {
        viewModelScope.launch {
            val freshKey = repository.getProfileOnce().geminiApiKey
            val (res, err) = photoAnalyzer.scanNutritionLabelPhoto(uri, localFilePath, freshKey)
            if (res != null) {
                announce("Nährwerttabelle erkannt: ${res.productName}")
            } else if (err != null) {
                announce(err)
            }
            onResult(res, err)
        }
    }

    fun requestHonestDailyEvaluation(onResult: (String, String?) -> Unit) {
        viewModelScope.launch {
            val freshProfile = repository.getProfileOnce()
            val summary = todaySummary.value
            val targets = dailyTargets.value
            val meals = mealsForSelectedDate.value
            val (text, model) = photoAnalyzer.generateHonestDailyEvaluation(
                meals = meals,
                totals = summary.totals,
                waterMl = summary.waterMl,
                targets = targets,
                report = summary.report,
                catalog = catalog.value,
                simpleLanguage = freshProfile.simpleLanguage,
                apiKey = freshProfile.geminiApiKey,
                dietaryPreferences = _dietaryPreferences.value
            )
            onResult(text, model)
        }
    }

    fun requestMealEvaluation(mealType: MealType, onResult: (String, String?) -> Unit) {
        viewModelScope.launch {
            val freshProfile = repository.getProfileOnce()
            val targets = dailyTargets.value
            val typeMeals = mealsForSelectedDate.value.filter { it.meal.mealTypeEnum() == mealType }
            val (text, model) = photoAnalyzer.generateHonestMealEvaluation(
                mealType = mealType,
                meals = typeMeals,
                targets = targets,
                catalog = catalog.value,
                simpleLanguage = freshProfile.simpleLanguage,
                apiKey = freshProfile.geminiApiKey,
                dietaryPreferences = _dietaryPreferences.value
            )
            onResult(text, model)
        }
    }

    fun requestDailyCoachTip(onResult: (String, String?) -> Unit) {
        viewModelScope.launch {
            val freshProfile = repository.getProfileOnce()
            val summary = todaySummary.value
            val targets = dailyTargets.value
            val (tip, model) = photoAnalyzer.generateDailyCoachTip(
                totals = summary.totals,
                waterMl = summary.waterMl,
                targets = targets,
                report = summary.report,
                simpleLanguage = freshProfile.simpleLanguage,
                apiKey = freshProfile.geminiApiKey,
                dietaryPreferences = _dietaryPreferences.value
            )
            onResult(tip, model)
        }
    }

    fun lookupBarcode(barcode: String, onResult: (FoodCatalogEntity?) -> Unit) {
        viewModelScope.launch {
            val found = repository.lookupBarcode(barcode)
            onResult(found)
        }
    }

    fun updateScannedProductFiber(item: FoodCatalogEntity, fiberPer100g: Double, onUpdated: (FoodCatalogEntity) -> Unit) {
        viewModelScope.launch {
            val updated = item.copy(fiberPer100g = fiberPer100g.coerceAtLeast(0.0), fiberKnown = true)
            repository.updateCatalogItem(updated)
            announce(
                message = "Ballaststoffe für ${updated.name} auf ${OptimalCheckEngine.formatVal(fiberPer100g)} Gramm pro 100 Gramm ergänzt.",
                shortMessage = "Ballaststoffe ergänzt."
            )
            onUpdated(updated)
        }
    }

    fun searchOnline(query: String) {
        if (query.trim().length < 2) return
        viewModelScope.launch {
            _isSearchingOnline.value = true
            _onlineSearchResults.value = repository.searchOnlineOpenFoodFacts(query)
            _isSearchingOnline.value = false
        }
    }

    fun saveProfile(updated: UserProfileEntity) {
        viewModelScope.launch {
            repository.saveProfile(updated)
            announce(
                message = "Profil, Ziele und Barrierefreiheit gespeichert.",
                shortMessage = "Profil gespeichert."
            )
        }
    }

    fun exportBackup(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val json = repository.exportBackupJson()
            onReady(json)
        }
    }

    fun importBackup(rawJson: String, replaceExisting: Boolean, onDone: (Result<String>) -> Unit) {
        viewModelScope.launch {
            val res = repository.importBackupJson(rawJson, replaceExisting)
            res.onSuccess { s ->
                val msg = "Backup wiederhergestellt: ${s.mealsImported} Mahlzeiten, ${s.recipesImported} Rezepte, ${s.waterDaysImported} Wassertage."
                announce(msg, "Backup importiert.")
                onDone(Result.success(msg))
            }.onFailure { err ->
                val msg = err.message ?: "Backup konnte nicht importiert werden."
                announce(msg)
                onDone(Result.failure(err))
            }
        }
    }

    fun exportDoctorCsv(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val csv = repository.exportDoctorCsv()
            onReady(csv)
        }
    }
}
