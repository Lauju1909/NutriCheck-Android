package com.nutricheck.app.domain

import com.nutricheck.app.data.local.FoodCatalogEntity
import com.nutricheck.app.data.local.MealWithIngredients
import com.nutricheck.app.model.DailyTargets
import com.nutricheck.app.model.DraftIngredient
import com.nutricheck.app.model.MealType
import com.nutricheck.app.model.NutrientProfile
import com.nutricheck.app.model.OptimalReport
import org.json.JSONObject
import kotlin.math.roundToInt

data class VerifiedSwapFact(
    val eatenName: String,
    val betterName: String,
    val proof: String
)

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
- Nutze bei Markenprodukten oder unklaren Produkten zuerst die Websuche, um genau zu prüfen, welches Produkt und welche realistischen Varianten gemeint sind, BEVOR du Rückfragen stellst!
- Zerlege zusammengesetzte Gerichte ehrlich in konkrete Einzelzutaten.
- Beachte, ob der Nutzer sagt, dass etwas selber gemacht, gekauft/fertig oder auswärts (Restaurant/Kantine) war, und passe Salz/Fett/Zucker entsprechend realistisch an.
- Stelle NUR dann eine Rückfrage (0 bis maximal 2), wenn etwas wirklich mehrdeutig ist (z. B. selber gemacht vs. gekauft, Brotsorte, Nudelsorte, Milch vs. Haferdrink, Soße). Wenn alles klar genannt wurde, gib "followUpQuestions": [] zurück.
- SEHR WICHTIG – OHNE NACHSCHAUEN BEANTWORTBAR: Alle Fragen und Antwort-Optionen müssen sofort aus dem Kopf ohne Nachschauen auf einer Verpackung beantwortbar sein (keine exakten Prozentzahlen wie „1,5 % / 3,5 %“, keine Grammzahlen, keine Markennamen – nur einfache Alltagswörter!).
- Biete in "options" nur realistische Antworten an, die zum Gesagten passen.
- ${if (simpleLanguage) "Formuliere sehr kurz und in einfacher Sprache." else "Formuliere klar und freundlich auf Deutsch."}
""".trimIndent()

    fun buildVoiceAudioMealPrompt(simpleLanguage: Boolean): String = """
Du bist der Sprach-Assistent einer barrierefreien deutschen Ernährungs-App.
Höre dir die beigefügte deutsche Sprachaufnahme des Nutzers sorgfältig an. Der Nutzer erzählt, was er gegessen oder getrunken hat.

