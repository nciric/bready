package com.example.bready.ui.timer

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.bready.R
import com.example.bready.data.local.entity.ScheduleStep
import com.example.bready.data.repository.RecipeRepository
import com.example.bready.data.timer.NotificationHelper
import com.example.bready.data.timer.TimerAlarmScheduler
import com.example.bready.data.timer.TimerPreferences
import com.example.bready.data.timer.TimerState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TimerUiState(
    val timer: TimerState = TimerState(),
    val nowMillis: Long = System.currentTimeMillis(),
    val customStageName: String = "",
    val customDurationText: String = "45",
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
    private val repository: RecipeRepository,
    private val timerPreferences: TimerPreferences,
    private val alarmScheduler: TimerAlarmScheduler,
    private val appContext: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        TimerUiState(
            timer = timerPreferences.load(),
            nowMillis = System.currentTimeMillis(),
            customStageName = appContext.getString(R.string.timer_default_custom_stage),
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

    fun updateCustomStageName(name: String) {
        _uiState.update { it.copy(customStageName = name) }
    }

    fun updateCustomDurationText(text: String) {
        _uiState.update { it.copy(customDurationText = text) }
    }

    fun startFromRecipeStep(
        recipeId: Long,
        recipeName: String,
        step: ScheduleStep
    ) {
        startTimerInternal(
            stageName = step.stageName,
            plannedDurationMinutes = step.plannedDurationMinutes,
            recipeId = recipeId,
            recipeName = recipeName,
            stepId = step.id,
            stepOrder = step.stepOrder
        )
    }

    fun startCustomTimer() {
        val state = _uiState.value
        val stageName = state.customStageName.trim().ifEmpty {
            appContext.getString(R.string.timer_default_custom_stage)
        }
        val minutes = state.customDurationText.toIntOrNull()?.coerceAtLeast(1) ?: 1
        startTimerInternal(
            stageName = stageName,
            plannedDurationMinutes = minutes,
            recipeId = null,
            recipeName = null,
            stepId = null,
            stepOrder = null
        )
    }

    private fun startTimerInternal(
        stageName: String,
        plannedDurationMinutes: Int,
        recipeId: Long?,
        recipeName: String?,
        stepId: Long?,
        stepOrder: Int?
    ) {
        val now = System.currentTimeMillis()
        val newState = TimerState.startNew(
            stageName = stageName,
            plannedDurationMinutes = plannedDurationMinutes,
            nowMillis = now,
            recipeId = recipeId,
            recipeName = recipeName,
            stepId = stepId,
            stepOrder = stepOrder
        )
        NotificationHelper.cancelTimerNotification(appContext)
        timerPreferences.save(newState)
        val exact = alarmScheduler.schedule(newState.targetEndTimeMillis, newState.stageName)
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
        val exact = alarmScheduler.schedule(updated.targetEndTimeMillis, updated.stageName)
        _uiState.update {
            it.copy(
                timer = updated,
                nowMillis = System.currentTimeMillis(),
                usedExactAlarm = exact
            )
        }
    }

    fun finishAndLogStage(onCompleted: (stageName: String, elapsedMinutes: Int, loggedToRecipe: Boolean) -> Unit) {
        val current = _uiState.value.timer
        if (!current.isActive) return
        val now = System.currentTimeMillis()
        val elapsedMins = current.elapsedMinutes(now)
        val linkedRecipeId = current.recipeId

        alarmScheduler.cancel()
        NotificationHelper.cancelTimerNotification(appContext)
        timerPreferences.clear()

        _uiState.update {
            it.copy(
                timer = TimerState(),
                nowMillis = now
            )
        }

        if (linkedRecipeId != null) {
            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(now))
            val bakeLogLine = appContext.getString(
                R.string.timer_bake_log_entry,
                timestamp,
                current.stageName,
                elapsedMins,
                current.plannedDurationMinutes,
                current.totalAddedMinutes
            )
            val stepLogLine = appContext.getString(
                R.string.timer_step_log_entry,
                timestamp,
                elapsedMins,
                current.totalAddedMinutes
            )
            viewModelScope.launch {
                repository.appendBakeLog(
                    recipeId = linkedRecipeId,
                    stepId = current.stepId,
                    bakeLogLine = bakeLogLine,
                    stepLogLine = stepLogLine
                )
                onCompleted(current.stageName, elapsedMins, true)
            }
        } else {
            onCompleted(current.stageName, elapsedMins, false)
        }
    }

    fun discardTimer() {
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

    fun refreshAlarmCapability() {
        _uiState.update {
            it.copy(usedExactAlarm = alarmScheduler.canScheduleExact())
        }
    }
}
