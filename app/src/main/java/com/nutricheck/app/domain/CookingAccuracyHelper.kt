package com.nutricheck.app.domain

import com.nutricheck.app.model.DraftIngredient
import com.nutricheck.app.model.NutrientProfile
import kotlin.math.roundToInt

enum class PreparationOrigin(val label: String, val shortHint: String) {
    HOMEMADE(
        "Selber gemacht",
        "Du weißt selbst, was drin ist – kein versteckter Fertigprodukt-Zuschlag."
    ),
    STORE_BOUGHT(
        "Gekauft / Fertigprodukt",
        "Fertiggerichte & fertige Soßen enthalten oft extra Salz, Fett und etwas Zucker."
    ),
    RESTAURANT(
        "Restaurant / Kantine",
        "Auswärts wird meist mit mehr Bratfett und Salz gekocht."
    )
}

enum class CookingFatOption(val label: String, val ingredientName: String?, val grams: Double) {
    NONE("Kein / kaum Bratfett", null, 0.0),
    ONE_TSP_OIL("Wenig Öl (ca. 1 TL)", "Olivenöl (Bratfett)", 5.0),
    ONE_TBSP_OIL("Normal Öl (ca. 1 EL)", "Olivenöl (Bratfett)", 10.0),
    TWO_TBSP_OIL("Viel Öl (ca. 2 EL)", "Olivenöl (Bratfett)", 20.0),
    ONE_TBSP_BUTTER("Mit Butter (ca. 1 EL)", "Butter (Bratfett)", 10.0)
}

enum class SaltSeasoningOption(val label: String, val saltGrams: Double) {
    NONE("Wenig / gar nicht", 0.0),
    NORMAL("Normal gesalzen", 0.5),
    STRONG("Kräftig gesalzen", 1.2)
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
    private val sugarPer100g = NutrientProfile(calories = 400.0, carbs = 100.0, sugar = 100.0)

    /**
     * Erkennt aus gesprochenem oder getipptem Text automatisch, ob etwas
     * selber gemacht, gekauft/fertig oder auswärts (Restaurant/Kantine) war.
     */
    fun detectPreparationOrigin(text: String): PreparationOrigin {
        val lower = text.lowercase()
        return when {
            listOf("restaurant", "kantine", "imbiss", "mensa", "bistro", "auswärts", "bestellt", "lieferdienst", "café", "cafe")
                .any { lower.contains(it) } -> PreparationOrigin.RESTAURANT
            listOf("fertig", "gekauft", "supermarkt", "tiefkühl", "tk ", "dose", "packung", "bäcker", "fertiggericht", "tütensuppe")
                .any { lower.contains(it) } -> PreparationOrigin.STORE_BOUGHT
            else -> PreparationOrigin.HOMEMADE
        }
    }

    /**
     * Ergänzt transparent und nachvollziehbar typische versteckte Anteile
     * (Fett, Salz, Zucker), wenn etwas NICHT selber gemacht, sondern gekauft
     * oder auswärts gegessen wurde. Bei "Selber gemacht" wird nichts künstlich aufgeschlagen.
     */
    fun toOriginIngredients(
        origin: PreparationOrigin,
        hasMainIngredients: Boolean,
        portionMultiplier: Double = 1.0
    ): List<DraftIngredient> {
        if (!hasMainIngredients || origin == PreparationOrigin.HOMEMADE) return emptyList()
        val mult = portionMultiplier.coerceIn(0.5, 2.0)
        return when (origin) {
            PreparationOrigin.HOMEMADE -> emptyList()
            PreparationOrigin.STORE_BOUGHT -> listOf(
                DraftIngredient(
                    name = "Verstecktes Fett (Fertigprodukt)",
                    grams = (5.0 * mult).roundToInt().toDouble().coerceAtLeast(3.0),
                    per100g = oilPer100g,
                    fromDatabase = true
                ),
                DraftIngredient(
                    name = "Versteckter Zucker (Fertigprodukt)",
                    grams = (4.0 * mult).roundToInt().toDouble().coerceAtLeast(2.0),
                    per100g = sugarPer100g,
                    fromDatabase = true
                ),
                DraftIngredient(
                    name = "Verstecktes Salz (Fertigprodukt)",
                    grams = ((0.9 * mult) * 10.0).roundToInt() / 10.0,
                    per100g = saltPer100g,
                    fromDatabase = true
                )
            )
            PreparationOrigin.RESTAURANT -> listOf(
                DraftIngredient(
                    name = "Bratfett / Öl (Restaurant / Kantine)",
                    grams = (10.0 * mult).roundToInt().toDouble().coerceAtLeast(5.0),
                    per100g = oilPer100g,
                    fromDatabase = true
                ),
                DraftIngredient(
                    name = "Verstecktes Salz (Restaurant / Kantine)",
                    grams = ((1.2 * mult) * 10.0).roundToInt() / 10.0,
                    per100g = saltPer100g,
                    fromDatabase = true
                )
            )
        }
    }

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
            lower.contains("öl") || lower.contains("butter") || lower.contains("margarine") -> listOf(
                HouseholdMeasure("1 TL (5 g)", 5.0),
                HouseholdMeasure("1 EL (10 g)", 10.0),
                HouseholdMeasure("2 EL (20 g)", 20.0)
            )
            lower.contains("honig") || lower.contains("marmelade") || lower.contains("konfitüre") || lower.contains("nuss-nougat") || lower.contains("mus") -> listOf(
                HouseholdMeasure("1 TL (7 g)", 7.0),
                HouseholdMeasure("1 EL (20 g)", 20.0),
                HouseholdMeasure("2 EL (40 g)", 40.0)
            )
            lower.contains("salami") || lower.contains("schinken") || lower.contains("aufschnitt") || lower.contains("wurst") -> listOf(
                HouseholdMeasure("1 Scheibe (15 g)", 15.0),
                HouseholdMeasure("2 Scheiben (30 g)", 30.0),
                HouseholdMeasure("4 Scheiben (60 g)", 60.0)
            )
            lower.contains("käse") || lower.contains("gouda") || lower.contains("emmentaler") || lower.contains("mozzarella") || lower.contains("feta") || lower.contains("camembert") -> listOf(
                HouseholdMeasure("1 Scheibe (25 g)", 25.0),
                HouseholdMeasure("2 Scheiben (50 g)", 50.0),
                HouseholdMeasure("Portion (75 g)", 75.0)
            )
            lower.contains("brot") || lower.contains("toast") -> listOf(
                HouseholdMeasure("1 Scheibe (40 g)", 40.0),
                HouseholdMeasure("1 große Sch. (55 g)", 55.0),
                HouseholdMeasure("2 Scheiben (90 g)", 90.0)
            )
            lower.contains("hühnerei") || lower == "ei" -> listOf(
                HouseholdMeasure("1 Ei (60 g)", 60.0),
                HouseholdMeasure("2 Eier (120 g)", 120.0),
                HouseholdMeasure("3 Eier (180 g)", 180.0)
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