Antworte AUSSCHLIESSLICH mit gültigem JSON (ohne Markdown):
{
  "transcript": "Wörtliche oder sauber verständliche deutsche Niederschrift dessen, was der Nutzer gesagt hat",
  "title": "Kurzer deutscher Name der Mahlzeit",
  "mealType": "BREAKFAST oder LUNCH oder DINNER oder SNACK (oder null wenn unklar)",
  "ingredients": [
    {
      "name": "Deutscher Grundzutaten-Name (z. B. Karotten, Vollkornbrot, Butter)",
      "grams": 100,
      "calPer100g": 130,
      "proteinPer100g": 4.5,
      "carbsPer100g": 24.0,
      "fatPer100g": 1.2,
      "fiberPer100g": 2.5,
      "sugarPer100g": 1.0,
      "saltPer100g": 0.4
    }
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
- Gib in "transcript" genau wieder, was der Nutzer auf der Aufnahme gesagt hat.
- Nutze bei Markenprodukten oder unklaren Produkten zuerst die Websuche, um genau zu prüfen, welches Produkt und welche realistischen Varianten gemeint sind, BEVOR du Rückfragen stellst!
- Zerlege zusammengesetzte Gerichte ehrlich in konkrete Einzelzutaten und lasse NICHTS weg, was der Nutzer genannt hat.
- Beachte, ob der Nutzer sagt, dass etwas selber gemacht, gekauft/fertig oder auswärts (Restaurant/Kantine) war, und passe Salz/Fett/Zucker realistisch an.
- Stelle NUR dann eine Rückfrage (0 bis maximal 2), wenn etwas wirklich mehrdeutig ist (z. B. selber gemacht vs. gekauft, Brotsorte, Nudelsorte, Milch vs. Haferdrink, Soße). Wenn alles klar gesagt wurde, gib "followUpQuestions": [] zurück.
- SEHR WICHTIG – OHNE NACHSCHAUEN BEANTWORTBAR: Alle Fragen und Antwort-Optionen müssen sofort aus dem Kopf ohne Nachschauen auf einer Verpackung beantwortbar sein (keine Prozentzahlen, keine Grammzahlen, keine Markennamen – nur einfache Alltagswörter!).
- ${if (simpleLanguage) "Formuliere sehr kurz und in einfacher Sprache." else "Formuliere klar und freundlich auf Deutsch."}
""".trimIndent()

    fun buildVoiceAudioRefinementPrompt(
        previousTitle: String,
        previousIngredientsSummary: String,
        simpleLanguage: Boolean
    ): String = """
Du bist der Sprach-Assistent einer barrierefreien deutschen Ernährungs-App.
Der Nutzer korrigiert oder ergänzt seine bereits erkannte Mahlzeit per Sprachaufnahme.

BISHER ERKANNTE MAHLZEIT:
- Titel: $previousTitle
- Bisherige Zutaten: $previousIngredientsSummary

AUFGABE:
Höre dir die neue deutsche Sprachaufnahme sorgfältig an und wende ALLE Korrekturen, Ergänzungen oder Streichungen des Nutzers auf die bisherige Mahlzeit an (z. B. Menge ändern, Zutat tauschen, Zutat entfernen, neue Zutat hinzufügen, Tageszeit ändern, selber gemacht vs. gekauft).
Gib die VOLLSTÄNDIGE aktualisierte Mahlzeit zurück (alle unveränderten Zutaten behalten!).
Antworte AUSSCHLIESSLICH mit gültigem JSON im selben Format wie bei der Erst-Erkennung:
${buildVoiceAudioMealPrompt(simpleLanguage)}
""".trimIndent()

    fun buildVoiceTextRefinementPrompt(
        previousTitle: String,
        previousIngredientsSummary: String,
        correctionText: String,
        simpleLanguage: Boolean
    ): String = """
Du bist der Sprach-Assistent einer barrierefreien deutschen Ernährungs-App.
Der Nutzer korrigiert oder ergänzt seine bereits erkannte Mahlzeit.

BISHER ERKANNTE MAHLZEIT:
- Titel: $previousTitle
- Bisherige Zutaten: $previousIngredientsSummary

KORREKTUR DES NUTZERS:
"$correctionText"

AUFGABE:
Wende ALLE Korrekturen, Ergänzungen oder Streichungen des Nutzers auf die bisherige Mahlzeit an und gib die VOLLSTÄNDIGE aktualisierte Mahlzeit zurück (alle unveränderten Zutaten behalten!).
Antworte AUSSCHLIESSLICH mit gültigem JSON im selben Format wie bei der Erst-Erkennung:
${buildVoiceAudioMealPrompt(simpleLanguage)}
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

    /**
     * Prüft deterministisch gegen echte Datenbankwerte, ob es für heute gegessene Zutaten
     * nachweislich bessere Alternativen gibt – damit die KI niemals Verbesserungen erfindet!
     */
    fun findVerifiedBetterSwaps(
        meals: List<MealWithIngredients>,
        catalog: List<FoodCatalogEntity>
    ): List<VerifiedSwapFact> {
        val byName = catalog.associateBy { it.name }
        val eatenNames = meals.flatMap { it.ingredients }.map { it.name }.distinct()
        val swaps = mutableListOf<VerifiedSwapFact>()

        val swapPairs = listOf(
            Triple("Weizennudeln (gekocht)", "Vollkornnudeln (gekocht)", "Ballaststoffe"),
            Triple("Suppennudeln (Weizen, gekocht)", "Vollkornnudeln (gekocht)", "Ballaststoffe"),
            Triple("Weißer Reis (gekocht)", "Naturreis / Vollkornreis (gekocht)", "Ballaststoffe"),
            Triple("Weißbrot / Weizenbrötchen", "Vollkornbrot (Roggen)", "Ballaststoffe"),
            Triple("Toastbrot (Weizen)", "Vollkorntoast", "Ballaststoffe"),
            Triple("Tortilla-Wrap (Weizen)", "Tortilla-Wrap (Vollkorn)", "Ballaststoffe"),
            Triple("Pizzateig (Weizen, gebacken)", "Pizzateig (Vollkorn, gebacken)", "Ballaststoffe"),
            Triple("Salami", "Kochschinken (mager)", "Fett & Salz"),
            Triple("Schinken / Aufschnitt", "Kochschinken (mager)", "Fett"),
            Triple("Sahnesoße / Rahmsoße", "Tomatensoße (hausgemacht)", "gesättigte Fette & Kalorien"),
            Triple("Vollmilchschokolade", "Zartbitterschokolade (70 %)", "weniger Zucker & mehr Ballaststoffe"),
            Triple("Cola / Limonade (gezuckert)", "Apfelsaftschorle (50/50)", "weniger Zucker")
        )

        for ((fromName, toName, metric) in swapPairs) {
            if (eatenNames.any { it.equals(fromName, ignoreCase = true) }) {
                val fromItem = byName[fromName] ?: continue
                val toItem = byName[toName] ?: continue
                val proof = when (metric) {
                    "Ballaststoffe" -> "${OptimalCheckEngine.formatVal(fromItem.fiberPer100g)} g → ${OptimalCheckEngine.formatVal(toItem.fiberPer100g)} g Ballaststoffe pro 100 g"
                    "Fett & Salz" -> "${OptimalCheckEngine.formatVal(fromItem.fatPer100g)} g Fett / ${OptimalCheckEngine.formatVal(fromItem.saltPer100g)} g Salz → ${OptimalCheckEngine.formatVal(toItem.fatPer100g)} g Fett / ${OptimalCheckEngine.formatVal(toItem.saltPer100g)} g Salz pro 100 g"
                    "Fett" -> "${OptimalCheckEngine.formatVal(fromItem.fatPer100g)} g → ${OptimalCheckEngine.formatVal(toItem.fatPer100g)} g Fett pro 100 g"
                    "gesättigte Fette & Kalorien" -> "${OptimalCheckEngine.formatVal(fromItem.satFatPer100g)} g → ${OptimalCheckEngine.formatVal(toItem.satFatPer100g)} g gesättigte Fette pro 100 g"
                    else -> "${OptimalCheckEngine.formatVal(fromItem.sugarPer100g)} g → ${OptimalCheckEngine.formatVal(toItem.sugarPer100g)} g Zucker pro 100 g"
                }
                swaps.add(VerifiedSwapFact(fromName, toName, proof))
            }
        }
        return swaps
    }

    fun buildHonestEvaluationPrompt(
        meals: List<MealWithIngredients>,
        totals: NutrientProfile,
        waterMl: Int,
        targets: DailyTargets,
        report: OptimalReport,
        verifiedSwaps: List<VerifiedSwapFact>,
        simpleLanguage: Boolean,
        dietaryPreferences: String = ""
    ): String {
        val mealLines = if (meals.isEmpty()) {
            "Heute wurden noch keine Mahlzeiten eingetragen."
        } else {
            meals.joinToString("\n") { m ->
                val ingDesc = m.ingredients.joinToString("; ") { ing ->
                    val n = ing.totalNutrients()
                    "${ing.name} (${ing.grams.roundToInt()} g: ${n.calories.roundToInt()} kcal, " +
                        "${OptimalCheckEngine.formatVal(n.fiber)} g Ballaststoffe, " +
                        "${OptimalCheckEngine.formatVal(n.protein)} g Eiweiß, " +
                        "${OptimalCheckEngine.formatVal(n.fat)} g Fett, " +
                        "${OptimalCheckEngine.formatVal(n.saturatedFat)} g ges. Fett, " +
                        "${OptimalCheckEngine.formatVal(n.sugar)} g Zucker, " +
                        "${OptimalCheckEngine.formatVal(n.salt)} g Salz)"
                }
                "- ${m.meal.mealTypeEnum().label} (${m.meal.title}): $ingDesc"
            }
        }
        val swapsBlock = if (verifiedSwaps.isEmpty()) {
            "Keine eindeutig besseren Produkt-Tausche bei den heute gegessenen Einzelzutaten gefunden."
        } else {
            verifiedSwaps.joinToString("\n") { "- Statt ${it.eatenName} → ${it.betterName} (${it.proof})" }
        }
        val prefLine = if (dietaryPreferences.isNotBlank()) {
            "\nAllergien & Vorlieben (STRIKT beachten): $dietaryPreferences"
        } else {
            ""
        }

        return """
Du bist ein streng faktenbasierter, ehrlicher deutscher Ernährungs-Auswerter in einer barrierefreien App.

TATSÄCHLICH HEUTE GEGESSENE MAHLZEITEN & ZUTATEN:
$mealLines

TAGES-GESAMTWERTE (IST / ZIEL):
- Optimal-Score: ${report.score} %
- Kalorien: ${totals.calories.roundToInt()} / ${targets.nutrients.calories.roundToInt()} kcal
- Ballaststoffe: ${OptimalCheckEngine.formatVal(totals.fiber)} / ${OptimalCheckEngine.formatVal(targets.nutrients.fiber)} g
- Eiweiß: ${OptimalCheckEngine.formatVal(totals.protein)} / ${OptimalCheckEngine.formatVal(targets.nutrients.protein)} g
- Fett: ${OptimalCheckEngine.formatVal(totals.fat)} / ${OptimalCheckEngine.formatVal(targets.nutrients.fat)} g (gesättigt: ${OptimalCheckEngine.formatVal(totals.saturatedFat)} / max ${OptimalCheckEngine.formatVal(targets.nutrients.saturatedFat)} g)
- Zucker: ${OptimalCheckEngine.formatVal(totals.sugar)} / max ${OptimalCheckEngine.formatVal(targets.nutrients.sugar)} g
- Salz: ${OptimalCheckEngine.formatVal(totals.salt)} / max ${OptimalCheckEngine.formatVal(targets.nutrients.salt)} g
- Wasser: $waterMl / ${targets.waterMl} ml$prefLine

GEPRÜFTE, NACHWEISLICH BESSERE ALTERNATIVEN AUS DER DATENBANK:
$swapsBlock

STRENGE REGELN (NIEMALS VERLETZEN!):
1. Erfinde NICHTS! Beziehe dich ausschließlich auf die oben genannten tatsächlich gegessenen Zutaten und echten Zahlen.
2. Kritisiere NIEMALS eine Zutat, die bereits gut/mager/ballaststoffreich ist (z. B. mageren Kochschinken nicht wegen Fett kritisieren, Vollkornbrot nicht wegen Ballaststoffen kritisieren!). Lobe stattdessen ausdrücklich, was heute schon richtig gut war.
3. Schlage eine Verbesserung NUR vor, wenn du vorher anhand der echten Zahlen geprüft hast, dass es wirklich etwas Besseres gibt (nutze vorrangig die geprüften Alternativen oben oder echte Nährstofflücken wie fehlende Ballaststoffe/Wasser).
4. Wenn heute alles schon top ist oder kaum etwas zu verbessern ist, sag das ehrlich!
5. ${if (simpleLanguage) "Schreibe in sehr einfacher, klarer Sprache, maximal 5 kurze Sätze, ohne Sternchen oder Emojis, gut vorlesbar." else "Schreibe klar, strukturiert und gut vorlesbar auf Deutsch (maximal 6 kurze Sätze, keine Markdown-Sternchen)."}
""".trimIndent()
    }

    fun buildMealEvaluationPrompt(
        mealType: MealType,
        meals: List<MealWithIngredients>,
        targets: DailyTargets,
        offlineEval: com.nutricheck.app.model.MealEvaluation,
        verifiedSwaps: List<VerifiedSwapFact>,
        simpleLanguage: Boolean,
        dietaryPreferences: String = ""
    ): String {
        val totals = meals.fold(NutrientProfile()) { acc, m -> acc + m.totalNutrients }
        val mealLines = meals.joinToString("\n") { m ->
            val ingDesc = m.ingredients.joinToString("; ") { ing ->
                val n = ing.totalNutrients()
                "${ing.name} (${ing.grams.roundToInt()} g: ${n.calories.roundToInt()} kcal, " +
                    "${OptimalCheckEngine.formatVal(n.fiber)} g Ballaststoffe, " +
                    "${OptimalCheckEngine.formatVal(n.protein)} g Eiweiß, " +
                    "${OptimalCheckEngine.formatVal(n.fat)} g Fett, " +
                    "${OptimalCheckEngine.formatVal(n.saturatedFat)} g ges. Fett, " +
                    "${OptimalCheckEngine.formatVal(n.sugar)} g Zucker, " +
                    "${OptimalCheckEngine.formatVal(n.salt)} g Salz)"
            }
            "- ${m.meal.title}: $ingDesc"
        }
        val swapsBlock = if (verifiedSwaps.isEmpty()) {
            "Keine eindeutig besseren Produkt-Tausche gefunden."
        } else {
            verifiedSwaps.joinToString("\n") { "- Statt ${it.eatenName} → ${it.betterName} (${it.proof})" }
        }
        val prefLine = if (dietaryPreferences.isNotBlank()) {
            "\nAllergien & Vorlieben (STRIKT beachten): $dietaryPreferences"
        } else {
            ""
        }

        return """
Du bist ein streng faktenbasierter, ehrlicher deutscher Ernährungs-Auswerter in einer barrierefreien App.
Bewerte AUSSCHLIESSLICH diese eine Mahlzeit: ${mealType.label}.

GEGESSENE ZUTATEN BEI ${mealType.label.uppercase()}:
$mealLines

SUMME DIESER MAHLZEIT (im Vergleich zum Tagesziel):
- Kalorien: ${totals.calories.roundToInt()} kcal (Tagesziel: ${targets.nutrients.calories.roundToInt()} kcal)
- Ballaststoffe: ${OptimalCheckEngine.formatVal(totals.fiber)} g (Tagesziel: ${OptimalCheckEngine.formatVal(targets.nutrients.fiber)} g)
- Eiweiß: ${OptimalCheckEngine.formatVal(totals.protein)} g (Tagesziel: ${OptimalCheckEngine.formatVal(targets.nutrients.protein)} g)
- Gesättigte Fette: ${OptimalCheckEngine.formatVal(totals.saturatedFat)} g (Tageslimit: ${OptimalCheckEngine.formatVal(targets.nutrients.saturatedFat)} g)
- Zucker: ${OptimalCheckEngine.formatVal(totals.sugar)} g (Tageslimit: ${OptimalCheckEngine.formatVal(targets.nutrients.sugar)} g)
- Salz: ${OptimalCheckEngine.formatVal(totals.salt)} g (Tageslimit: ${OptimalCheckEngine.formatVal(targets.nutrients.salt)} g)
- Vitamin C: ${OptimalCheckEngine.formatVal(totals.vitaminC)} mg · Eisen: ${OptimalCheckEngine.formatVal(totals.iron)} mg · Folat: ${OptimalCheckEngine.formatVal(totals.folate)} µg · Kalzium: ${OptimalCheckEngine.formatVal(totals.calcium)} mg$prefLine

OFFLINE-VORPRÜFUNG:
- Status: ${offlineEval.statusLabel}
- Gut: ${offlineEval.positives.joinToString(", ").ifBlank { "noch keine Highlights" }}
- Zu wenig / fehlt: ${offlineEval.missingOrLow.joinToString(", ").ifBlank { "nichts Auffälliges" }}
- Zu hoch: ${offlineEval.tooHigh.joinToString(", ").ifBlank { "nichts Auffälliges" }}

GEPRÜFTE BESSERE ALTERNATIVEN:
$swapsBlock

AUFGABE & STRENGE REGELN:
1. Erkläre kurz und ehrlich: Was war bei diesem ${mealType.label} gut? Was war zu wenig oder fehlt (z. B. Ballaststoffe, Eiweiß, Gemüse/Vitamine) oder zu hoch (Zucker, Salz, gesättigte Fette)?
2. SEHR WICHTIG – TIPPS MÜSSEN ZUM KONKRETEN ESSEN PASSEN: Gib 1 bis 2 konkrete, alltagstaugliche Tipps, die geschmacklich und praktisch GENAU zu den oben gegessenen Speisen und zu ${mealType.label} passen! Schlage NIEMALS unpassende Lebensmittel vor (z. B. KEINE Haferflocken oder Beeren zu warmem Mittagessen wie Nudeln/Suppe/Reis, KEINEN Fisch oder Linsen zu süßem Müsli/Joghurt).
3. Erfinde NICHTS und kritisiere niemals Zutaten, die bereits gut/mager/ballaststoffreich sind.
4. ${if (simpleLanguage) "Schreibe in sehr einfacher, klarer Sprache, maximal 4 kurze Sätze, ohne Sternchen oder Emojis, gut vorlesbar." else "Schreibe klar, freundlich und gut vorlesbar auf Deutsch (maximal 5 kurze Sätze, keine Markdown-Sternchen)."}
""".trimIndent()
    }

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
            val transcript = root.optString("transcript").trim().ifBlank { originalInput }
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
                    val matched = GeminiPhotoParser.matchCatalogItem(name, catalog)
                    if (matched != null) {
                        ingredients.add(
                            DraftIngredient(
                                name = matched.name,
                                grams = grams.coerceIn(5.0, 1500.0).roundToInt().toDouble(),
                                per100g = matched.per100gProfile(),
                                fromDatabase = true
                            )
                        )
                    } else if (obj.has("calPer100g")) {
                        val protein = obj.optDouble("proteinPer100g", 0.0).safeNonNeg().coerceAtMost(100.0)
                        val carbs = obj.optDouble("carbsPer100g", 0.0).safeNonNeg().coerceAtMost(100.0)
                        val fat = obj.optDouble("fatPer100g", 0.0).safeNonNeg().coerceAtMost(100.0)
                        val fiber = obj.optDouble("fiberPer100g", 0.0).safeNonNeg().coerceAtMost(60.0)
                        val sugar = obj.optDouble("sugarPer100g", 0.0).safeNonNeg().coerceAtMost(carbs)
                        val salt = obj.optDouble("saltPer100g", 0.0).safeNonNeg().coerceAtMost(15.0)
                        val rawKcal = obj.optDouble("calPer100g", Double.NaN)
                        val kcal = PlausibilityChecker.sanitizePer100gCalories(rawKcal, protein, carbs, fat, fiber)
                        ingredients.add(
                            DraftIngredient(
                                name = name,
                                grams = grams.coerceIn(5.0, 1500.0).roundToInt().toDouble(),
                                per100g = NutrientProfile(
                                    calories = kcal,
                                    protein = protein,
                                    carbs = carbs,
                                    fat = fat,
                                    saturatedFat = (fat * 0.3).coerceAtMost(fat),
                                    fiber = fiber,
                                    sugar = sugar,
                                    salt = salt
                                ),
                                fromDatabase = false
                            )
                        )
                    }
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
                rawText = transcript,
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
            val protein = root.optDouble("protein", 0.0).safeNonNeg().coerceAtMost(100.0)
            val carbs = root.optDouble("carbs", 0.0).safeNonNeg().coerceAtMost(100.0)
            val sugar = root.optDouble("sugar", 0.0).safeNonNeg().coerceAtMost(carbs)
            val fat = root.optDouble("fat", 0.0).safeNonNeg().coerceAtMost(100.0)
            val satFat = root.optDouble("saturatedFat", 0.0).safeNonNeg().coerceAtMost(fat)
            val fiber = root.optDouble("fiber", 0.0).safeNonNeg().coerceAtMost(60.0)
            val salt = root.optDouble("salt", 0.0).safeNonNeg().coerceAtMost(100.0)
            val sanitizedKcal = PlausibilityChecker.sanitizePer100gCalories(
                rawKcal = root.optDouble("calories", Double.NaN),
                protein = protein,
                carbs = carbs,
                fat = fat,
                fiber = fiber
            )
            val profile = NutrientProfile(
                calories = sanitizedKcal,
                protein = protein,
                carbs = carbs,
                sugar = sugar,
                fat = fat,
                saturatedFat = satFat,
                fiber = fiber,
                salt = salt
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
