package com.nutricheck.app

import com.nutricheck.app.data.FoodCatalogSeed
import com.nutricheck.app.data.remote.OpenFoodFactsClient
import com.nutricheck.app.domain.DishQuestionTemplates
import com.nutricheck.app.domain.FoodLabelMapper
import com.nutricheck.app.domain.GeminiPhotoParser
import com.nutricheck.app.domain.PlausibilityChecker
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodCatalogAndTemplatesTest {

    @Test
    fun catalogHasAtLeast220UniqueGermanFoodsWithFolate() {
        val items = FoodCatalogSeed.items
        assertTrue("Datenbank muss mindestens 220 Einträge haben (aktuell ${items.size})", items.size >= 220)

        val uniqueNames = items.map { it.name }.toSet()
        assertEquals("Alle Lebensmittelnamen im Katalog müssen eindeutig sein", items.size, uniqueNames.size)

        val withFolate = items.count { it.folatePer100g > 0.0 }
        assertTrue("Die meisten Lebensmittel müssen realistische Folat-Werte besitzen ($withFolate)", withFolate >= 150)
    }

    @Test
    fun everyCatalogItemPassesPlausibilityCheck() {
        val invalidItems = FoodCatalogSeed.items.mapNotNull { item ->
            val res = PlausibilityChecker.validateCustomFoodPer100g(item.per100gProfile())
            if (!res.isValid) "${item.name}: ${res.blockingErrors.joinToString("; ")}" else null
        }
        assertTrue(
            "Alle Seed-Lebensmittel müssen realistisch & plausibel sein. Fehler:\n${invalidItems.joinToString("\n")}",
            invalidItems.isEmpty()
        )
    }

    @Test
    fun everyDishTemplateOptionMatchesExactCatalogEntry() {
        val templates = DishQuestionTemplates.allTemplates
        assertTrue("Es müssen mindestens 12 Alltagsgerichte vorhanden sein", templates.size >= 12)

        val catalogNames = FoodCatalogSeed.items.map { it.name }.toSet()
        val missing = mutableListOf<String>()
        for (tpl in templates) {
            for (step in tpl.steps) {
                for (opt in step.options) {
                    if (opt.catalogName !in catalogNames) {
                        missing.add("${tpl.id}/${step.id}: '${opt.catalogName}'")
                    }
                }
            }
        }
        assertTrue("Fehlende Katalog-Referenzen in Templates:\n${missing.joinToString("\n")}", missing.isEmpty())
    }

    @Test
    fun foodLabelMapperTranslatesEnglishLabelsAndRanksTemplates() {
        val pizzaHints = FoodLabelMapper.mapLabels(
            listOf("Tableware", "Plate", "Pizza", "Cheese", "Tomato"),
            FoodCatalogSeed.items
        )
        assertTrue(pizzaHints.germanLabels.contains("Pizza"))
        assertFalse("Generische Begriffe wie Tableware dürfen nicht erscheinen", pizzaHints.germanLabels.any { it.equals("Tableware", true) })
        assertEquals("pizza_flammkuchen", pizzaHints.suggestedTemplates.first().id)
        assertTrue(pizzaHints.suggestedCatalogItems.isNotEmpty())

        val soupHints = FoodLabelMapper.mapLabels(
            listOf("Food", "Bowl", "Noodle soup", "Carrot"),
            FoodCatalogSeed.items
        )
        assertEquals("noodle_soup", soupHints.suggestedTemplates.first().id)
        assertTrue(soupHints.germanLabels.contains("Nudelsuppe"))

        val kebabHints = FoodLabelMapper.mapLabels(
            listOf("Kebab", "Flatbread", "Salad"),
            FoodCatalogSeed.items
        )
        assertEquals("wrap_doener", kebabHints.suggestedTemplates.first().id)
    }

    @Test
    fun geminiPhotoParserParsesStructuredJsonAndMatchesLocalDatabase() {
        val sampleJson = """
            ```json
            {
              "dishName": "Gemüsenudelsuppe",
              "templateId": "noodle_soup",
              "confidenceNote": "Karotten und Brühe sichtbar, Nudelsorte ist unsicher.",
              "ingredients": [
                {"name": "Karotten / Möhren", "grams": 70, "uncertain": false},
                {"name": "Klare Gemüsebrühe", "grams": 300, "uncertain": false},
                {"name": "Suppennudeln", "grams": 90, "uncertain": true}
              ],
              "followUpQuestions": [
                {
                  "question": "Welche Nudelsorte wurde verwendet?",
                  "options": [
                    {"label": "Vollkornnudeln", "catalogHint": "Vollkornnudeln (gekocht)", "grams": 90},
                    {"label": "Weiße Suppennudeln", "catalogHint": "Suppennudeln (Weizen, gekocht)", "grams": 90}
                  ]
                }
              ]
            }
            ```
        """.trimIndent()

        val parsed = GeminiPhotoParser.parseStructuredResponse(sampleJson, FoodCatalogSeed.items)
        assertNotNull(parsed)
        assertEquals("Gemüsenudelsuppe", parsed!!.dishName)
        assertEquals("noodle_soup", parsed.templateId)
        assertEquals(3, parsed.recognizedIngredients.size)
        assertTrue(parsed.recognizedIngredients.all { it.matchedCatalogItem != null })
        assertEquals(1, parsed.followUpQuestions.size)
        assertEquals(2, parsed.followUpQuestions.first().options.size)

        val drafts = parsed.toVerifiedDraftIngredients()
        assertEquals(3, drafts.size)
        assertTrue(drafts.all { it.fromDatabase })

        assertNull(GeminiPhotoParser.parseStructuredResponse("kein json", FoodCatalogSeed.items))
    }

    @Test
    fun openFoodFactsParserDetectsMissingFiberAndReadsFolate() {
        val client = OpenFoodFactsClient()

        val missingFiberJson = JSONObject(
            """
            {
              "product_name_de": "Vollkorn-Knuspermüsli",
              "brands": "BioHof",
              "nutriments": {
                "energy-kcal_100g": 380,
                "proteins_100g": 11.0,
                "carbohydrates_100g": 62.0,
                "fat_100g": 8.0,
                "saturated-fat_100g": 1.5,
                "sugars_100g": 9.0,
                "salt_100g": 0.2,
                "vitamin-b9_100g": 0.00005
              }
            }
            """.trimIndent()
        )
        val parsedMissing = client.parseProductJson(missingFiberJson, "4001234567890")
        assertNotNull(parsedMissing)
        assertFalse("Fehlende Ballaststoffe müssen erkannt werden", parsedMissing!!.fiberKnown)
        assertEquals(50.0, parsedMissing.folatePer100g, 0.5)

        val withFiberJson = JSONObject(
            """
            {
              "product_name_de": "Haferflocken Fein",
              "brands": "Mühle",
              "nutriments": {
                "energy-kcal_100g": 370,
                "proteins_100g": 13.5,
                "carbohydrates_100g": 59.0,
                "fat_100g": 7.0,
                "fiber_100g": 10.0,
                "sugars_100g": 1.0,
                "salt_100g": 0.02
              }
            }
            """.trimIndent()
        )
        val parsedComplete = client.parseProductJson(withFiberJson, "4001234567891")
        assertNotNull(parsedComplete)
        assertTrue("Vorhandene Ballaststoffe müssen als fiberKnown=true erkannt werden", parsedComplete!!.fiberKnown)
        assertEquals(10.0, parsedComplete.fiberPer100g, 0.01)
    }
}
