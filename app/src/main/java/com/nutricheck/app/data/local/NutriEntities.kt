package com.nutricheck.app.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.nutricheck.app.model.ActivityLevel
import com.nutricheck.app.model.DraftIngredient
import com.nutricheck.app.model.Gender
import com.nutricheck.app.model.MealSource
import com.nutricheck.app.model.MealType
import com.nutricheck.app.model.NutrientProfile
import com.nutricheck.app.model.NutritionGoal
import kotlin.math.roundToInt

@Entity(tableName = "meal_entries", indices = [Index("date")])
data class MealEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String, // YYYY-MM-DD
    val mealType: String = MealType.LUNCH.name,
    val title: String,
    val photoPath: String? = null,
    val source: String = MealSource.MANUAL.name,
    val integrityNote: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun mealTypeEnum(): MealType = runCatching { MealType.valueOf(mealType) }.getOrDefault(MealType.LUNCH)
    fun sourceEnum(): MealSource = runCatching { MealSource.valueOf(source) }.getOrDefault(MealSource.MANUAL)
}

@Entity(
    tableName = "meal_ingredients",
    foreignKeys = [
        ForeignKey(
            entity = MealEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["mealId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("mealId")]
)
data class MealIngredientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mealId: Long,
    val name: String,
    val grams: Double,
    val fromDatabase: Boolean = true,
    // Nährwerte pro 100g (Quelle der Wahrheit, damit Mengenänderungen immer exakt neu berechnen)
    val calPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val satFatPer100g: Double,
    val fiberPer100g: Double,
    val sugarPer100g: Double,
    val saltPer100g: Double,
    val vitCPer100g: Double,
    val vitDPer100g: Double,
    val vitB12Per100g: Double,
    val folatePer100g: Double = 0.0,
    val ironPer100g: Double,
    val calciumPer100g: Double,
    val magnesiumPer100g: Double,
    val potassiumPer100g: Double
) {
    fun per100gProfile(): NutrientProfile = NutrientProfile(
        calories = calPer100g,
        protein = proteinPer100g,
        carbs = carbsPer100g,
        fat = fatPer100g,
        saturatedFat = satFatPer100g,
        fiber = fiberPer100g,
        sugar = sugarPer100g,
        salt = saltPer100g,
        vitaminC = vitCPer100g,
        vitaminD = vitDPer100g,
        vitaminB12 = vitB12Per100g,
        folate = folatePer100g,
        iron = ironPer100g,
        calcium = calciumPer100g,
        magnesium = magnesiumPer100g,
        potassium = potassiumPer100g
    )

    fun totalNutrients(): NutrientProfile = per100gProfile().scaleByGrams(grams)
}

data class MealWithIngredients(
    @Embedded val meal: MealEntryEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "mealId"
    )
    val ingredients: List<MealIngredientEntity>
) {
    /**
     * Quelle der Wahrheit: Die Nährwerte einer Mahlzeit werden IMMER exakt aus ihren
     * tatsächlichen Zutaten summiert – niemals aus dem Gerichtsnamen.
     */
    val totalNutrients: NutrientProfile
        get() = ingredients.fold(NutrientProfile()) { acc, ing -> acc + ing.totalNutrients() }
}

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val servings: Int = 4,
    val defaultMealType: String = MealType.LUNCH.name,
    val isFavorite: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun mealTypeEnum(): MealType = runCatching { MealType.valueOf(defaultMealType) }.getOrDefault(MealType.LUNCH)
}

@Entity(
    tableName = "recipe_ingredients",
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("recipeId")]
)
data class RecipeIngredientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipeId: Long,
    val name: String,
    val grams: Double, // Gesamtmenge im gesamten Rezept
    val fromDatabase: Boolean = true,
    val calPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val satFatPer100g: Double,
    val fiberPer100g: Double,
    val sugarPer100g: Double,
    val saltPer100g: Double,
    val vitCPer100g: Double = 0.0,
    val vitDPer100g: Double = 0.0,
    val vitB12Per100g: Double = 0.0,
    val folatePer100g: Double = 0.0,
    val ironPer100g: Double = 0.0,
    val calciumPer100g: Double = 0.0,
    val magnesiumPer100g: Double = 0.0,
    val potassiumPer100g: Double = 0.0
) {
    fun per100gProfile(): NutrientProfile = NutrientProfile(
        calories = calPer100g,
        protein = proteinPer100g,
        carbs = carbsPer100g,
        fat = fatPer100g,
        saturatedFat = satFatPer100g,
        fiber = fiberPer100g,
        sugar = sugarPer100g,
        salt = saltPer100g,
        vitaminC = vitCPer100g,
        vitaminD = vitDPer100g,
        vitaminB12 = vitB12Per100g,
        folate = folatePer100g,
        iron = ironPer100g,
        calcium = calciumPer100g,
        magnesium = magnesiumPer100g,
        potassium = potassiumPer100g
    )

    fun totalNutrients(): NutrientProfile = per100gProfile().scaleByGrams(grams)
}

