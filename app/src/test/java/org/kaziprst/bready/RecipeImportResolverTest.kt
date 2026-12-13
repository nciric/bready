package org.kaziprst.bready

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.kaziprst.bready.data.backup.ImportConflictKind
import org.kaziprst.bready.data.backup.ImportResolutionAction
import org.kaziprst.bready.data.backup.RecipeImportResolver
import org.kaziprst.bready.data.local.entity.Ingredient
import org.kaziprst.bready.data.local.entity.Recipe
import org.kaziprst.bready.data.local.entity.RecipeWithDetails
import org.kaziprst.bready.data.local.entity.ScheduleStep

class RecipeImportResolverTest {

    private fun sampleRecipe(
        id: Long = 0L,
        name: String,
        notes: String = "Notes",
        sharedBy: String? = null,
        flourGrams: Double = 500.0
    ): RecipeWithDetails {
        return RecipeWithDetails(
            recipe = Recipe(id = id, name = name, notes = notes, sharedBy = sharedBy),
            ingredients = listOf(
                Ingredient(1L, id, "00 Flour", flourGrams, isFlour = true),
                Ingredient(2L, id, "Water", 325.0, isFlour = false)
            ),
            scheduleSteps = listOf(
                ScheduleStep(1L, id, 1, "Mix", 15, "Mix well")
            )
        )
    }

    @Test
    fun `classifies new, identical duplicate, and title conflict with smart renames`() {
        val existing = listOf(
            sampleRecipe(id = 1L, name = "00 Pizza Dough", flourGrams = 600.0),
            sampleRecipe(id = 2L, name = "Somun", flourGrams = 500.0)
        )
        val incoming = listOf(
            sampleRecipe(name = "Brioche", sharedBy = "Marko"),
            sampleRecipe(name = "  somun ", flourGrams = 500.0, sharedBy = "Marko"),
            sampleRecipe(name = "00 Pizza Dough", flourGrams = 550.0, sharedBy = "Marko")
        )

        val candidates = RecipeImportResolver.analyze(incoming, existing)
        assertEquals(3, candidates.size)

        assertEquals(ImportConflictKind.NEW, candidates[0].conflictKind)
        assertEquals(ImportResolutionAction.IMPORT_AS_NEW, candidates[0].action)
        assertNull(candidates[0].suggestedRenamedTitle)

        assertEquals(ImportConflictKind.IDENTICAL_DUPLICATE, candidates[1].conflictKind)
        assertEquals(ImportResolutionAction.SKIP, candidates[1].action)
        assertEquals("somun (Marko)", candidates[1].suggestedRenamedTitle)

        assertEquals(ImportConflictKind.TITLE_CONFLICT, candidates[2].conflictKind)
        assertEquals(ImportResolutionAction.KEEP_BOTH_RENAMED, candidates[2].action)
        assertEquals("00 Pizza Dough (Marko)", candidates[2].suggestedRenamedTitle)
    }

    @Test
    fun `falls back to numbered suffix when sender name is absent or already taken`() {
        val claimed = setOf("00 pizza dough", "00 pizza dough (marko)", "00 pizza dough (2)")

        assertEquals(
            "00 Pizza Dough (Marko 2)",
            RecipeImportResolver.generateUniqueTitle("00 Pizza Dough", "Marko", claimed)
        )
        assertEquals(
            "00 Pizza Dough (3)",
            RecipeImportResolver.generateUniqueTitle("00 Pizza Dough", null, claimed)
        )
    }

    @Test
    fun `handles intra-batch duplicate titles cleanly and builds replace vs insert plan`() {
        val existing = listOf(
            sampleRecipe(id = 10L, name = "Pizza", flourGrams = 600.0)
        )
        val incoming = listOf(
            sampleRecipe(name = "Pizza", flourGrams = 550.0, sharedBy = "Ana"),
            sampleRecipe(name = "Pizza", flourGrams = 520.0, sharedBy = "Ana"),
            sampleRecipe(name = "Focaccia", flourGrams = 400.0, sharedBy = "Ana")
        )

        val analyzed = RecipeImportResolver.analyze(incoming, existing)
        assertEquals("Pizza (Ana)", analyzed[0].suggestedRenamedTitle)
        assertEquals("Pizza (Ana 2)", analyzed[1].suggestedRenamedTitle)

        // Choose REPLACE on first conflict, KEEP_BOTH on second, IMPORT on third
        val edited = listOf(
            analyzed[0].copy(action = ImportResolutionAction.REPLACE_EXISTING),
            analyzed[1].copy(action = ImportResolutionAction.KEEP_BOTH_RENAMED),
            analyzed[2]
        )

        val plan = RecipeImportResolver.buildOperations(edited, existing)
        assertEquals(1, plan.replacements.size)
        assertEquals(10L, plan.replacements[0].first)
        assertEquals("Ana", plan.replacements[0].second.recipe.sharedBy)

        assertEquals(2, plan.inserts.size)
        assertEquals("Pizza (Ana 2)", plan.inserts[0].recipe.name)
        assertEquals("Focaccia", plan.inserts[1].recipe.name)
    }
}
