package com.nutricheck.app

import com.nutricheck.app.data.FoodCatalogSeed
import com.nutricheck.app.data.local.MealEntryEntity
import com.nutricheck.app.data.local.MealIngredientEntity
import com.nutricheck.app.data.local.MealWithIngredients
import com.nutricheck.app.data.local.RecipeEntity
import com.nutricheck.app.data.local.RecipeIngredientEntity
import com.nutricheck.app.data.local.RecipeWithIngredients
import com.nutricheck.app.domain.PlausibilityChecker
import com.nutricheck.app.model.DraftIngredient
import com.nutricheck.app.model.MealSource
import com.nutricheck.app.model.MealType
import com.nutricheck.app.model.NutrientProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeAndPlausibilityTest {

    @Test
    fun recipePortionScalingCalculatesExactHalfSingleAndDoubleServings() {
        val noodles = FoodCatalogSeed.items.first { it.name == "Vollkornnudeln (gekocht)" }
        val carrots = FoodCatalogSeed.items.first { it.name == "Karotten / Möhren" }
        val broth = FoodCatalogSeed.items.first { it.name == "Klare Gemüsebrühe" }

        // Topf Gemüsenudelsuppe für 4 Portionen
        val recipe = RecipeWithIngredients(
            recipe = RecipeEntity(id = 1, name = "Meine Gemüsenudelsuppe", servings = 4),
            ingredients = listOf(
                RecipeIngredientEntity(
                    recipeId = 1, name = noodles.name, grams = 400.0, fromDatabase = true,
                    calPer100g = noodles.calPer100g, proteinPer100g = noodles.proteinPer100g,
                    carbsPer100g = noodles.carbsPer100g, fatPer100g = noodles.fatPer100g,
                    satFatPer100g = noodles.satFatPer100g, fiberPer100g = noodles.fiberPer100g,
                    sugarPer100g = noodles.sugarPer100g, saltPer100g = noodles.saltPer100g
                ),
                RecipeIngredientEntity(
                    recipeId = 1, name = carrots.name, grams = 240.0, fromDatabase = true,
                    calPer100g = carrots.calPer100g, proteinPer100g = carrots.proteinPer100g,
                    carbsPer100g = carrots.carbsPer100g, fatPer100g = carrots.fatPer100g,
                    satFatPer100g = carrots.satFatPer100g, fiberPer100g = carrots.fiberPer100g,
                    sugarPer100g = carrots.sugarPer100g, saltPer100g = carrots.saltPer100g
                ),
                RecipeIngredientEntity(
                    recipeId = 1, name = broth.name, grams = 1200.0, fromDatabase = true,
                    calPer100g = broth.calPer100g, proteinPer100g = broth.proteinPer100g,
                    carbsPer100g = broth.carbsPer100g, fatPer100g = broth.fatPer100g,
                    satFatPer100g = broth.satFatPer100g, fiberPer100g = broth.fiberPer100g,
                    sugarPer100g = broth.sugarPer100g, saltPer100g = broth.saltPer100g
                )
            )
        )

        val onePortion = recipe.toDraftIngredients(1.0)
        assertEquals(100.0, onePortion[0].grams, 0.1)
        assertEquals(60.0, onePortion[1].grams, 0.1)
        assertEquals(300.0, onePortion[2].grams, 0.1)

        val halfPortion = recipe.toDraftIngredients(0.5)
        assertEquals(50.0, halfPortion[0].grams, 0.1)
        assertEquals(30.0, halfPortion[1].grams, 0.1)

        val doublePortion = recipe.toDraftIngredients(2.0)
        assertEquals(200.0, doublePortion[0].grams, 0.1)

        val singleKcal = onePortion.sumOf { it.totalNutrients.calories }
        assertEquals(recipe.perServingNutrients.calories, singleKcal, 0.5)
    }

    @Test
    fun plausibilityCheckerWarnsOnUnrealisticSingleIngredientPortions() {
        val flax = FoodCatalogSeed.items.first { it.name.contains("Leinsamen") }
        val oil = FoodCatalogSeed.items.first { it.name == "Olivenöl" }

        val flaxWarnings = PlausibilityChecker.checkIngredientPortion(flax.name, 95.0, flax.per100gProfile())
        assertTrue("Über 80 g Leinsamen muss warnen", flaxWarnings.isNotEmpty())

        val normalFlax = PlausibilityChecker.checkIngredientPortion(flax.name, 15.0, flax.per100gProfile())
        assertTrue("15 g Leinsamen ist normal", normalFlax.isEmpty())

        val oilWarnings = PlausibilityChecker.checkIngredientPortion(oil.name, 120.0, oil.per100gProfile())
        assertTrue("Über 100 g Öl in einer Portion muss warnen", oilWarnings.isNotEmpty())

        val normalOil = PlausibilityChecker.checkIngredientPortion(oil.name, 15.0, oil.per100gProfile())
        assertTrue("15 g Olivenöl ist normal", normalOil.isEmpty())
    }

    @Test
    fun plausibilityCheckerDetectsDuplicateIngredientsAndDuplicateMeals() {
        val oats = FoodCatalogSeed.items.first { it.name.contains("Haferflocken") }
        val dupDraft = listOf(
            DraftIngredient(name = oats.name, grams = 60.0, per100g = oats.per100gProfile()),
            DraftIngredient(name = oats.name, grams = 60.0, per100g = oats.per100gProfile())
        )
        val ingWarnings = PlausibilityChecker.checkDraftIngredients(dupDraft)
        assertTrue("Doppelte Zutat muss erkannt werden", ingWarnings.any { it.contains("Doppelte Zutat") })

        val existingMeal = MealWithIngredients(
            meal = MealEntryEntity(id = 10, date = "2026-11-27", mealType = MealType.BREAKFAST.name, title = "Haferbrei"),
            ingredients = listOf(
                MealIngredientEntity(
                    mealId = 10, name = oats.name, grams = 60.0, fromDatabase = true,
                    calPer100g = oats.calPer100g, proteinPer100g = oats.proteinPer100g,
                    carbsPer100g = oats.carbsPer100g, fatPer100g = oats.fatPer100g,
                    satFatPer100g = oats.satFatPer100g, fiberPer100g = oats.fiberPer100g,
                    sugarPer100g = oats.sugarPer100g, saltPer100g = oats.saltPer100g,
                    vitCPer100g = 0.0, vitDPer100g = 0.0, vitB12Per100g = 0.0, folatePer100g = oats.folatePer100g,
                    ironPer100g = oats.ironPer100g, calciumPer100g = oats.calciumPer100g,
                    magnesiumPer100g = oats.magnesiumPer100g, potassiumPer100g = oats.potassiumPer100g
                )
            )
        )
        val dupMealWarn = PlausibilityChecker.checkDuplicateMeal(
            existingMealId = 0L,
            newTitle = "Haferbrei",
            newMealType = MealType.BREAKFAST,
            newCalories = 223.0,
            existingMealsSameDay = listOf(existingMeal)
        )
        assertNotNull("Doppelte Mahlzeit am selben Tag muss erkannt werden", dupMealWarn)

        val sameMealEdit = PlausibilityChecker.checkDuplicateMeal(
            existingMealId = 10L,
            newTitle = "Haferbrei",
            newMealType = MealType.BREAKFAST,
            newCalories = 223.0,
            existingMealsSameDay = listOf(existingMeal)
        )
        assertNull("Das Bearbeiten derselben Mahlzeit darf kein Doppeleintrag sein", sameMealEdit)
    }

    @Test
    fun honestyMetricsSeparatesVerifiedAndCustomOrWarnedMeals() {
        val exactBarcode = MealWithIngredients(
            meal = MealEntryEntity(id = 1, date = "2026-11-27", title = "Skyr", source = MealSource.BARCODE.name),
            ingredients = listOf(
                MealIngredientEntity(
                    mealId = 1, name = "Skyr", grams = 150.0, fromDatabase = true,
                    calPer100g = 64.0, proteinPer100g = 11.0, carbsPer100g = 4.0, fatPer100g = 0.2,
                    satFatPer100g = 0.1, fiberPer100g = 0.0, sugarPer100g = 4.0, saltPer100g = 0.1,
                    vitCPer100g = 0.0, vitDPer100g = 0.0, vitB12Per100g = 0.6, folatePer100g = 15.0,
                    ironPer100g = 0.0, calciumPer100g = 115.0, magnesiumPer100g = 11.0, potassiumPer100g = 140.0
                )
            )
        )
        val customManual = MealWithIngredients(
            meal = MealEntryEntity(
                id = 2,
                date = "2026-11-27",
                title = "Eigener Mix",
                source = MealSource.MANUAL.name,
                integrityNote = "Name geändert"
            ),
            ingredients = listOf(
                MealIngredientEntity(
                    mealId = 2, name = "Eigenes Brot", grams = 80.0, fromDatabase = false,
                    calPer100g = 230.0, proteinPer100g = 8.0, carbsPer100g = 42.0, fatPer100g = 2.0,
                    satFatPer100g = 0.4, fiberPer100g = 6.0, sugarPer100g = 2.0, saltPer100g = 1.1,
                    vitCPer100g = 0.0, vitDPer100g = 0.0, vitB12Per100g = 0.0, folatePer100g = 0.0,
                    ironPer100g = 0.0, calciumPer100g = 0.0, magnesiumPer100g = 0.0, potassiumPer100g = 0.0
                )
            )
        )

        val honesty = PlausibilityChecker.evaluateHonestyMetrics(listOf(exactBarcode, customManual))
        assertEquals(2, honesty.totalMeals)
        assertEquals(1, honesty.exactDatabaseOrBarcodeMeals)
        assertEquals(1, honesty.barcodeMeals)
        assertEquals(1, honesty.customOrEditedMeals)
        assertEquals(50, honesty.exactPercent)
        assertTrue(honesty.summaryText.contains("50 %"))
    }

    @Test
    fun plausibilityCheckerBlocksZeroKcalHighFiberAndExtremeMicronutrientsAndSplitSeeds() {
        // 1. 0 kcal + hohe Ballaststoffe blockieren
        val zeroKcalHighFiber = PlausibilityChecker.validateCustomFoodPer100g(
            NutrientProfile(calories = 0.0, fiber = 25.0)
        )
        assertTrue("0 kcal bei 25 g Ballaststoffen muss blockiert werden", !zeroKcalHighFiber.isValid)

        // 2. Unrealistische Mikronährstoffe blockieren
        val fakeMicros = PlausibilityChecker.validateCustomFoodPer100g(
            NutrientProfile(calories = 100.0, carbs = 20.0, protein = 5.0, vitaminC = 5000.0)
        )
        assertTrue("5000 mg Vitamin C pro 100 g muss blockiert werden", !fakeMicros.isValid)

        // 3. Negative Mikronährstoffe blockieren
        val negMicros = PlausibilityChecker.validateCustomFoodPer100g(
            NutrientProfile(calories = 100.0, carbs = 25.0, iron = -2.0)
        )
        assertTrue("Negative Mikronährstoffe müssen blockiert werden", !negMicros.isValid)

        // 4. Aufgeteilte Samen (> 80 g kombiniert) warnen
        val flax = FoodCatalogSeed.items.first { it.name.contains("Leinsamen") }
        val splitSeeds = listOf(
            DraftIngredient(name = "Leinsamen", grams = 45.0, per100g = flax.per100gProfile()),
            DraftIngredient(name = "Chiasamen", grams = 45.0, per100g = flax.per100gProfile())
        )
        val splitWarnings = PlausibilityChecker.checkDraftIngredients(splitSeeds)
        assertTrue(
            "Aufgeteilte Samen (> 80 g kombiniert) müssen warnen: $splitWarnings",
            splitWarnings.any { it.contains("Samen/Kleie") }
        )

        // 5. Kalorien nach Foto-Aufnahme drastisch gesenkt
        val photoCalDrop = PlausibilityChecker.checkEditIntegrity(
            originalTitle = "Pizza",
            newTitle = "Pizza",
            originalFiber = 4.0,
            newFiber = 4.0,
            isFromPhoto = true,
            originalCalories = 750.0,
            newCalories = 200.0
        )
        assertNotNull("Starker Kalorienabfall nach Foto muss warnen", photoCalDrop)
    }

    @Test
    fun foodLabelMapperUsesWordBoundaryMatching() {
        val donutHints = com.nutricheck.app.domain.FoodLabelMapper.mapLabels(
            listOf("Donut"),
            FoodCatalogSeed.items
        )
        assertTrue(
            "Donut darf nicht als Nüsse gematcht werden: ${donutHints.germanLabels}",
            donutHints.germanLabels.none { it == "Nüsse" }
        )

        val berriesHints = com.nutricheck.app.domain.FoodLabelMapper.mapLabels(
            listOf("Berries", "Nuts"),
            FoodCatalogSeed.items
        )
        assertTrue(
            "Plural 'Nuts' muss als Nüsse erkannt werden: ${berriesHints.germanLabels}",
            "Nüsse" in berriesHints.germanLabels
        )
        assertTrue(
            "Plural 'Berries' muss als Beeren erkannt werden: ${berriesHints.germanLabels}",
            "Beeren" in berriesHints.germanLabels
        )
    }
}
