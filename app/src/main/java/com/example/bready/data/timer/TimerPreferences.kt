package com.example.bready.data.timer

import android.content.Context
import androidx.core.content.edit

class TimerPreferences(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): TimerState {
        val isActive = prefs.getBoolean(KEY_IS_ACTIVE, false)
        if (!isActive) return TimerState()
        val recipeId = prefs.getLong(KEY_RECIPE_ID, -1L).takeIf { it > 0L }
        val stepId = prefs.getLong(KEY_STEP_ID, -1L).takeIf { it > 0L }
        val stepOrder = prefs.getInt(KEY_STEP_ORDER, -1).takeIf { it > 0 }
        return TimerState(
            isActive = true,
            stageName = prefs.getString(KEY_STAGE_NAME, "") ?: "",
            plannedDurationMinutes = prefs.getInt(KEY_PLANNED_MINUTES, 0),
            stageStartTimeMillis = prefs.getLong(KEY_START_MILLIS, 0L),
            targetEndTimeMillis = prefs.getLong(KEY_TARGET_END_MILLIS, 0L),
            totalAddedMinutes = prefs.getInt(KEY_ADDED_MINUTES, 0),
            recipeId = recipeId,
            recipeName = prefs.getString(KEY_RECIPE_NAME, null),
            stepId = stepId,
            stepOrder = stepOrder
        )
    }

    fun save(state: TimerState) {
        if (!state.isActive) {
            clear()
            return
        }
        prefs.edit {
            putBoolean(KEY_IS_ACTIVE, true)
            putString(KEY_STAGE_NAME, state.stageName)
            putInt(KEY_PLANNED_MINUTES, state.plannedDurationMinutes)
            putLong(KEY_START_MILLIS, state.stageStartTimeMillis)
            putLong(KEY_TARGET_END_MILLIS, state.targetEndTimeMillis)
            putInt(KEY_ADDED_MINUTES, state.totalAddedMinutes)
            putLong(KEY_RECIPE_ID, state.recipeId ?: -1L)
            putString(KEY_RECIPE_NAME, state.recipeName)
            putLong(KEY_STEP_ID, state.stepId ?: -1L)
            putInt(KEY_STEP_ORDER, state.stepOrder ?: -1)
        }
    }

    fun clear() {
        prefs.edit { clear() }
    }

    private companion object {
        const val PREFS_NAME = "bready_timer_prefs"
        const val KEY_IS_ACTIVE = "is_active"
        const val KEY_STAGE_NAME = "stage_name"
        const val KEY_PLANNED_MINUTES = "planned_minutes"
        const val KEY_START_MILLIS = "start_millis"
        const val KEY_TARGET_END_MILLIS = "target_end_millis"
        const val KEY_ADDED_MINUTES = "added_minutes"
        const val KEY_RECIPE_ID = "recipe_id"
        const val KEY_RECIPE_NAME = "recipe_name"
        const val KEY_STEP_ID = "step_id"
        const val KEY_STEP_ORDER = "step_order"
    }
}
