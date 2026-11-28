package com.nutricheck.app.domain

import com.nutricheck.app.data.local.FoodCatalogEntity
import com.nutricheck.app.model.DailyTargets
import com.nutricheck.app.model.DraftIngredient
import com.nutricheck.app.model.MealType
import com.nutricheck.app.model.NutrientProfile
import com.nutricheck.app.model.OptimalReport
import org.json.JSONObject
import kotlin.math.roundToInt

data class NutritionLabelScanResult(
    val productName: String,
    val defaultPortionGrams: Double,
    val per100g: NutrientProfile,
    val spokenSummary: String,
    val plausibilityWarnings: List<String>,
    val usedModel: String
)

/**
 * Reine, unit-testbare Parser & Prompts für:
 * 1. KI-Spracheingabe (Alltagssprache -> echte Zutaten + nur nötige Rückfragen)
 * 2. Nährwerttabellen-Foto-Scanner (Packungsrückseite -> exakte Werte pro 100 g + Vorlesetext)
 * 3. Persönlicher KI-Coach (konkrete Essens-Ideen für heute fehlende Nährstoffe)
 */
object GeminiExtrasParser {

    fun buildVoiceMealPrompt(userText: String, simpleLanguage: Boolean): String = """
Du bist der Sprach-Assistent einer barrierefreien deutschen Ernährungs-App.
Der Nutzer hat gesagt oder geschrieben: "$userText"

Antworte AUSSCHLIESSLICH mit gültigem JSON (ohne Markdown):
{
  "title": "Kurzer deutscher Name der Mahlzeit",
  "mealType": "BREAKFAST oder LUNCH oder DINNER oder SNACK (oder null wenn unklar)",
  "ingredients": [
    {"name": "Deutscher Grundzutaten-Name (z. B. Karotten, Vollkornbrot, Butter)", "grams": 100}
  ],
  "followUpQuestions": [
    {
      "question": "Kurze Rückfrage nur wenn es mehrere realistische Möglichkeiten gibt?",
      "required": true,
      "multiSelect": false,
      "options": [
        {"label": "Vollkornnudeln", "catalogHint": "Vollkornnudeln (gekocht)", "grams": 150},
        {"label": "Weizennudeln", "catalogHint": "Weizennudeln (gekocht)", "grams": 150}
      ]
    }
  ]
}
Regeln:
- Zerlege zusammengesetzte Gerichte ehrlich in konkrete Einzelzutaten.
- Stelle NUR dann eine Rückfrage (0 bis maximal 2), wenn etwas wirklich mehrdeutig ist (z. B. Brotsorte, Nudelsorte, Milch vs. Haferdrink, Soße). Wenn alles klar genannt wurde, gib "followUpQuestions": [] zurück.
- Biete in "options" nur realistische Antworten an, die zum Gesagten passen.
- ${if (simpleLanguage) "Formuliere sehr kurz und in einfacher Sprache." else "Formuliere klar und freundlich auf Deutsch."}
""".trimIndent()

    const val NUTRITION_LABEL_PROMPT: String = """
Lies die Nährwerttabelle auf dieser Verpackung sorgfältig auf Deutsch ab (Werte pro 100 g oder 100 ml).
Antworte AUSSCHLIESSLICH mit gültigem JSON (ohne Markdown):
{
  "productName": "Produktname falls sichtbar, sonst Verpacktes Produkt",
  "portionGrams": 100,
  "calories": 0,
  "protein": 0,
  "carbs": 0,
  "sugar": 0,
  "fat": 0,
  "saturatedFat": 0,
  "fiber": 0,
  "salt": 0
}
Regeln:
- Gib alle Nährwerte als Dezimalzahl pro 100 g (oder 100 ml) an.
- Nutze kcal (nicht kJ) für "calories". Falls nur kJ sichtbar ist, teile durch 4.184.
- Falls ein Wert (z. B. Ballaststoffe) nicht auf der Tabelle steht, gib 0 an.
"""

