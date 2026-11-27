package com.nutricheck.app.domain

import com.nutricheck.app.data.local.FoodCatalogEntity
import com.nutricheck.app.data.local.MealEntryEntity
import com.nutricheck.app.data.local.MealIngredientEntity
import com.nutricheck.app.data.local.MealWithIngredients
import com.nutricheck.app.data.local.RecipeEntity
import com.nutricheck.app.data.local.RecipeIngredientEntity
import com.nutricheck.app.data.local.RecipeWithIngredients
import com.nutricheck.app.data.local.UserProfileEntity
import com.nutricheck.app.data.local.WaterLogEntity
import com.nutricheck.app.model.DailyTargets
import com.nutricheck.app.model.MealSource
import com.nutricheck.app.model.MealType
import com.nutricheck.app.model.NutrientProfile
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.Locale
import kotlin.math.roundToInt

data class ParsedBackupData(
    val version: Int,
    val profile: UserProfileEntity?,
    val waterLogs: List<WaterLogEntity>,
    val meals: List<Pair<MealEntryEntity, List<MealIngredientEntity>>>,
    val recipes: List<Pair<RecipeEntity, List<RecipeIngredientEntity>>>,
    val customCatalogItems: List<FoodCatalogEntity>
)

sealed class BackupImportResult {
    data class Success(val data: ParsedBackupData) : BackupImportResult()
    data class Error(val message: String) : BackupImportResult()
}

/**
 * Vollständiger lokaler JSON-Backup-Export & -Import (Version 1 & 2 kompatibel)
 * sowie CSV-Export (Tages-/Wochenübersicht) für Arzt oder Ernährungsberatung.
 */
object BackupAndExportManager {

    const val BACKUP_FORMAT_VERSION = 2

