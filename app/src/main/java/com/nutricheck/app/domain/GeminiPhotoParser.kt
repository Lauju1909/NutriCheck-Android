package com.nutricheck.app.domain

import com.nutricheck.app.data.local.FoodCatalogEntity
import com.nutricheck.app.model.DraftIngredient
import org.json.JSONObject
import kotlin.math.roundToInt

data class AiRecognizedIngredient(
    val name: String,
    val grams: Double,
    val uncertain: Boolean,
    val matchedCatalogItem: FoodCatalogEntity? = null
)

data class AiFollowUpOption(
    val label: String,
    val catalogHint: String,
    val grams: Double,
    val fallbackItem: FoodCatalogEntity? = null
)

data class AiFollowUpQuestion(
    val id: String,
    val question: String,
    val options: List<AiFollowUpOption>
)

data class StructuredGeminiPhotoResult(
    val dishName: String,
    val templateId: String?,
    val confidenceNote: String,
    val recognizedIngredients: List<AiRecognizedIngredient>,
    val followUpQuestions: List<AiFollowUpQuestion>
) {
    /**
     * Wandelt die sicher erkannten & in der lokalen Datenbank gefundenen Zutaten in
     * ehrliche DraftIngredients um (Nährwerte kommen IMMER aus der lokalen Datenbank).
     */
    fun toVerifiedDraftIngredients(): List<DraftIngredient> =
        recognizedIngredients.mapNotNull { rec ->
            val item = rec.matchedCatalogItem ?: return@mapNotNull null
            DraftIngredient(
                name = item.name,
                grams = rec.grams.coerceIn(5.0, 1500.0).roundToInt().toDouble(),
                per100g = item.per100gProfile(),
                fromDatabase = true
            )
        }
}

/**
 * Parst strukturierte JSON-Antworten aus dem optionalen kostenlosen Gemini Free-Tier-Modus
 * und ordnet alle Zutaten strikt der lokalen Offline-Datenbank zu.
 */
object GeminiPhotoParser {

    const val STRUCTURED_PROMPT: String = """
Analysiere das Essensfoto für eine barrierefreie Ernährungs-App auf Deutsch.
Antworte AUSSCHLIESSLICH mit gültigem JSON in genau diesem Format (ohne Markdown):
{
  "dishName": "Kurzer deutscher Gerichtsname",
  "templateId": "eine von: noodle_soup, stew, cream_soup, pasta_dish, pan_fry, casserole, pizza_flammkuchen, wrap_doener, bread_meal, porridge_smoothie, muesli_bowl, salad_bowl, warm_plate, snacks",
  "confidenceNote": "1 kurzer Satz auf Deutsch, was genau auf dem Foto zu sehen ist und was ggf. unklar ist.",
  "ingredients": [
    {
      "name": "Deutscher Zutatenname",
      "grams": 120,
      "uncertain": false,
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
      "question": "Kurze einfache Rückfrage zu einer unsicheren Zutat?",
      "options": [
        {"label": "Vollkornnudeln", "catalogHint": "Vollkornnudeln (gekocht)", "grams": 150, "calPer100g": 128, "proteinPer100g": 5.3, "carbsPer100g": 23.0, "fatPer100g": 1.1, "fiberPer100g": 4.8, "sugarPer100g": 0.8, "saltPer100g": 0.1},
        {"label": "Weizennudeln", "catalogHint": "Weizennudeln (gekocht)", "grams": 150, "calPer100g": 138, "proteinPer100g": 4.5, "carbsPer100g": 27.0, "fatPer100g": 0.9, "fiberPer100g": 1.4, "sugarPer100g": 0.6, "saltPer100g": 0.1}
      ]
    }
  ]
}
Regeln:
1. Nutze bei Markenprodukten, Fertiggerichten oder unklaren Nährwerten zuerst die Websuche, um echte Produkte, reale Varianten und genaue Nährwerte pro 100 g zu prüfen, BEVOR du Rückfragen stellst!
2. JEDE einzelne Zutat oder Speise, die du in "confidenceNote" erwähnst oder auf dem Foto siehst, MUSS auch als eigener Eintrag in "ingredients" stehen – nichts weglassen!
3. Gib für jede Zutat realistische Nährwerte pro 100 g an (besonders Ballaststoffe fiberPer100g).
4. Stelle unter "followUpQuestions" NUR dann Fragen (0 bis maximal 3), wenn es auf dem Foto wirklich mehrere realistische Möglichkeiten gibt ODER wenn für genaue Kalorien, Fett, Eiweiß, Salz oder Ballaststoffe eine wichtige versteckte Info fehlt (z. B. selber gemacht vs. gekauft/Fertigprodukt, Bratöl/Butter, Soße, Vollkorn vs. hell, Käsemenge). Wenn alles eindeutig ist, gib "followUpQuestions": [] zurück.
5. SEHR WICHTIG – OHNE NACHSCHAUEN BEANTWORTBAR: Jede Frage und jede Antwort-Option MUSS der Nutzer sofort aus dem Kopf beantworten können, OHNE auf eine Packung oder Nährwerttabelle schauen zu müssen! Frage NIEMALS nach exakten Prozentzahlen (z. B. kein „1,5 % oder 3,5 %?“), NIEMALS nach genauen Grammzahlen und NIEMALS nach Markennamen. Nutze einfache Alltagswörter wie „Mager / leicht“, „Normal“, „Cremig / reichhaltig“, „Selber gemacht“, „Gekauft / fertig“, „Vollkorn / dunkel“, „Hell / normal“.
6. Beachte auch, ob etwas selber gemacht wirkt oder gekauft/Fertigprodukt/Restaurant ist, und berücksichtige das bei Salz, Fett und Zucker.
7. Gib in "options" AUSSCHLIESSLICH realistische Antworten an, die zu dem Foto auch wirklich sein können.
"""

