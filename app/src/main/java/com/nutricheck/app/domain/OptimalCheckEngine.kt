package com.nutricheck.app.domain

import com.nutricheck.app.data.FoodCatalogSeed
import com.nutricheck.app.data.local.FoodCatalogEntity
import com.nutricheck.app.data.local.UserProfileEntity
import com.nutricheck.app.model.DailyTargets
import com.nutricheck.app.model.FoodRecommendation
import com.nutricheck.app.model.Gender
import com.nutricheck.app.model.HonestyMetrics
import com.nutricheck.app.model.NutrientEvaluation
import com.nutricheck.app.model.NutrientFoodSuggestion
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
                folate = 300.0, // DGE-Richtwert 300 µg/Tag
                iron = ironTarget,
                calcium = 1000.0,
                magnesium = 350.0,
                potassium = 4000.0
            ),
            waterMl = waterMl
        )
    }

    fun evaluate(
        actual: NutrientProfile,
        waterMl: Int,
        targets: DailyTargets,
        catalog: List<FoodCatalogEntity> = FoodCatalogSeed.items,
        simpleLanguage: Boolean = false
    ): OptimalReport {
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
            evalMinimum("folate", "Folat (Vitamin B9)", "µg", actual.folate, t.folate, 0.80, 0.50),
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
            "folate" to 1.5,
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

        val effectiveCatalog = if (catalog.isNotEmpty()) catalog else FoodCatalogSeed.items
        val suggestions = suggestFoodsForDeficits(evals, effectiveCatalog)
        val tips = buildTips(evals, suggestions, simpleLanguage)
        return OptimalReport(
            score = score,
            overallStatus = overall,
            evaluations = evals,
            tips = tips,
            foodSuggestions = suggestions
        )
    }

    /**
     * Erzeugt konkrete, automatische Lebensmittel-Vorschläge aus der lokalen Offline-Datenbank
     * mit realistischen Gramm-Angaben genau für die fehlenden Nährstoffe.
     */
    fun suggestFoodsForDeficits(
        evaluations: List<NutrientEvaluation>,
        catalog: List<FoodCatalogEntity>,
        maxNutrients: Int = 4
    ): List<NutrientFoodSuggestion> {
        if (catalog.isEmpty()) return emptyList()

        // Priorisierte Reihenfolge fehlender Mindest-Nährstoffe
        val priorityKeys = listOf("fiber", "protein", "iron", "vitC", "magnesium", "folate", "calcium", "potassium", "vitD", "vitB12")
        val byKey = evaluations.associateBy { it.key }

        val deficits = priorityKeys.mapNotNull { key ->
            val ev = byKey[key] ?: return@mapNotNull null
            if (ev.status == NutrientStatus.CRITICAL_LOW || ev.status == NutrientStatus.SLIGHTLY_LOW) {
                val missing = (ev.target - ev.actual).coerceAtLeast(0.0)
                if (missing > 0.0) ev to missing else null
            } else null
        }.sortedWith(
            compareBy<Pair<NutrientEvaluation, Double>> {
                if (it.first.status == NutrientStatus.CRITICAL_LOW) 0 else 1
            }.thenBy { priorityKeys.indexOf(it.first.key) }
        ).take(maxNutrients)

        // Filter out pure oils/sugar/sweets/sauces/salt-heavy condiments for healthy suggestions
        val healthyCandidates = catalog.filter { item ->
            item.category != "Brühen & Soßen" &&
                item.category != "Getränke" &&
                item.saltPer100g < 2.2 &&
                item.sugarPer100g < 22.0 &&
                item.fatPer100g < 75.0 &&
                !item.name.contains("Kleie", ignoreCase = true) // Weizenkleie nur moderat statt 100g
        }.ifEmpty { catalog }

        return deficits.mapNotNull { (ev, missing) ->
            val extractor: (FoodCatalogEntity) -> Double = when (ev.key) {
                "fiber" -> { it -> it.fiberPer100g }
                "protein" -> { it -> it.proteinPer100g }
                "iron" -> { it -> it.ironPer100g }
                "vitC" -> { it -> it.vitCPer100g }
                "magnesium" -> { it -> it.magnesiumPer100g }
                "folate" -> { it -> it.folatePer100g }
                "calcium" -> { it -> it.calciumPer100g }
                "potassium" -> { it -> it.potassiumPer100g }
                "vitD" -> { it -> it.vitDPer100g }
                "vitB12" -> { it -> it.vitB12Per100g }
                else -> return@mapNotNull null
            }

            // Rank by realistic portion gain (defaultPortionGrams * nutrientPer100g / 100)
            val ranked = healthyCandidates
                .map { item ->
                    val per100 = extractor(item)
                    val perPortion = per100 * item.defaultPortionGrams / 100.0
                    Triple(item, per100, perPortion)
                }
                .filter { it.second > 0.0 && it.third > 0.0 }
                .sortedByDescending { it.third }

            // Diversify categories so we don't suggest 3 nuts or 3 fishes in a row
            val picked = mutableListOf<Triple<FoodCatalogEntity, Double, Double>>()
            val seenCat = mutableSetOf<String>()
            for (cand in ranked) {
                if (picked.size >= 3) break
                if (cand.first.category !in seenCat || picked.size >= 2) {
                    picked.add(cand)
                    seenCat.add(cand.first.category)
                }
            }
            if (picked.isEmpty()) return@mapNotNull null

            val recs = picked.map { (item, per100, _) ->
                val idealGrams = (missing / per100) * 100.0
                val minGrams = (item.defaultPortionGrams * 0.5).coerceAtLeast(10.0)
                val maxGrams = (item.defaultPortionGrams * 1.5).coerceAtMost(250.0)
                val realisticRaw = idealGrams.coerceIn(minGrams, maxGrams)
                // Auf saubere 5-g-Schritte runden
                val roundedGrams = ((realisticRaw / 5.0).roundToInt() * 5).coerceAtLeast(10)
                val gain = per100 * roundedGrams / 100.0
                FoodRecommendation(
                    foodName = item.name,
                    recommendedGrams = roundedGrams,
                    nutrientGain = gain,
                    unit = ev.unit
                )
            }

            NutrientFoodSuggestion(
                nutrientKey = ev.key,
                nutrientLabel = ev.label,
                missingAmount = missing,
                unit = ev.unit,
                recommendations = recs
            )
        }
    }

    /**
     * Erstellt einen klaren, ruhigen deutschen Vorlesetext für TextToSpeech („Tagesstatus vorlesen“).
     */
    fun buildSpokenDailyReport(
        totals: NutrientProfile,
        waterMl: Int,
        targets: DailyTargets,
        report: OptimalReport,
        honesty: HonestyMetrics? = null,
        simpleLanguage: Boolean = false
    ): String {
        val kcal = totals.calories.roundToInt()
        val kcalTarget = targets.nutrients.calories.roundToInt()
        val fiber = formatVal(totals.fiber)
        val fiberTarget = formatVal(targets.nutrients.fiber)
        val statusText = statusLabel(report.overallStatus)
        val topTips = report.tips.take(2)

        return if (simpleLanguage) {
            buildString {
                append("Dein Tagesstatus. ")
                append("Score: ${report.score} Prozent, $statusText. ")
                append("Kalorien: $kcal von $kcalTarget. ")
                append("Ballaststoffe: $fiber von $fiberTarget Gramm. ")
                append("Wasser: $waterMl von ${targets.waterMl} Milliliter. ")
                topTips.forEachIndexed { idx, tip ->
                    append("Tipp ${idx + 1}: $tip ")
                }
            }.trim()
        } else {
            buildString {
                append("Hier ist dein aktueller Tagesbericht von NutriCheck. ")
                append("Dein Optimal-Score liegt bei ${report.score} Prozent, Status: $statusText. ")
                append("Du hast bisher $kcal von $kcalTarget Kilokalorien und $fiber von $fiberTarget Gramm Ballaststoffen gegessen. ")
                append("Beim Wasser stehst du bei $waterMl von ${targets.waterMl} Millilitern. ")
                if (honesty != null && honesty.totalMeals > 0) {
                    append("Genauigkeit: ${honesty.exactDatabaseOrBarcodeMeals} von ${honesty.totalMeals} Mahlzeiten stammen aus geprüften Zutaten. ")
                }
                if (topTips.isNotEmpty()) {
                    append("Die wichtigsten Tipps für heute: ")
                    topTips.forEachIndexed { idx, tip ->
                        append("Erstens: ".takeIf { idx == 0 } ?: "Zweitens: ")
                        append("$tip ")
                    }
                }
            }.trim()
        }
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

    private fun buildTips(
        evals: List<NutrientEvaluation>,
        suggestions: List<NutrientFoodSuggestion>,
        simpleLanguage: Boolean
    ): List<String> {
        val tips = mutableListOf<String>()
        val byKey = evals.associateBy { it.key }
        val sugByKey = suggestions.associateBy { it.nutrientKey }

        byKey["fiber"]?.takeIf { it.status != NutrientStatus.OPTIMAL }?.let {
            val missing = (it.target - it.actual).coerceAtLeast(0.0)
            val topFood = sugByKey["fiber"]?.recommendations?.firstOrNull()
            if (simpleLanguage) {
                val foodPart = topFood?.let { r -> " Zum Beispiel ${r.recommendedGrams} g ${r.foodName}." }.orEmpty()
                tips.add("Es fehlen ${formatVal(missing)} g Ballaststoffe.$foodPart")
            } else {
                val foodPart = topFood?.let { r ->
                    " Vorschlag: ${r.recommendedGrams} g ${r.foodName} (+${formatVal(r.nutrientGain)} g)."
                } ?: " Gute Quellen: Haferflocken, Vollkornbrot, Linsen, Beeren oder Leinsamen."
                tips.add("Ballaststoffe: Dir fehlen noch ${formatVal(missing)} g.$foodPart")
            }
        }
        byKey["water"]?.takeIf { it.status != NutrientStatus.OPTIMAL }?.let {
            val missing = (it.target - it.actual).coerceAtLeast(0.0).roundToInt()
            if (simpleLanguage) {
                tips.add("Trinke noch $missing ml Wasser.")
            } else {
                tips.add("Wasser: Trinke noch ca. $missing ml Wasser oder ungesüßten Tee.")
            }
        }
        byKey["protein"]?.takeIf { it.status != NutrientStatus.OPTIMAL }?.let {
            val missing = (it.target - it.actual).coerceAtLeast(0.0)
            val topFood = sugByKey["protein"]?.recommendations?.firstOrNull()
            val foodPart = topFood?.let { r -> " Z. B. ${r.recommendedGrams} g ${r.foodName} (+${formatVal(r.nutrientGain)} g)." }.orEmpty()
            if (simpleLanguage) {
                tips.add("Es fehlen ${formatVal(missing)} g Eiweiß.$foodPart")
            } else {
                tips.add("Eiweiß: Es fehlen noch ${formatVal(missing)} g.$foodPart")
            }
        }
        byKey["sugar"]?.takeIf { it.status != NutrientStatus.OPTIMAL }?.let {
            if (simpleLanguage) {
                tips.add("Zucker ist heute zu hoch: ${formatVal(it.actual)} g.")
            } else {
                tips.add("Zucker: Du liegst über dem Tageslimit (${formatVal(it.actual)} g / max. ${formatVal(it.target)} g).")
            }
        }
        byKey["salt"]?.takeIf { it.status != NutrientStatus.OPTIMAL }?.let {
            if (simpleLanguage) {
                tips.add("Salz ist heute zu hoch: ${formatVal(it.actual)} g.")
            } else {
                tips.add("Salz: Heute relativ viel Salz (${formatVal(it.actual)} g / max. ${formatVal(it.target)} g) – achte auf Fertigbrühen und Aufschnitt.")
            }
        }

        val lowMicroSug = suggestions.firstOrNull {
            it.nutrientKey in setOf("iron", "vitC", "magnesium", "folate", "calcium", "vitD", "vitB12")
        }
        if (lowMicroSug != null && lowMicroSug.recommendations.isNotEmpty()) {
            val rec = lowMicroSug.recommendations.first()
            if (simpleLanguage) {
                tips.add("${lowMicroSug.nutrientLabel} niedrig: Iss z. B. ${rec.recommendedGrams} g ${rec.foodName}.")
            } else {
                tips.add("${lowMicroSug.nutrientLabel} niedrig (fehlen ${formatVal(lowMicroSug.missingAmount)} ${lowMicroSug.unit}): z. B. ${rec.recommendedGrams} g ${rec.foodName} (+${formatVal(rec.nutrientGain)} ${rec.unit}).")
            }
        }

        if (tips.isEmpty()) {
            tips.add(
                if (simpleLanguage) "Super! Alle Werte sind heute optimal."
                else "Stark! Alle wichtigen Nährstoffe liegen heute im optimalen Bereich."
            )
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
