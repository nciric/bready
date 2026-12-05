package com.example.bready

import com.example.bready.data.timer.TimerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerStateTest {

    @Test
    fun `adding minutes pushes targetEndTime forward without resetting elapsed time`() {
        val start = 1_000_000L
        val timer = TimerState.startNew(
            stageName = "Hands-Off Bulk Fermentation",
            plannedDurationMinutes = 275,
            nowMillis = start,
            recipeId = 1L,
            recipeName = "Whole Wheat",
            stepId = 4L,
            stepOrder = 4
        )

        val checkTime = start + 60 * 60_000L // 60 min elapsed
        assertEquals(60 * 60_000L, timer.elapsedMillis(checkTime))
        assertEquals(215 * 60_000L, timer.remainingMillis(checkTime))

        val afterAdd15 = timer.withAddedMinutes(15)
        val afterAdd30 = afterAdd15.withAddedMinutes(30)

        assertEquals(start, afterAdd30.stageStartTimeMillis)
        assertEquals(60 * 60_000L, afterAdd30.elapsedMillis(checkTime))
        assertEquals(260 * 60_000L, afterAdd30.remainingMillis(checkTime))
        assertEquals(45, afterAdd30.totalAddedMinutes)
    }

    @Test
    fun `overtime produces negative remainingMillis and positive elapsedMillis`() {
        val start = 1_000_000L
        val timer = TimerState.startNew("Bake Covered", 20, start)
        val after25Min = start + 25 * 60_000L

        assertTrue(timer.remainingMillis(after25Min) < 0L)
        assertEquals(-5 * 60_000L, timer.remainingMillis(after25Min))
        assertEquals(25, timer.elapsedMinutes(after25Min))
    }
}
