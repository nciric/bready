package org.kaziprst.bready.data.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import org.kaziprst.bready.MainActivity

class TimerAlarmScheduler(private val context: Context) {

    private val alarmManager: AlarmManager? =
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    /**
     * Schedules an exact alarm for [targetEndTimeMillis] using [AlarmManager.setAlarmClock]
     * so it fires on time even in Doze/Bedtime mode without requiring SCHEDULE_EXACT_ALARM.
     */
    fun schedule(targetEndTimeMillis: Long, stageName: String): Boolean {
        val manager = alarmManager ?: return false
        val pendingIntent = buildPendingIntent(stageName)
        manager.cancel(pendingIntent)

        val triggerAt = targetEndTimeMillis.coerceAtLeast(System.currentTimeMillis() + 500L)
        return try {
            val showIntent = PendingIntent.getActivity(
                context,
                SHOW_REQUEST_CODE,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(NotificationHelper.EXTRA_OPEN_TIMER, true)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            manager.setAlarmClock(
                AlarmManager.AlarmClockInfo(triggerAt, showIntent),
                pendingIntent
            )
            true
        } catch (_: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !manager.canScheduleExactAlarms()) {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                false
            } else {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                true
            }
        }
    }

    fun canScheduleExact(): Boolean {
        return alarmManager != null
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
        private const val SHOW_REQUEST_CODE = 4202
    }
}
