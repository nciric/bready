package org.kaziprst.bready.data.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.kaziprst.bready.R

class TimerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_SILENCE_ALARM -> {
                NotificationHelper.cancelTimerNotification(context)
            }

            ACTION_ADD_MINUTES -> {
                val minutes = intent.getIntExtra(EXTRA_ADD_MINUTES, 0)
                NotificationHelper.cancelTimerNotification(context)
                if (minutes > 0) {
                    val prefs = TimerPreferences(context)
                    val current = prefs.load()
                    if (current.isActive) {
                        val updated = current.withAddedMinutes(minutes)
                        prefs.save(updated)
                        TimerAlarmScheduler(context).schedule(
                            updated.targetEndTimeMillis,
                            updated.label
                        )
                    }
                }
            }

            else -> {
                val prefs = TimerPreferences(context)
                val activeState = prefs.load()
                val stageName = intent.getStringExtra(TimerAlarmScheduler.EXTRA_STAGE_NAME)
                    ?.takeIf { it.isNotBlank() }
                    ?: activeState.label.takeIf { it.isNotBlank() }
                    ?: context.getString(R.string.timer_default_custom_stage)

                NotificationHelper.showTimerCompleteNotification(context, stageName)
            }
        }
    }

    companion object {
        const val ACTION_SILENCE_ALARM = "org.kaziprst.bready.ACTION_SILENCE_ALARM"
        const val ACTION_ADD_MINUTES = "org.kaziprst.bready.ACTION_ADD_MINUTES"
        const val EXTRA_ADD_MINUTES = "extra_add_minutes"
    }
}
