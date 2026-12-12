package org.kaziprst.bready.data.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.kaziprst.bready.R

class TimerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = TimerPreferences(context)
        val activeState = prefs.load()
        val stageName = intent.getStringExtra(TimerAlarmScheduler.EXTRA_STAGE_NAME)
            ?.takeIf { it.isNotBlank() }
            ?: activeState.label.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.timer_default_custom_stage)

        NotificationHelper.showTimerCompleteNotification(context, stageName)
    }
}
