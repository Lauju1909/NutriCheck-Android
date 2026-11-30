package com.nutricheck.app.domain

import com.nutricheck.app.data.local.MealWithIngredients
import com.nutricheck.app.model.DraftIngredient
import com.nutricheck.app.model.HonestyMetrics
import com.nutricheck.app.model.MealSource
import com.nutricheck.app.model.MealType
import com.nutricheck.app.model.NutrientProfile
import kotlin.math.abs
import kotlin.math.roundToInt

data class PlausibilityResult(
    val isValid: Boolean,
    val blockingErrors: List<String> = emptyList(),
    val warnings: List<String> = emptyList()
)

/**
 * Schützt den Optimal-Check vor unrealistischen, doppelten oder geschönten Eingaben.
 * Beispiel: Man kann nicht durch Umbenennen ("Nudelsuppe" -> "Nudeleintopf"),
 * Fantasie-Nährwerte oder unrealistische Mengen (z. B. 120 g Leinsamen oder 150 g Öl)
 * den Ballaststoff- oder Kalorien-Check künstlich grün machen.
 */
object PlausibilityChecker {

    /**
     * Prüft und korrigiert Kalorien pro 100 g anhand der Atwater-Formel (4*P + 4*C + 9*F + 2*Fib):
     * - Erkennt versehentliche kJ-Angaben im kcal-Feld (z. B. 1520 statt 363 kcal) und rechnet / 4,184 um.
     * - Erhält echte 0-kcal-Getränke (Wasser, schwarzer Kaffee, Tee) bei 0 g Makros.
     * - Korrigiert fehlende (0 kcal trotz Makros) oder extrem unplausible KI-/Crowdsourcing-Werte.
     */
    fun sanitizePer100gCalories(
        rawKcal: Double,
        protein: Double,
        carbs: Double,
        fat: Double,
        fiber: Double = 0.0
    ): Double {
        val safeP = protein.takeIf { it.isFinite() && it >= 0.0 }?.coerceAtMost(100.0) ?: 0.0
        val safeC = carbs.takeIf { it.isFinite() && it >= 0.0 }?.coerceAtMost(100.0) ?: 0.0
        val safeF = fat.takeIf { it.isFinite() && it >= 0.0 }?.coerceAtMost(100.0) ?: 0.0
        val safeFib = fiber.takeIf { it.isFinite() && it >= 0.0 }?.coerceAtMost(60.0) ?: 0.0
        val atwater = ((safeP * 4.0) + (safeC * 4.0) + (safeF * 9.0) + (safeFib * 2.0)).coerceIn(0.0, 900.0)

        val cleanRaw = rawKcal.takeIf { it.isFinite() && it >= 0.0 } ?: Double.NaN
        if (cleanRaw.isNaN()) return atwater

        // Fall 1: Echte 0-kcal-Getränke (Wasser, Tee, schwarzer Kaffee, Zero-Getränke)
        if (atwater < 2.0 && cleanRaw <= 15.0) {
            return cleanRaw.coerceAtLeast(0.0)
        }

        // Fall 2: Versehentlich kJ statt kcal eingetragen (z. B. > 920 oder ca. 4,184x Atwater)
        val asKcalFromKj = cleanRaw / 4.184
        if (cleanRaw > 920.0) {
            return if (atwater > 15.0 && abs(asKcalFromKj - atwater) <= maxOf(45.0, atwater * 0.30)) {
                asKcalFromKj.coerceIn(0.0, 900.0)
            } else if (atwater > 15.0) {
                atwater
            } else {
                asKcalFromKj.coerceIn(0.0, 900.0)
            }
        }
        if (atwater >= 40.0 && cleanRaw >= 180.0 && abs(asKcalFromKj - atwater) <= maxOf(25.0, atwater * 0.15) &&
            abs(cleanRaw - atwater) > atwater * 1.5
        ) {
            return asKcalFromKj.coerceIn(0.0, 900.0)
        }

        // Fall 3: Makros vorhanden, aber kcal = 0 oder extrem unplausibel (z. B. Portions-kcal in per100g)
        if (atwater >= 20.0) {
            val diff = abs(cleanRaw - atwater)
            if (cleanRaw <= 1.0 || diff > maxOf(80.0, atwater * 0.50)) {
                return atwater
            }
        }

        return cleanRaw.coerceIn(0.0, 900.0)
    }

