package com.nutricheck.app.data

import com.nutricheck.app.data.local.FoodCatalogEntity
import com.nutricheck.app.data.local.MealEntryEntity
import com.nutricheck.app.data.local.MealIngredientEntity
import com.nutricheck.app.data.local.MealWithIngredients
import com.nutricheck.app.data.local.NutriDao
import com.nutricheck.app.data.local.UserProfileEntity
import com.nutricheck.app.data.local.WaterLogEntity
import com.nutricheck.app.data.remote.OpenFoodFactsClient
import com.nutricheck.app.model.DraftIngredient
import com.nutricheck.app.model.MealSource
import com.nutricheck.app.model.MealType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

class NutriRepository(
    private val dao: NutriDao,
    private val offClient: OpenFoodFactsClient = OpenFoodFactsClient()
) {
    suspend fun ensureInitialized() {
        if (dao.catalogCount() == 0) {
            dao.insertCatalogItems(FoodCatalogSeed.items)
        }
        if (dao.getProfileOnce() == null) {
            dao.upsertProfile(UserProfileEntity())
        }
    }

    fun observeMealsForDate(date: String): Flow<List<MealWithIngredients>> = dao.observeMealsForDate(date)

    fun observeMealsBetween(startDate: String, endDate: String): Flow<List<MealWithIngredients>> =
        dao.observeMealsBetween(startDate, endDate)

    fun observeWaterForDate(date: String): Flow<Int> =
        dao.observeWaterForDate(date).map { it?.milliliters ?: 0 }

    fun observeWaterBetween(startDate: String, endDate: String): Flow<Map<String, Int>> =
        dao.observeWaterBetween(startDate, endDate).map { list ->
            list.associate { it.date to it.milliliters }
        }

    fun observeProfile(): Flow<UserProfileEntity> =
        dao.observeProfile().map { it ?: UserProfileEntity() }

    fun observeCatalog(): Flow<List<FoodCatalogEntity>> = dao.observeAllCatalog()

    suspend fun getMealById(id: Long): MealWithIngredients? = dao.getMealById(id)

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
                ironPer100g = p.iron,
                calciumPer100g = p.calcium,
                magnesiumPer100g = p.magnesium,
                potassiumPer100g = p.potassium
            )
        }
        return dao.saveMealWithIngredients(meal, entities)
    }

    suspend fun deleteMeal(mealId: Long) = dao.deleteMealById(mealId)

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
        dao.insertCatalogItem(remote)
        return remote
    }

    suspend fun addCustomFoodToCatalog(item: FoodCatalogEntity): Long = dao.insertCatalogItem(item)

    suspend fun exportBackupJson(): String {
        val meals = dao.getAllMealsOnce()
        val waters = dao.getAllWaterOnce()
        val profile = dao.getProfileOnce() ?: UserProfileEntity()

        val root = JSONObject()
        root.put("version", 1)
        root.put("profile", JSONObject().apply {
            put("name", profile.name)
            put("age", profile.age)
            put("gender", profile.gender)
            put("heightCm", profile.heightCm)
            put("weightKg", profile.weightKg)
            put("activityLevel", profile.activityLevel)
            put("goal", profile.goal)
        })
        root.put("water", JSONArray().apply {
            waters.forEach { w ->
                put(JSONObject().put("date", w.date).put("milliliters", w.milliliters))
            }
        })
        root.put("meals", JSONArray().apply {
            meals.forEach { m ->
                put(JSONObject().apply {
                    put("date", m.meal.date)
                    put("mealType", m.meal.mealType)
                    put("title", m.meal.title)
                    put("source", m.meal.source)
                    put("ingredients", JSONArray().apply {
                        m.ingredients.forEach { ing ->
                            put(JSONObject().apply {
                                put("name", ing.name)
                                put("grams", ing.grams)
                                put("calPer100g", ing.calPer100g)
                                put("proteinPer100g", ing.proteinPer100g)
                                put("carbsPer100g", ing.carbsPer100g)
                                put("fatPer100g", ing.fatPer100g)
                                put("fiberPer100g", ing.fiberPer100g)
                                put("sugarPer100g", ing.sugarPer100g)
                                put("saltPer100g", ing.saltPer100g)
                            })
                        }
                    })
                })
            }
        })
        return root.toString(2)
    }
}
