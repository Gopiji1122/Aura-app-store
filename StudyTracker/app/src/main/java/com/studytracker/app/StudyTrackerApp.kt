package com.studytracker.app

import android.app.Application
import com.studytracker.app.di.AppContainer
import com.studytracker.app.service.StudyTimerService
import com.studytracker.app.worker.UsageSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class StudyTrackerApp : Application() {

    lateinit var container: AppContainer
        private set

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notifications.ensureChannels()
        UsageSyncWorker.schedulePeriodic(this)

        // Lightweight startup recovery checks off main thread
        applicationScope.launch {
            container.focusModeRepository.reconcileActiveSession(restartForegroundIfActive = true)
            container.studyRepository.checkAndHandleExpiredTimer()
            StudyTimerService.syncServiceState(this@StudyTrackerApp)
        }
    }
}