    fun validateCustomFoodPer100g(profile: NutrientProfile): PlausibilityResult {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        if (profile.calories < 0 || profile.protein < 0 || profile.carbs < 0 ||
            profile.fat < 0 || profile.fiber < 0 || profile.sugar < 0 || profile.salt < 0 ||
            profile.saturatedFat < 0 || profile.vitaminC < 0 || profile.vitaminD < 0 ||
            profile.vitaminB12 < 0 || profile.folate < 0 || profile.iron < 0 ||
            profile.calcium < 0 || profile.magnesium < 0 || profile.potassium < 0
        ) {
            errors.add("Nährwerte dürfen nicht negativ sein.")
        }

        if (profile.calories > 950.0) {
            errors.add("Unplausibel: Selbst reines Öl hat maximal ca. 900 kcal pro 100 g.")
        }

        if (profile.salt > 100.0) {
            errors.add("Unplausibel: 100 g Lebensmittel können nicht mehr als 100 g Salz enthalten.")
        }

        val macroMass = profile.protein + profile.carbs + profile.fat + profile.fiber
        if (macroMass > 105.0) {
            errors.add("Unplausibel: 100 g Lebensmittel können nicht mehr als 100 g Makronährstoffe + Ballaststoffe enthalten (aktuell ${macroMass.toInt()} g).")
        }

        if (profile.fiber > 60.0) {
            errors.add("Unplausibel: Über 60 g Ballaststoffe pro 100 g kommen bei normalen Lebensmitteln nicht vor.")
        }

        if (profile.fiber >= 10.0 && profile.calories < profile.fiber * 1.2) {
            errors.add("Unplausibel: Hohe Ballaststoffe (${profile.fiber.toInt()} g/100 g) bei fast 0 kcal sind unrealistisch.")
        }

        if (profile.sugar > profile.carbs + 2.0) {
            errors.add("Unplausibel: Zucker (${profile.sugar.toInt()} g) kann nicht höher sein als Kohlenhydrate (${profile.carbs.toInt()} g).")
        }

        if (profile.saturatedFat > profile.fat + 1.0) {
            errors.add("Unplausibel: Gesättigte Fette können nicht höher sein als Gesamtfett.")
        }

        // Realistische Obergrenzen für Mikronährstoffe pro 100 g (gegen künstliches Grünfärben)
        if (profile.vitaminC > 2500.0 || profile.vitaminD > 200.0 || profile.vitaminB12 > 250.0 ||
            profile.folate > 3500.0 || profile.iron > 150.0 || profile.calcium > 2500.0 ||
            profile.magnesium > 1500.0 || profile.potassium > 5000.0
        ) {
            errors.add("Unplausibel: Ein oder mehrere Vitamin-/Mineralstoffwerte liegen weit über natürlichen Lebensmitteln.")
        }

        val expectedKcal = (profile.protein * 4.0) + (profile.carbs * 4.0) + (profile.fat * 9.0) + (profile.fiber * 2.0)
        val diff = abs(profile.calories - expectedKcal)
        if (expectedKcal > 15.0 && diff > maxOf(45.0, expectedKcal * 0.35)) {
            errors.add(
                "Kalorien passen nicht zu den Makronährstoffen: Laut Eiweiß, Kohlenhydraten und Fett müssten es ca. ${expectedKcal.toInt()} kcal/100 g sein (eingegeben: ${profile.calories.toInt()} kcal)."
            )
        } else if (expectedKcal > 15.0 && diff > 30.0) {
            warnings.add("Hinweis: Kalorien weichen leicht von den Makronährstoffen ab (erwartet ca. ${expectedKcal.toInt()} kcal).")
        }

        return PlausibilityResult(
            isValid = errors.isEmpty(),
            blockingErrors = errors,
            warnings = warnings
        )
    }

