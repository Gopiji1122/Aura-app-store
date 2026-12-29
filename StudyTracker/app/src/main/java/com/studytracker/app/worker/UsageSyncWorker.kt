package com.studytracker.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.studytracker.app.StudyTrackerApp
import java.util.concurrent.TimeUnit

/**
 * Battery-friendly periodic snapshot worker.
 * Saves daily UsageStats snapshots to Room so historical reports remain intact
 * even after Android clears raw usage events, and checks daily limit notifications.
 * Never used for second-by-second countdowns.
 */
class UsageSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? StudyTrackerApp ?: return Result.success()
        return runCatching {
            app.container.usageRepository.syncTodayAndRecentDays(daysBack = 2, evaluateAlerts = true)
            app.container.focusModeRepository.reconcileActiveSession()
            app.container.studyRepository.checkAndHandleExpiredTimer()
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "study_tracker_usage_sync"

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<UsageSyncWorker>(1, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
