package com.nutricheck.app

import com.nutricheck.app.data.FoodCatalogSeed
import com.nutricheck.app.data.local.UserProfileEntity
import com.nutricheck.app.domain.ChartNutrient
import com.nutricheck.app.domain.DayMetricPoint
import com.nutricheck.app.domain.OptimalCheckEngine
import com.nutricheck.app.domain.TrendAnalyticsEngine
import com.nutricheck.app.domain.TrendDirection
import com.nutricheck.app.model.NutrientProfile
import com.nutricheck.app.model.NutrientStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OptimalCoachAndTrendsTest {

    @Test
    fun optimalCheckEvaluatesAll17MetricsIncludingFolateAndSuggestsLocalFoods() {
        val targets = OptimalCheckEngine.calculateDailyTargets(UserProfileEntity())
        assertEquals(300.0, targets.nutrients.folate, 0.1)

        val deficitProfile = targets.nutrients.copy(
            fiber = 10.0,
            iron = 2.0,
            vitaminC = 15.0,
            protein = 30.0,
            magnesium = 90.0,
            folate = 60.0
        )
        val report = OptimalCheckEngine.evaluate(deficitProfile, 1400, targets, FoodCatalogSeed.items)
        assertEquals("Optimal-Check muss 17 Metriken (16 Nährstoffe + Wasser) auswerten", 17, report.evaluations.size)
        assertTrue(report.evaluations.any { it.key == "folate" })
        assertTrue("Es müssen automatische Lebensmittel-Vorschläge erzeugt werden", report.foodSuggestions.isNotEmpty())

        val fiberSuggestion = report.foodSuggestions.firstOrNull { it.nutrientKey == "fiber" }
        assertTrue(fiberSuggestion != null && fiberSuggestion.recommendations.isNotEmpty())
        assertTrue(fiberSuggestion!!.recommendations.all { it.recommendedGrams in 10..250 && it.nutrientGain > 0.0 })
    }

    @Test
    fun spokenDailyReportSupportsNormalAndSimpleGerman() {
        val targets = OptimalCheckEngine.calculateDailyTargets(UserProfileEntity())
        val totals = targets.nutrients.copy(fiber = 14.0)
        val report = OptimalCheckEngine.evaluate(totals, 1500, targets, FoodCatalogSeed.items)

        val normalSpeech = OptimalCheckEngine.buildSpokenDailyReport(totals, 1500, targets, report, null, simpleLanguage = false)
        val simpleSpeech = OptimalCheckEngine.buildSpokenDailyReport(totals, 1500, targets, report, null, simpleLanguage = true)

        assertTrue(normalSpeech.contains("NutriCheck"))
        assertTrue(normalSpeech.contains("Ballaststoffen"))
        assertTrue(simpleSpeech.contains("Dein Tagesstatus"))
        assertTrue("Einfache Sprache sollte kürzer/knapper sein", simpleSpeech.length < normalSpeech.length)
    }

    @Test
    fun periodComparisonComputesTrendArrowsAndTextCorrectly() {
        val baseDate = LocalDate.of(2026, 11, 27)
        val prevWeek = (7L..13L).map { offset ->
            DayMetricPoint(
                date = baseDate.minusDays(offset),
                totals = NutrientProfile(calories = 2000.0, fiber = 20.0, protein = 70.0, sugar = 55.0, salt = 7.0),
                waterMl = 1800,
                score = 68,
                mealCount = 3
            )
        }
        val currWeek = (0L..6L).map { offset ->
            DayMetricPoint(
                date = baseDate.minusDays(offset),
                totals = NutrientProfile(calories = 2010.0, fiber = 28.0, protein = 82.0, sugar = 42.0, salt = 5.2),
                waterMl = 2250,
                score = 84,
                mealCount = 3
            )
        }

        val trends = TrendAnalyticsEngine.comparePeriods(currWeek, prevWeek, "letzte Woche")
        assertEquals(ChartNutrient.entries.size, trends.size)

        val fiberTrend = trends.first { it.nutrient == ChartNutrient.FIBER }
        assertEquals(TrendDirection.UP, fiberTrend.direction)
        assertEquals(8.0, fiberTrend.delta, 0.01)
        assertTrue(fiberTrend.isImprovement)
        assertTrue(fiberTrend.displayText.contains("↑") && fiberTrend.displayText.contains("mehr als letzte Woche"))

        val saltTrend = trends.first { it.nutrient == ChartNutrient.SALT }
        assertEquals(TrendDirection.DOWN, saltTrend.direction)
        assertTrue("Weniger Salz ist eine Verbesserung", saltTrend.isImprovement)
        assertTrue(saltTrend.displayText.contains("↓") && saltTrend.displayText.contains("weniger als letzte Woche"))
    }

    @Test
    fun patternDetectionFindsRecurringLowFiberAndHighSaltDays() {
        val targets = OptimalCheckEngine.calculateDailyTargets(UserProfileEntity())
        val baseDate = LocalDate.of(2026, 11, 27)
        val days = (0L..6L).map { offset ->
            val lowFiber = offset < 5L
            DayMetricPoint(
                date = baseDate.minusDays(offset),
                totals = NutrientProfile(
                    calories = 2000.0,
                    fiber = if (lowFiber) 18.0 else 34.0,
                    protein = 80.0,
                    salt = if (offset < 4L) 8.2 else 4.5,
                    sugar = 35.0
                ),
                waterMl = 2400,
                score = if (lowFiber) 65 else 88,
                mealCount = 3
            )
        }

        val patterns = TrendAnalyticsEngine.detectPatterns(days, targets, "den letzten 7 Tagen")
        assertTrue("Wiederkehrender Ballaststoffmangel muss erkannt werden", patterns.any { it.detail.contains("5 von 7") && it.detail.contains("Ballaststoffe") })
        assertTrue("Wiederkehrend hohes Salz muss erkannt werden", patterns.any { it.detail.contains("Salz") && it.status == NutrientStatus.CRITICAL_HIGH })
    }

    @Test
    fun evaluateMealCoversAllMealTypesAndSimpleLanguage() {
        val targets = OptimalCheckEngine.calculateDailyTargets(UserProfileEntity())

        fun mealWith(
            type: com.nutricheck.app.model.MealType,
            title: String,
            ingredient: com.nutricheck.app.data.local.MealIngredientEntity
        ) = com.nutricheck.app.data.local.MealWithIngredients(
            meal = com.nutricheck.app.data.local.MealEntryEntity(
                id = ingredient.mealId,
                date = "2026-11-29",
                mealType = type.name,
                title = title
            ),
            ingredients = listOf(ingredient)
        )

        // 0. Leere Mahlzeit
        val emptyEval = OptimalCheckEngine.evaluateMeal(
            com.nutricheck.app.model.MealType.DINNER,
            emptyList(),
            targets
        )
        assertEquals("Noch offen", emptyEval.statusLabel)
        assertTrue(emptyEval.spokenSummary.contains("Abendbrot"))

        // 1. Ausgewogenes Frühstück (viel Ballaststoffe, Eiweiß, Vitamin C, wenig Zucker/Salz)
        val balancedBreakfast = mealWith(
            type = com.nutricheck.app.model.MealType.BREAKFAST,
            title = "Hafer-Skyr-Beeren-Bowl",
            ingredient = com.nutricheck.app.data.local.MealIngredientEntity(
                mealId = 11L,
                name = "Hafer-Skyr-Beeren-Bowl",
                grams = 300.0,
                calPer100g = 160.0,
                proteinPer100g = 8.5,
                carbsPer100g = 20.0,
                fatPer100g = 3.5,
                satFatPer100g = 0.8,
                fiberPer100g = 4.0,
                sugarPer100g = 2.5,
                saltPer100g = 0.1,
                vitCPer100g = 15.0,
                vitDPer100g = 0.5,
                vitB12Per100g = 0.4,
                folatePer100g = 35.0,
                ironPer100g = 1.5,
                calciumPer100g = 120.0,
                magnesiumPer100g = 45.0,
                potassiumPer100g = 220.0
            )
        )
        for (simple in listOf(false, true)) {
            val eval = OptimalCheckEngine.evaluateMeal(
                com.nutricheck.app.model.MealType.BREAKFAST,
                listOf(balancedBreakfast),
                targets,
                simpleLanguage = simple
            )
            assertEquals(NutrientStatus.OPTIMAL, eval.status)
            assertTrue("Ballaststoffe positiv (simple=$simple): ${eval.positives}", eval.positives.any { it.contains("Ballaststoff") })
            assertTrue("Eiweiß positiv (simple=$simple): ${eval.positives}", eval.positives.any { it.contains("Eiweiß") })
            assertTrue("Vitamin C positiv (simple=$simple): ${eval.positives}", eval.positives.any { it.contains("Vitamin C") })
            assertTrue("Keine zu-hoch-Warnungen (simple=$simple)", eval.tooHigh.isEmpty())
            assertTrue(eval.spokenSummary.contains("Frühstück"))
        }

        // 2. Ballaststoff- und gemüsearmes Mittagessen mit viel Salz & gesättigtem Fett
        val heavyLunch = mealWith(
            type = com.nutricheck.app.model.MealType.LUNCH,
            title = "Sahne-Wurst-Nudeln",
            ingredient = com.nutricheck.app.data.local.MealIngredientEntity(
                mealId = 12L,
                name = "Sahne-Wurst-Nudeln",
                grams = 300.0,
                calPer100g = 220.0,
                proteinPer100g = 3.0,
                carbsPer100g = 24.0,
                fatPer100g = 12.0,
                satFatPer100g = 5.0,
                fiberPer100g = 0.6,
                sugarPer100g = 2.0,
                saltPer100g = 1.4,
                vitCPer100g = 0.0,
                vitDPer100g = 0.0,
                vitB12Per100g = 0.2,
                folatePer100g = 5.0,
                ironPer100g = 0.2,
                calciumPer100g = 15.0,
                magnesiumPer100g = 10.0,
                potassiumPer100g = 90.0
            )
        )
        for (simple in listOf(false, true)) {
            val eval = OptimalCheckEngine.evaluateMeal(
                com.nutricheck.app.model.MealType.LUNCH,
                listOf(heavyLunch),
                targets,
                simpleLanguage = simple
            )
            assertTrue("Ballaststoffe fehlen (simple=$simple): ${eval.missingOrLow}", eval.missingOrLow.any { it.contains("Ballaststoff") })
            assertTrue("Eiweiß fehlt (simple=$simple): ${eval.missingOrLow}", eval.missingOrLow.any { it.contains("Eiweiß") })
            assertTrue("Vitamin C/Gemüse fehlt (simple=$simple): ${eval.missingOrLow}", eval.missingOrLow.any { it.contains("Vitamin C") })
            assertTrue("Salz zu hoch (simple=$simple): ${eval.tooHigh}", eval.tooHigh.any { it.contains("Salz") })
            assertTrue("Gesättigte Fette zu hoch (simple=$simple): ${eval.tooHigh}", eval.tooHigh.any { it.contains("Gesättigte Fette") })
            assertTrue(eval.spokenSummary.contains("Mittagessen"))
            assertTrue(eval.tip.isNotBlank())
            assertTrue("Nudel-Tipp muss zum Nudelgericht passen: ${eval.tip}", eval.tip.contains("Nudel", ignoreCase = true) || eval.tip.contains("Brokkoli", ignoreCase = true))
            assertTrue("Kein Haferflocken-Tipp zu Mittagessen-Nudeln: ${eval.tip}", !eval.tip.contains("Haferflocken", ignoreCase = true))
        }

        // 3. Zucker- & salzreicher Snack
        val sweetSaltySnack = mealWith(
            type = com.nutricheck.app.model.MealType.SNACK,
            title = "Schokoriegel & Salzstangen",
            ingredient = com.nutricheck.app.data.local.MealIngredientEntity(
                mealId = 13L,
                name = "Süß-Salzig-Mix",
                grams = 100.0,
                calPer100g = 460.0,
                proteinPer100g = 4.0,
                carbsPer100g = 62.0,
                fatPer100g = 20.0,
                satFatPer100g = 9.0,
                fiberPer100g = 1.0,
                sugarPer100g = 32.0,
                saltPer100g = 2.4,
                vitCPer100g = 0.0,
                vitDPer100g = 0.0,
                vitB12Per100g = 0.0,
                folatePer100g = 5.0,
                ironPer100g = 0.5,
                calciumPer100g = 20.0,
                magnesiumPer100g = 15.0,
                potassiumPer100g = 80.0
            )
        )
        val snackEval = OptimalCheckEngine.evaluateMeal(
            com.nutricheck.app.model.MealType.SNACK,
            listOf(sweetSaltySnack),
            targets
        )
        assertTrue(snackEval.tooHigh.any { it.contains("Zucker") })
        assertTrue(snackEval.tooHigh.any { it.contains("Salz") })
        assertTrue(snackEval.spokenSummary.contains("Zwischendurch"))

        // 4. KI-Prompt für einzelne Mahlzeit enthält exakte Zutaten & Offline-Vorprüfung
        val prompt = com.nutricheck.app.domain.GeminiExtrasParser.buildMealEvaluationPrompt(
            mealType = com.nutricheck.app.model.MealType.LUNCH,
            meals = listOf(heavyLunch),
            targets = targets,
            offlineEval = OptimalCheckEngine.evaluateMeal(com.nutricheck.app.model.MealType.LUNCH, listOf(heavyLunch), targets),
            verifiedSwaps = emptyList(),
            simpleLanguage = false,
            dietaryPreferences = "Keine Nüsse"
        )
        assertTrue(prompt.contains("Mittagessen"))
        assertTrue(prompt.contains("Sahne-Wurst-Nudeln"))
        assertTrue(prompt.contains("Keine Nüsse"))
    }
}
