package org.kaziprst.bready

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.kaziprst.bready.data.backup.RecipeShareHelper
import org.kaziprst.bready.data.local.entity.Ingredient
import org.kaziprst.bready.data.local.entity.Recipe
import org.kaziprst.bready.data.local.entity.RecipeWithDetails
import org.kaziprst.bready.data.local.entity.ScheduleStep

class RecipeShareFormatterTest {

    private fun sample(name: String, sharedBy: String? = null) = RecipeWithDetails(
        recipe = Recipe(id = 1L, name = name, notes = "Crisp crust", sharedBy = sharedBy),
        ingredients = listOf(
            Ingredient(1L, 1L, "Tipo 00 Flour", 600.0, isFlour = true),
            Ingredient(2L, 1L, "Water", 390.0, isFlour = false)
        ),
        scheduleSteps = listOf(
            ScheduleStep(1L, 1L, 1, "Mix", 30, "Rest covered"),
            ScheduleStep(2L, 1L, 2, "Cold Ferment", 1440, "Fridge overnight")
        )
    )

    @Test
    fun `buildShareFilename creates clean slugs for single and multi recipes`() {
        assertEquals(
            "00-pizza-dough-yeast.bready",
            RecipeShareHelper.buildShareFilename(listOf(sample("00 Pizza Dough (Yeast)")))
        )
        assertEquals(
            "bready-3-recipes.bready",
            RecipeShareHelper.buildShareFilename(listOf(sample("A"), sample("B"), sample("C")))
        )
    }

    @Test
    fun `formatRecipeAsPlainText includes attribution, baker percentages, and schedule`() {
        val text = RecipeShareHelper.formatRecipeAsPlainText(
            recipeWithDetails = sample("00 Pizza Dough"),
            senderOverride = "Nebojša"
        )

        assertTrue(text.contains("00 Pizza Dough"))
        assertTrue(text.contains("Shared by Nebojša"))
        assertTrue(text.contains("Tipo 00 Flour: 600g (100.0%)"))
        assertTrue(text.contains("Water: 390g (65.0%)"))
        assertTrue(text.contains("1. Mix (30 min)"))
        assertTrue(text.contains("2. Cold Ferment (24h)"))
    }
}
