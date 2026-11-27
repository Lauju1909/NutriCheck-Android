package com.nutricheck.app.domain

import com.nutricheck.app.data.local.UserProfileEntity
import com.nutricheck.app.model.DailyTargets
import com.nutricheck.app.model.Gender
import com.nutricheck.app.model.NutrientEvaluation
import com.nutricheck.app.model.NutrientProfile
import com.nutricheck.app.model.NutrientStatus
import com.nutricheck.app.model.OptimalReport
import kotlin.math.roundToInt

object OptimalCheckEngine {

    fun calculateDailyTargets(profile: UserProfileEntity): DailyTargets {
        // Mifflin-St Jeor Grundumsatz
        val genderOffset = when (profile.genderEnum()) {
            Gender.MALE -> 5.0
            Gender.FEMALE -> -161.0
            Gender.DIVERSE -> -78.0
        }
        val bmr = (10.0 * profile.weightKg) + (6.25 * profile.heightCm) - (5.0 * profile.age) + genderOffset
        val computedCalories = (bmr * profile.activityEnum().factor + profile.goalEnum().calorieDelta)
            .coerceIn(1300.0, 4000.0)
        val calories = profile.customCalories ?: computedCalories

        val protein = profile.customProtein ?: (profile.weightKg * 1.1).coerceIn(50.0, 180.0)
        val fat = (calories * 0.30) / 9.0
        val carbs = ((calories - (protein * 4.0) - (fat * 9.0)) / 4.0).coerceAtLeast(100.0)
        val fiber = profile.customFiber ?: 30.0 // DGE-Richtwert >= 30 g/Tag
        val satFatMax = (calories * 0.10) / 9.0
        val sugarMax = (calories * 0.10) / 4.0 // WHO/DGE <= 10 % Energie (~50 g)
        val saltMax = 6.0 // DGE <= 6 g/Tag

        val ironTarget = if (profile.genderEnum() == Gender.FEMALE && profile.age < 51) 15.0 else 10.0
        val waterMl = profile.customWaterMl ?: (profile.weightKg * 32.0).roundToInt().coerceIn(1500, 4000)

        return DailyTargets(
            nutrients = NutrientProfile(
                calories = calories,
                protein = protein,
                carbs = carbs,
                fat = fat,
                saturatedFat = satFatMax,
                fiber = fiber,
                sugar = sugarMax,
                salt = saltMax,
                vitaminC = 100.0,
                vitaminD = 20.0,
                vitaminB12 = 4.0,
                iron = ironTarget,
                calcium = 1000.0,
                magnesium = 350.0,
                potassium = 4000.0
            ),
            waterMl = waterMl
        )
    }

