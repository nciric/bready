package org.kaziprst.bready

import org.kaziprst.bready.data.timer.TimerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerStateTest {

    @Test
    fun `adding minutes pushes targetEndTime and updates total time without resetting elapsed`() {
        val start = 1_000_000L
        val timer = TimerState.startNew(
            label = "Bulk Rise",
            plannedDurationMinutes = 240,
            nowMillis = start
        )

        val checkTime = start + 60 * 60_000L // 60 min elapsed
        assertEquals(60 * 60_000L, timer.elapsedMillis(checkTime))
        assertEquals(180 * 60_000L, timer.remainingMillis(checkTime))
        assertEquals(240, timer.totalTargetMinutes)

        val afterAdd15 = timer.withAddedMinutes(15)
        val afterAdd30 = afterAdd15.withAddedMinutes(30)

        assertEquals(start, afterAdd30.startTimeMillis)
        assertEquals(60 * 60_000L, afterAdd30.elapsedMillis(checkTime))
        assertEquals(225 * 60_000L, afterAdd30.remainingMillis(checkTime))
        assertEquals(45, afterAdd30.totalAddedMinutes)
        assertEquals(285, afterAdd30.totalTargetMinutes)
    }

    @Test
    fun `resetting timer restarts countdown from now and clears added minutes`() {
        val start = 1_000_000L
        val timer = TimerState.startNew("Bake Timer", 60, start)
            .withAddedMinutes(15)

        val resetAt = start + 20 * 60_000L
        val reset = timer.resetFrom(resetAt)

        assertEquals(resetAt, reset.startTimeMillis)
        assertEquals(resetAt + 60 * 60_000L, reset.targetEndTimeMillis)
        assertEquals(0, reset.totalAddedMinutes)
        assertEquals(60, reset.totalTargetMinutes)
    }

    @Test
    fun `overtime produces negative remainingMillis and positive elapsedMillis`() {
        val start = 1_000_000L
        val timer = TimerState.startNew("Bake Timer", 20, start)
        val after25Min = start + 25 * 60_000L

        assertTrue(timer.remainingMillis(after25Min) < 0L)
        assertEquals(-5 * 60_000L, timer.remainingMillis(after25Min))
        assertEquals(25, timer.elapsedMinutes(after25Min))
    }
}
