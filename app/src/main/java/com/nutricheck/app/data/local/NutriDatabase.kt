package com.nutricheck.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        MealEntryEntity::class,
        MealIngredientEntity::class,
        FoodCatalogEntity::class,
        WaterLogEntity::class,
        UserProfileEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NutriDatabase : RoomDatabase() {
    abstract fun nutriDao(): NutriDao

    companion object {
        @Volatile
        private var INSTANCE: NutriDatabase? = null

        fun getInstance(context: Context): NutriDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NutriDatabase::class.java,
                    "nutricheck.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
