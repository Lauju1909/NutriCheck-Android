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
    val grams: Double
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
  "confidenceNote": "1 kurzer Satz auf Deutsch, was sichtbar ist und was unsicher ist (z. B. Nudelsorte, Öl oder Soße).",
  "ingredients": [
    {"name": "Deutscher Zutatenname", "grams": 120, "uncertain": false}
  ],
  "followUpQuestions": [
    {
      "question": "Kurze einfache Rückfrage zu einer unsicheren Zutat?",
      "options": [
        {"label": "Option A", "catalogHint": "Vollkornnudeln", "grams": 150},
        {"label": "Option B", "catalogHint": "Weizennudeln", "grams": 150}
      ]
    }
  ]
}
Regeln:
1. Liste unter "ingredients" genau das auf, was du auf dem Foto erkennst ("uncertain": false für eindeutig sichtbare Zutaten).
2. Stelle unter "followUpQuestions" NUR dann Fragen (0 bis maximal 3), wenn es auf dem Foto wirklich mehrere realistische Möglichkeiten gibt (z. B. Weizen- vs. Vollkornnudeln, Gemüse- vs. Hühnerbrühe, Joghurt vs. Quark). Wenn alles eindeutig ist (z. B. ein einzelner Apfel), gib "followUpQuestions": [] zurück!
3. Gib in "options" AUSSCHLIESSLICH realistische Antworten an, die zu dem Foto auch wirklich sein können – niemals unpassende Gerichte oder Fantasie-Optionen.
"""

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
                    val matched = matchCatalogItem(name, catalog)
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
                        opts.add(AiFollowUpOption(label = label, catalogHint = hint, grams = grams.coerceIn(5.0, 1500.0)))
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
