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
}