    /**
     * Prüft, ob bei einer bestehenden Mahlzeit nur der Name geändert wurde oder
     * nach einer Foto-Analyse die Ballaststoffe sprunghaft geändert bzw. Kalorien versteckt wurden.
     */
    fun checkEditIntegrity(
        originalTitle: String?,
        newTitle: String,
        originalFiber: Double?,
        newFiber: Double,
        isFromPhoto: Boolean,
        originalCalories: Double? = null,
        newCalories: Double? = null
    ): String? {
        if (originalTitle != null && originalTitle.trim().lowercase() != newTitle.trim().lowercase()) {
            if (originalFiber != null && abs(newFiber - originalFiber) < 0.05) {
                return "Name geändert ($originalTitle → $newTitle). Nährwerte bleiben ehrlich an die tatsächlichen Zutaten gebunden."
            }
        }
        if (isFromPhoto && originalFiber != null && (newFiber - originalFiber) >= 8.0) {
            return "Hinweis: Ballaststoffe nach Foto-Aufnahme stark erhöht (+${OptimalCheckEngine.formatVal(newFiber - originalFiber)} g). Bitte nur echte Zutaten eintragen."
        }
        if (isFromPhoto && originalCalories != null && newCalories != null &&
            originalCalories >= 250.0 && newCalories <= originalCalories * 0.40
        ) {
            return "Hinweis: Kalorien nach Foto-Aufnahme stark verringert (${originalCalories.roundToInt()} → ${newCalories.roundToInt()} kcal). Bitte echte Portionsgrößen beibehalten."
        }
        return null
    }

    /**
     * Prüft einzelne Zutaten auf unrealistische Portionsgrößen in einer Mahlzeit
     * (z. B. > 80 g Leinsamen/Chia, > 100 g Öl/Butter, > 35 g Ballaststoffe aus einer Zutat).
     */
    fun checkIngredientPortion(
        name: String,
        grams: Double,
        per100g: NutrientProfile
    ): List<String> {
        val warnings = mutableListOf<String>()
        val lower = name.lowercase()

        val isSeedOrBran = lower.contains("leinsamen") || lower.contains("chia") ||
            lower.contains("flohsamen") || lower.contains("kleie")
        if (isSeedOrBran && grams > 80.0) {
            warnings.add(
                "Unplausible Menge: ${grams.roundToInt()} g $name in einer Portion (über 80 g). Bitte prüfe, ob du wirklich so viel gegessen hast."
            )
        }

        val isPureFat = per100g.fat >= 75.0 ||
            lower.contains("öl") || lower.contains("butter") || lower.contains("margarine")
        if (isPureFat && grams > 100.0) {
            warnings.add(
                "Unplausible Menge: ${grams.roundToInt()} g $name in einer Portion (über 100 g Fett/Öl). Stimmt die Gramm-Angabe?"
            )
        }

        val isNutOrNutButter = !isPureFat && per100g.fat >= 45.0 && per100g.calories >= 550.0
        if (isNutOrNutButter && grams > 150.0) {
            warnings.add(
                "Sehr große Menge: ${grams.roundToInt()} g $name (${(per100g.calories * grams / 100.0).roundToInt()} kcal). Bitte Menge kurz prüfen."
            )
        }

        if (per100g.salt >= 5.0 && grams > 40.0) {
            warnings.add(
                "Sehr salzreich: ${grams.roundToInt()} g $name enthalten ${OptimalCheckEngine.formatVal(per100g.salt * grams / 100.0)} g Salz. Stimmt die Menge?"
            )
        }

        val totalFiberFromItem = per100g.fiber * grams / 100.0
        if (!isSeedOrBran && totalFiberFromItem > 35.0) {
            warnings.add(
                "Ungewöhnlich viele Ballaststoffe (${OptimalCheckEngine.formatVal(totalFiberFromItem)} g) aus einer einzelnen Zutat ($name). Bitte Gramm-Angabe prüfen."
            )
        }

        val isLiquidOrSoup = lower.contains("brühe") || lower.contains("tee") ||
            lower.contains("kaffee") || lower.contains("wasser") || lower.contains("schorle") ||
            lower.contains("milch") || lower.contains("drink")
        if (!isLiquidOrSoup && grams > 1000.0) {
            warnings.add(
                "Über 1 kg einer einzelnen Zutat (${grams.roundToInt()} g $name). Bitte prüfe die Portion."
            )
        }

        return warnings
    }

