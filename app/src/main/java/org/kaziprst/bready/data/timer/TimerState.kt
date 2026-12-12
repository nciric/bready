package org.kaziprst.bready.data.timer

import kotlin.math.roundToInt

data class TimerState(
    val isActive: Boolean = false,
    val label: String = "",
    val plannedDurationMinutes: Int = 0,
    val startTimeMillis: Long = 0L,
    val targetEndTimeMillis: Long = 0L,
    val totalAddedMinutes: Int = 0
) {
    val totalTargetMinutes: Int
        get() = (plannedDurationMinutes + totalAddedMinutes).coerceAtLeast(0)

    fun remainingMillis(nowMillis: Long): Long = targetEndTimeMillis - nowMillis

    fun elapsedMillis(nowMillis: Long): Long = (nowMillis - startTimeMillis).coerceAtLeast(0L)

    fun elapsedMinutes(nowMillis: Long): Int =
        (elapsedMillis(nowMillis) / 60_000.0).roundToInt()

    fun withAddedMinutes(minutes: Int): TimerState {
        if (!isActive || minutes <= 0) return this
        return copy(
            targetEndTimeMillis = targetEndTimeMillis + minutes * 60_000L,
            totalAddedMinutes = totalAddedMinutes + minutes
        )
    }

    fun resetFrom(nowMillis: Long): TimerState {
        if (!isActive) return this
        val safeMinutes = plannedDurationMinutes.coerceAtLeast(1)
        return copy(
            startTimeMillis = nowMillis,
            targetEndTimeMillis = nowMillis + safeMinutes * 60_000L,
            totalAddedMinutes = 0
        )
    }

    companion object {
        fun startNew(
            label: String,
            plannedDurationMinutes: Int,
            nowMillis: Long
        ): TimerState {
            val safeMinutes = plannedDurationMinutes.coerceAtLeast(1)
            return TimerState(
                isActive = true,
                label = label,
                plannedDurationMinutes = safeMinutes,
                startTimeMillis = nowMillis,
                targetEndTimeMillis = nowMillis + safeMinutes * 60_000L,
                totalAddedMinutes = 0
            )
        }
    }
}
