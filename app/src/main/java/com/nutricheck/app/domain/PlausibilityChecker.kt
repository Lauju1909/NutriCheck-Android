package com.nutricheck.app.domain

import com.nutricheck.app.model.NutrientProfile
import kotlin.math.abs

data class PlausibilityResult(
    val isValid: Boolean,
    val blockingErrors: List<String> = emptyList(),
    val warnings: List<String> = emptyList()
)

/**
 * Schützt den Optimal-Check vor unrealistischen oder geschönten Eingaben.
 * Beispiel: Man kann nicht durch Umbenennen ("Nudelsuppe" -> "Nudeleintopf") oder
 * Fantasie-Nährwerte den Ballaststoff- oder Kalorien-Check künstlich grün machen.
 */
object PlausibilityChecker {

    fun validateCustomFoodPer100g(profile: NutrientProfile): PlausibilityResult {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        if (profile.calories < 0 || profile.protein < 0 || profile.carbs < 0 ||
            profile.fat < 0 || profile.fiber < 0 || profile.sugar < 0 || profile.salt < 0
        ) {
            errors.add("Nährwerte dürfen nicht negativ sein.")
        }

        val macroMass = profile.protein + profile.carbs + profile.fat + profile.fiber
        if (macroMass > 105.0) {
            errors.add("Unplausibel: 100 g Lebensmittel können nicht mehr als 100 g Makronährstoffe + Ballaststoffe enthalten (aktuell ${macroMass.toInt()} g).")
        }

        if (profile.fiber > 60.0) {
            errors.add("Unplausibel: Über 60 g Ballaststoffe pro 100 g kommen bei normalen Lebensmitteln nicht vor.")
        }

        if (profile.sugar > profile.carbs + 2.0) {
            errors.add("Unplausibel: Zucker (${profile.sugar.toInt()} g) kann nicht höher sein als Kohlenhydrate (${profile.carbs.toInt()} g).")
        }

        if (profile.saturatedFat > profile.fat + 1.0) {
            errors.add("Unplausibel: Gesättigte Fette können nicht höher sein als Gesamtfett.")
        }

        val expectedKcal = (profile.protein * 4.0) + (profile.carbs * 4.0) + (profile.fat * 9.0) + (profile.fiber * 2.0)
        val diff = abs(profile.calories - expectedKcal)
        if (expectedKcal > 40.0 && diff > maxOf(65.0, expectedKcal * 0.35)) {
            errors.add(
                "Kalorien passen nicht zu den Makronährstoffen: Laut Eiweiß, Kohlenhydraten und Fett müssten es ca. ${expectedKcal.toInt()} kcal/100 g sein (eingegeben: ${profile.calories.toInt()} kcal)."
            )
        } else if (expectedKcal > 20.0 && diff > 35.0) {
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
     * nach einer Foto-Analyse die Ballaststoffe sprunghaft geändert wurden.
     */
    fun checkEditIntegrity(
        originalTitle: String?,
        newTitle: String,
        originalFiber: Double?,
        newFiber: Double,
        isFromPhoto: Boolean
    ): String? {
        if (originalTitle != null && originalTitle.trim().lowercase() != newTitle.trim().lowercase()) {
            if (originalFiber != null && abs(newFiber - originalFiber) < 0.05) {
                return "Name geändert ($originalTitle → $newTitle). Nährwerte bleiben ehrlich an die tatsächlichen Zutaten gebunden."
            }
        }
        if (isFromPhoto && originalFiber != null && (newFiber - originalFiber) >= 8.0) {
            return "Hinweis: Ballaststoffe nach Foto-Aufnahme stark erhöht (+${OptimalCheckEngine.formatVal(newFiber - originalFiber)} g). Bitte nur echte Zutaten eintragen."
        }
        return null
    }
}
