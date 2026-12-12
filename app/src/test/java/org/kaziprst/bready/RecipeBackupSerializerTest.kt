package org.kaziprst.bready

import org.kaziprst.bready.data.backup.RecipeBackupSerializer
import org.kaziprst.bready.data.local.entity.Ingredient
import org.kaziprst.bready.data.local.entity.Recipe
import org.kaziprst.bready.data.local.entity.RecipeWithDetails
import org.kaziprst.bready.data.local.entity.ScheduleStep
import org.junit.Assert.assertEquals
import org.junit.Test

class RecipeBackupSerializerTest {

    @Test
    fun `export and import round trip preserves recipes ingredients and steps`() {
        val sample = RecipeWithDetails(
            recipe = Recipe(
                id = 42L,
                name = "100% Home-Milled Whole Wheat Sourdough",
                notes = "Total dough weight: 1505g.",
                createdAt = 1000L,
                updatedAt = 2000L
            ),
            ingredients = listOf(
                Ingredient(1L, 42L, "Home-Milled Whole Wheat Flour", 750.0, isFlour = true),
                Ingredient(2L, 42L, "Water", 580.0, isFlour = false),
                Ingredient(3L, 42L, "Salt", 15.0, isFlour = false)
            ),
            scheduleSteps = listOf(
                ScheduleStep(2L, 42L, 2, "Autolyse", 60, "Rest 60 min"),
                ScheduleStep(1L, 42L, 1, "Feed Starter", 240, "Mix levain")
            )
        )

        val json = RecipeBackupSerializer.exportToJson(listOf(sample), exportedAtMillis = 5000L)
        val imported = RecipeBackupSerializer.importFromJson(json)

        assertEquals(1, imported.size)
        val restored = imported.first()
        assertEquals(0L, restored.recipe.id)
        assertEquals("100% Home-Milled Whole Wheat Sourdough", restored.recipe.name)
        assertEquals("Total dough weight: 1505g.", restored.recipe.notes)
        assertEquals(3, restored.ingredients.size)
        assertEquals(true, restored.ingredients[0].isFlour)
        assertEquals(750.0, restored.ingredients[0].weightGrams, 0.001)

        assertEquals(2, restored.scheduleSteps.size)
        assertEquals(1, restored.scheduleSteps[0].stepOrder)
        assertEquals("Feed Starter", restored.scheduleSteps[0].stageName)
        assertEquals(2, restored.scheduleSteps[1].stepOrder)
        assertEquals("Autolyse", restored.scheduleSteps[1].stageName)
    }
}