    fun buildCoachPrompt(
        totals: NutrientProfile,
        waterMl: Int,
        targets: DailyTargets,
        report: OptimalReport,
        simpleLanguage: Boolean,
        dietaryPreferences: String = ""
    ): String {
        val missingFiber = (targets.nutrients.fiber - totals.fiber).coerceAtLeast(0.0)
        val remainingKcal = (targets.nutrients.calories - totals.calories).roundToInt()
        val missingProtein = (targets.nutrients.protein - totals.protein).coerceAtLeast(0.0)
        val missingWater = (targets.waterMl - waterMl).coerceAtLeast(0)
        val lowNutrients = report.evaluations
            .filter { !it.isUpperLimit && it.status != com.nutricheck.app.model.NutrientStatus.OPTIMAL }
            .joinToString(", ") { "${it.label} (${OptimalCheckEngine.formatVal(it.actual)}/${OptimalCheckEngine.formatVal(it.target)} ${it.unit})" }
        val highNutrients = report.evaluations
            .filter { it.isUpperLimit && it.status != com.nutricheck.app.model.NutrientStatus.OPTIMAL }
            .joinToString(", ") { "${it.label} (${OptimalCheckEngine.formatVal(it.actual)}/max ${OptimalCheckEngine.formatVal(it.target)} ${it.unit})" }
        val prefLine = if (dietaryPreferences.isNotBlank()) {
            "\n- WICHTIGE Allergien & Vorlieben (STRIKT einhalten!): $dietaryPreferences"
        } else {
            ""
        }

        return """
Du bist ein freundlicher, ehrlicher deutscher Ernährungs-Coach in einer barrierefreien App.
Heutiger Stand des Nutzers:
- Optimal-Score: ${report.score} %
- Kalorien: ${totals.calories.roundToInt()} von ${targets.nutrients.calories.roundToInt()} kcal (noch ca. $remainingKcal kcal offen)
- Ballaststoffe: ${OptimalCheckEngine.formatVal(totals.fiber)} von ${OptimalCheckEngine.formatVal(targets.nutrients.fiber)} g (fehlen ${OptimalCheckEngine.formatVal(missingFiber)} g)
- Eiweiß: ${OptimalCheckEngine.formatVal(totals.protein)} von ${OptimalCheckEngine.formatVal(targets.nutrients.protein)} g (fehlen ${OptimalCheckEngine.formatVal(missingProtein)} g)
- Wasser: $waterMl von ${targets.waterMl} ml (fehlen $missingWater ml)
- Niedrige Nährstoffe: ${lowNutrients.ifBlank { "keine" }}
- Überschrittene Limits: ${highNutrients.ifBlank { "keine" }}$prefLine

Aufgabe:
Gib 2 kurze, konkrete und alltagstaugliche deutsche Essens- oder Snack-Ideen (mit ungefähren Gramm-Angaben), die genau die heutigen Lücken (besonders Ballaststoffe!) sinnvoll schließen.
${if (simpleLanguage) "Wichtig: Schreibe in sehr einfacher Sprache, kurze Sätze, maximal 4 Sätze insgesamt, gut vorlesbar ohne Emojis oder Sternchen." else "Wichtig: Maximal 5 kurze, gut vorlesbare Sätze auf Deutsch ohne Markdown-Sternchen."}
""".trimIndent()
    }

