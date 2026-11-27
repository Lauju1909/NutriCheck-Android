package com.nutricheck.app.domain

import com.nutricheck.app.model.DailyTargets
import com.nutricheck.app.model.NutrientProfile
import com.nutricheck.app.model.NutrientStatus
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

enum class ChartNutrient(
    val key: String,
    val label: String,
    val unit: String,
    val isUpperLimit: Boolean = false
) {
    CALORIES("calories", "Kalorien", "kcal", false),
    FIBER("fiber", "Ballaststoffe", "g", false),
    PROTEIN("protein", "Eiweiß", "g", false),
    SUGAR("sugar", "Zucker", "g", true),
    SALT("salt", "Salz", "g", true),
    WATER("water", "Wasser", "ml", false)
}

data class DayMetricPoint(
    val date: LocalDate,
    val totals: NutrientProfile,
    val waterMl: Int,
    val score: Int,
    val mealCount: Int
) {
    val isTracked: Boolean get() = mealCount > 0 || waterMl > 0

    fun valueFor(nutrient: ChartNutrient): Double = when (nutrient) {
        ChartNutrient.CALORIES -> totals.calories
        ChartNutrient.FIBER -> totals.fiber
        ChartNutrient.PROTEIN -> totals.protein
        ChartNutrient.SUGAR -> totals.sugar
        ChartNutrient.SALT -> totals.salt
        ChartNutrient.WATER -> waterMl.toDouble()
    }
}

enum class TrendDirection { UP, DOWN, STABLE }

data class PeriodTrendItem(
    val nutrient: ChartNutrient,
    val currentAvg: Double,
    val previousAvg: Double,
    val delta: Double,
    val direction: TrendDirection,
    val isImprovement: Boolean,
    val displayText: String,
    val spokenText: String
)

data class RecurringPattern(
    val title: String,
    val detail: String,
    val status: NutrientStatus
)

/**
 * Wochen- und Monats-Coach:
 * - Vergleicht aktuellen Zeitraum mit Vorwoche / Vormonat (Trendpfeile + klarer Text)
 * - Erkennt wiederkehrende Muster (z. B. "An 5 von 7 Tagen unter 30 g Ballaststoffe")
 * - Liefert Zielwerte für die Nährstoff-Filterung im Verlauf
 */
object TrendAnalyticsEngine {

    fun targetFor(nutrient: ChartNutrient, targets: DailyTargets): Double = when (nutrient) {
        ChartNutrient.CALORIES -> targets.nutrients.calories
        ChartNutrient.FIBER -> targets.nutrients.fiber
        ChartNutrient.PROTEIN -> targets.nutrients.protein
        ChartNutrient.SUGAR -> targets.nutrients.sugar
        ChartNutrient.SALT -> targets.nutrients.salt
        ChartNutrient.WATER -> targets.waterMl.toDouble()
    }

    fun statusForDayNutrient(
        point: DayMetricPoint,
        nutrient: ChartNutrient,
        targets: DailyTargets
    ): NutrientStatus {
        val value = point.valueFor(nutrient)
        val target = targetFor(nutrient, targets).coerceAtLeast(1.0)
        val ratio = value / target
        return when {
            nutrient.isUpperLimit -> when {
                ratio <= 1.0 -> NutrientStatus.OPTIMAL
                ratio <= 1.25 -> NutrientStatus.SLIGHTLY_HIGH
                else -> NutrientStatus.CRITICAL_HIGH
            }
            nutrient == ChartNutrient.CALORIES -> when {
                ratio in 0.85..1.15 -> NutrientStatus.OPTIMAL
                ratio < 0.70 -> NutrientStatus.CRITICAL_LOW
                ratio < 0.85 -> NutrientStatus.SLIGHTLY_LOW
                ratio > 1.25 -> NutrientStatus.CRITICAL_HIGH
                else -> NutrientStatus.SLIGHTLY_HIGH
            }
            else -> when {
                ratio >= 0.85 -> NutrientStatus.OPTIMAL
                ratio >= 0.60 -> NutrientStatus.SLIGHTLY_LOW
                else -> NutrientStatus.CRITICAL_LOW
            }
        }
    }