    fun exportToJson(
        profile: UserProfileEntity,
        waterLogs: List<WaterLogEntity>,
        meals: List<MealWithIngredients>,
        recipes: List<RecipeWithIngredients>,
        customCatalogItems: List<FoodCatalogEntity> = emptyList()
    ): String {
        val root = JSONObject()
        root.put("app", "NutriCheck")
        root.put("version", BACKUP_FORMAT_VERSION)
        root.put("exportedAt", Instant.now().toString())

        root.put("profile", JSONObject().apply {
            put("name", profile.name)
            put("age", profile.age)
            put("gender", profile.gender)
            put("heightCm", profile.heightCm)
            put("weightKg", profile.weightKg)
            put("activityLevel", profile.activityLevel)
            put("goal", profile.goal)
            profile.customCalories?.let { put("customCalories", it) }
            profile.customFiber?.let { put("customFiber", it) }
            profile.customProtein?.let { put("customProtein", it) }
            profile.customWaterMl?.let { put("customWaterMl", it) }
            put("highContrast", profile.highContrast)
            put("simpleLanguage", profile.simpleLanguage)
            // Hinweis: API-Key wird bewusst NICHT in Backups gespeichert (Datenschutz)
        })

        root.put("water", JSONArray().apply {
            waterLogs.sortedBy { it.date }.forEach { w ->
                put(JSONObject().put("date", w.date).put("milliliters", w.milliliters))
            }
        })

        root.put("meals", JSONArray().apply {
            meals.forEach { m ->
                put(JSONObject().apply {
                    put("date", m.meal.date)
                    put("mealType", m.meal.mealType)
                    put("title", m.meal.title)
                    put("source", m.meal.source)
                    m.meal.integrityNote?.let { put("integrityNote", it) }
                    put("createdAt", m.meal.createdAt)
                    put("ingredients", JSONArray().apply {
                        m.ingredients.forEach { ing ->
                            put(JSONObject().apply {
                                put("name", ing.name)
                                put("grams", ing.grams)
                                put("fromDatabase", ing.fromDatabase)
                                put("calPer100g", ing.calPer100g)
                                put("proteinPer100g", ing.proteinPer100g)
                                put("carbsPer100g", ing.carbsPer100g)
                                put("fatPer100g", ing.fatPer100g)
                                put("satFatPer100g", ing.satFatPer100g)
                                put("fiberPer100g", ing.fiberPer100g)
                                put("sugarPer100g", ing.sugarPer100g)
                                put("saltPer100g", ing.saltPer100g)
                                put("vitCPer100g", ing.vitCPer100g)
                                put("vitDPer100g", ing.vitDPer100g)
                                put("vitB12Per100g", ing.vitB12Per100g)
                                put("folatePer100g", ing.folatePer100g)
                                put("ironPer100g", ing.ironPer100g)
                                put("calciumPer100g", ing.calciumPer100g)
                                put("magnesiumPer100g", ing.magnesiumPer100g)
                                put("potassiumPer100g", ing.potassiumPer100g)
                            })
                        }
                    })
                })
            }
        })

        root.put("recipes", JSONArray().apply {
            recipes.forEach { r ->
                put(JSONObject().apply {
                    put("name", r.recipe.name)
                    put("servings", r.recipe.servings)
                    put("defaultMealType", r.recipe.defaultMealType)
                    put("isFavorite", r.recipe.isFavorite)
                    put("createdAt", r.recipe.createdAt)
                    put("ingredients", JSONArray().apply {
                        r.ingredients.forEach { ing ->
                            put(JSONObject().apply {
                                put("name", ing.name)
                                put("grams", ing.grams)
                                put("fromDatabase", ing.fromDatabase)
                                put("calPer100g", ing.calPer100g)
                                put("proteinPer100g", ing.proteinPer100g)
                                put("carbsPer100g", ing.carbsPer100g)
                                put("fatPer100g", ing.fatPer100g)
                                put("satFatPer100g", ing.satFatPer100g)
                                put("fiberPer100g", ing.fiberPer100g)
                                put("sugarPer100g", ing.sugarPer100g)
                                put("saltPer100g", ing.saltPer100g)
                                put("vitCPer100g", ing.vitCPer100g)
                                put("vitDPer100g", ing.vitDPer100g)
                                put("vitB12Per100g", ing.vitB12Per100g)
                                put("folatePer100g", ing.folatePer100g)
                                put("ironPer100g", ing.ironPer100g)
                                put("calciumPer100g", ing.calciumPer100g)
                                put("magnesiumPer100g", ing.magnesiumPer100g)
                                put("potassiumPer100g", ing.potassiumPer100g)
                            })
                        }
                    })
                })
            }
        })

        root.put("customCatalog", JSONArray().apply {
            customCatalogItems.forEach { item ->
                put(JSONObject().apply {
                    put("name", item.name)
                    put("category", item.category)
                    item.barcode?.let { put("barcode", it) }
                    put("defaultPortionGrams", item.defaultPortionGrams)
                    put("calPer100g", item.calPer100g)
                    put("proteinPer100g", item.proteinPer100g)
                    put("carbsPer100g", item.carbsPer100g)
                    put("fatPer100g", item.fatPer100g)
                    put("satFatPer100g", item.satFatPer100g)
                    put("fiberPer100g", item.fiberPer100g)
                    put("sugarPer100g", item.sugarPer100g)
                    put("saltPer100g", item.saltPer100g)
                    put("vitCPer100g", item.vitCPer100g)
                    put("vitDPer100g", item.vitDPer100g)
                    put("vitB12Per100g", item.vitB12Per100g)
                    put("folatePer100g", item.folatePer100g)
                    put("ironPer100g", item.ironPer100g)
                    put("calciumPer100g", item.calciumPer100g)
                    put("magnesiumPer100g", item.magnesiumPer100g)
                    put("potassiumPer100g", item.potassiumPer100g)
                    put("fiberKnown", item.fiberKnown)
                })
            }
        })

        return root.toString(2)
    }

    fun parseBackupJson(rawJson: String, existingGeminiKey: String = ""): BackupImportResult {
        if (rawJson.isBlank()) {
            return BackupImportResult.Error("Die gewählte Backup-Datei ist leer.")
        }
        return runCatching {
            val root = JSONObject(rawJson.trim())
            val version = root.optInt("version", 0)
            if (version <= 0 || (!root.has("meals") && !root.has("profile") && !root.has("water") && !root.has("recipes"))) {
                return BackupImportResult.Error("Keine gültige NutriCheck-Backup-Datei erkannt.")
            }

            val profile = root.optJSONObject("profile")?.let { p ->
                UserProfileEntity(
                    id = 1,
                    name = p.optString("name", "Mein Profil").ifBlank { "Mein Profil" },
                    age = p.optInt("age", 30).coerceIn(10, 110),
                    gender = p.optString("gender", "DIVERSE"),
                    heightCm = p.optInt("heightCm", 172).coerceIn(100, 230),
                    weightKg = p.optDouble("weightKg", 72.0).takeIf { !it.isNaN() }?.coerceIn(30.0, 250.0) ?: 72.0,
                    activityLevel = p.optString("activityLevel", "MODERATE"),
                    goal = p.optString("goal", "MAINTAIN"),
                    customCalories = if (p.has("customCalories") && !p.isNull("customCalories")) p.optDouble("customCalories").takeIf { !it.isNaN() && it > 0 } else null,
                    customFiber = if (p.has("customFiber") && !p.isNull("customFiber")) p.optDouble("customFiber").takeIf { !it.isNaN() && it > 0 } else null,
                    customProtein = if (p.has("customProtein") && !p.isNull("customProtein")) p.optDouble("customProtein").takeIf { !it.isNaN() && it > 0 } else null,
                    customWaterMl = if (p.has("customWaterMl") && !p.isNull("customWaterMl")) p.optInt("customWaterMl").takeIf { it > 0 } else null,
                    geminiApiKey = existingGeminiKey,
                    highContrast = p.optBoolean("highContrast", false),
                    simpleLanguage = p.optBoolean("simpleLanguage", false)
                )
            }

            val waterLogs = mutableListOf<WaterLogEntity>()
            root.optJSONArray("water")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val w = arr.optJSONObject(i) ?: continue
                    val date = w.optString("date").trim()
                    if (date.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) {
                        waterLogs.add(WaterLogEntity(date = date, milliliters = w.optInt("milliliters", 0).coerceIn(0, 10000)))
                    }
                }
            }