    fun evaluate(actual: NutrientProfile, waterMl: Int, targets: DailyTargets): OptimalReport {
        val t = targets.nutrients
        val evals = listOf(
            evalCorridor("calories", "Kalorien", "kcal", actual.calories, t.calories, 0.85, 1.15, 0.70, 1.25),
            evalMinimum("fiber", "Ballaststoffe", "g", actual.fiber, t.fiber, 0.90, 0.65),
            evalMinimum("protein", "Eiweiß", "g", actual.protein, t.protein, 0.85, 0.65),
            evalCorridor("carbs", "Kohlenhydrate", "g", actual.carbs, t.carbs, 0.75, 1.25, 0.50, 1.45),
            evalCorridor("fat", "Fett", "g", actual.fat, t.fat, 0.70, 1.20, 0.50, 1.40),
            evalUpperLimit("sugar", "Zucker", "g", actual.sugar, t.sugar),
            evalUpperLimit("satFat", "Gesättigte Fette", "g", actual.saturatedFat, t.saturatedFat),
            evalUpperLimit("salt", "Salz", "g", actual.salt, t.salt),
            evalMinimum("water", "Wasser", "ml", waterMl.toDouble(), targets.waterMl.toDouble(), 0.85, 0.60),
            evalMinimum("vitC", "Vitamin C", "mg", actual.vitaminC, t.vitaminC, 0.80, 0.50),
            evalMinimum("vitD", "Vitamin D", "µg", actual.vitaminD, t.vitaminD, 0.70, 0.30),
            evalMinimum("vitB12", "Vitamin B12", "µg", actual.vitaminB12, t.vitaminB12, 0.80, 0.50),
            evalMinimum("iron", "Eisen", "mg", actual.iron, t.iron, 0.80, 0.50),
            evalMinimum("calcium", "Calcium", "mg", actual.calcium, t.calcium, 0.80, 0.50),
            evalMinimum("magnesium", "Magnesium", "mg", actual.magnesium, t.magnesium, 0.80, 0.50),
            evalMinimum("potassium", "Kalium", "mg", actual.potassium, t.potassium, 0.80, 0.50)
        )

        // Gewichteter Score: Kalorien, Ballaststoffe, Eiweiß, Zucker, Salz, Wasser wiegen stärker
        val weights = mapOf(
            "calories" to 18.0,
            "fiber" to 18.0,
            "protein" to 12.0,
            "carbs" to 6.0,
            "fat" to 6.0,
            "sugar" to 8.0,
            "satFat" to 5.0,
            "salt" to 7.0,
            "water" to 8.0,
            "vitC" to 2.0,
            "vitD" to 1.5,
            "vitB12" to 1.5,
            "iron" to 2.0,
            "calcium" to 2.0,
            "magnesium" to 1.5,
            "potassium" to 1.5
        )

        var earned = 0.0
        var maxPoints = 0.0
        for (ev in evals) {
            val w = weights[ev.key] ?: 1.0
            maxPoints += w
            val factor = when (ev.status) {
                NutrientStatus.OPTIMAL -> 1.0
                NutrientStatus.SLIGHTLY_LOW, NutrientStatus.SLIGHTLY_HIGH -> 0.6
                NutrientStatus.CRITICAL_LOW, NutrientStatus.CRITICAL_HIGH -> 0.15
            }
            earned += w * factor
        }
        val score = ((earned / maxPoints) * 100.0).roundToInt().coerceIn(0, 100)
        val overall = when {
            score >= 80 -> NutrientStatus.OPTIMAL
            score >= 55 -> NutrientStatus.SLIGHTLY_LOW
            else -> NutrientStatus.CRITICAL_LOW
        }

        val tips = buildTips(evals)
        return OptimalReport(score = score, overallStatus = overall, evaluations = evals, tips = tips)
    }

    private fun evalCorridor(
        key: String,
        label: String,
        unit: String,
        actual: Double,
        target: Double,
        optLow: Double,
        optHigh: Double,
        critLow: Double,
        critHigh: Double
    ): NutrientEvaluation {
        val ratio = if (target > 0) actual / target else 0.0
        val (status, hint) = when {
            ratio in optLow..optHigh -> NutrientStatus.OPTIMAL to "Optimal im Zielbereich"
            ratio < critLow -> NutrientStatus.CRITICAL_LOW to "Deutlich unter dem Ziel (${actual.roundToInt()} von ${target.roundToInt()} $unit)"
            ratio < optLow -> NutrientStatus.SLIGHTLY_LOW to "Etwas unter dem Ziel"
            ratio > critHigh -> NutrientStatus.CRITICAL_HIGH to "Deutlich über dem Ziel"
            else -> NutrientStatus.SLIGHTLY_HIGH to "Leicht über dem Ziel"
        }
        return NutrientEvaluation(key, label, unit, actual, target, false, status, hint)
    }

    private fun evalMinimum(
        key: String,
        label: String,
        unit: String,
        actual: Double,
        target: Double,
        optRatio: Double,
        warnRatio: Double
    ): NutrientEvaluation {
        val ratio = if (target > 0) actual / target else 0.0
        val missing = (target - actual).coerceAtLeast(0.0)
        val (status, hint) = when {
            ratio >= optRatio -> NutrientStatus.OPTIMAL to "Optimal erreicht"
            ratio >= warnRatio -> NutrientStatus.SLIGHTLY_LOW to "Es fehlen noch ${formatVal(missing)} $unit"
            else -> NutrientStatus.CRITICAL_LOW to "Deutlich zu niedrig – es fehlen ${formatVal(missing)} $unit"
        }
        return NutrientEvaluation(key, label, unit, actual, target, false, status, hint)
    }

