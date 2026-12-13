package org.kaziprst.bready

import org.junit.Assert.assertEquals
import org.junit.Test
import org.kaziprst.bready.ui.recipes.moveItemInList

class RecipeOrderTest {

    @Test
    fun `moveItemInList moves item up and down accurately`() {
        val initial = listOf(10L, 20L, 30L, 40L)

        assertEquals(listOf(20L, 10L, 30L, 40L), moveItemInList(initial, 1, 0))
        assertEquals(listOf(10L, 30L, 20L, 40L), moveItemInList(initial, 1, 2))
        assertEquals(listOf(40L, 10L, 20L, 30L), moveItemInList(initial, 3, 0))
        assertEquals(listOf(20L, 30L, 40L, 10L), moveItemInList(initial, 0, 3))
    }

    @Test
    fun `moveItemInList returns original list on invalid or no-op indices`() {
        val initial = listOf(1L, 2L, 3L)

        assertEquals(initial, moveItemInList(initial, 1, 1))
        assertEquals(initial, moveItemInList(initial, -1, 1))
        assertEquals(initial, moveItemInList(initial, 0, 5))
        assertEquals(emptyList<Long>(), moveItemInList(emptyList<Long>(), 0, 0))
    }
}
