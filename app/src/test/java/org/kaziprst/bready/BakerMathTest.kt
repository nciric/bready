package org.kaziprst.bready

import org.kaziprst.bready.data.local.entity.Ingredient
import org.kaziprst.bready.domain.BakerMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BakerMathTest {

    @Test
    fun `bakers percentage calculates correctly across single and multi flour`() {
        val ingredients = listOf(
            Ingredient(1, 1, "Whole Wheat", 450.0, isFlour = true),
            Ingredient(2, 1, "White Flour", 300.0, isFlour = true),
            Ingredient(3, 1, "Water", 540.0, isFlour = false),
            Ingredient(4, 1, "Starter", 160.0, isFlour = false),
            Ingredient(5, 1, "Salt", 15.0, isFlour = false)
        )

        val totalFlour = BakerMath.totalFlourWeight(ingredients)
        assertEquals(750.0, totalFlour, 0.001)
        assertEquals(1465.0, BakerMath.baseTotalDoughWeight(ingredients), 0.001)

        assertEquals(60.0, BakerMath.bakersPercentage(450.0, totalFlour)!!, 0.01)
        assertEquals(40.0, BakerMath.bakersPercentage(300.0, totalFlour)!!, 0.01)
        assertEquals(72.0, BakerMath.bakersPercentage(540.0, totalFlour)!!, 0.01)
        assertEquals(2.0, BakerMath.bakersPercentage(15.0, totalFlour)!!, 0.01)
    }

    @Test
    fun `zero flour handles bakers percentage safely without crashing`() {
        val ingredients = listOf(
            Ingredient(1, 1, "Water", 500.0, isFlour = false),
            Ingredient(2, 1, "Salt", 10.0, isFlour = false)
        )

        val totalFlour = BakerMath.totalFlourWeight(ingredients)
        assertEquals(0.0, totalFlour, 0.001)
        assertNull(BakerMath.bakersPercentage(500.0, totalFlour))
        assertNull(BakerMath.formatPercentage(null))
    }

    @Test
    fun `scaler rounds small weights under 20g to 0_1g and larger weights to nearest gram`() {
        assertEquals(7.5, BakerMath.roundScaledWeight(7.54), 0.001)
        assertEquals(15.3, BakerMath.roundScaledWeight(15.26), 0.001)
        assertEquals(20.0, BakerMath.roundScaledWeight(20.4), 0.001)
        assertEquals(290.0, BakerMath.roundScaledWeight(290.4), 0.001)
        assertEquals(291.0, BakerMath.roundScaledWeight(290.6), 0.001)

        assertEquals("7.5", BakerMath.formatWeightGrams(7.54))
        assertEquals("580", BakerMath.formatWeightGrams(580.0))
    }

    @Test
    fun `scale factor handles zero base weight safely`() {
        assertEquals(1.0, BakerMath.scaleFactor(1000.0, 0.0), 0.001)
        assertEquals(2.0, BakerMath.scaleFactor(3010.0, 1505.0), 0.001)
        assertEquals(0.5, BakerMath.scaleFactor(752.5, 1505.0), 0.001)
    }
}
