package com.nutricheck.app

import com.nutricheck.app.domain.CookingAccuracyHelper
import com.nutricheck.app.domain.CookingFatOption
import com.nutricheck.app.domain.SaltSeasoningOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CookingAccuracyHelperTest {

    @Test
    fun cookingFatAndSaltProduceExactExtraNutrients() {
        assertNull(CookingAccuracyHelper.toFatIngredient(CookingFatOption.NONE))
        val tbspOil = CookingAccuracyHelper.toFatIngredient(CookingFatOption.ONE_TBSP_OIL)
        assertNotNull(tbspOil)
        assertEquals(88.4, tbspOil!!.totalNutrients.calories, 0.2)
        assertEquals(10.0, tbspOil.totalNutrients.fat, 0.1)

        val strongSalt = CookingAccuracyHelper.toSaltIngredient(SaltSeasoningOption.STRONG)
        assertNotNull(strongSalt)
        assertEquals(1.2, strongSalt!!.totalNutrients.salt, 0.01)
    }

    @Test
    fun rawCookedConversionWorksForNoodlesAndRiceOnly() {
        assertTrue(CookingAccuracyHelper.isCookedDryStaple("Vollkornnudeln (gekocht)"))
        assertTrue(CookingAccuracyHelper.isCookedDryStaple("Naturreis / Vollkornreis (gekocht)"))
        assertFalse(CookingAccuracyHelper.isCookedDryStaple("Apfel"))

        assertEquals(200.0, CookingAccuracyHelper.rawToCookedGrams(80.0), 0.1)
        assertEquals(80.0, CookingAccuracyHelper.cookedToRawGrams(200.0), 0.1)
    }
}
