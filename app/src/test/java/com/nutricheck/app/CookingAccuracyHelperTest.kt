package com.nutricheck.app

import com.nutricheck.app.domain.CookingAccuracyHelper
import com.nutricheck.app.domain.CookingFatOption
import com.nutricheck.app.domain.PreparationOrigin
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

    @Test
    fun homemadeAddsNoHiddenExtrasWhileStoreBoughtAndRestaurantDo() {
        assertTrue(CookingAccuracyHelper.toOriginIngredients(PreparationOrigin.HOMEMADE, hasMainIngredients = true).isEmpty())
        assertTrue(CookingAccuracyHelper.toOriginIngredients(PreparationOrigin.STORE_BOUGHT, hasMainIngredients = false).isEmpty())

        val storeExtras = CookingAccuracyHelper.toOriginIngredients(PreparationOrigin.STORE_BOUGHT, hasMainIngredients = true)
        assertEquals(3, storeExtras.size)
        assertTrue(storeExtras.sumOf { it.totalNutrients.salt } >= 0.8)
        assertTrue(storeExtras.sumOf { it.totalNutrients.sugar } >= 3.0)

        val restExtras = CookingAccuracyHelper.toOriginIngredients(PreparationOrigin.RESTAURANT, hasMainIngredients = true)
        assertEquals(2, restExtras.size)
        assertTrue(restExtras.sumOf { it.totalNutrients.fat } >= 9.0)
        assertTrue(restExtras.sumOf { it.totalNutrients.salt } >= 1.0)

        assertEquals(PreparationOrigin.HOMEMADE, CookingAccuracyHelper.detectPreparationOrigin("Selber gemachte Nudelsuppe"))
        assertEquals(PreparationOrigin.STORE_BOUGHT, CookingAccuracyHelper.detectPreparationOrigin("Gekaufte Fertig-Lasagne aus dem Supermarkt"))
        assertEquals(PreparationOrigin.RESTAURANT, CookingAccuracyHelper.detectPreparationOrigin("Mittagessen in der Kantine"))
    }
}
