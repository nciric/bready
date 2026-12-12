package org.kaziprst.bready.data.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

class TimerAlarmScheduler(private val context: Context) {

    private val alarmManager: AlarmManager? =
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    /**
     * Schedules an alarm for [targetEndTimeMillis].
     * Returns true if exact scheduling was used, false if it fell back to inexact scheduling.
     */
    fun schedule(targetEndTimeMillis: Long, stageName: String): Boolean {
        val manager = alarmManager ?: return false
        val pendingIntent = buildPendingIntent(stageName)
        manager.cancel(pendingIntent)

        val triggerAt = targetEndTimeMillis.coerceAtLeast(System.currentTimeMillis() + 500L)
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            manager.canScheduleExactAlarms()
        } else {
            true
        }

        return if (canExact) {
            try {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                true
            } catch (_: SecurityException) {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                false
            }
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            false
        }
    }

    fun canScheduleExact(): Boolean {
        val manager = alarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            manager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun cancel() {
        val manager = alarmManager ?: return
        manager.cancel(buildPendingIntent(""))
    }

    private fun buildPendingIntent(stageName: String): PendingIntent {
        val intent = Intent(context, TimerAlarmReceiver::class.java).apply {
            action = ACTION_STAGE_TIMER_ALARM
            putExtra(EXTRA_STAGE_NAME, stageName)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val ACTION_STAGE_TIMER_ALARM = "org.kaziprst.bready.ACTION_STAGE_TIMER_ALARM"
        const val EXTRA_STAGE_NAME = "extra_stage_name"
        private const val REQUEST_CODE = 4201
    }
}