    fun buildRefinementPrompt(previousDish: String, previousIngredientsSummary: String, userCorrection: String): String = """
Der Nutzer korrigiert deine vorherige Foto-Analyse in einer ehrlichen Ernährungs-App.
Vorher erkanntes Gericht: $previousDish
Vorherige Zutaten: $previousIngredientsSummary
Korrektur des Nutzers (per Sprache oder Text): "$userCorrection"

Aufgabe:
Gleiche die Korrektur des Nutzers SORGFÄLTIG noch einmal direkt mit dem Foto ab!
- Übernimm berechtigte Korrekturen (z. B. Vollkorn statt Weizen, korrigierte Mengen, vergessene Zutaten wie Öl/Soße/Belag, falsch erkannte Speisen).
- Wenn etwas offensichtlich nicht zum Foto passt, erwähne es freundlich in "confidenceNote" und stelle ggf. eine kurze Rückfrage.
- Antworte AUSSCHLIESSLICH mit gültigem JSON im exakt gleichen Format wie bei der Erst-Analyse:
$STRUCTURED_PROMPT
""".trimIndent()

    fun parseStructuredResponse(
        rawText: String,
        catalog: List<FoodCatalogEntity>
    ): StructuredGeminiPhotoResult? {
        val cleaned = extractJsonObject(rawText) ?: return null
        return runCatching {
            val root = JSONObject(cleaned)
            val dishName = root.optString("dishName").trim().ifBlank { "Erkanntes Gericht" }
            val templateId = root.optString("templateId").trim().ifBlank { null }
            val confidenceNote = root.optString("confidenceNote").trim()
                .ifBlank { "Bitte prüfe die erkannten Zutaten und beantworte die kurzen Rückfragen." }

            val ingredients = mutableListOf<AiRecognizedIngredient>()
            val ingArr = root.optJSONArray("ingredients")
            if (ingArr != null) {
                for (i in 0 until ingArr.length()) {
                    val obj = ingArr.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    if (name.isBlank()) continue
                    val grams = obj.optDouble("grams", 100.0).takeIf { !it.isNaN() && it > 0 } ?: 100.0
                    val uncertain = obj.optBoolean("uncertain", false)
                    val matched = matchCatalogItem(name, catalog) ?: buildFallbackCatalogItem(name, grams, obj)
                    ingredients.add(
                        AiRecognizedIngredient(
                            name = name,
                            grams = grams.coerceIn(5.0, 1500.0),
                            uncertain = uncertain,
                            matchedCatalogItem = matched
                        )
                    )
                }
            }

            val questions = mutableListOf<AiFollowUpQuestion>()
            val qArr = root.optJSONArray("followUpQuestions")
            if (qArr != null) {
                for (i in 0 until qArr.length()) {
                    val qObj = qArr.optJSONObject(i) ?: continue
                    val question = qObj.optString("question").trim()
                    if (question.isBlank()) continue
                    val optArr = qObj.optJSONArray("options") ?: continue
                    val opts = mutableListOf<AiFollowUpOption>()
                    for (j in 0 until optArr.length()) {
                        val oObj = optArr.optJSONObject(j) ?: continue
                        val label = oObj.optString("label").trim()
                        if (label.isBlank()) continue
                        val hint = oObj.optString("catalogHint").trim().ifBlank { label }
                        val grams = oObj.optDouble("grams", 100.0).takeIf { !it.isNaN() && it > 0 } ?: 100.0
                        val isNone = label.lowercase().startsWith("ohne ") || label.lowercase() == "nichts"
                        val fallbackItem = if (isNone) null else (matchCatalogItem(hint, catalog) ?: buildFallbackCatalogItem(label, grams, oObj))
                        opts.add(
                            AiFollowUpOption(
                                label = label,
                                catalogHint = hint,
                                grams = grams.coerceIn(5.0, 1500.0),
                                fallbackItem = fallbackItem
                            )
                        )
                    }
                    if (opts.isNotEmpty()) {
                        questions.add(AiFollowUpQuestion(id = "ai_q_$i", question = question, options = opts))
                    }
                }
            }

            StructuredGeminiPhotoResult(
                dishName = dishName,
                templateId = templateId,
                confidenceNote = confidenceNote,
                recognizedIngredients = ingredients,
                followUpQuestions = questions
            )
        }.getOrNull()
    }

