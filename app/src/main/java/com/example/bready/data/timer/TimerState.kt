package com.example.bready.data.timer

import kotlin.math.roundToInt

data class TimerState(
    val isActive: Boolean = false,
    val stageName: String = "",
    val plannedDurationMinutes: Int = 0,
    val stageStartTimeMillis: Long = 0L,
    val targetEndTimeMillis: Long = 0L,
    val totalAddedMinutes: Int = 0,
    val recipeId: Long? = null,
    val recipeName: String? = null,
    val stepId: Long? = null,
    val stepOrder: Int? = null
) {
    fun remainingMillis(nowMillis: Long): Long = targetEndTimeMillis - nowMillis

    fun elapsedMillis(nowMillis: Long): Long = (nowMillis - stageStartTimeMillis).coerceAtLeast(0L)

    fun elapsedMinutes(nowMillis: Long): Int =
        (elapsedMillis(nowMillis) / 60_000.0).roundToInt()

    fun withAddedMinutes(minutes: Int): TimerState {
        if (!isActive || minutes <= 0) return this
        return copy(
            targetEndTimeMillis = targetEndTimeMillis + minutes * 60_000L,
            totalAddedMinutes = totalAddedMinutes + minutes
        )
    }

    companion object {
        fun startNew(
            stageName: String,
            plannedDurationMinutes: Int,
            nowMillis: Long,
            recipeId: Long? = null,
            recipeName: String? = null,
            stepId: Long? = null,
            stepOrder: Int? = null
        ): TimerState {
            val safeMinutes = plannedDurationMinutes.coerceAtLeast(1)
            return TimerState(
                isActive = true,
                stageName = stageName,
                plannedDurationMinutes = safeMinutes,
                stageStartTimeMillis = nowMillis,
                targetEndTimeMillis = nowMillis + safeMinutes * 60_000L,
                totalAddedMinutes = 0,
                recipeId = recipeId,
                recipeName = recipeName,
                stepId = stepId,
                stepOrder = stepOrder
            )
        }
    }
}
