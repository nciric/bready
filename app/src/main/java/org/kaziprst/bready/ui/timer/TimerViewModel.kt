package org.kaziprst.bready.ui.timer

import android.content.Context
import org.kaziprst.bready.R
import org.kaziprst.bready.data.timer.NotificationHelper
import org.kaziprst.bready.data.timer.TimerAlarmScheduler
import org.kaziprst.bready.data.timer.TimerPreferences
import org.kaziprst.bready.data.timer.TimerState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

data class TimerUiState(
    val timer: TimerState = TimerState(),
    val nowMillis: Long = System.currentTimeMillis(),
    val labelInput: String = "",
    val durationMinutesInput: String = "60",
    val usedExactAlarm: Boolean = true
) {
    val remainingMillis: Long
        get() = if (timer.isActive) timer.remainingMillis(nowMillis) else 0L

    val elapsedMillis: Long
        get() = if (timer.isActive) timer.elapsedMillis(nowMillis) else 0L

    val isOvertime: Boolean
        get() = timer.isActive && remainingMillis < 0L
}

class TimerViewModel(
    private val timerPreferences: TimerPreferences,
    private val alarmScheduler: TimerAlarmScheduler,
    private val appContext: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        TimerUiState(
            timer = timerPreferences.load(),
            nowMillis = System.currentTimeMillis(),
            usedExactAlarm = alarmScheduler.canScheduleExact()
        )
    )
    val uiState: StateFlow<TimerUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            while (true) {
                delay(500L)
                if (_uiState.value.timer.isActive) {
                    _uiState.update { it.copy(nowMillis = System.currentTimeMillis()) }
                }
            }
        }
    }

    fun updateLabelInput(name: String) {
        _uiState.update { it.copy(labelInput = name) }
    }

    fun updateDurationInput(text: String) {
        _uiState.update { it.copy(durationMinutesInput = text) }
    }

    fun selectPresetMinutes(minutes: Int) {
        _uiState.update { it.copy(durationMinutesInput = minutes.toString()) }
    }

    fun startTimer() {
        val state = _uiState.value
        val label = state.labelInput.trim().ifEmpty {
            appContext.getString(R.string.timer_default_custom_stage)
        }
        val minutes = state.durationMinutesInput.toIntOrNull()?.coerceAtLeast(1) ?: 60
        val now = System.currentTimeMillis()
        val newState = TimerState.startNew(
            label = label,
            plannedDurationMinutes = minutes,
            nowMillis = now
        )
        NotificationHelper.cancelTimerNotification(appContext)
        timerPreferences.save(newState)
        val exact = alarmScheduler.schedule(newState.targetEndTimeMillis, newState.label)
        _uiState.update {
            it.copy(
                timer = newState,
                nowMillis = now,
                usedExactAlarm = exact
            )
        }
    }

    fun addMinutes(minutes: Int) {
        val current = _uiState.value.timer
        if (!current.isActive) return
        val updated = current.withAddedMinutes(minutes)
        NotificationHelper.cancelTimerNotification(appContext)
        timerPreferences.save(updated)
        val exact = alarmScheduler.schedule(updated.targetEndTimeMillis, updated.label)
        _uiState.update {
            it.copy(
                timer = updated,
                nowMillis = System.currentTimeMillis(),
                usedExactAlarm = exact
            )
        }
    }

    fun resetTimer() {
        val current = _uiState.value.timer
        if (!current.isActive) return
        val now = System.currentTimeMillis()
        val reset = current.resetFrom(now)
        NotificationHelper.cancelTimerNotification(appContext)
        timerPreferences.save(reset)
        val exact = alarmScheduler.schedule(reset.targetEndTimeMillis, reset.label)
        _uiState.update {
            it.copy(
                timer = reset,
                nowMillis = now,
                usedExactAlarm = exact
            )
        }
    }

    fun clearTimer() {
        alarmScheduler.cancel()
        NotificationHelper.cancelTimerNotification(appContext)
        timerPreferences.clear()
        _uiState.update {
            it.copy(
                timer = TimerState(),
                nowMillis = System.currentTimeMillis()
            )
        }
    }
}
