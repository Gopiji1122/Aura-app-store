package com.studytracker.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.studytracker.app.StudyTrackerApp
import com.studytracker.app.service.StudyTimerService
import com.studytracker.app.worker.UsageSyncWorker
import kotlinx.coroutines.launch

/**
 * Recovers active Focus Mode sessions, running Study Timers, alarms, and periodic sync
 * after reboot, app upgrade, manual clock adjustment, or timezone change.
 */
class BootAndTimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val supported = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED
        )
        if (action !in supported) return

        val app = context.applicationContext as? StudyTrackerApp ?: return
        val pending = goAsync()
        app.applicationScope.launch {
            try {
                UsageSyncWorker.schedulePeriodic(context)
                app.container.focusModeRepository.reconcileActiveSession(
                    restartForegroundIfActive = (action == Intent.ACTION_BOOT_COMPLETED ||
                        action == "android.intent.action.QUICKBOOT_POWERON" ||
                        action == Intent.ACTION_MY_PACKAGE_REPLACED)
                )
                app.container.studyRepository.checkAndHandleExpiredTimer()
                StudyTimerService.syncServiceState(context)
            } finally {
                pending.finish()
            }
        }
    }
}
