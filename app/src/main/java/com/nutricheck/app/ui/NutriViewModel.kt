package com.nutricheck.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nutricheck.app.data.NutriRepository
import com.nutricheck.app.data.local.FoodCatalogEntity
import com.nutricheck.app.data.local.MealWithIngredients
import com.nutricheck.app.data.local.NutriDatabase
import com.nutricheck.app.data.local.UserProfileEntity
import com.nutricheck.app.data.remote.PhotoAnalysisResult
import com.nutricheck.app.data.remote.PhotoFoodAnalyzer
import com.nutricheck.app.domain.OptimalCheckEngine
import com.nutricheck.app.domain.PlausibilityChecker
import com.nutricheck.app.model.DailyTargets
import com.nutricheck.app.model.DraftIngredient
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
    val mealCount: Int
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
    val integrityWarning: String? = null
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

    val dailyTargets: StateFlow<DailyTargets> = profile.combine(_selectedDate) { p, _ ->
        OptimalCheckEngine.calculateDailyTargets(p)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        OptimalCheckEngine.calculateDailyTargets(UserProfileEntity())
    )

    val catalog: StateFlow<List<FoodCatalogEntity>> = repository.observeCatalog()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mealsForSelectedDate: StateFlow<List<MealWithIngredients>> = _selectedDate
        .flatMapLatest { d -> repository.observeMealsForDate(d.toString()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val waterForSelectedDate: StateFlow<Int> = _selectedDate
        .flatMapLatest { d -> repository.observeWaterForDate(d.toString()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val todaySummary: StateFlow<DaySummary> = combine(
        _selectedDate,
        mealsForSelectedDate,
        waterForSelectedDate,
        dailyTargets
    ) { date, meals, water, targets ->
        val totals = meals.fold(NutrientProfile()) { acc, m -> acc + m.totalNutrients }
        val report = OptimalCheckEngine.evaluate(totals, water, targets)
        DaySummary(date = date, totals = totals, waterMl = water, report = report, mealCount = meals.size)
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

    // Letzte 7 Tage (Wochenansicht)
    val weekSummaries: StateFlow<List<DaySummary>> = _selectedDate.flatMapLatest { endDate ->
        val startDate = endDate.minusDays(6)
        combine(
            repository.observeMealsBetween(startDate.toString(), endDate.toString()),
            repository.observeWaterBetween(startDate.toString(), endDate.toString()),
            dailyTargets
        ) { meals, waterMap, targets ->
            val byDate = meals.groupBy { it.meal.date }
            (0L..6L).map { offset ->
                val d = startDate.plusDays(offset)
                val ds = d.toString()
                val dayMeals = byDate[ds].orEmpty()
                val totals = dayMeals.fold(NutrientProfile()) { acc, m -> acc + m.totalNutrients }
                val w = waterMap[ds] ?: 0
                DaySummary(d, totals, w, OptimalCheckEngine.evaluate(totals, w, targets), dayMeals.size)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Aktueller Kalendermonat (Monatsansicht)
    val monthSummaries: StateFlow<List<DaySummary>> = _selectedDate.flatMapLatest { refDate ->
        val ym = YearMonth.from(refDate)
        val start = ym.atDay(1)
        val end = ym.atEndOfMonth()
        combine(
            repository.observeMealsBetween(start.toString(), end.toString()),
            repository.observeWaterBetween(start.toString(), end.toString()),
            dailyTargets
        ) { meals, waterMap, targets ->
            val byDate = meals.groupBy { it.meal.date }
            (1..ym.lengthOfMonth()).map { dayNum ->
                val d = ym.atDay(dayNum)
                val ds = d.toString()
                val dayMeals = byDate[ds].orEmpty()
                val totals = dayMeals.fold(NutrientProfile()) { acc, m -> acc + m.totalNutrients }
                val w = waterMap[ds] ?: 0
                DaySummary(d, totals, w, OptimalCheckEngine.evaluate(totals, w, targets), dayMeals.size)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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

    fun announce(message: String) {
        _statusAnnouncement.value = message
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
            announce("Wasser aktualisiert: $newTotal Milliliter.")
        }
    }

    fun startNewDraft(
        mealType: MealType = MealType.LUNCH,
        source: MealSource = MealSource.MANUAL,
        title: String = "",
        photoPath: String? = null,
        ingredients: List<DraftIngredient> = emptyList()
    ) {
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
            integrityWarning = null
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
                integrityWarning = mealWith.meal.integrityNote
            )
            onLoaded()
        }
    }

    fun updateDraftTitle(newTitle: String) {
        _draft.update { d ->
            val warning = PlausibilityChecker.checkEditIntegrity(
                originalTitle = d.originalTitle,
                newTitle = newTitle,
                originalFiber = d.originalFiber,
                newFiber = d.totalNutrients.fiber,
                isFromPhoto = d.source == MealSource.PHOTO
            )
            d.copy(title = newTitle, integrityWarning = warning)
        }
    }

    fun updateDraftMealType(type: MealType) {
        _draft.update { it.copy(mealType = type) }
    }

    fun addIngredientToDraft(item: FoodCatalogEntity, grams: Double = item.defaultPortionGrams) {
        _draft.update { d ->
            val updated = d.ingredients + DraftIngredient(
                name = item.name,
                grams = grams.coerceAtLeast(1.0),
                per100g = item.per100gProfile(),
                fromDatabase = true
            )
            val newFiber = updated.sumOf { it.totalNutrients.fiber }
            val warning = PlausibilityChecker.checkEditIntegrity(
                d.originalTitle, d.title, d.originalFiber, newFiber, d.source == MealSource.PHOTO
            )
            d.copy(ingredients = updated, integrityWarning = warning)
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
            d.copy(ingredients = updated)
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
                    ironPer100g = per100g.iron,
                    calciumPer100g = per100g.calcium,
                    magnesiumPer100g = per100g.magnesium,
                    potassiumPer100g = per100g.potassium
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
            val newFiber = updated.sumOf { it.totalNutrients.fiber }
            val warning = PlausibilityChecker.checkEditIntegrity(
                d.originalTitle, d.title, d.originalFiber, newFiber, d.source == MealSource.PHOTO
            )
            d.copy(ingredients = updated, integrityWarning = warning)
        }
    }

    fun removeIngredientFromDraft(localId: String) {
        _draft.update { d ->
            d.copy(ingredients = d.ingredients.filterNot { it.localId == localId })
        }
    }

    fun saveCurrentDraft(onSaved: () -> Unit) {
        val d = _draft.value
        if (d.ingredients.isEmpty()) {
            announce("Bitte mindestens eine Zutat hinzufügen.")
            return
        }
        viewModelScope.launch {
            repository.saveMeal(
                existingId = d.existingMealId,
                date = d.date,
                mealType = d.mealType,
                title = d.title.ifBlank { d.ingredients.first().name },
                photoPath = d.photoPath,
                source = d.source,
                integrityNote = d.integrityWarning,
                ingredients = d.ingredients
            )
            announce("Mahlzeit gespeichert.")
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

    fun analyzePhoto(uri: Uri) {
        viewModelScope.launch {
            _isAnalyzingPhoto.value = true
            _photoAnalysis.value = null
            val res = photoAnalyzer.analyzePhoto(uri, profile.value.geminiApiKey)
            _photoAnalysis.value = res
            _isAnalyzingPhoto.value = false
            announce("Foto ausgewertet. Bitte wähle das passende Gericht und prüfe die Zutaten.")
        }
    }

    fun lookupBarcode(barcode: String, onResult: (FoodCatalogEntity?) -> Unit) {
        viewModelScope.launch {
            val found = repository.lookupBarcode(barcode)
            if (found != null) {
                announce("Produkt gefunden: ${found.name}")
            } else {
                announce("Barcode nicht gefunden. Du kannst das Lebensmittel manuell eingeben.")
            }
            onResult(found)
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
            announce("Profil und Zielwerte gespeichert.")
        }
    }

    fun exportBackup(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val json = repository.exportBackupJson()
            onReady(json)
        }
    }
}
