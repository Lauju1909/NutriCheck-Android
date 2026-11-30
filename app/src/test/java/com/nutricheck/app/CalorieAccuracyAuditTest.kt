package com.nutricheck.app

import com.nutricheck.app.data.FoodCatalogSeed
import com.nutricheck.app.data.remote.OpenFoodFactsClient
import com.nutricheck.app.domain.CookingAccuracyHelper
import com.nutricheck.app.domain.GeminiExtrasParser
import com.nutricheck.app.domain.GeminiPhotoParser
import com.nutricheck.app.domain.PlausibilityChecker
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalorieAccuracyAuditTest {

    private val catalog = FoodCatalogSeed.items

    @Test
    fun all249OfflineCatalogFoodsMatchAtwaterEnergyAndMacroBounds() {
        assertTrue(catalog.size >= 240)
        for (item in catalog) {
            assertTrue("sugar <= carbs for ${item.name}", item.sugarPer100g <= item.carbsPer100g + 0.5)
            assertTrue("satFat <= fat for ${item.name}", item.satFatPer100g <= item.fatPer100g + 0.5)
            val macroSum = item.proteinPer100g + item.carbsPer100g + item.fatPer100g + item.fiberPer100g
            assertTrue("macro+fiber sum <= 103g for ${item.name} (was $macroSum)", macroSum <= 103.0)

            val atwaterExcl = item.proteinPer100g * 4.0 + item.carbsPer100g * 4.0 + item.fatPer100g * 9.0 + item.fiberPer100g * 2.0
            val atwaterIncl = item.proteinPer100g * 4.0 + item.carbsPer100g * 4.0 + item.fatPer100g * 9.0
            val lo = minOf(atwaterExcl, atwaterIncl)
            val hi = maxOf(atwaterExcl, atwaterIncl)
            if (item.calPer100g > 20.0) {
                assertTrue(
                    "kcal (${item.calPer100g}) out of Atwater range [$lo..$hi] for ${item.name}",
                    item.calPer100g >= lo - maxOf(20.0, lo * 0.12) &&
                        item.calPer100g <= hi + maxOf(20.0, hi * 0.12)
                )
            }
        }
    }

    @Test
    fun geminiCatalogMatcherNeverMatchesWrongFoodForShortOrCommonTerms() {
        val cases = mapOf(
            "Ei" to "Hühnerei (gekocht)",
            "Käse" to "Gouda / Schnittkäse",
            "Reibekäse" to "Gouda / Schnittkäse",
            "Spaghetti" to "Weizennudeln (gekocht)",
            "Hackfleischsoße" to "Bolognesesoße (Rind & Tomate)",
            "Hühnerfleisch" to "Hähnchenbrust (gegart)",
            "Öl" to "Olivenöl",
            "Brot" to "Mischbrot",
            "Salat" to "Blattsalat / Feldsalat",
            "Dressing" to "Salatdressing (Essig & Öl)"
        )
        for ((query, expected) in cases) {
            val matched = GeminiPhotoParser.matchCatalogItem(query, catalog)
            assertNotNull("Expected match for '$query'", matched)
            assertEquals("Query '$query' matched wrong item", expected, matched!!.name)
        }
    }

    @Test
    fun sanitizePer100gCaloriesFixesKjZeroKcalDrinksAndWildAiMistakes() {
        // 1. Echte 0-kcal-Getränke bleiben 0 kcal
        assertEquals(0.0, PlausibilityChecker.sanitizePer100gCalories(0.0, 0.0, 0.0, 0.0, 0.0), 0.01)

        // 2. Versehentliche kJ im kcal-Feld (1520 kJ -> ~363 kcal)
        val fromKj = PlausibilityChecker.sanitizePer100gCalories(1520.0, 12.5, 71.0, 2.0, 3.0)
        assertTrue("1520 kJ should convert to ~363 kcal, got $fromKj", fromKj in 355.0..370.0)

        // 3. Fehlende 0 kcal trotz Makros -> Atwater (~351 kcal)
        val missingKcal = PlausibilityChecker.sanitizePer100gCalories(0.0, 12.0, 60.0, 7.0, 0.0)
        assertEquals(351.0, missingKcal, 2.0)

        // 4. Extrem unplausible KI-Portions-kcal in per100g (650 kcal bei P=5, C=20, F=2 -> 118 kcal)
        val fixedAi = PlausibilityChecker.sanitizePer100gCalories(650.0, 5.0, 20.0, 2.0, 0.0)
        assertEquals(118.0, fixedAi, 2.0)

        // 5. Gemini Photo Fallback für 0-kcal-Getränk bleibt 0 kcal (nicht 100 kcal!)
        val waterJson = """
            {
              "dishName": "Mineralwasser",
              "templateId": "snacks",
              "confidenceNote": "Ein Glas Wasser.",
              "ingredients": [
                {"name": "Mineralwasser still", "grams": 250, "uncertain": false, "calPer100g": 0, "proteinPer100g": 0, "carbsPer100g": 0, "fatPer100g": 0, "fiberPer100g": 0}
              ],
              "followUpQuestions": []
            }
        """.trimIndent()
        val parsedWater = GeminiPhotoParser.parseStructuredResponse(waterJson, catalog)
        assertNotNull(parsedWater)
        assertEquals(0.0, parsedWater!!.recognizedIngredients.first().matchedCatalogItem!!.calPer100g, 0.01)

        // 6. OCR-Scanner kJ-Fehler wird automatisch korrigiert
        val ocrKjJson = """
            {
              "productName": "Vollkorn-Cracker",
              "portionGrams": 30,
              "calories": 1650,
              "protein": 11.0,
              "carbs": 65.0,
              "sugar": 2.0,
              "fat": 9.0,
              "saturatedFat": 1.2,
              "fiber": 8.0,
              "salt": 1.4
            }
        """.trimIndent()
        val ocrResult = GeminiExtrasParser.parseNutritionLabelResponse(ocrKjJson, "test")
        assertNotNull(ocrResult)
        assertTrue("OCR 1650 kJ should convert to ~394 kcal, got ${ocrResult!!.per100g.calories}", ocrResult.per100g.calories in 385.0..410.0)

        // 7. Open Food Facts Crowdsourcing-kJ-Fehler wird automatisch korrigiert
        val offClient = OpenFoodFactsClient()
        val badOffJson = JSONObject(
            """
            {
              "product_name_de": "Test-Haferkekse",
              "nutriments": {
                "energy-kcal_100g": 1850,
                "proteins_100g": 8.0,
                "carbohydrates_100g": 65.0,
                "fat_100g": 16.0,
                "fiber_100g": 5.0,
                "sodium_100g": 0.2
              }
            }
            """.trimIndent()
        )
        val parsedOff = offClient.parseProductJson(badOffJson, "4000000000001")
        assertNotNull(parsedOff)
        assertTrue("OFF 1850 kJ-in-kcal should convert to ~442 kcal, got ${parsedOff!!.calPer100g}", parsedOff.calPer100g in 430.0..460.0)
        assertEquals(0.5, parsedOff.saltPer100g, 0.01)
    }

    @Test
    fun householdMeasuresAndRawCookedConversionsAreRealistic() {
        assertEquals(200.0, CookingAccuracyHelper.rawToCookedGrams(80.0), 0.1)
        assertEquals(80.0, CookingAccuracyHelper.cookedToRawGrams(200.0), 0.1)

        val salami = CookingAccuracyHelper.householdMeasuresFor("Salami")
        assertEquals(15.0, salami.first().grams, 0.1)

        val gouda = CookingAccuracyHelper.householdMeasuresFor("Gouda / Schnittkäse")
        assertEquals(25.0, gouda.first().grams, 0.1)

        val oil = CookingAccuracyHelper.householdMeasuresFor("Olivenöl")
        assertEquals(10.0, oil[1].grams, 0.1)

        val egg = CookingAccuracyHelper.householdMeasuresFor("Hühnerei (gekocht)")
        assertEquals(60.0, egg.first().grams, 0.1)
    }
}