    /**
     * Prüft alle Zutaten eines Entwurfs auf extreme Portionsgrößen, doppelte Zutaten
     * sowie aufgeteilte „Trick“-Mengen (z. B. mehrere Samen/Kleien oder Öle summiert).
     */
    fun checkDraftIngredients(ingredients: List<DraftIngredient>): List<String> {
        val warnings = mutableListOf<String>()

        // 1. Einzelzutaten-Portionen prüfen
        ingredients.forEach { ing ->
            warnings.addAll(checkIngredientPortion(ing.name, ing.grams, ing.per100g))
        }

        // 2. Summen-Schutz gegen Aufteilen in mehrere Zutaten (z. B. 40 g Leinsamen + 50 g Chia)
        val seedBranItems = ingredients.filter { ing ->
            val l = ing.name.lowercase()
            l.contains("leinsamen") || l.contains("chia") || l.contains("flohsamen") || l.contains("kleie")
        }
        val totalSeedBranGrams = seedBranItems.sumOf { it.grams }
        if (totalSeedBranGrams > 80.0 && seedBranItems.size > 1) {
            warnings.add(
                "Unplausible Gesamtmenge: ${totalSeedBranGrams.roundToInt()} g Samen/Kleie in einer Mahlzeit kombiniert (über 80 g). Bitte Mengen prüfen."
            )
        }

        val pureFatItems = ingredients.filter { ing ->
            val l = ing.name.lowercase()
            ing.per100g.fat >= 75.0 || l.contains("öl") || l.contains("butter") || l.contains("margarine")
        }
        val totalPureFatGrams = pureFatItems.sumOf { it.grams }
        if (totalPureFatGrams > 100.0 && pureFatItems.size > 1) {
            warnings.add(
                "Unplausible Gesamtmenge: ${totalPureFatGrams.roundToInt()} g Öl/Fett in einer Mahlzeit kombiniert (über 100 g)."
            )
        }

        val totalMealFiber = ingredients.sumOf { it.totalNutrients.fiber }
        if (totalMealFiber > 45.0) {
            warnings.add(
                "Ungewöhnlich hohe Ballaststoffe in einer einzelnen Mahlzeit (${OptimalCheckEngine.formatVal(totalMealFiber)} g). Bitte prüfe alle Gramm-Angaben."
            )
        }

        // 3. Doppelte Zutaten innerhalb derselben Mahlzeit erkennen
        val countsByName = ingredients.groupingBy { it.name.trim().lowercase() }.eachCount()
        countsByName.filter { it.value > 1 }.forEach { (lowerName, count) ->
            val display = ingredients.first { it.name.trim().lowercase() == lowerName }.name
            warnings.add(
                "Doppelte Zutat: „$display“ ist ${count}× in dieser Mahlzeit enthalten. Falls das ein Versehen war, entferne bitte den doppelten Eintrag."
            )
        }

        return warnings.distinct()
    }