    fun matchCatalogItem(query: String, catalog: List<FoodCatalogEntity>): FoodCatalogEntity? {
        val q = query.trim().lowercase()
        if (q.isBlank() || catalog.isEmpty()) return null

        // 1. Exakter Treffer
        catalog.firstOrNull { it.name.lowercase() == q }?.let { return it }
        // 2. Direkter Teilstring-Treffer
        catalog.firstOrNull { it.name.lowercase().contains(q) || q.contains(it.name.lowercase().substringBefore(" (")) }
            ?.let { return it }
        // 3. Wort-Überschneidung
        val qTokens = q.split(Regex("[^a-zäöüß0-9]+")).filter { it.length >= 3 }
        if (qTokens.isEmpty()) return null
        return catalog
            .map { item ->
                val lower = item.name.lowercase()
                val hits = qTokens.count { tok -> lower.contains(tok) }
                item to hits
            }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
            ?.first
    }

    private fun buildFallbackCatalogItem(name: String, defaultGrams: Double, obj: JSONObject): FoodCatalogEntity {
        val protein = obj.optDouble("proteinPer100g", 4.0).takeIf { !it.isNaN() && it >= 0 } ?: 4.0
        val carbs = obj.optDouble("carbsPer100g", 12.0).takeIf { !it.isNaN() && it >= 0 } ?: 12.0
        val fat = obj.optDouble("fatPer100g", 3.5).takeIf { !it.isNaN() && it >= 0 } ?: 3.5
        val fiber = obj.optDouble("fiberPer100g", 2.0).takeIf { !it.isNaN() && it >= 0 }?.coerceAtMost(45.0) ?: 2.0
        val sugar = obj.optDouble("sugarPer100g", 2.0).takeIf { !it.isNaN() && it >= 0 }?.coerceAtMost(carbs) ?: 2.0
        val salt = obj.optDouble("saltPer100g", 0.4).takeIf { !it.isNaN() && it >= 0 }?.coerceAtMost(15.0) ?: 0.4
        val computedKcal = (protein * 4.0) + (carbs * 4.0) + (fat * 9.0) + (fiber * 2.0)
        val rawKcal = obj.optDouble("calPer100g", computedKcal).takeIf { !it.isNaN() && it > 0 } ?: computedKcal
        return FoodCatalogEntity(
            name = name,
            category = "Foto-KI-Erkennung",
            defaultPortionGrams = defaultGrams.coerceIn(5.0, 1500.0),
            calPer100g = rawKcal.coerceIn(0.0, 900.0),
            proteinPer100g = protein.coerceAtMost(100.0),
            carbsPer100g = carbs.coerceAtMost(100.0),
            fatPer100g = fat.coerceAtMost(100.0),
            satFatPer100g = (fat * 0.3).coerceAtMost(fat),
            fiberPer100g = fiber,
            sugarPer100g = sugar,
            saltPer100g = salt
        )
    }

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
