package com.nutricheck.app

import com.nutricheck.app.data.FoodCatalogSeed
import com.nutricheck.app.domain.NaturalLanguageMealParser
import com.nutricheck.app.model.MealType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NaturalLanguageMealParserTest {

    @Test
    fun noodleSoupInSimpleGermanRecognizesCarrotsAndAsksNoodleTypeAndBroth() {
        val parsed = NaturalLanguageMealParser.parse(
            "Ich habe einen Teller Nudelsuppe mit Karotten gegessen",
            FoodCatalogSeed.items
        )

        assertTrue(parsed.recognizedIngredients.any { it.name == "Karotten / Möhren" })
        assertTrue("Muss nach Nudelsorte fragen", parsed.followUpQuestions.any { it.id == "q_soup_noodles" })
        assertTrue("Muss nach Brühe fragen", parsed.followUpQuestions.any { it.id == "q_soup_broth" })

        val noodleQ = parsed.followUpQuestions.first { it.id == "q_soup_noodles" }
        val brothQ = parsed.followUpQuestions.first { it.id == "q_soup_broth" }
        val wholeGrainOpt = noodleQ.options.first { it.label.contains("Vollkorn") }
        val veggieBrothOpt = brothQ.options.first { it.label.contains("Gemüsebrühe") }

        val finalIngredients = NaturalLanguageMealParser.combineWithAnswers(
            parsed = parsed,
            selectedIngredientNames = parsed.recognizedIngredients.map { it.name }.toSet(),
            answers = mapOf(
                noodleQ.id to listOf(wholeGrainOpt),
                brothQ.id to listOf(veggieBrothOpt)
            ),
            catalog = FoodCatalogSeed.items
        )

        assertEquals(3, finalIngredients.size)
        assertTrue(finalIngredients.all { it.fromDatabase })
        assertTrue(finalIngredients.any { it.name == "Vollkornnudeln (gekocht)" })
        assertTrue(finalIngredients.any { it.name == "Klare Gemüsebrühe" })
    }

    @Test
    fun breakfastBreadWithCheeseDetectsMealTypeSlicesAndAsksBreadType() {
        val parsed = NaturalLanguageMealParser.parse(
            "Zum Frühstück 2 Scheiben Brot mit Käse",
            FoodCatalogSeed.items
        )

        assertEquals(MealType.BREAKFAST, parsed.detectedMealType)
        assertTrue(parsed.recognizedIngredients.any { it.name == "Gouda / Schnittkäse" })

        val breadQ = parsed.followUpQuestions.firstOrNull { it.id == "q_bread_type" }
        assertTrue("Bei unklarem 'Brot' muss nach Brotsorte gefragt werden", breadQ != null)
        val wholeBread = breadQ!!.options.first { it.label.contains("Vollkornbrot") }
        assertEquals("2 Scheiben Brot müssen ca. 100 g ergeben", 100.0, wholeBread.grams, 0.5)
    }

    @Test
    fun specificInputWithNegationProducesNoUnnecessaryQuestions() {
        val parsed = NaturalLanguageMealParser.parse(
            "Zum Abendbrot 2 Scheiben Vollkornbrot mit Käse ohne Butter",
            FoodCatalogSeed.items
        )

        assertEquals(MealType.DINNER, parsed.detectedMealType)
        val bread = parsed.recognizedIngredients.firstOrNull { it.name == "Vollkornbrot (Roggen)" }
        assertTrue(bread != null && bread.grams == 100.0)
        assertTrue(parsed.recognizedIngredients.any { it.name == "Gouda / Schnittkäse" })
        assertFalse("Verneinte Butter darf nicht hinzugefügt werden", parsed.recognizedIngredients.any { it.name == "Butter" })
        assertFalse("Brotsorte ist eindeutig, keine Brotfrage nötig", parsed.followUpQuestions.any { it.id == "q_bread_type" })
        assertFalse("Butter wurde verneint, keine Aufstrich-Frage nötig", parsed.followUpQuestions.any { it.id == "q_bread_spread" })
    }

    @Test
    fun exactGramsMillilitersAndSpoonsAreParsedAccurately() {
        val parsed = NaturalLanguageMealParser.parse(
            "250 ml Hafermilch mit 60 g Haferflocken, 1 EL Leinsamen und eine Banane",
            FoodCatalogSeed.items
        )

        val oatDrink = parsed.recognizedIngredients.firstOrNull { it.name.contains("Haferdrink") }
        val oats = parsed.recognizedIngredients.firstOrNull { it.name.contains("Haferflocken") }
        val flax = parsed.recognizedIngredients.firstOrNull { it.name.contains("Leinsamen") }
        val banana = parsed.recognizedIngredients.firstOrNull { it.name == "Banane" }

        assertEquals(250.0, oatDrink?.grams ?: 0.0, 0.5)
        assertEquals(60.0, oats?.grams ?: 0.0, 0.5)
        assertEquals(10.0, flax?.grams ?: 0.0, 0.5)
        assertEquals(120.0, banana?.grams ?: 0.0, 0.5)
        assertTrue("Alle Zutaten sind eindeutig – keine Pflichtfrage offen", parsed.followUpQuestions.none { it.required })
    }

    @Test
    fun ambiguousPastaRiceSaladPizzaAndDoenerTriggerTargetedQuestions() {
        val pasta = NaturalLanguageMealParser.parse("Mittags Nudeln mit Soße", FoodCatalogSeed.items)
        assertEquals(MealType.LUNCH, pasta.detectedMealType)
        assertTrue(pasta.followUpQuestions.any { it.id == "q_pasta_type" })
        assertTrue(pasta.followUpQuestions.any { it.id == "q_pasta_sauce" })

        val rice = NaturalLanguageMealParser.parse("Reis mit Hähnchen", FoodCatalogSeed.items)
        assertTrue(rice.recognizedIngredients.any { it.name == "Hähnchenbrust (gegart)" })
        assertTrue(rice.followUpQuestions.any { it.id == "q_rice_type" })

        val salad = NaturalLanguageMealParser.parse("Großer Salat mit Tomaten und Gurke", FoodCatalogSeed.items)
        assertTrue(salad.followUpQuestions.any { it.id == "q_salad_dressing" })

        val saladNoDressing = NaturalLanguageMealParser.parse("Salat mit Tomaten ohne Dressing", FoodCatalogSeed.items)
        assertFalse(saladNoDressing.followUpQuestions.any { it.id == "q_salad_dressing" })

        val doener = NaturalLanguageMealParser.parse("Ein Döner", FoodCatalogSeed.items)
        assertTrue(doener.followUpQuestions.any { it.id == "q_wrap_fill" })

        // Alle Katalog-Verweise in allen Rückfragen müssen im FoodCatalogSeed existieren!
        val validNames = FoodCatalogSeed.items.map { it.name }.toSet()
        listOf(pasta, rice, salad, doener).flatMap { it.followUpQuestions }.flatMap { it.options }
            .mapNotNull { it.catalogName }
            .forEach { name ->
                assertTrue("Unbekannter Katalogname in Rückfrage: $name", name in validNames)
            }
    }
}
