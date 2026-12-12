package org.kaziprst.bready.data.timer

import android.content.Context
import androidx.core.content.edit

class TimerPreferences(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): TimerState {
        val isActive = prefs.getBoolean(KEY_IS_ACTIVE, false)
        if (!isActive) return TimerState()
        return TimerState(
            isActive = true,
            label = prefs.getString(KEY_LABEL, "") ?: "",
            plannedDurationMinutes = prefs.getInt(KEY_PLANNED_MINUTES, 0),
            startTimeMillis = prefs.getLong(KEY_START_MILLIS, 0L),
            targetEndTimeMillis = prefs.getLong(KEY_TARGET_END_MILLIS, 0L),
            totalAddedMinutes = prefs.getInt(KEY_ADDED_MINUTES, 0)
        )
    }

    fun save(state: TimerState) {
        if (!state.isActive) {
            clear()
            return
        }
        prefs.edit {
            putBoolean(KEY_IS_ACTIVE, true)
            putString(KEY_LABEL, state.label)
            putInt(KEY_PLANNED_MINUTES, state.plannedDurationMinutes)
            putLong(KEY_START_MILLIS, state.startTimeMillis)
            putLong(KEY_TARGET_END_MILLIS, state.targetEndTimeMillis)
            putInt(KEY_ADDED_MINUTES, state.totalAddedMinutes)
        }
    }

    fun registerListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    fun clear() {
        prefs.edit { clear() }
    }

    private companion object {
        const val PREFS_NAME = "bready_timer_prefs"
        const val KEY_IS_ACTIVE = "is_active"
        const val KEY_LABEL = "stage_name"
        const val KEY_PLANNED_MINUTES = "planned_minutes"
        const val KEY_START_MILLIS = "start_millis"
        const val KEY_TARGET_END_MILLIS = "target_end_millis"
        const val KEY_ADDED_MINUTES = "added_minutes"
    }
}