    fun parseVoiceMealResponse(
        rawText: String,
        originalInput: String,
        catalog: List<FoodCatalogEntity>,
        simpleLanguage: Boolean
    ): ParsedMealInput? {
        val cleaned = extractJsonObject(rawText) ?: return null
        return runCatching {
            val root = JSONObject(cleaned)
            val title = root.optString("title").trim().ifBlank { "Mahlzeit" }
            val mealTypeStr = root.optString("mealType").trim().uppercase()
            val detectedType = runCatching { MealType.valueOf(mealTypeStr) }.getOrNull()

            val ingredients = mutableListOf<DraftIngredient>()
            val ingArr = root.optJSONArray("ingredients")
            if (ingArr != null) {
                for (i in 0 until ingArr.length()) {
                    val obj = ingArr.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    if (name.isBlank()) continue
                    val grams = obj.optDouble("grams", 100.0).takeIf { !it.isNaN() && it > 0 } ?: 100.0
                    val matched = GeminiPhotoParser.matchCatalogItem(name, catalog) ?: continue
                    ingredients.add(
                        DraftIngredient(
                            name = matched.name,
                            grams = grams.coerceIn(5.0, 1500.0).roundToInt().toDouble(),
                            per100g = matched.per100gProfile(),
                            fromDatabase = true
                        )
                    )
                }
            }

            val questions = mutableListOf<SmartFollowUpQuestion>()
            val qArr = root.optJSONArray("followUpQuestions")
            if (qArr != null) {
                for (i in 0 until qArr.length()) {
                    val qObj = qArr.optJSONObject(i) ?: continue
                    val qText = qObj.optString("question").trim()
                    if (qText.isBlank()) continue
                    val required = qObj.optBoolean("required", false)
                    val multiSelect = qObj.optBoolean("multiSelect", false)
                    val optArr = qObj.optJSONArray("options") ?: continue
                    val opts = mutableListOf<SmartFollowUpOption>()
                    for (j in 0 until optArr.length()) {
                        val oObj = optArr.optJSONObject(j) ?: continue
                        val label = oObj.optString("label").trim()
                        if (label.isBlank()) continue
                        val hint = oObj.optString("catalogHint").trim().ifBlank { label }
                        val grams = oObj.optDouble("grams", 100.0).takeIf { !it.isNaN() && it > 0 } ?: 100.0
                        val matched = GeminiPhotoParser.matchCatalogItem(hint, catalog)
                        opts.add(
                            SmartFollowUpOption(
                                label = label,
                                catalogName = matched?.name,
                                grams = grams.coerceIn(5.0, 1500.0)
                            )
                        )
                    }
                    if (opts.size >= 2) {
                        questions.add(
                            SmartFollowUpQuestion(
                                id = "ai_voice_q_$i",
                                question = qText,
                                reason = "Mehrere realistische Möglichkeiten – bitte kurz auswählen.",
                                multiSelect = multiSelect,
                                required = required,
                                options = opts
                            )
                        )
                    }
                }
            }

            if (ingredients.isEmpty() && questions.isEmpty()) return@runCatching null

            val spokenSummary = buildString {
                if (ingredients.isNotEmpty()) {
                    append("KI hat erkannt: ")
                    append(ingredients.joinToString(", ") { "${it.grams.roundToInt()} Gramm ${it.name}" })
                    append(". ")
                }
                if (questions.isNotEmpty()) {
                    append(
                        if (simpleLanguage) "Bitte beantworte noch ${questions.size} kurze Frage."
                        else "Bitte beantworte noch ${questions.size} kurze Rückfrage(n)."
                    )
                } else {
                    append("Alles eindeutig erkannt – bereit zum Speichern.")
                }
            }

            ParsedMealInput(
                rawText = originalInput,
                suggestedTitle = title,
                detectedMealType = detectedType,
                detectedPortionSize = PortionSize.MEDIUM,
                recognizedIngredients = ingredients,
                followUpQuestions = questions,
                matchedTemplate = null,
                spokenSummary = spokenSummary
            )
        }.getOrNull()
    }

    fun parseNutritionLabelResponse(rawText: String, usedModel: String): NutritionLabelScanResult? {
        val cleaned = extractJsonObject(rawText) ?: return null
        return runCatching {
            val root = JSONObject(cleaned)
            val name = root.optString("productName").trim().ifBlank { "Verpacktes Produkt" }
            val portion = root.optDouble("portionGrams", 100.0).takeIf { !it.isNaN() && it > 0 } ?: 100.0
            val profile = NutrientProfile(
                calories = root.optDouble("calories", 0.0).safeNonNeg(),
                protein = root.optDouble("protein", 0.0).safeNonNeg(),
                carbs = root.optDouble("carbs", 0.0).safeNonNeg(),
                sugar = root.optDouble("sugar", 0.0).safeNonNeg(),
                fat = root.optDouble("fat", 0.0).safeNonNeg(),
                saturatedFat = root.optDouble("saturatedFat", 0.0).safeNonNeg(),
                fiber = root.optDouble("fiber", 0.0).safeNonNeg(),
                salt = root.optDouble("salt", 0.0).safeNonNeg()
            )
            val plausibility = PlausibilityChecker.validateCustomFoodPer100g(profile)
            val warnings = plausibility.blockingErrors + plausibility.warnings
            val spoken = "Erkanntes Produkt: $name. Pro 100 Gramm: ${profile.calories.roundToInt()} Kilokalorien, " +
                "${OptimalCheckEngine.formatVal(profile.fiber)} Gramm Ballaststoffe, " +
                "${OptimalCheckEngine.formatVal(profile.protein)} Gramm Eiweiß, " +
                "${OptimalCheckEngine.formatVal(profile.carbs)} Gramm Kohlenhydrate, davon ${OptimalCheckEngine.formatVal(profile.sugar)} Gramm Zucker, " +
                "${OptimalCheckEngine.formatVal(profile.fat)} Gramm Fett und ${OptimalCheckEngine.formatVal(profile.salt)} Gramm Salz."

            NutritionLabelScanResult(
                productName = name,
                defaultPortionGrams = portion.coerceIn(5.0, 1000.0),
                per100g = profile,
                spokenSummary = spoken,
                plausibilityWarnings = warnings,
                usedModel = usedModel
            )
        }.getOrNull()
    }

    private fun Double.safeNonNeg(): Double = if (isNaN() || isInfinite() || this < 0.0) 0.0 else this

    private fun extractJsonObject(raw: String): String? {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return trimmed.substring(start, end + 1)
    }
}
