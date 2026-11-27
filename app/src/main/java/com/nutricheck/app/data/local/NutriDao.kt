package com.nutricheck.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NutriDao {

    @Transaction
    @Query("SELECT * FROM meal_entries WHERE date = :date ORDER BY createdAt ASC")
    fun observeMealsForDate(date: String): Flow<List<MealWithIngredients>>

    @Transaction
    @Query("SELECT * FROM meal_entries WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC, createdAt ASC")
    fun observeMealsBetween(startDate: String, endDate: String): Flow<List<MealWithIngredients>>

    @Transaction
    @Query("SELECT * FROM meal_entries ORDER BY date DESC, createdAt DESC")
    suspend fun getAllMealsOnce(): List<MealWithIngredients>

    @Transaction
    @Query("SELECT * FROM meal_entries WHERE id = :mealId")
    suspend fun getMealById(mealId: Long): MealWithIngredients?

    @Transaction
    @Query("SELECT * FROM meal_entries WHERE mealType = :mealType ORDER BY date DESC, createdAt DESC LIMIT 1")
    suspend fun getLatestMealByType(mealType: String): MealWithIngredients?

    @Transaction
    @Query("SELECT * FROM meal_entries ORDER BY date DESC, createdAt DESC LIMIT 20")
    fun observeRecentMeals(): Flow<List<MealWithIngredients>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeal(meal: MealEntryEntity): Long

    @Update
    suspend fun updateMeal(meal: MealEntryEntity)

    @Query("DELETE FROM meal_entries WHERE id = :mealId")
    suspend fun deleteMealById(mealId: Long)

    @Query("DELETE FROM meal_entries")
    suspend fun deleteAllMeals()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIngredients(ingredients: List<MealIngredientEntity>)

    @Query("DELETE FROM meal_ingredients WHERE mealId = :mealId")
    suspend fun deleteIngredientsForMeal(mealId: Long)

    @Transaction
    suspend fun saveMealWithIngredients(
        meal: MealEntryEntity,
        ingredients: List<MealIngredientEntity>
    ): Long {
        val mealId = if (meal.id == 0L) {
            insertMeal(meal)
        } else {
            updateMeal(meal)
            deleteIngredientsForMeal(meal.id)
            meal.id
        }
        insertIngredients(ingredients.map { it.copy(id = 0, mealId = mealId) })
        return mealId
    }

    // Recipes
    @Transaction
    @Query("SELECT * FROM recipes ORDER BY isFavorite DESC, name ASC")
    fun observeAllRecipes(): Flow<List<RecipeWithIngredients>>

    @Transaction
    @Query("SELECT * FROM recipes ORDER BY isFavorite DESC, name ASC")
    suspend fun getAllRecipesOnce(): List<RecipeWithIngredients>

    @Transaction
    @Query("SELECT * FROM recipes WHERE id = :recipeId")
    suspend fun getRecipeById(recipeId: Long): RecipeWithIngredients?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipe(recipe: RecipeEntity): Long

    @Update
    suspend fun updateRecipe(recipe: RecipeEntity)

    @Query("DELETE FROM recipes WHERE id = :recipeId")
    suspend fun deleteRecipeById(recipeId: Long)

    @Query("DELETE FROM recipes")
    suspend fun deleteAllRecipes()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipeIngredients(ingredients: List<RecipeIngredientEntity>)

    @Query("DELETE FROM recipe_ingredients WHERE recipeId = :recipeId")
    suspend fun deleteIngredientsForRecipe(recipeId: Long)

    @Transaction
    suspend fun saveRecipeWithIngredients(
        recipe: RecipeEntity,
        ingredients: List<RecipeIngredientEntity>
    ): Long {
        val recipeId = if (recipe.id == 0L) {
            insertRecipe(recipe)
        } else {
            updateRecipe(recipe)
            deleteIngredientsForRecipe(recipe.id)
            recipe.id
        }
        insertRecipeIngredients(ingredients.map { it.copy(id = 0, recipeId = recipeId) })
        return recipeId
    }

    // Water
    @Query("SELECT * FROM water_logs WHERE date = :date")
    fun observeWaterForDate(date: String): Flow<WaterLogEntity?>

    @Query("SELECT * FROM water_logs WHERE date BETWEEN :startDate AND :endDate")
    fun observeWaterBetween(startDate: String, endDate: String): Flow<List<WaterLogEntity>>

    @Query("SELECT * FROM water_logs")
    suspend fun getAllWaterOnce(): List<WaterLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWater(log: WaterLogEntity)

    @Query("DELETE FROM water_logs")
    suspend fun deleteAllWater()

    // Food Catalog
    @Query("SELECT * FROM food_catalog ORDER BY name ASC")
    fun observeAllCatalog(): Flow<List<FoodCatalogEntity>>

    @Query("SELECT * FROM food_catalog ORDER BY name ASC")
    suspend fun getAllCatalogOnce(): List<FoodCatalogEntity>

    @Query("SELECT name FROM food_catalog")
    suspend fun getAllCatalogNames(): List<String>

    @Query("SELECT * FROM food_catalog WHERE name LIKE '%' || :query || '%' OR category LIKE '%' || :query || '%' ORDER BY name ASC LIMIT 60")
    suspend fun searchCatalog(query: String): List<FoodCatalogEntity>

    @Query("SELECT * FROM food_catalog WHERE barcode = :barcode LIMIT 1")
    suspend fun findByBarcode(barcode: String): FoodCatalogEntity?

    @Query("SELECT COUNT(*) FROM food_catalog")
    suspend fun catalogCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCatalogItems(items: List<FoodCatalogEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCatalogItem(item: FoodCatalogEntity): Long

    @Update
    suspend fun updateCatalogItem(item: FoodCatalogEntity)

    @Query("UPDATE food_catalog SET folatePer100g = :folate WHERE name = :name AND folatePer100g = 0.0")
    suspend fun backfillFolateByName(name: String, folate: Double)

    // User Profile
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfileOnce(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)
}
