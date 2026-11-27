package com.nutricheck.app

import com.nutricheck.app.data.FoodCatalogSeed
import com.nutricheck.app.data.local.MealEntryEntity
import com.nutricheck.app.data.local.MealIngredientEntity
import com.nutricheck.app.data.local.MealWithIngredients
import com.nutricheck.app.data.local.UserProfileEntity
import com.nutricheck.app.domain.DishQuestionTemplates
import com.nutricheck.app.domain.OptimalCheckEngine
import com.nutricheck.app.domain.PlausibilityChecker
import com.nutricheck.app.domain.PortionSize
import com.nutricheck.app.model.NutrientProfile
import com.nutricheck.app.model.NutrientStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NutriEngineTest {

    @Test
    fun renamingDishDoesNotChangeNutrients() {
        val whiteNoodles = FoodCatalogSeed.items.first { it.name.contains("Suppennudeln") }
        val broth = FoodCatalogSeed.items.first { it.name.contains("Gemüsebrühe") }

        val ingredients = listOf(
            MealIngredientEntity(
                mealId = 1, name = whiteNoodles.name, grams = 80.0, fromDatabase = true,
                calPer100g = whiteNoodles.calPer100g, proteinPer100g = whiteNoodles.proteinPer100g,
                carbsPer100g = whiteNoodles.carbsPer100g, fatPer100g = whiteNoodles.fatPer100g,
                satFatPer100g = whiteNoodles.satFatPer100g, fiberPer100g = whiteNoodles.fiberPer100g,
                sugarPer100g = whiteNoodles.sugarPer100g, saltPer100g = whiteNoodles.saltPer100g,
                vitCPer100g = 0.0, vitDPer100g = 0.0, vitB12Per100g = 0.0,
                ironPer100g = whiteNoodles.ironPer100g, calciumPer100g = 0.0,
                magnesiumPer100g = whiteNoodles.magnesiumPer100g, potassiumPer100g = whiteNoodles.potassiumPer100g
            ),
            MealIngredientEntity(
                mealId = 1, name = broth.name, grams = 300.0, fromDatabase = true,
                calPer100g = broth.calPer100g, proteinPer100g = broth.proteinPer100g,
                carbsPer100g = broth.carbsPer100g, fatPer100g = broth.fatPer100g,
                satFatPer100g = broth.satFatPer100g, fiberPer100g = broth.fiberPer100g,
                sugarPer100g = broth.sugarPer100g, saltPer100g = broth.saltPer100g,
                vitCPer100g = 0.0, vitDPer100g = 0.0, vitB12Per100g = 0.0,
                ironPer100g = 0.0, calciumPer100g = 0.0, magnesiumPer100g = 0.0,
                potassiumPer100g = broth.potassiumPer100g
            )
        )

        val asSuppe = MealWithIngredients(
            meal = MealEntryEntity(id = 1, date = "2026-11-27", title = "Nudelsuppe"),
            ingredients = ingredients
        )
        val renamedToEintopf = MealWithIngredients(
            meal = MealEntryEntity(id = 1, date = "2026-11-27", title = "Nudeleintopf"),
            ingredients = ingredients
        )

        assertEquals(asSuppe.totalNutrients.fiber, renamedToEintopf.totalNutrients.fiber, 0.001)
        assertEquals(asSuppe.totalNutrients.calories, renamedToEintopf.totalNutrients.calories, 0.001)

        val note = PlausibilityChecker.checkEditIntegrity(
            originalTitle = "Nudelsuppe",
            newTitle = "Nudeleintopf",
            originalFiber = asSuppe.totalNutrients.fiber,
            newFiber = renamedToEintopf.totalNutrients.fiber,
            isFromPhoto = true
        )
        assertNotNull(note)
        assertTrue(note!!.contains("tatsächlichen Zutaten"))
    }

    @Test
    fun wholeGrainAndVeggieNoodleSoupHasMuchMoreFiberThanWhiteNoodleSoup() {
        val soupTemplate = DishQuestionTemplates.allTemplates.first { it.id == "noodle_soup" }
        val whiteChoice = listOf(
            soupTemplate.steps[0].options.first { it.label.contains("Weiße") },
            soupTemplate.steps[1].options.first()
        )
        val wholeGrainWithVeggies = listOf(
            soupTemplate.steps[0].options.first { it.label.contains("Vollkorn") },
            soupTemplate.steps[1].options.first(),
            soupTemplate.steps[2].options.first { it.label.contains("Karotten") },
            soupTemplate.steps[2].options.first { it.label.contains("Linsen") }
        )

        val whiteIng = DishQuestionTemplates.buildIngredientsFromSelection(whiteChoice, PortionSize.MEDIUM, FoodCatalogSeed.items)
        val wholeIng = DishQuestionTemplates.buildIngredientsFromSelection(wholeGrainWithVeggies, PortionSize.MEDIUM, FoodCatalogSeed.items)

        val whiteFiber = whiteIng.sumOf { it.totalNutrients.fiber }
        val wholeFiber = wholeIng.sumOf { it.totalNutrients.fiber }

        assertTrue("Vollkorn + Gemüse muss deutlich mehr Ballaststoffe liefern ($wholeFiber vs $whiteFiber)", wholeFiber > whiteFiber + 8.0)
    }

    @Test
    fun plausibilityCheckerBlocksImpossibleCustomValues() {
        val impossible = NutrientProfile(
            calories = 50.0, // viel zu niedrig für 50 g Fett
            protein = 20.0,
            carbs = 50.0,
            fat = 50.0,
            fiber = 70.0
        )
        val res = PlausibilityChecker.validateCustomFoodPer100g(impossible)
        assertFalse(res.isValid)
        assertTrue(res.blockingErrors.size >= 2)

        val realistic = NutrientProfile(
            calories = 370.0,
            protein = 13.5,
            carbs = 58.7,
            fat = 7.0,
            fiber = 10.0,
            sugar = 1.0,
            salt = 0.02
        )
        assertTrue(PlausibilityChecker.validateCustomFoodPer100g(realistic).isValid)
    }

    @Test
    fun optimalCheckEvaluatesLowFiberAndOptimalDayCorrectly() {
        val targets = OptimalCheckEngine.calculateDailyTargets(UserProfileEntity())
        val optimalDay = OptimalCheckEngine.evaluate(targets.nutrients, targets.waterMl, targets)
        assertTrue("Optimaler Tag sollte >= 90 % erreichen, war ${optimalDay.score}", optimalDay.score >= 90)
        assertEquals(NutrientStatus.OPTIMAL, optimalDay.overallStatus)

        val lowFiberDay = OptimalCheckEngine.evaluate(
            targets.nutrients.copy(fiber = 8.0, sugar = 95.0, salt = 11.0),
            800,
            targets
        )
        assertTrue("Niedrige Ballaststoffe + viel Zucker/Salz müssen Score deutlich senken", lowFiberDay.score < 70)
        assertTrue(lowFiberDay.tips.any { it.contains("Ballaststoffe") })
    }
}