    private fun evalUpperLimit(
        key: String,
        label: String,
        unit: String,
        actual: Double,
        maxTarget: Double
    ): NutrientEvaluation {
        val ratio = if (maxTarget > 0) actual / maxTarget else 0.0
        val (status, hint) = when {
            ratio <= 1.0 -> NutrientStatus.OPTIMAL to "Im gesunden Limit (max. ${formatVal(maxTarget)} $unit)"
            ratio <= 1.25 -> NutrientStatus.SLIGHTLY_HIGH to "Leicht über dem empfohlenen Limit"
            else -> NutrientStatus.CRITICAL_HIGH to "Deutlich über dem Limit (${formatVal(actual)} statt max. ${formatVal(maxTarget)} $unit)"
        }
        return NutrientEvaluation(key, label, unit, actual, maxTarget, true, status, hint)
    }

    private fun buildTips(evals: List<NutrientEvaluation>): List<String> {
        val tips = mutableListOf<String>()
        val byKey = evals.associateBy { it.key }

        byKey["fiber"]?.takeIf { it.status != NutrientStatus.OPTIMAL }?.let {
            val missing = (it.target - it.actual).coerceAtLeast(0.0)
            tips.add("Ballaststoffe: Dir fehlen noch ${formatVal(missing)} g. Gute echte Quellen sind Vollkornnudeln/-brot, Haferflocken, Linsen, Beeren oder Leinsamen.")
        }
        byKey["water"]?.takeIf { it.status != NutrientStatus.OPTIMAL }?.let {
            val missing = (it.target - it.actual).coerceAtLeast(0.0).roundToInt()
            tips.add("Wasser: Trinke noch ca. $missing ml Wasser oder ungesüßten Tee.")
        }
        byKey["protein"]?.takeIf { it.status != NutrientStatus.OPTIMAL }?.let {
            val missing = (it.target - it.actual).coerceAtLeast(0.0)
            tips.add("Eiweiß: Es fehlen noch ${formatVal(missing)} g (z. B. Magerquark, Linsen, Ei, Tofu oder Fisch).")
        }
        byKey["sugar"]?.takeIf { it.status != NutrientStatus.OPTIMAL }?.let {
            tips.add("Zucker: Du liegst über dem Tageslimit (${formatVal(it.actual)} g / max. ${formatVal(it.target)} g).")
        }
        byKey["salt"]?.takeIf { it.status != NutrientStatus.OPTIMAL }?.let {
            tips.add("Salz: Heute relativ viel Salz (${formatVal(it.actual)} g / max. ${formatVal(it.target)} g) – achte auf Fertigbrühen und Aufschnitt.")
        }
        val lowMicros = evals.filter {
            it.key in setOf("vitC", "vitD", "vitB12", "iron", "calcium", "magnesium", "potassium") &&
                it.status == NutrientStatus.CRITICAL_LOW
        }
        if (lowMicros.isNotEmpty()) {
            tips.add("Vitamine & Mineralstoffe niedrig: ${lowMicros.joinToString(", ") { it.label }}.")
        }
        if (tips.isEmpty()) {
            tips.add("Stark! Alle wichtigen Nährstoffe liegen heute im optimalen Bereich.")
        }
        return tips
    }

    fun formatVal(v: Double): String = if (v >= 100.0 || v == v.roundToInt().toDouble()) {
        v.roundToInt().toString()
    } else {
        String.format(java.util.Locale.GERMAN, "%.1f", v)
    }

    fun statusLabel(status: NutrientStatus): String = when (status) {
        NutrientStatus.OPTIMAL -> "Optimal"
        NutrientStatus.SLIGHTLY_LOW -> "Etwas niedrig"
        NutrientStatus.SLIGHTLY_HIGH -> "Etwas hoch"
        NutrientStatus.CRITICAL_LOW -> "Zu niedrig"
        NutrientStatus.CRITICAL_HIGH -> "Zu hoch"
    }
}