data class RecipeWithIngredients(
    @Embedded val recipe: RecipeEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "recipeId"
    )
    val ingredients: List<RecipeIngredientEntity>
) {
    val totalNutrients: NutrientProfile
        get() = ingredients.fold(NutrientProfile()) { acc, ing -> acc + ing.totalNutrients() }

    val perServingNutrients: NutrientProfile
        get() = totalNutrients.divideBy(recipe.servings.coerceAtLeast(1).toDouble())

    /**
     * Erzeugt exakte Einzelzutaten für die gewünschte Portionsanzahl (z. B. 0.5, 1.0, 2.0).
     * Nährwerte bleiben strikt an die Zutaten gebunden.
     */
    fun toDraftIngredients(portionFactor: Double = 1.0): List<DraftIngredient> {
        val safeServings = recipe.servings.coerceAtLeast(1).toDouble()
        val scale = (portionFactor / safeServings).coerceAtLeast(0.01)
        return ingredients.map { ing ->
            val scaledGrams = (ing.grams * scale).coerceAtLeast(1.0)
            val roundedGrams = if (scaledGrams >= 10.0) scaledGrams.roundToInt().toDouble()
            else (scaledGrams * 10.0).roundToInt() / 10.0
            DraftIngredient(
                name = ing.name,
                grams = roundedGrams,
                per100g = ing.per100gProfile(),
                fromDatabase = ing.fromDatabase
            )
        }
    }
}

@Entity(tableName = "food_catalog", indices = [Index("name"), Index("barcode")])
data class FoodCatalogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String,
    val barcode: String? = null,
    val defaultPortionGrams: Double = 100.0,
    val calPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val satFatPer100g: Double,
    val fiberPer100g: Double,
    val sugarPer100g: Double,
    val saltPer100g: Double,
    val vitCPer100g: Double = 0.0,
    val vitDPer100g: Double = 0.0,
    val vitB12Per100g: Double = 0.0,
    val folatePer100g: Double = 0.0,
    val ironPer100g: Double = 0.0,
    val calciumPer100g: Double = 0.0,
    val magnesiumPer100g: Double = 0.0,
    val potassiumPer100g: Double = 0.0,
    val fiberKnown: Boolean = true
) {
    fun per100gProfile(): NutrientProfile = NutrientProfile(
        calories = calPer100g,
        protein = proteinPer100g,
        carbs = carbsPer100g,
        fat = fatPer100g,
        saturatedFat = satFatPer100g,
        fiber = fiberPer100g,
        sugar = sugarPer100g,
        salt = saltPer100g,
        vitaminC = vitCPer100g,
        vitaminD = vitDPer100g,
        vitaminB12 = vitB12Per100g,
        folate = folatePer100g,
        iron = ironPer100g,
        calcium = calciumPer100g,
        magnesium = magnesiumPer100g,
        potassium = potassiumPer100g
    )
}

@Entity(tableName = "water_logs")
data class WaterLogEntity(
    @PrimaryKey val date: String, // YYYY-MM-DD
    val milliliters: Int = 0
)

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val name: String = "Mein Profil",
    val age: Int = 30,
    val gender: String = Gender.DIVERSE.name,
    val heightCm: Int = 172,
    val weightKg: Double = 72.0,
    val activityLevel: String = ActivityLevel.MODERATE.name,
    val goal: String = NutritionGoal.MAINTAIN.name,
    val customCalories: Double? = null,
    val customFiber: Double? = null,
    val customProtein: Double? = null,
    val customWaterMl: Int? = null,
    val geminiApiKey: String = "",
    val highContrast: Boolean = false,
    val simpleLanguage: Boolean = false
) {
    fun genderEnum(): Gender = runCatching { Gender.valueOf(gender) }.getOrDefault(Gender.DIVERSE)
    fun activityEnum(): ActivityLevel = runCatching { ActivityLevel.valueOf(activityLevel) }.getOrDefault(ActivityLevel.MODERATE)
    fun goalEnum(): NutritionGoal = runCatching { NutritionGoal.valueOf(goal) }.getOrDefault(NutritionGoal.MAINTAIN)
}