            val meals = mutableListOf<Pair<MealEntryEntity, List<MealIngredientEntity>>>()
            root.optJSONArray("meals")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val m = arr.optJSONObject(i) ?: continue
                    val date = m.optString("date").trim()
                    if (!date.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) continue
                    val title = m.optString("title", "Mahlzeit").trim().ifBlank { "Mahlzeit" }
                    val mealType = runCatching { MealType.valueOf(m.optString("mealType", "LUNCH")) }.getOrDefault(MealType.LUNCH).name
                    val source = runCatching { MealSource.valueOf(m.optString("source", "MANUAL")) }.getOrDefault(MealSource.MANUAL).name
                    val integrityNote = m.optString("integrityNote").takeIf { it.isNotBlank() && it != "null" }
                    val createdAt = m.optLong("createdAt", System.currentTimeMillis())

                    val ingList = mutableListOf<MealIngredientEntity>()
                    m.optJSONArray("ingredients")?.let { ingArr ->
                        for (j in 0 until ingArr.length()) {
                            val ing = ingArr.optJSONObject(j) ?: continue
                            val name = ing.optString("name").trim()
                            if (name.isBlank()) continue
                            ingList.add(
                                MealIngredientEntity(
                                    mealId = 0,
                                    name = name,
                                    grams = safeDouble(ing, "grams", 100.0).coerceIn(1.0, 5000.0),
                                    fromDatabase = ing.optBoolean("fromDatabase", true),
                                    calPer100g = safeDouble(ing, "calPer100g"),
                                    proteinPer100g = safeDouble(ing, "proteinPer100g"),
                                    carbsPer100g = safeDouble(ing, "carbsPer100g"),
                                    fatPer100g = safeDouble(ing, "fatPer100g"),
                                    satFatPer100g = safeDouble(ing, "satFatPer100g"),
                                    fiberPer100g = safeDouble(ing, "fiberPer100g"),
                                    sugarPer100g = safeDouble(ing, "sugarPer100g"),
                                    saltPer100g = safeDouble(ing, "saltPer100g"),
                                    vitCPer100g = safeDouble(ing, "vitCPer100g"),
                                    vitDPer100g = safeDouble(ing, "vitDPer100g"),
                                    vitB12Per100g = safeDouble(ing, "vitB12Per100g"),
                                    folatePer100g = safeDouble(ing, "folatePer100g"),
                                    ironPer100g = safeDouble(ing, "ironPer100g"),
                                    calciumPer100g = safeDouble(ing, "calciumPer100g"),
                                    magnesiumPer100g = safeDouble(ing, "magnesiumPer100g"),
                                    potassiumPer100g = safeDouble(ing, "potassiumPer100g")
                                )
                            )
                        }
                    }
                    if (ingList.isNotEmpty()) {
                        meals.add(
                            MealEntryEntity(
                                date = date,
                                mealType = mealType,
                                title = title,
                                source = source,
                                integrityNote = integrityNote,
                                createdAt = createdAt
                            ) to ingList
                        )
                    }
                }
            }

            val recipes = mutableListOf<Pair<RecipeEntity, List<RecipeIngredientEntity>>>()
            root.optJSONArray("recipes")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val r = arr.optJSONObject(i) ?: continue
                    val name = r.optString("name").trim()
                    if (name.isBlank()) continue
                    val servings = r.optInt("servings", 1).coerceIn(1, 50)
                    val mealType = runCatching { MealType.valueOf(r.optString("defaultMealType", "LUNCH")) }.getOrDefault(MealType.LUNCH).name
                    val isFav = r.optBoolean("isFavorite", true)
                    val createdAt = r.optLong("createdAt", System.currentTimeMillis())

                    val ingList = mutableListOf<RecipeIngredientEntity>()
                    r.optJSONArray("ingredients")?.let { ingArr ->
                        for (j in 0 until ingArr.length()) {
                            val ing = ingArr.optJSONObject(j) ?: continue
                            val ingName = ing.optString("name").trim()
                            if (ingName.isBlank()) continue
                            ingList.add(
                                RecipeIngredientEntity(
                                    recipeId = 0,
                                    name = ingName,
                                    grams = safeDouble(ing, "grams", 100.0).coerceIn(1.0, 10000.0),
                                    fromDatabase = ing.optBoolean("fromDatabase", true),
                                    calPer100g = safeDouble(ing, "calPer100g"),
                                    proteinPer100g = safeDouble(ing, "proteinPer100g"),
                                    carbsPer100g = safeDouble(ing, "carbsPer100g"),
                                    fatPer100g = safeDouble(ing, "fatPer100g"),
                                    satFatPer100g = safeDouble(ing, "satFatPer100g"),
                                    fiberPer100g = safeDouble(ing, "fiberPer100g"),
                                    sugarPer100g = safeDouble(ing, "sugarPer100g"),
                                    saltPer100g = safeDouble(ing, "saltPer100g"),
                                    vitCPer100g = safeDouble(ing, "vitCPer100g"),
                                    vitDPer100g = safeDouble(ing, "vitDPer100g"),
                                    vitB12Per100g = safeDouble(ing, "vitB12Per100g"),
                                    folatePer100g = safeDouble(ing, "folatePer100g"),
                                    ironPer100g = safeDouble(ing, "ironPer100g"),
                                    calciumPer100g = safeDouble(ing, "calciumPer100g"),
                                    magnesiumPer100g = safeDouble(ing, "magnesiumPer100g"),
                                    potassiumPer100g = safeDouble(ing, "potassiumPer100g")
                                )
                            )
                        }
                    }
                    if (ingList.isNotEmpty()) {
                        recipes.add(
                            RecipeEntity(
                                name = name,
                                servings = servings,
                                defaultMealType = mealType,
                                isFavorite = isFav,
                                createdAt = createdAt
                            ) to ingList
                        )
                    }
                }
            }

            val customCatalog = mutableListOf<FoodCatalogEntity>()
            root.optJSONArray("customCatalog")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val c = arr.optJSONObject(i) ?: continue
                    val name = c.optString("name").trim()
                    if (name.isBlank()) continue
                    customCatalog.add(
                        FoodCatalogEntity(
                            name = name,
                            category = c.optString("category", "Eigene Zutaten").ifBlank { "Eigene Zutaten" },
                            barcode = c.optString("barcode").takeIf { it.isNotBlank() && it != "null" },
                            defaultPortionGrams = safeDouble(c, "defaultPortionGrams", 100.0).coerceAtLeast(1.0),
                            calPer100g = safeDouble(c, "calPer100g"),
                            proteinPer100g = safeDouble(c, "proteinPer100g"),
                            carbsPer100g = safeDouble(c, "carbsPer100g"),
                            fatPer100g = safeDouble(c, "fatPer100g"),
                            satFatPer100g = safeDouble(c, "satFatPer100g"),
                            fiberPer100g = safeDouble(c, "fiberPer100g"),
                            sugarPer100g = safeDouble(c, "sugarPer100g"),
                            saltPer100g = safeDouble(c, "saltPer100g"),
                            vitCPer100g = safeDouble(c, "vitCPer100g"),
                            vitDPer100g = safeDouble(c, "vitDPer100g"),
                            vitB12Per100g = safeDouble(c, "vitB12Per100g"),
                            folatePer100g = safeDouble(c, "folatePer100g"),
                            ironPer100g = safeDouble(c, "ironPer100g"),
                            calciumPer100g = safeDouble(c, "calciumPer100g"),
                            magnesiumPer100g = safeDouble(c, "magnesiumPer100g"),
                            potassiumPer100g = safeDouble(c, "potassiumPer100g"),
                            fiberKnown = c.optBoolean("fiberKnown", true)
                        )
                    )
                }
            }

            BackupImportResult.Success(
                ParsedBackupData(
                    version = version,
                    profile = profile,
                    waterLogs = waterLogs,
                    meals = meals,
                    recipes = recipes,
                    customCatalogItems = customCatalog
                )
            )
        }.getOrElse {
            BackupImportResult.Error("Backup konnte nicht gelesen werden: ungültiges JSON-Format.")
        }
    }

    /**
     * Erzeugt einen deutschen Semikolon-CSV-Bericht (UTF-8 mit BOM für Excel & LibreOffice)
     * für Ernährungsberatung oder Arztbesuch.
     */
    fun exportDoctorCsv(
        meals: List<MealWithIngredients>,
        waterLogs: List<WaterLogEntity>,
        targets: DailyTargets
    ): String {
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM für Umlaute in Excel
        sb.appendLine("Tagesübersicht (NutriCheck Ernährungsprotokoll)")
        sb.appendLine(
            listOf(
                "Datum", "Mahlzeiten", "Kalorien (kcal)", "Ballaststoffe (g)", "Eiweiß (g)",
                "Kohlenhydrate (g)", "Fett (g)", "Gesättigte Fette (g)", "Zucker (g)", "Salz (g)",
                "Wasser (ml)", "Vitamin C (mg)", "Vitamin D (µg)", "Vitamin B12 (µg)", "Folat (µg)",
                "Eisen (mg)", "Calcium (mg)", "Magnesium (mg)", "Kalium (mg)", "Optimal-Score (%)"
            ).joinToString(";")
        )

        val mealsByDate = meals.groupBy { it.meal.date }
        val waterByDate = waterLogs.associate { it.date to it.milliliters }
        val allDates = (mealsByDate.keys + waterByDate.keys).sortedDescending()

        for (date in allDates) {
            val dayMeals = mealsByDate[date].orEmpty()
            val totals = dayMeals.fold(NutrientProfile()) { acc, m -> acc + m.totalNutrients }
            val water = waterByDate[date] ?: 0
            val report = OptimalCheckEngine.evaluate(totals, water, targets)
            sb.appendLine(
                listOf(
                    date,
                    dayMeals.size.toString(),
                    totals.calories.roundToInt().toString(),
                    csvNum(totals.fiber),
                    csvNum(totals.protein),
                    csvNum(totals.carbs),
                    csvNum(totals.fat),
                    csvNum(totals.saturatedFat),
                    csvNum(totals.sugar),
                    csvNum(totals.salt),
                    water.toString(),
                    csvNum(totals.vitaminC),
                    csvNum(totals.vitaminD),
                    csvNum(totals.vitaminB12),
                    csvNum(totals.folate),
                    csvNum(totals.iron),
                    csvNum(totals.calcium),
                    csvNum(totals.magnesium),
                    csvNum(totals.potassium),
                    report.score.toString()
                ).joinToString(";")
            )
        }

        sb.appendLine()
        sb.appendLine("Mahlzeiten-Details (zutatenbasiert)")
        sb.appendLine("Datum;Tageszeit;Gericht;Quelle;Kalorien (kcal);Ballaststoffe (g);Eiweiß (g);Zucker (g);Salz (g);Zutaten")
        for (m in meals.sortedWith(compareByDescending<MealWithIngredients> { it.meal.date }.thenBy { it.meal.mealTypeEnum().sortOrder })) {
            val t = m.totalNutrients
            val ingText = m.ingredients.joinToString(", ") { "${it.name} (${it.grams.roundToInt()} g)" }
            sb.appendLine(
                listOf(
                    m.meal.date,
                    csvEscape(m.meal.mealTypeEnum().label),
                    csvEscape(m.meal.title),
                    csvEscape(m.meal.sourceEnum().label),
                    t.calories.roundToInt().toString(),
                    csvNum(t.fiber),
                    csvNum(t.protein),
                    csvNum(t.sugar),
                    csvNum(t.salt),
                    csvEscape(ingText)
                ).joinToString(";")
            )
        }

        return sb.toString()
    }

    private fun safeDouble(obj: JSONObject, key: String, fallback: Double = 0.0): Double {
        val v = obj.optDouble(key, fallback)
        return if (v.isNaN() || v.isInfinite() || v < 0.0) fallback else v
    }

    private fun csvNum(v: Double): String = String.format(Locale.GERMAN, "%.1f", v)

    private fun csvEscape(raw: String): String {
        val cleaned = raw.replace("\n", " ").replace("\r", " ")
        return if (cleaned.contains(';') || cleaned.contains('"')) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else cleaned
    }
}
