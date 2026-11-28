package com.nutricheck.app.data

import com.nutricheck.app.data.local.FoodCatalogEntity
import com.nutricheck.app.data.local.MealEntryEntity
import com.nutricheck.app.data.local.MealIngredientEntity
import com.nutricheck.app.data.local.MealWithIngredients
import com.nutricheck.app.data.local.NutriDao
import com.nutricheck.app.data.local.RecipeEntity
import com.nutricheck.app.data.local.RecipeIngredientEntity
import com.nutricheck.app.data.local.RecipeWithIngredients
import com.nutricheck.app.data.local.UserProfileEntity
import com.nutricheck.app.data.local.WaterLogEntity
import com.nutricheck.app.data.remote.OpenFoodFactsClient
import com.nutricheck.app.domain.BackupAndExportManager
import com.nutricheck.app.domain.BackupImportResult
import com.nutricheck.app.domain.OptimalCheckEngine
import com.nutricheck.app.domain.ParsedBackupData
import com.nutricheck.app.model.DraftIngredient
import com.nutricheck.app.model.MealSource
import com.nutricheck.app.model.MealType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class ImportSummary(
    val mealsImported: Int,
    val recipesImported: Int,
    val waterDaysImported: Int,
    val profileRestored: Boolean
)

class NutriRepository(
    private val dao: NutriDao,
    private val offClient: OpenFoodFactsClient = OpenFoodFactsClient()
) {
    /**
     * Initialisiert Profil & lokale Offline-Datenbank.
     * Bei Updates von v1.0.0 auf v2.0.0 werden alle neuen Lebensmittel-Einträge
     * automatisch nachgeladen und Folat-Werte ergänzt – ohne eigene Daten zu verlieren.
     */
    suspend fun ensureInitialized() {
        val existingNames = dao.getAllCatalogNames().toHashSet()
        val missingSeedItems = FoodCatalogSeed.items.filter { it.name !in existingNames }
        if (missingSeedItems.isNotEmpty()) {
            dao.insertCatalogItems(missingSeedItems)
        }
        // Folat-Werte für bestehende v1-Seed-Lebensmittel ergänzen
        if (existingNames.isNotEmpty()) {
            FoodCatalogSeed.items
                .filter { it.name in existingNames && it.folatePer100g > 0.0 }
                .forEach { dao.backfillFolateByName(it.name, it.folatePer100g) }
        }
        if (dao.getProfileOnce() == null) {
            dao.upsertProfile(UserProfileEntity())
        }
    }

    fun observeMealsForDate(date: String): Flow<List<MealWithIngredients>> = dao.observeMealsForDate(date)

    fun observeMealsBetween(startDate: String, endDate: String): Flow<List<MealWithIngredients>> =
        dao.observeMealsBetween(startDate, endDate)

    fun observeRecentMeals(): Flow<List<MealWithIngredients>> = dao.observeRecentMeals()

    fun observeWaterForDate(date: String): Flow<Int> =
        dao.observeWaterForDate(date).map { it?.milliliters ?: 0 }

    fun observeWaterBetween(startDate: String, endDate: String): Flow<Map<String, Int>> =
        dao.observeWaterBetween(startDate, endDate).map { list ->
            list.associate { it.date to it.milliliters }
        }

    fun observeProfile(): Flow<UserProfileEntity> =
        dao.observeProfile().map { it ?: UserProfileEntity() }

    suspend fun getProfileOnce(): UserProfileEntity = dao.getProfileOnce() ?: UserProfileEntity()

    fun observeCatalog(): Flow<List<FoodCatalogEntity>> = dao.observeAllCatalog()

    fun observeRecipes(): Flow<List<RecipeWithIngredients>> = dao.observeAllRecipes()

    suspend fun getMealById(id: Long): MealWithIngredients? = dao.getMealById(id)

    suspend fun getLatestMealByType(type: MealType): MealWithIngredients? = dao.getLatestMealByType(type.name)

    suspend fun getRecipeById(id: Long): RecipeWithIngredients? = dao.getRecipeById(id)

    suspend fun saveMeal(
        existingId: Long,
        date: String,
        mealType: MealType,
        title: String,
        photoPath: String?,
        source: MealSource,
        integrityNote: String?,
        ingredients: List<DraftIngredient>
    ): Long {
        val meal = MealEntryEntity(
            id = existingId,
            date = date,
            mealType = mealType.name,
            title = title.trim().ifBlank { mealType.label },
            photoPath = photoPath,
            source = source.name,
            integrityNote = integrityNote
        )
        val entities = ingredients.map { ing ->
            val p = ing.per100g
            MealIngredientEntity(
                mealId = existingId,
                name = ing.name,
                grams = ing.grams,
                fromDatabase = ing.fromDatabase,
                calPer100g = p.calories,
                proteinPer100g = p.protein,
                carbsPer100g = p.carbs,
                fatPer100g = p.fat,
                satFatPer100g = p.saturatedFat,
                fiberPer100g = p.fiber,
                sugarPer100g = p.sugar,
                saltPer100g = p.salt,
                vitCPer100g = p.vitaminC,
                vitDPer100g = p.vitaminD,
                vitB12Per100g = p.vitaminB12,
                folatePer100g = p.folate,
                ironPer100g = p.iron,
                calciumPer100g = p.calcium,
                magnesiumPer100g = p.magnesium,
                potassiumPer100g = p.potassium
            )
        }
        return dao.saveMealWithIngredients(meal, entities)
    }

    suspend fun deleteMeal(mealId: Long) = dao.deleteMealById(mealId)

    suspend fun saveRecipe(
        existingId: Long = 0L,
        name: String,
        servings: Int,
        defaultMealType: MealType,
        isFavorite: Boolean = true,
        ingredients: List<DraftIngredient>
    ): Long {
        val recipe = RecipeEntity(
            id = existingId,
            name = name.trim().ifBlank { "Mein Rezept" },
            servings = servings.coerceIn(1, 50),
            defaultMealType = defaultMealType.name,
            isFavorite = isFavorite
        )
        val entities = ingredients.map { ing ->
            val p = ing.per100g
            RecipeIngredientEntity(
                recipeId = existingId,
                name = ing.name,
                grams = ing.grams,
                fromDatabase = ing.fromDatabase,
                calPer100g = p.calories,
                proteinPer100g = p.protein,
                carbsPer100g = p.carbs,
                fatPer100g = p.fat,
                satFatPer100g = p.saturatedFat,
                fiberPer100g = p.fiber,
                sugarPer100g = p.sugar,
                saltPer100g = p.salt,
                vitCPer100g = p.vitaminC,
                vitDPer100g = p.vitaminD,
                vitB12Per100g = p.vitaminB12,
                folatePer100g = p.folate,
                ironPer100g = p.iron,
                calciumPer100g = p.calcium,
                magnesiumPer100g = p.magnesium,
                potassiumPer100g = p.potassium
            )
        }
        return dao.saveRecipeWithIngredients(recipe, entities)
    }

    suspend fun deleteRecipe(recipeId: Long) = dao.deleteRecipeById(recipeId)

    suspend fun addWater(date: String, deltaMl: Int, currentMl: Int) {
        val updated = (currentMl + deltaMl).coerceIn(0, 10000)
        dao.upsertWater(WaterLogEntity(date = date, milliliters = updated))
    }

    suspend fun saveProfile(profile: UserProfileEntity) = dao.upsertProfile(profile)

    suspend fun searchLocalCatalog(query: String): List<FoodCatalogEntity> =
        if (query.isBlank()) FoodCatalogSeed.items else dao.searchCatalog(query)

    suspend fun searchOnlineOpenFoodFacts(query: String): List<FoodCatalogEntity> =
        offClient.searchGermanProducts(query)

    suspend fun lookupBarcode(barcode: String): FoodCatalogEntity? {
        dao.findByBarcode(barcode)?.let { return it }
        val remote = offClient.fetchByBarcode(barcode) ?: return null
        val newId = dao.insertCatalogItem(remote)
        return remote.copy(id = newId)
    }

    suspend fun updateCatalogItem(item: FoodCatalogEntity) {
        if (item.id > 0L) {
            dao.updateCatalogItem(item)
        } else {
            dao.insertCatalogItem(item)
        }
    }

    suspend fun addCustomFoodToCatalog(item: FoodCatalogEntity): Long = dao.insertCatalogItem(item)

    suspend fun exportBackupJson(): String {
        val meals = dao.getAllMealsOnce()
        val waters = dao.getAllWaterOnce()
        val recipes = dao.getAllRecipesOnce()
        val profile = dao.getProfileOnce() ?: UserProfileEntity()
        val seedNames = FoodCatalogSeed.items.map { it.name }.toHashSet()
        val customCatalog = dao.getAllCatalogOnce().filter { it.name !in seedNames }

        return BackupAndExportManager.exportToJson(
            profile = profile,
            waterLogs = waters,
            meals = meals,
            recipes = recipes,
            customCatalogItems = customCatalog
        )
    }

    suspend fun importBackupJson(rawJson: String, replaceExisting: Boolean): Result<ImportSummary> {
        val existingKey = dao.getProfileOnce()?.geminiApiKey.orEmpty()
        return when (val parsed = BackupAndExportManager.parseBackupJson(rawJson, existingKey)) {
            is BackupImportResult.Error -> Result.failure(IllegalArgumentException(parsed.message))
            is BackupImportResult.Success -> {
                val summary = applyParsedBackup(parsed.data, replaceExisting)
                Result.success(summary)
            }
        }
    }

    private suspend fun applyParsedBackup(data: ParsedBackupData, replaceExisting: Boolean): ImportSummary {
        if (replaceExisting) {
            dao.deleteAllMeals()
            dao.deleteAllRecipes()
            dao.deleteAllWater()
        }

        var profileRestored = false
        data.profile?.let {
            dao.upsertProfile(it)
            profileRestored = true
        }

        data.waterLogs.forEach { w ->
            dao.upsertWater(w)
        }

        data.meals.forEach { (meal, ingredients) ->
            dao.saveMealWithIngredients(meal.copy(id = 0), ingredients)
        }

        data.recipes.forEach { (recipe, ingredients) ->
            dao.saveRecipeWithIngredients(recipe.copy(id = 0), ingredients)
        }

        if (data.customCatalogItems.isNotEmpty()) {
            val existingNames = dao.getAllCatalogNames().toHashSet()
            val toAdd = data.customCatalogItems.filter { it.name !in existingNames }
            if (toAdd.isNotEmpty()) {
                dao.insertCatalogItems(toAdd)
            }
        }

        return ImportSummary(
            mealsImported = data.meals.size,
            recipesImported = data.recipes.size,
            waterDaysImported = data.waterLogs.size,
            profileRestored = profileRestored
        )
    }

    suspend fun exportDoctorCsv(): String {
        val meals = dao.getAllMealsOnce()
        val waters = dao.getAllWaterOnce()
        val profile = dao.getProfileOnce() ?: UserProfileEntity()
        val targets = OptimalCheckEngine.calculateDailyTargets(profile)
        return BackupAndExportManager.exportDoctorCsv(meals, waters, targets)
    }
}
