package com.nutricheck.app.model

enum class MealType(val label: String, val sortOrder: Int) {
    BREAKFAST("Frühstück", 0),
    LUNCH("Mittagessen", 1),
    DINNER("Abendbrot", 2),
    SNACK("Zwischendurch", 3)
}

enum class MealSource(val label: String) {
    PHOTO("Foto"),
    BARCODE("Barcode"),
    RECIPE("Rezept"),
    MANUAL("Eingabe")
}

enum class Gender(val label: String) {
    FEMALE("Weiblich"),
    MALE("Männlich"),
    DIVERSE("Divers")
}

enum class ActivityLevel(val label: String, val factor: Double) {
    LOW("Wenig Bewegung", 1.3),
    MODERATE("Normal aktiv", 1.5),
    ACTIVE("Sehr aktiv", 1.75)
}

enum class NutritionGoal(val label: String, val calorieDelta: Double) {
    LOSE("Abnehmen", -350.0),
    MAINTAIN("Gewicht halten", 0.0),
    GAIN("Muskelaufbau / Zunehmen", 300.0)
}

data class NutrientProfile(
    val calories: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val saturatedFat: Double = 0.0,
    val fiber: Double = 0.0,
    val sugar: Double = 0.0,
    val salt: Double = 0.0,
    val vitaminC: Double = 0.0,
    val vitaminD: Double = 0.0,
    val vitaminB12: Double = 0.0,
    val folate: Double = 0.0, // µg (DGE-Richtwert: 300 µg/Tag)
    val iron: Double = 0.0,
    val calcium: Double = 0.0,
    val magnesium: Double = 0.0,
    val potassium: Double = 0.0
) {
    operator fun plus(other: NutrientProfile): NutrientProfile = NutrientProfile(
        calories = calories + other.calories,
        protein = protein + other.protein,
        carbs = carbs + other.carbs,
        fat = fat + other.fat,
        saturatedFat = saturatedFat + other.saturatedFat,
        fiber = fiber + other.fiber,
        sugar = sugar + other.sugar,
        salt = salt + other.salt,
        vitaminC = vitaminC + other.vitaminC,
        vitaminD = vitaminD + other.vitaminD,
        vitaminB12 = vitaminB12 + other.vitaminB12,
        folate = folate + other.folate,
        iron = iron + other.iron,
        calcium = calcium + other.calcium,
        magnesium = magnesium + other.magnesium,
        potassium = potassium + other.potassium
    )

    fun scaleByGrams(grams: Double): NutrientProfile {
        val factor = grams / 100.0
        return NutrientProfile(
            calories = calories * factor,
            protein = protein * factor,
            carbs = carbs * factor,
            fat = fat * factor,
            saturatedFat = saturatedFat * factor,
            fiber = fiber * factor,
            sugar = sugar * factor,
            salt = salt * factor,
            vitaminC = vitaminC * factor,
            vitaminD = vitaminD * factor,
            vitaminB12 = vitaminB12 * factor,
            folate = folate * factor,
            iron = iron * factor,
            calcium = calcium * factor,
            magnesium = magnesium * factor,
            potassium = potassium * factor
        )
    }

    fun divideBy(divisor: Double): NutrientProfile {
        if (divisor <= 0.0) return NutrientProfile()
        return NutrientProfile(
            calories = calories / divisor,
            protein = protein / divisor,
            carbs = carbs / divisor,
            fat = fat / divisor,
            saturatedFat = saturatedFat / divisor,
            fiber = fiber / divisor,
            sugar = sugar / divisor,
            salt = salt / divisor,
            vitaminC = vitaminC / divisor,
            vitaminD = vitaminD / divisor,
            vitaminB12 = vitaminB12 / divisor,
            folate = folate / divisor,
            iron = iron / divisor,
            calcium = calcium / divisor,
            magnesium = magnesium / divisor,
            potassium = potassium / divisor
        )
    }
}

enum class NutrientStatus {
    OPTIMAL,
    SLIGHTLY_LOW,
    SLIGHTLY_HIGH,
    CRITICAL_LOW,
    CRITICAL_HIGH
}

data class NutrientEvaluation(
    val key: String,
    val label: String,
    val unit: String,
    val actual: Double,
    val target: Double,
    val isUpperLimit: Boolean,
    val status: NutrientStatus,
    val hint: String
)

data class FoodRecommendation(
    val foodName: String,
    val recommendedGrams: Int,
    val nutrientGain: Double,
    val unit: String
)

data class NutrientFoodSuggestion(
    val nutrientKey: String,
    val nutrientLabel: String,
    val missingAmount: Double,
    val unit: String,
    val recommendations: List<FoodRecommendation>
)

data class OptimalReport(
    val score: Int,
    val overallStatus: NutrientStatus,
    val evaluations: List<NutrientEvaluation>,
    val tips: List<String>,
    val foodSuggestions: List<NutrientFoodSuggestion> = emptyList()
)

data class MealEvaluation(
    val mealType: MealType,
    val status: NutrientStatus,
    val statusLabel: String,
    val positives: List<String>,
    val missingOrLow: List<String>,
    val tooHigh: List<String>,
    val tip: String,
    val spokenSummary: String
)

data class DailyTargets(
    val nutrients: NutrientProfile,
    val waterMl: Int
)

data class HonestyMetrics(
    val totalMeals: Int,
    val exactDatabaseOrBarcodeMeals: Int,
    val barcodeMeals: Int,
    val recipeMeals: Int,
    val photoMeals: Int,
    val customOrEditedMeals: Int,
    val exactPercent: Int,
    val summaryText: String,
    val shortSummaryText: String
)

data class DraftIngredient(
    val localId: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val grams: Double,
    val per100g: NutrientProfile,
    val fromDatabase: Boolean = true
) {
    val totalNutrients: NutrientProfile
        get() = per100g.scaleByGrams(grams)
}
