package com.nutricheck.app.domain

import com.nutricheck.app.model.DraftIngredient
import com.nutricheck.app.model.NutrientProfile
import kotlin.math.roundToInt

enum class CookingFatOption(val label: String, val ingredientName: String?, val grams: Double) {
    NONE("Kein Bratfett", null, 0.0),
    ONE_TSP_OIL("1 TL Öl (+44 kcal)", "Olivenöl (Bratfett)", 5.0),
    ONE_TBSP_OIL("1 EL Öl (+88 kcal)", "Olivenöl (Bratfett)", 10.0),
    TWO_TBSP_OIL("2 EL Öl (+177 kcal)", "Olivenöl (Bratfett)", 20.0),
    ONE_TBSP_BUTTER("1 EL Butter (+74 kcal)", "Butter (Bratfett)", 10.0)
}

enum class SaltSeasoningOption(val label: String, val saltGrams: Double) {
    NONE("Wenig / keins", 0.0),
    NORMAL("Normal (+0,5 g Salz)", 0.5),
    STRONG("Kräftig (+1,2 g Salz)", 1.2)
}

data class HouseholdMeasure(val label: String, val grams: Double)

/**
 * Genauigkeits-Helfer für exakte Kalorien, Fett, Eiweiß, Ballaststoffe & Salz:
 * - Verstecktes Bratfett & Salz per 1 Tipp
 * - Roh/Trocken <-> Gekocht Umrechnung (z. B. 80 g trockene Nudeln = 200 g gekochte Nudeln)
 * - Einfache Haushaltsmaße (TL, EL, Scheibe, Handvoll, Portion)
 */
object CookingAccuracyHelper {

    private val oilPer100g = NutrientProfile(calories = 884.0, fat = 100.0, saturatedFat = 14.0)
    private val butterPer100g = NutrientProfile(calories = 741.0, protein = 0.7, carbs = 0.6, fat = 82.0, saturatedFat = 51.0, sugar = 0.6, salt = 0.03, vitaminD = 1.2, calcium = 15.0, potassium = 20.0)
    private val saltPer100g = NutrientProfile(salt = 100.0)

    fun toFatIngredient(option: CookingFatOption): DraftIngredient? {
        val name = option.ingredientName ?: return null
        val profile = if (option == CookingFatOption.ONE_TBSP_BUTTER) butterPer100g else oilPer100g
        return DraftIngredient(
            name = name,
            grams = option.grams,
            per100g = profile,
            fromDatabase = true
        )
    }

    fun toSaltIngredient(option: SaltSeasoningOption): DraftIngredient? {
        if (option.saltGrams <= 0.0) return null
        return DraftIngredient(
            name = "Speisesalz (nachgewürzt)",
            grams = option.saltGrams,
            per100g = saltPer100g,
            fromDatabase = true
        )
    }

    /**
     * Erkennt typische gekochte Trockenprodukte (Nudeln, Reis, Hülsenfrüchte, Getreide),
     * bei denen Roh- vs. Gekocht-Gewicht einen ~2,5-fachen Unterschied macht.
     */
    fun isCookedDryStaple(ingredientName: String): Boolean {
        val lower = ingredientName.lowercase()
        if (!lower.contains("gekocht")) return false
        val keywords = listOf("nudel", "reis", "linse", "kichererbse", "bohne", "quinoa", "bulgur", "couscous", "hirse", "buchweizen")
        return keywords.any { lower.contains(it) }
    }

    fun rawToCookedGrams(rawGrams: Double): Double = (rawGrams * 2.5).roundToInt().toDouble().coerceAtLeast(5.0)

    fun cookedToRawGrams(cookedGrams: Double): Double = (cookedGrams / 2.5).roundToInt().toDouble().coerceAtLeast(5.0)

    fun householdMeasuresFor(ingredientName: String): List<HouseholdMeasure> {
        val lower = ingredientName.lowercase()
        return when {
            lower.contains("öl") || lower.contains("butter") || lower.contains("margarine") || lower.contains("honig") || lower.contains("marmelade") -> listOf(
                HouseholdMeasure("1 TL (5 g)", 5.0),
                HouseholdMeasure("1 EL (15 g)", 15.0),
                HouseholdMeasure("2 EL (30 g)", 30.0)
            )
            lower.contains("brot") || lower.contains("toast") || lower.contains("käse") || lower.contains("schinken") || lower.contains("salami") -> listOf(
                HouseholdMeasure("1 Scheibe (35 g)", 35.0),
                HouseholdMeasure("1 große Sch. (50 g)", 50.0),
                HouseholdMeasure("2 Scheiben (100 g)", 100.0)
            )
            lower.contains("brühe") || lower.contains("milch") || lower.contains("drink") || lower.contains("saft") || lower.contains("kaffee") || lower.contains("tee") -> listOf(
                HouseholdMeasure("1 Tasse (150 ml)", 150.0),
                HouseholdMeasure("1 Glas (250 ml)", 250.0),
                HouseholdMeasure("1 Teller (300 ml)", 300.0)
            )
            lower.contains("nuss") || lower.contains("nüsse") || lower.contains("mandel") || lower.contains("samen") || lower.contains("kerne") || lower.contains("beeren") -> listOf(
                HouseholdMeasure("1 EL (15 g)", 15.0),
                HouseholdMeasure("1 Handvoll (30 g)", 30.0),
                HouseholdMeasure("Schälchen (80 g)", 80.0)
            )
            else -> listOf(
                HouseholdMeasure("1 EL (15 g)", 15.0),
                HouseholdMeasure("1 Handvoll (50 g)", 50.0),
                HouseholdMeasure("1 Portion (150 g)", 150.0),
                HouseholdMeasure("Groß (250 g)", 250.0)
            )
        }
    }
}
