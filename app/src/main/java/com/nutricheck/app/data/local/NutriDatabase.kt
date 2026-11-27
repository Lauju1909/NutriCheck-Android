package com.nutricheck.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MealEntryEntity::class,
        MealIngredientEntity::class,
        RecipeEntity::class,
        RecipeIngredientEntity::class,
        FoodCatalogEntity::class,
        WaterLogEntity::class,
        UserProfileEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class NutriDatabase : RoomDatabase() {
    abstract fun nutriDao(): NutriDao

    companion object {
        @Volatile
        private var INSTANCE: NutriDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE meal_ingredients ADD COLUMN folatePer100g REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE food_catalog ADD COLUMN folatePer100g REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE food_catalog ADD COLUMN fiberKnown INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN highContrast INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN simpleLanguage INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS recipes (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        servings INTEGER NOT NULL,
                        defaultMealType TEXT NOT NULL,
                        isFavorite INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS recipe_ingredients (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        recipeId INTEGER NOT NULL,
                        name TEXT NOT NULL,
                        grams REAL NOT NULL,
                        fromDatabase INTEGER NOT NULL,
                        calPer100g REAL NOT NULL,
                        proteinPer100g REAL NOT NULL,
                        carbsPer100g REAL NOT NULL,
                        fatPer100g REAL NOT NULL,
                        satFatPer100g REAL NOT NULL,
                        fiberPer100g REAL NOT NULL,
                        sugarPer100g REAL NOT NULL,
                        saltPer100g REAL NOT NULL,
                        vitCPer100g REAL NOT NULL,
                        vitDPer100g REAL NOT NULL,
                        vitB12Per100g REAL NOT NULL,
                        folatePer100g REAL NOT NULL,
                        ironPer100g REAL NOT NULL,
                        calciumPer100g REAL NOT NULL,
                        magnesiumPer100g REAL NOT NULL,
                        potassiumPer100g REAL NOT NULL,
                        FOREIGN KEY(recipeId) REFERENCES recipes(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_recipe_ingredients_recipeId ON recipe_ingredients(recipeId)")
            }
        }

        fun getInstance(context: Context): NutriDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NutriDatabase::class.java,
                    "nutricheck.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