    fun comparePeriods(
        currentDays: List<DayMetricPoint>,
        previousDays: List<DayMetricPoint>,
        comparisonLabel: String // z. B. "letzte Woche" oder "letzten Monat"
    ): List<PeriodTrendItem> {
        val curActive = currentDays.filter { it.isTracked }
        val prevActive = previousDays.filter { it.isTracked }
        if (curActive.isEmpty() || prevActive.isEmpty()) return emptyList()

        return ChartNutrient.entries.map { nutrient ->
            val curAvg = curActive.map { it.valueFor(nutrient) }.average()
            val prevAvg = prevActive.map { it.valueFor(nutrient) }.average()
            val delta = curAvg - prevAvg
            val threshold = when (nutrient) {
                ChartNutrient.CALORIES -> 35.0
                ChartNutrient.WATER -> 80.0
                ChartNutrient.SALT -> 0.3
                else -> 1.0
            }
            val direction = when {
                delta > threshold -> TrendDirection.UP
                delta < -threshold -> TrendDirection.DOWN
                else -> TrendDirection.STABLE
            }
            val isImprovement = when (direction) {
                TrendDirection.STABLE -> true
                TrendDirection.UP -> !nutrient.isUpperLimit && nutrient != ChartNutrient.CALORIES
                TrendDirection.DOWN -> nutrient.isUpperLimit
            }

            val absStr = OptimalCheckEngine.formatVal(abs(delta))
            val arrow = when (direction) {
                TrendDirection.UP -> "↑"
                TrendDirection.DOWN -> "↓"
                TrendDirection.STABLE -> "→"
            }
            val displayText = when (direction) {
                TrendDirection.UP -> "$arrow +$absStr ${nutrient.unit} ${nutrient.label} mehr als $comparisonLabel"
                TrendDirection.DOWN -> "$arrow -$absStr ${nutrient.unit} ${nutrient.label} weniger als $comparisonLabel"
                TrendDirection.STABLE -> "$arrow ${nutrient.label} stabil im Vergleich zu $comparisonLabel"
            }
            val spokenText = when (direction) {
                TrendDirection.UP -> "Trend steigend: plus $absStr ${nutrient.unit} ${nutrient.label} mehr als $comparisonLabel (aktuell durchschnittlich ${OptimalCheckEngine.formatVal(curAvg)} ${nutrient.unit})."
                TrendDirection.DOWN -> "Trend sinkend: minus $absStr ${nutrient.unit} ${nutrient.label} weniger als $comparisonLabel (aktuell durchschnittlich ${OptimalCheckEngine.formatVal(curAvg)} ${nutrient.unit})."
                TrendDirection.STABLE -> "Trend stabil bei ${nutrient.label} im Vergleich zu $comparisonLabel (durchschnittlich ${OptimalCheckEngine.formatVal(curAvg)} ${nutrient.unit})."
            }

            PeriodTrendItem(
                nutrient = nutrient,
                currentAvg = curAvg,
                previousAvg = prevAvg,
                delta = delta,
                direction = direction,
                isImprovement = isImprovement,
                displayText = displayText,
                spokenText = spokenText
            )
        }
    }

    fun detectPatterns(
        days: List<DayMetricPoint>,
        targets: DailyTargets,
        periodLabel: String // z. B. "den letzten 7 Tagen" oder "diesem Monat"
    ): List<RecurringPattern> {
        val tracked = days.filter { it.isTracked }
        if (tracked.size < 2) return emptyList()

        val patterns = mutableListOf<RecurringPattern>()
        val n = tracked.size

        // 1. Ballaststoffe regelmäßig unter Ziel
        val lowFiberDays = tracked.count { it.totals.fiber < targets.nutrients.fiber * 0.9 }
        if (lowFiberDays >= maxOf(2, (n * 0.5).roundToInt())) {
            patterns.add(
                RecurringPattern(
                    title = "Ballaststoffe regelmäßig zu niedrig",
                    detail = "In $periodLabel an $lowFiberDays von $n erfassten Tagen unter ${OptimalCheckEngine.formatVal(targets.nutrients.fiber)} g Ballaststoffe.",
                    status = NutrientStatus.CRITICAL_LOW
                )
            )
        }

        // 2. Wasser regelmäßig unter Ziel
        val lowWaterDays = tracked.count { it.waterMl < (targets.waterMl * 0.85).roundToInt() }
        if (lowWaterDays >= maxOf(2, (n * 0.5).roundToInt())) {
            patterns.add(
                RecurringPattern(
                    title = "Häufig zu wenig getrunken",
                    detail = "In $periodLabel an $lowWaterDays von $n Tagen unter dem Wasserziel (${targets.waterMl} ml).",
                    status = NutrientStatus.SLIGHTLY_LOW
                )
            )
        }

        // 3. Salz regelmäßig über Limit
        val highSaltDays = tracked.count { it.totals.salt > targets.nutrients.salt }
        if (highSaltDays >= maxOf(2, (n * 0.45).roundToInt())) {
            patterns.add(
                RecurringPattern(
                    title = "Salz häufig über dem Tageslimit",
                    detail = "In $periodLabel an $highSaltDays von $n Tagen über max. ${OptimalCheckEngine.formatVal(targets.nutrients.salt)} g Salz.",
                    status = NutrientStatus.CRITICAL_HIGH
                )
            )
        }

        // 4. Zucker regelmäßig über Limit
        val highSugarDays = tracked.count { it.totals.sugar > targets.nutrients.sugar }
        if (highSugarDays >= maxOf(2, (n * 0.45).roundToInt())) {
            patterns.add(
                RecurringPattern(
                    title = "Zucker wiederholt über dem Limit",
                    detail = "In $periodLabel an $highSugarDays von $n Tagen über max. ${OptimalCheckEngine.formatVal(targets.nutrients.sugar)} g Zucker.",
                    status = NutrientStatus.SLIGHTLY_HIGH
                )
            )
        }

        // 5. Eiweiß regelmäßig zu niedrig
        val lowProteinDays = tracked.count { it.totals.protein < targets.nutrients.protein * 0.80 }
        if (lowProteinDays >= maxOf(2, (n * 0.5).roundToInt())) {
            patterns.add(
                RecurringPattern(
                    title = "Eiweiß oft unter dem Bedarf",
                    detail = "In $periodLabel an $lowProteinDays von $n Tagen unter ${OptimalCheckEngine.formatVal(targets.nutrients.protein * 0.80)} g Eiweiß.",
                    status = NutrientStatus.SLIGHTLY_LOW
                )
            )
        }

        // 6. Positives Muster: viele Optimal-Tage
        val optimalDays = tracked.count { it.score >= 80 }
        if (optimalDays >= maxOf(2, (n * 0.5).roundToInt())) {
            patterns.add(
                RecurringPattern(
                    title = "Starke Konstanz beim Optimal-Check",
                    detail = "In $periodLabel an $optimalDays von $n Tagen einen Optimal-Score von mindestens 80 % erreicht!",
                    status = NutrientStatus.OPTIMAL
                )
            )
        }

        return patterns
    }
}
