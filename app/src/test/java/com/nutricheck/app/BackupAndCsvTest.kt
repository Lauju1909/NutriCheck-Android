package com.nutricheck.app

import com.nutricheck.app.data.FoodCatalogSeed
import com.nutricheck.app.data.local.MealEntryEntity
import com.nutricheck.app.data.local.MealIngredientEntity
import com.nutricheck.app.data.local.MealWithIngredients
import com.nutricheck.app.data.local.RecipeEntity
import com.nutricheck.app.data.local.RecipeIngredientEntity
import com.nutricheck.app.data.local.RecipeWithIngredients
import com.nutricheck.app.data.local.UserProfileEntity
import com.nutricheck.app.data.local.WaterLogEntity
import com.nutricheck.app.domain.BackupAndExportManager
import com.nutricheck.app.domain.BackupImportResult
import com.nutricheck.app.domain.OptimalCheckEngine
import com.nutricheck.app.model.MealSource
import com.nutricheck.app.model.MealType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupAndCsvTest {

    @Test
    fun jsonExportAndImportRoundtripPreservesAllDataWithoutLeakingApiKey() {
        val profile = UserProfileEntity(
            name = "Max",
            age = 34,
            heightCm = 180,
            weightKg = 78.5,
            customFiber = 35.0,
            geminiApiKey = "SECRET_SHOULD_NOT_EXPORT",
            highContrast = true,
            simpleLanguage = true
        )
        val lentils = FoodCatalogSeed.items.first { it.name == "Linsen (gekocht)" }
        val meal = MealWithIngredients(
            meal = MealEntryEntity(
                id = 1,
                date = "2026-11-26",
                mealType = MealType.LUNCH.name,
                title = "Linseneintopf",
                source = MealSource.RECIPE.name
            ),
            ingredients = listOf(
                MealIngredientEntity(
                    mealId = 1, name = lentils.name, grams = 200.0, fromDatabase = true,
                    calPer100g = lentils.calPer100g, proteinPer100g = lentils.proteinPer100g,
                    carbsPer100g = lentils.carbsPer100g, fatPer100g = lentils.fatPer100g,
                    satFatPer100g = lentils.satFatPer100g, fiberPer100g = lentils.fiberPer100g,
                    sugarPer100g = lentils.sugarPer100g, saltPer100g = lentils.saltPer100g,
                    vitCPer100g = lentils.vitCPer100g, vitDPer100g = lentils.vitDPer100g,
                    vitB12Per100g = lentils.vitB12Per100g, folatePer100g = lentils.folatePer100g,
                    ironPer100g = lentils.ironPer100g, calciumPer100g = lentils.calciumPer100g,
                    magnesiumPer100g = lentils.magnesiumPer100g, potassiumPer100g = lentils.potassiumPer100g
                )
            )
        )
        val recipe = RecipeWithIngredients(
            recipe = RecipeEntity(id = 1, name = "Linseneintopf-Topf", servings = 4),
            ingredients = listOf(
                RecipeIngredientEntity(
                    recipeId = 1, name = lentils.name, grams = 800.0, fromDatabase = true,
                    calPer100g = lentils.calPer100g, proteinPer100g = lentils.proteinPer100g,
                    carbsPer100g = lentils.carbsPer100g, fatPer100g = lentils.fatPer100g,
                    satFatPer100g = lentils.satFatPer100g, fiberPer100g = lentils.fiberPer100g,
                    sugarPer100g = lentils.sugarPer100g, saltPer100g = lentils.saltPer100g,
                    folatePer100g = lentils.folatePer100g
                )
            )
        )
        val water = listOf(WaterLogEntity(date = "2026-11-26", milliliters = 2500))

        val exported = BackupAndExportManager.exportToJson(profile, water, listOf(meal), listOf(recipe))
        assertFalse("API-Key darf nicht im Export-JSON enthalten sein", exported.contains("SECRET_SHOULD_NOT_EXPORT"))

        val imported = BackupAndExportManager.parseBackupJson(exported, existingGeminiKey = "KEEP_EXISTING")
        assertTrue(imported is BackupImportResult.Success)
        val data = (imported as BackupImportResult.Success).data

        assertEquals(2, data.version)
        assertEquals("Max", data.profile?.name)
        assertEquals(35.0, data.profile?.customFiber ?: 0.0, 0.01)
        assertTrue(data.profile?.highContrast == true)
        assertTrue(data.profile?.simpleLanguage == true)
        assertEquals("KEEP_EXISTING", data.profile?.geminiApiKey)

        assertEquals(1, data.waterLogs.size)
        assertEquals(2500, data.waterLogs.first().milliliters)

        assertEquals(1, data.meals.size)
        assertEquals("Linseneintopf", data.meals.first().first.title)
        assertEquals(lentils.folatePer100g, data.meals.first().second.first().folatePer100g, 0.1)

        assertEquals(1, data.recipes.size)
        assertEquals(4, data.recipes.first().first.servings)
    }

    @Test
    fun jsonImportIsBackwardsCompatibleWithV1AndRejectsInvalidInput() {
        val v1Json = """
            {
              "version": 1,
              "profile": {"name": "Alt", "age": 28, "gender": "FEMALE", "heightCm": 168, "weightKg": 62.0, "activityLevel": "MODERATE", "goal": "MAINTAIN"},
              "water": [{"date": "2026-11-20", "milliliters": 1750}],
              "meals": [
                {
                  "date": "2026-11-20",
                  "mealType": "BREAKFAST",
                  "title": "Müsli",
                  "source": "MANUAL",
                  "ingredients": [
                    {"name": "Haferflocken", "grams": 60, "calPer100g": 372, "proteinPer100g": 13.5, "carbsPer100g": 58.7, "fatPer100g": 7.0, "fiberPer100g": 10.0, "sugarPer100g": 1.0, "saltPer100g": 0.02}
                  ]
                }
              ]
            }
        """.trimIndent()

        val v1Result = BackupAndExportManager.parseBackupJson(v1Json)
        assertTrue(v1Result is BackupImportResult.Success)
        val v1Data = (v1Result as BackupImportResult.Success).data
        assertEquals(1, v1Data.meals.size)
        assertEquals(1, v1Data.waterLogs.size)

        val invalidResult = BackupAndExportManager.parseBackupJson("{kaputt")
        assertTrue(invalidResult is BackupImportResult.Error)

        val emptyResult = BackupAndExportManager.parseBackupJson("  ")
        assertTrue(emptyResult is BackupImportResult.Error)
    }

    @Test
    fun doctorCsvExportIncludesBomGermanSemicolonsAndNutrients() {
        val targets = OptimalCheckEngine.calculateDailyTargets(UserProfileEntity())
        val oats = FoodCatalogSeed.items.first { it.name.contains("Haferflocken") }
        val meal = MealWithIngredients(
            meal = MealEntryEntity(id = 1, date = "2026-11-27", mealType = MealType.BREAKFAST.name, title = "Porridge; mit Beeren"),
            ingredients = listOf(
                MealIngredientEntity(
                    mealId = 1, name = oats.name, grams = 60.0, fromDatabase = true,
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
        val csv = BackupAndExportManager.exportDoctorCsv(
            meals = listOf(meal),
            waterLogs = listOf(WaterLogEntity("2026-11-27", 2000)),
            targets = targets
        )
        assertTrue("CSV muss UTF-8 BOM für Excel enthalten", csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("Folat (µg)"))
        assertTrue(csv.contains("2026-11-27;1;223"))
        assertTrue("Semikolon im Titel muss korrekt escaped werden", csv.contains("\"Porridge; mit Beeren\""))
    }
}
