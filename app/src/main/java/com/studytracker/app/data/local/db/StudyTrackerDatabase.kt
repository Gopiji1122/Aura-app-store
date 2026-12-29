package com.studytracker.app.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DailyUsageSummaryEntity::class,
        AppUsageRecordEntity::class,
        AppRuleEntity::class,
        SubjectEntity::class,
        StudySessionEntity::class,
        FocusSessionEntity::class,
        BlockedAttemptEntity::class,
        NotificationLogEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class StudyTrackerDatabase : RoomDatabase() {
    abstract fun usageDao(): UsageDao
    abstract fun appRuleDao(): AppRuleDao
    abstract fun subjectDao(): SubjectDao
    abstract fun studySessionDao(): StudySessionDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun blockedAttemptDao(): BlockedAttemptDao
    abstract fun notificationLogDao(): NotificationLogDao

    companion object {
        const val DB_NAME = "study_tracker.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE focus_sessions ADD COLUMN allowEarlyCancel INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        fun create(context: Context): StudyTrackerDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                StudyTrackerDatabase::class.java,
                DB_NAME
            )
                .addMigrations(MIGRATION_1_2)
                .build()
        }
    }
}
