package com.studytracker.app.domain.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.studytracker.app.MainActivity
import com.studytracker.app.R
import com.studytracker.app.data.system.PermissionChecker
import com.studytracker.app.util.TimeFormatters

class NotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_USAGE = "usage_alerts"
        const val CHANNEL_STUDY = "study_timers"
        const val CHANNEL_FOCUS = "focus_mode"

        const val NOTIF_ID_GLOBAL_ALERT = 1001
        const val NOTIF_ID_STUDY_DONE = 1002
        const val NOTIF_ID_BREAK = 1003
        const val NOTIF_ID_GOAL_DONE = 1004
        const val NOTIF_ID_FOCUS_ACTIVE = 1005
        const val NOTIF_ID_FOCUS_DONE = 1006
        const val NOTIF_ID_STUDY_ACTIVE = 1007
    }

    fun ensureChannels() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val usageChannel = NotificationChannel(
            CHANNEL_USAGE,
            context.getString(R.string.ch_usage_alerts),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            enableVibration(true)
        }
        val studyChannel = NotificationChannel(
            CHANNEL_STUDY,
            context.getString(R.string.ch_study_timers),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            enableVibration(true)
        }
        val focusChannel = NotificationChannel(
            CHANNEL_FOCUS,
            context.getString(R.string.ch_focus_mode),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
        }
        nm.createNotificationChannels(listOf(usageChannel, studyChannel, focusChannel))
    }

    private fun mainPendingIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun canNotify(): Boolean = PermissionChecker.hasNotificationPermission(context)

    fun showGlobalLimitWarning(percent: Int, usedMillis: Long, limitMinutes: Int) {
        if (!canNotify()) return
        val usedStr = TimeFormatters.formatDurationCompact(usedMillis)
        val limitStr = TimeFormatters.formatMinutesCompact(limitMinutes)
        val title = if (percent >= 100) {
            context.getString(R.string.notif_global_done_title)
        } else {
            context.getString(R.string.notif_global_warn_title, percent)
        }
        val body = if (percent >= 100) {
            context.getString(R.string.notif_global_done_body, limitStr)
        } else {
            context.getString(R.string.notif_global_warn_body, usedStr, limitStr)
        }
        notifySafe(
            NOTIF_ID_GLOBAL_ALERT,
            NotificationCompat.Builder(context, CHANNEL_USAGE)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(mainPendingIntent())
                .build()
        )
    }

    fun showAppLimitWarning(packageName: String, appName: String, percent: Int, usedMillis: Long, limitMinutes: Int) {
        if (!canNotify()) return
        val usedStr = TimeFormatters.formatDurationCompact(usedMillis)
        val limitStr = TimeFormatters.formatMinutesCompact(limitMinutes)
        val title = if (percent >= 100) {
            context.getString(R.string.notif_app_done_title, appName)
        } else {
            context.getString(R.string.notif_app_warn_title, appName, percent)
        }
        val body = if (percent >= 100) {
            context.getString(R.string.notif_app_done_body, limitStr)
        } else {
            context.getString(R.string.notif_app_warn_body, appName, usedStr, limitStr)
        }
        val notifId = 2000 + (packageName.hashCode() and 0x7FFF)
        notifySafe(
            notifId,
            NotificationCompat.Builder(context, CHANNEL_USAGE)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(mainPendingIntent())
                .build()
        )
    }

    fun showStudySessionComplete(durationSeconds: Long) {
        if (!canNotify()) return
        val durStr = TimeFormatters.formatDurationCompact(durationSeconds * 1000L)
        notifySafe(
            NOTIF_ID_STUDY_DONE,
            NotificationCompat.Builder(context, CHANNEL_STUDY)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(context.getString(R.string.notif_study_done_title))
                .setContentText(context.getString(R.string.notif_study_done_body, durStr))
                .setAutoCancel(true)
                .setContentIntent(mainPendingIntent())
                .build()
        )
    }

    fun showBreakReminder(breakMinutes: Int) {
        if (!canNotify()) return
        notifySafe(
            NOTIF_ID_BREAK,
            NotificationCompat.Builder(context, CHANNEL_STUDY)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(context.getString(R.string.notif_break_title))
                .setContentText(context.getString(R.string.notif_break_body, breakMinutes))
                .setAutoCancel(true)
                .setContentIntent(mainPendingIntent())
                .build()
        )
    }

    fun showDailyGoalAchieved(goalMinutes: Int) {
        if (!canNotify()) return
        val goalStr = TimeFormatters.formatMinutesCompact(goalMinutes)
        notifySafe(
            NOTIF_ID_GOAL_DONE,
            NotificationCompat.Builder(context, CHANNEL_STUDY)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(context.getString(R.string.notif_goal_done_title))
                .setContentText(context.getString(R.string.notif_goal_done_body, goalStr))
                .setAutoCancel(true)
                .setContentIntent(mainPendingIntent())
                .build()
        )
    }

    fun buildFocusActiveNotification(endWallClockMs: Long): Notification {
        val endLabel = TimeFormatters.formatClockTime(endWallClockMs)
        return NotificationCompat.Builder(context, CHANNEL_FOCUS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.notif_focus_active_title))
            .setContentText(context.getString(R.string.notif_focus_active_body, endLabel))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(mainPendingIntent())
            .build()
    }

    fun buildLimitGuardNotification(): Notification {
        return NotificationCompat.Builder(context, CHANNEL_FOCUS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.notif_limit_guard_title))
            .setContentText(context.getString(R.string.notif_limit_guard_body))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(mainPendingIntent())
            .build()
    }

    fun buildStudyTimerActiveNotification(title: String, remainingLabel: String): Notification {
        return NotificationCompat.Builder(context, CHANNEL_FOCUS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(remainingLabel)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(mainPendingIntent())
            .build()
    }

    fun showFocusSessionComplete() {
        if (!canNotify()) return
        notifySafe(
            NOTIF_ID_FOCUS_DONE,
            NotificationCompat.Builder(context, CHANNEL_STUDY)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(context.getString(R.string.notif_focus_done_title))
                .setContentText(context.getString(R.string.notif_focus_done_body))
                .setAutoCancel(true)
                .setContentIntent(mainPendingIntent())
                .build()
        )
    }

    fun cancel(id: Int) {
        runCatching { NotificationManagerCompat.from(context).cancel(id) }
    }

    private fun notifySafe(id: Int, notification: Notification) {
        if (!canNotify()) return
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently on Android 13+; fail silently without crashing.
        }
    }
}
