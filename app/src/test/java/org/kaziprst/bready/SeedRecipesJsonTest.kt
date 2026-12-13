package org.kaziprst.bready

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.kaziprst.bready.data.backup.RecipeBackupSerializer
import java.io.File

class SeedRecipesJsonTest {

    @Test
    fun `bundled seed_recipes json parses cleanly with all 6 starter recipes`() {
        val rawFile = File("src/main/res/raw/seed_recipes.json")
        assertTrue("Expected seed_recipes.json at ${rawFile.absolutePath}", rawFile.exists())

        val entries = RecipeBackupSerializer.importSeedEntries(rawFile.readText(Charsets.UTF_8))
        assertEquals(6, entries.size)

        val expectedIds = listOf(
            "whole_wheat_sourdough",
            "60_40_sourdough",
            "pizza_00_yeast",
            "pizza_00_sourdough",
            "lepinja_somun_yeast",
            "lepinja_somun_sourdough"
        )
        assertEquals(expectedIds, entries.map { it.seedId })

        val expectedTotals = mapOf(
            "whole_wheat_sourdough" to 1505.0,
            "60_40_sourdough" to 1465.0,
            "pizza_00_yeast" to 1020.0,
            "pizza_00_sourdough" to 1028.0,
            "lepinja_somun_yeast" to 873.5,
            "lepinja_somun_sourdough" to 870.0
        )

        for (entry in entries) {
            val details = entry.recipeWithDetails
            val totalFlour = details.ingredients.filter { it.isFlour }.sumOf { it.weightGrams }
            val totalDough = details.ingredients.sumOf { it.weightGrams }
            assertTrue("${entry.seedId} should have flour ingredients", totalFlour > 0.0)
            assertTrue("${entry.seedId} should have schedule steps", details.orderedSteps.isNotEmpty())
            assertEquals(
                "Total dough weight mismatch for ${entry.seedId}",
                expectedTotals.getValue(entry.seedId),
                totalDough,
                0.001
            )
            details.orderedSteps.forEachIndexed { idx, step ->
                assertEquals(idx + 1, step.stepOrder)
                assertTrue(step.plannedDurationMinutes >= 1)
            }
        }
    }

    @Test
    fun `exportToJson omits null seedId field`() {
        val rawFile = File("src/main/res/raw/seed_recipes.json")
        val imported = RecipeBackupSerializer.importFromJson(rawFile.readText(Charsets.UTF_8))
        val exported = RecipeBackupSerializer.exportToJson(imported.take(1))
        assertFalse("Exported backup JSON should not contain null seedId", exported.contains("seedId"))
    }
}
