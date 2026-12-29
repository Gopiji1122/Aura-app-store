package com.studytracker.app.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.studytracker.app.receiver.SessionAlarmReceiver

object AlarmScheduler {
    const val ACTION_FOCUS_ENDED = "com.studytracker.app.ACTION_FOCUS_ENDED"
    const val ACTION_STUDY_TIMER_ENDED = "com.studytracker.app.ACTION_STUDY_TIMER_ENDED"

    private const val REQ_FOCUS_END = 3001
    private const val REQ_STUDY_END = 3002

    fun scheduleFocusEnd(context: Context, triggerAtWallMs: Long) {
        schedule(context, triggerAtWallMs, ACTION_FOCUS_ENDED, REQ_FOCUS_END)
    }

    fun cancelFocusEnd(context: Context) {
        cancel(context, ACTION_FOCUS_ENDED, REQ_FOCUS_END)
    }

    fun scheduleStudyTimerEnd(context: Context, triggerAtWallMs: Long) {
        schedule(context, triggerAtWallMs, ACTION_STUDY_TIMER_ENDED, REQ_STUDY_END)
    }

    fun cancelStudyTimerEnd(context: Context) {
        cancel(context, ACTION_STUDY_TIMER_ENDED, REQ_STUDY_END)
    }

    private fun schedule(context: Context, triggerAtWallMs: Long, action: String, reqCode: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = pendingIntent(context, action, reqCode)
        val safeTime = maxOf(triggerAtWallMs, System.currentTimeMillis() + 1_000L)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (am.canScheduleExactAlarms()) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTime, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTime, pi)
                }
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTime, pi)
            }
        }.onFailure {
            runCatching { am.set(AlarmManager.RTC_WAKEUP, safeTime, pi) }
        }
    }

    private fun cancel(context: Context, action: String, reqCode: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching { am.cancel(pendingIntent(context, action, reqCode)) }
    }

    private fun pendingIntent(context: Context, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, SessionAlarmReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
