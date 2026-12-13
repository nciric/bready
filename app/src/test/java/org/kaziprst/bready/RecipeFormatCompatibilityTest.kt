package org.kaziprst.bready

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.kaziprst.bready.data.backup.RecipeBackupSerializer
import org.kaziprst.bready.data.backup.RecipeParseResult
import org.kaziprst.bready.data.local.entity.Ingredient
import org.kaziprst.bready.data.local.entity.Recipe
import org.kaziprst.bready.data.local.entity.RecipeWithDetails
import org.kaziprst.bready.data.local.entity.ScheduleStep

class RecipeFormatCompatibilityTest {

    @Test
    fun `legacy v1 backup without version metadata or sharedBy parses cleanly`() {
        val legacyJson = """
            {
              "version": 1,
              "exportedAtMillis": 1700000000000,
              "recipes": [
                {
                  "name": "Legacy Sourdough",
                  "notes": "Old export",
                  "ingredients": [
                    { "name": "Flour", "weightGrams": 500.0, "isFlour": true }
                  ],
                  "scheduleSteps": [
                    { "stepOrder": 1, "stageName": "Bake", "plannedDurationMinutes": 35, "notes": "Hot" }
                  ]
                }
              ]
            }
        """.trimIndent()

        val result = RecipeBackupSerializer.parseShareOrBackup(legacyJson, currentAppVersionCode = 4)
        assertTrue(result is RecipeParseResult.Success)
        val success = result as RecipeParseResult.Success
        assertFalse(success.isFromNewerVersion)
        assertEquals(1, success.recipes.size)
        assertEquals("Legacy Sourdough", success.recipes[0].recipe.name)
        assertEquals(null, success.recipes[0].recipe.sharedBy)
    }

    @Test
    fun `newer additive payload ignores unknown fields and flags isFromNewerVersion`() {
        val futureAdditiveJson = """
            {
              "app": "bready",
              "version": 2,
              "minFormatVersion": 1,
              "appVersionName": "2.0",
              "appVersionCode": 12,
              "sharedBy": "Nebojša",
              "futureTopLevelField": true,
              "recipes": [
                {
                  "name": "Future Focaccia",
                  "notes": "Rosemary",
                  "ovenTempC": 230,
                  "tags": ["flatbread", "olive-oil"],
                  "ingredients": [
                    { "name": "Bread Flour", "weightGrams": 500.0, "isFlour": true, "brand": "Caputo" }
                  ],
                  "scheduleSteps": [
                    { "stepOrder": 1, "stageName": "Proof", "plannedDurationMinutes": 120, "notes": "Warm" }
                  ]
                }
              ]
            }
        """.trimIndent()

        val result = RecipeBackupSerializer.parseShareOrBackup(futureAdditiveJson, currentAppVersionCode = 4)
        assertTrue(result is RecipeParseResult.Success)
        val success = result as RecipeParseResult.Success
        assertTrue(success.isFromNewerVersion)
        assertEquals("2.0", success.sourceAppVersionName)
        assertEquals("Nebojša", success.recipes[0].recipe.sharedBy)
        assertEquals("Future Focaccia", success.recipes[0].recipe.name)
    }

    @Test
    fun `breaking future minFormatVersion returns UnsupportedFormatVersion`() {
        val breakingFutureJson = """
            {
              "app": "bready",
              "version": 3,
              "minFormatVersion": 2,
              "appVersionName": "3.0",
              "appVersionCode": 30,
              "recipes": []
            }
        """.trimIndent()

        val result = RecipeBackupSerializer.parseShareOrBackup(breakingFutureJson, currentAppVersionCode = 4)
        assertTrue(result is RecipeParseResult.UnsupportedFormatVersion)
        val unsupported = result as RecipeParseResult.UnsupportedFormatVersion
        assertEquals(2, unsupported.requiredVersion)
        assertEquals("3.0", unsupported.sourceAppVersionName)
    }

    @Test
    fun `exportToJson preserves sharedBy attribution on round trip`() {
        val recipe = RecipeWithDetails(
            recipe = Recipe(id = 1L, name = "Somun", notes = "Puffy", sharedBy = null),
            ingredients = listOf(Ingredient(1L, 1L, "Flour", 500.0, true)),
            scheduleSteps = listOf(ScheduleStep(1L, 1L, 1, "Bake", 8, "260C"))
        )

        val json = RecipeBackupSerializer.exportToJson(
            recipes = listOf(recipe),
            sharedBy = "Nebojša",
            appVersionName = "1.3",
            appVersionCode = 4
        )
        val parsed = RecipeBackupSerializer.parseShareOrBackup(json, currentAppVersionCode = 4)
        assertTrue(parsed is RecipeParseResult.Success)
        val success = parsed as RecipeParseResult.Success
        assertFalse(success.isFromNewerVersion)
        assertEquals("Nebojša", success.recipes[0].recipe.sharedBy)
    }
}
