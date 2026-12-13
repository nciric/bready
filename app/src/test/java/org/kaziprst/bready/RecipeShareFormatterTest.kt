package org.kaziprst.bready

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.kaziprst.bready.data.backup.RecipeShareHelper
import org.kaziprst.bready.data.local.entity.Ingredient
import org.kaziprst.bready.data.local.entity.Recipe
import org.kaziprst.bready.data.local.entity.RecipeWithDetails
import org.kaziprst.bready.data.local.entity.ScheduleStep
import org.kaziprst.bready.data.settings.AppSettings
import org.kaziprst.bready.data.settings.TemperatureUnit
import org.kaziprst.bready.data.settings.WeightUnit
import org.kaziprst.bready.domain.FallbackUnitRenderer
import java.util.Locale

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
        assertTrue(text.contains("Tipo 00 Flour: 600 g (100.0%)"))
        assertTrue(text.contains("Water: 390 g (65.0%)"))
        assertTrue(text.contains("1. Mix (30 min)"))
        assertTrue(text.contains("2. Cold Ferment (24h)"))
    }

    @Test
    fun `formatRecipeAsPlainText applies volume and temperature overrides via renderer`() {
        val recipe = RecipeWithDetails(
            recipe = Recipe(id = 1L, name = "Somun", notes = "Preheat 500°F (260°C), rest at 20°C."),
            ingredients = listOf(
                Ingredient(1L, 1L, "Bread Flour", 600.0, isFlour = true),
                Ingredient(2L, 1L, "Salt", 16.5, isFlour = false)
            ),
            scheduleSteps = listOf(
                ScheduleStep(1L, 1L, 1, "Bake at 260°C", 8, "Bake hot at 500°F (260°C)")
            )
        )
        val settings = AppSettings(
            weightUnit = WeightUnit.KITCHEN_VOLUME,
            ambientTempUnit = TemperatureUnit.CELSIUS,
            ovenTempUnit = TemperatureUnit.FAHRENHEIT
        )
        val text = RecipeShareHelper.formatRecipeAsPlainText(
            recipeWithDetails = recipe,
            settings = settings,
            renderer = FallbackUnitRenderer(Locale.GERMANY)
        )

        assertTrue(text.contains("Preheat 500°F, rest at 20°C."))
        assertTrue(text.contains("Bread Flour: ~5 cups (600 g)"))
        assertTrue(text.contains("Salt: ~2,75 tsp (16,5 g)"))
        assertTrue(text.contains("1. Bake at 500°F (8 min)"))
    }
}
