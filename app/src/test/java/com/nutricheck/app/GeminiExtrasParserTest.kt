package com.nutricheck.app

import com.nutricheck.app.data.FoodCatalogSeed
import com.nutricheck.app.data.local.MealEntryEntity
import com.nutricheck.app.data.local.MealIngredientEntity
import com.nutricheck.app.data.local.MealWithIngredients
import com.nutricheck.app.data.local.UserProfileEntity
import com.nutricheck.app.domain.GeminiExtrasParser
import com.nutricheck.app.domain.GeminiPhotoParser
import com.nutricheck.app.domain.OptimalCheckEngine
import com.nutricheck.app.domain.SmartPhotoClarifier
import com.nutricheck.app.model.MealType
import com.nutricheck.app.model.NutrientProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiExtrasParserTest {

    @Test
    fun parsesAiVoiceMealJsonWithRealIngredientsAndFollowUpQuestion() {
        val json = """
            {
              "title": "Nudelsuppe mit Karotten",
              "mealType": "LUNCH",
              "ingredients": [
                {"name": "Karotten", "grams": 80},
                {"name": "Gemüsebrühe", "grams": 300}
              ],
              "followUpQuestions": [
                {
                  "question": "Welche Nudeln waren in der Suppe?",
                  "required": true,
                  "multiSelect": false,
                  "options": [
                    {"label": "Vollkornnudeln", "catalogHint": "Vollkornnudeln (gekocht)", "grams": 90},
                    {"label": "Weiße Suppennudeln", "catalogHint": "Suppennudeln (Weizen, gekocht)", "grams": 80}
                  ]
                }
              ]
            }
        """.trimIndent()

        val parsed = GeminiExtrasParser.parseVoiceMealResponse(json, "Mittags Nudelsuppe mit Karotten", FoodCatalogSeed.items, false)
        assertNotNull(parsed)
        assertEquals(MealType.LUNCH, parsed!!.detectedMealType)
        assertEquals(2, parsed.recognizedIngredients.size)
        assertEquals(1, parsed.followUpQuestions.size)
        assertTrue(parsed.spokenSummary.contains("KI hat erkannt"))
    }

    @Test
    fun parsesNutritionLabelScanJsonAndBuildsSpokenSummary() {
        val json = """
            {
              "productName": "Bio Haferkekse",
              "portionGrams": 40,
              "calories": 442,
              "protein": 8.5,
              "carbs": 62.0,
              "sugar": 18.0,
              "fat": 16.5,
              "saturatedFat": 4.2,
              "fiber": 7.5,
              "salt": 0.65
            }
        """.trimIndent()

        val res = GeminiExtrasParser.parseNutritionLabelResponse(json, "gemini-3.8-flash")
        assertNotNull(res)
        assertEquals("Bio Haferkekse", res!!.productName)
        assertEquals(7.5, res.per100g.fiber, 0.01)
        assertTrue(res.spokenSummary.contains("Bio Haferkekse"))
        assertTrue(res.spokenSummary.contains("Ballaststoffe"))
        assertTrue(res.plausibilityWarnings.isEmpty())
    }

    @Test
    fun buildsCoachPromptWithFiberAndCalorieGaps() {
        val targets = OptimalCheckEngine.calculateDailyTargets(UserProfileEntity())
        val totals = NutrientProfile(calories = 1100.0, fiber = 12.0, protein = 45.0)
        val report = OptimalCheckEngine.evaluate(totals, 1000, targets)
        val prompt = GeminiExtrasParser.buildCoachPrompt(
            totals, 1000, targets, report, simpleLanguage = true, dietaryPreferences = "Vegan, Keine Nüsse"
        )
        assertTrue(prompt.contains("Ballaststoffe"))
        assertTrue(prompt.contains("einfacher Sprache"))
        assertTrue(prompt.contains("Vegan, Keine Nüsse"))
    }

    @Test
    fun geminiPhotoParserNeverDropsIngredientsNotInLocalCatalog() {
        val json = """
            {
              "dishName": "Kartoffelspalten mit Kräuterquark",
              "templateId": "warm_plate",
              "confidenceNote": "Zu sehen sind Kartoffelspalten und ein Dip.",
              "ingredients": [
                {"name": "Rosmarin-Kartoffelspalten", "grams": 220, "uncertain": false, "calPer100g": 135, "proteinPer100g": 2.4, "carbsPer100g": 21.0, "fatPer100g": 4.2, "fiberPer100g": 2.8, "sugarPer100g": 1.0, "saltPer100g": 0.6}
              ],
              "followUpQuestions": []
            }
        """.trimIndent()
        val parsed = GeminiPhotoParser.parseStructuredResponse(json, FoodCatalogSeed.items)
        assertNotNull(parsed)
        assertEquals(1, parsed!!.recognizedIngredients.size)
        assertNotNull("Auch unbekannte Speisen dürfen nicht verschluckt werden", parsed.recognizedIngredients.first().matchedCatalogItem)
        val plan = SmartPhotoClarifier.buildPlan(emptyList(), emptyList(), parsed, FoodCatalogSeed.items)
        assertEquals(1, plan.recognizedItems.count { it.isCertain && it.catalogItem != null })
    }

    @Test
    fun honestSwapFactCheckerOnlyFlagsActuallyImprovableFoodsAndNotLeanHam() {
        val leanHam = FoodCatalogSeed.items.first { it.name == "Kochschinken (mager)" }
        val salami = FoodCatalogSeed.items.first { it.name == "Salami" }

        fun toMeal(item: com.nutricheck.app.data.local.FoodCatalogEntity) = MealWithIngredients(
            meal = MealEntryEntity(id = 1, date = "2026-11-28", title = item.name),
            ingredients = listOf(
                MealIngredientEntity(
                    mealId = 1, name = item.name, grams = 40.0, fromDatabase = true,
                    calPer100g = item.calPer100g, proteinPer100g = item.proteinPer100g,
                    carbsPer100g = item.carbsPer100g, fatPer100g = item.fatPer100g,
                    satFatPer100g = item.satFatPer100g, fiberPer100g = item.fiberPer100g,
                    sugarPer100g = item.sugarPer100g, saltPer100g = item.saltPer100g,
                    vitCPer100g = 0.0, vitDPer100g = 0.0, vitB12Per100g = 0.0,
                    folatePer100g = 0.0, ironPer100g = 0.0, calciumPer100g = 0.0,
                    magnesiumPer100g = 0.0, potassiumPer100g = 0.0
                )
            )
        )

        val leanSwaps = GeminiExtrasParser.findVerifiedBetterSwaps(listOf(toMeal(leanHam)), FoodCatalogSeed.items)
        assertTrue("Magerer Kochschinken darf nicht unnötig kritisiert werden", leanSwaps.isEmpty())

        val salamiSwaps = GeminiExtrasParser.findVerifiedBetterSwaps(listOf(toMeal(salami)), FoodCatalogSeed.items)
        assertEquals(1, salamiSwaps.size)
        assertEquals("Kochschinken (mager)", salamiSwaps.first().betterName)
    }

    @Test
    fun parsesAudioVoiceMealWithTranscriptAndFallbackIngredient() {
        val prompt = GeminiExtrasParser.buildVoiceAudioMealPrompt(simpleLanguage = true)
        assertTrue(prompt.contains("transcript"))
        assertTrue(prompt.contains("OHNE NACHSCHAUEN"))

        val json = """
            {
              "transcript": "Ich habe mittags selber gemachte Linsensuppe mit einer Scheibe Vollkornbrot gegessen",
              "title": "Selber gemachte Linsensuppe",
              "mealType": "LUNCH",
              "ingredients": [
                {"name": "Linsen (gekocht)", "grams": 200},
                {"name": "Spezial-Kräutercroutons", "grams": 20, "calPer100g": 410, "proteinPer100g": 11.0, "carbsPer100g": 68.0, "fatPer100g": 9.0, "fiberPer100g": 4.0, "sugarPer100g": 3.0, "saltPer100g": 1.2}
              ],
              "followUpQuestions": []
            }
        """.trimIndent()

        val parsed = GeminiExtrasParser.parseVoiceMealResponse(json, "Sprachaufnahme", FoodCatalogSeed.items, true)
        assertNotNull(parsed)
        assertTrue(parsed!!.rawText.contains("selber gemachte Linsensuppe"))
        assertEquals(MealType.LUNCH, parsed.detectedMealType)
        assertEquals(2, parsed.recognizedIngredients.size)
    }
}
