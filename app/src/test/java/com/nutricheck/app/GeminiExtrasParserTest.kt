package com.nutricheck.app

import com.nutricheck.app.data.FoodCatalogSeed
import com.nutricheck.app.data.local.UserProfileEntity
import com.nutricheck.app.domain.GeminiExtrasParser
import com.nutricheck.app.domain.OptimalCheckEngine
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
        val prompt = GeminiExtrasParser.buildCoachPrompt(totals, 1000, targets, report, simpleLanguage = true)
        assertTrue(prompt.contains("Ballaststoffe"))
        assertTrue(prompt.contains("einfacher Sprache"))
    }
}