    /**
     * Erkennt potenziell doppelt eingetragene Mahlzeiten am selben Tag.
     */
    fun checkDuplicateMeal(
        existingMealId: Long,
        newTitle: String,
        newMealType: MealType,
        newCalories: Double,
        existingMealsSameDay: List<MealWithIngredients>
    ): String? {
        val normalizedTitle = newTitle.trim().lowercase()
        val match = existingMealsSameDay.firstOrNull { m ->
            if (existingMealId != 0L && m.meal.id == existingMealId) return@firstOrNull false
            val sameType = m.meal.mealTypeEnum() == newMealType
            val sameTitle = normalizedTitle.isNotBlank() && m.meal.title.trim().lowercase() == normalizedTitle
            val similarKcal = newCalories > 20.0 && abs(m.totalNutrients.calories - newCalories) <= maxOf(15.0, newCalories * 0.05)
            sameType && (sameTitle || (similarKcal && m.ingredients.isNotEmpty()))
        }
        return match?.let {
            "Möglicher Doppeleintrag: „${it.meal.title}“ (${it.totalNutrients.calories.roundToInt()} kcal) wurde heute bereits bei ${newMealType.label} eingetragen."
        }
    }

    /**
     * Berechnet die transparente „Ehrlichkeit & Genauigkeit“-Auswertung für Tag, Woche oder Monat.
     */
    fun evaluateHonestyMetrics(meals: List<MealWithIngredients>): HonestyMetrics {
        if (meals.isEmpty()) {
            return HonestyMetrics(
                totalMeals = 0,
                exactDatabaseOrBarcodeMeals = 0,
                barcodeMeals = 0,
                recipeMeals = 0,
                photoMeals = 0,
                customOrEditedMeals = 0,
                exactPercent = 100,
                summaryText = "Noch keine Mahlzeiten erfasst. Alle Einträge werden strikt aus ihren echten Einzelzutaten berechnet.",
                shortSummaryText = "Noch keine Einträge."
            )
        }

        var exact = 0
        var barcode = 0
        var recipe = 0
        var photo = 0
        var customOrEdited = 0

        for (m in meals) {
            when (m.meal.sourceEnum()) {
                MealSource.BARCODE -> barcode++
                MealSource.RECIPE -> recipe++
                MealSource.PHOTO -> photo++
                MealSource.MANUAL -> Unit
            }
            val hasCustomIngredient = m.ingredients.any { !it.fromDatabase }
            val hasIntegrityNote = !m.meal.integrityNote.isNullOrBlank()
            val hasPortionWarning = m.ingredients.any {
                checkIngredientPortion(it.name, it.grams, it.per100gProfile()).isNotEmpty()
            }
            if (hasCustomIngredient || hasIntegrityNote || hasPortionWarning) {
                customOrEdited++
            } else {
                exact++
            }
        }

        val total = meals.size
        val percent = ((exact.toDouble() / total) * 100.0).roundToInt().coerceIn(0, 100)
        val details = buildList {
            add("$exact von $total Mahlzeiten basieren komplett auf geprüften Datenbank-, Rezept- oder Barcode-Zutaten ($percent %).")
            if (barcode > 0) add("$barcode× Barcode")
            if (recipe > 0) add("$recipe× Eigenes Rezept")
            if (photo > 0) add("$photo× Foto-Assistent")
            if (customOrEdited > 0) add("$customOrEdited× eigene Zutat oder Hinweis zur Prüfung")
        }
        val summaryText = if (details.size > 1) {
            "${details.first()} (${details.drop(1).joinToString(" · ")})"
        } else {
            details.first()
        }
        val shortSummaryText = "$percent % exakt ($exact/$total geprüft, $customOrEdited manuell/Hinweis)"

        return HonestyMetrics(
            totalMeals = total,
            exactDatabaseOrBarcodeMeals = exact,
            barcodeMeals = barcode,
            recipeMeals = recipe,
            photoMeals = photo,
            customOrEditedMeals = customOrEdited,
            exactPercent = percent,
            summaryText = summaryText,
            shortSummaryText = shortSummaryText
        )
    }
}
