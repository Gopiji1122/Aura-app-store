package com.studytracker.app.di

import android.content.Context
import com.studytracker.app.data.backup.BackupManager
import com.studytracker.app.data.local.db.StudyTrackerDatabase
import com.studytracker.app.data.local.prefs.UserPreferencesStore
import com.studytracker.app.data.repository.AppControlRepository
import com.studytracker.app.data.repository.FocusModeRepository
import com.studytracker.app.data.repository.ReportsRepository
import com.studytracker.app.data.repository.StudyRepository
import com.studytracker.app.data.repository.UsageRepository
import com.studytracker.app.data.system.InstalledAppsProvider
import com.studytracker.app.data.system.UsageStatsCollector
import com.studytracker.app.domain.notification.NotificationHelper

/**
 * Lightweight manual dependency container avoiding heavy DI codegen overhead.
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    val database: StudyTrackerDatabase by lazy { StudyTrackerDatabase.create(appContext) }
    val preferences: UserPreferencesStore by lazy { UserPreferencesStore(appContext) }
    val installedApps: InstalledAppsProvider by lazy { InstalledAppsProvider(appContext) }
    val usageCollector: UsageStatsCollector by lazy { UsageStatsCollector(appContext) }
    val notifications: NotificationHelper by lazy { NotificationHelper(appContext) }

    val usageRepository: UsageRepository by lazy {
        UsageRepository(appContext, database, preferences, usageCollector, installedApps, notifications)
    }
    val appControlRepository: AppControlRepository by lazy {
        AppControlRepository(database, preferences, installedApps)
    }
    val studyRepository: StudyRepository by lazy {
        StudyRepository(appContext, database, preferences, notifications)
    }
    val focusModeRepository: FocusModeRepository by lazy {
        FocusModeRepository(appContext, database, preferences, studyRepository, notifications)
    }
    val reportsRepository: ReportsRepository by lazy {
        ReportsRepository(database, preferences, installedApps)
    }
    val backupManager: BackupManager by lazy {
        BackupManager(database, preferences)
    }
}
