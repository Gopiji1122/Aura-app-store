package com.studytracker.app.data.repository

import android.content.Context
import android.os.SystemClock
import com.studytracker.app.data.local.db.FocusSessionEntity
import com.studytracker.app.data.local.db.StudyTrackerDatabase
import com.studytracker.app.data.local.prefs.UserPreferencesStore
import com.studytracker.app.data.system.BootCountProvider
import com.studytracker.app.domain.logic.TimerEngine
import com.studytracker.app.domain.model.FocusSession
import com.studytracker.app.domain.model.StudySessionType
import com.studytracker.app.domain.notification.NotificationHelper
import com.studytracker.app.service.StudyTimerService
import com.studytracker.app.util.AlarmScheduler
import com.studytracker.app.util.TimeFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class FocusModeRepository(
    private val context: Context,
    private val db: StudyTrackerDatabase,
    private val prefs: UserPreferencesStore,
    private val studyRepository: StudyRepository,
    private val notifications: NotificationHelper
) {

    @Volatile
    private var cachedActiveSession: FocusSession? = null

    val activeSessionFlow: Flow<FocusSession?> =
        db.focusSessionDao().observeActiveSession().map { entity ->
            val mapped = entity?.toDomain()
            cachedActiveSession = mapped
            mapped
        }

    fun getCachedActiveSession(): FocusSession? = cachedActiveSession

    suspend fun getActiveSession(): FocusSession? = withContext(Dispatchers.IO) {
        val entity = db.focusSessionDao().getActiveSession()
        val domain = entity?.toDomain()
        cachedActiveSession = domain
        domain
    }

    suspend fun startFocusSession(
        durationMinutes: Int,
        allowedPackages: List<String>,
        allowEarlyCancel: Boolean = false
    ): FocusSession =
        withContext(Dispatchers.IO) {
            val nowWall = System.currentTimeMillis()
            val nowElapsed = SystemClock.elapsedRealtime()
            val bootCount = BootCountProvider.currentBootCount(context)

            // Refuse to replace an active locked session before its timer expires.
            db.focusSessionDao().getActiveSession()?.let { existing ->
                val domainExisting = existing.toDomain()
                if (!TimerEngine.canEndFocusSessionEarly(domainExisting, nowElapsed, nowWall, bootCount)) {
                    return@withContext domainExisting
                }
                db.focusSessionDao().finishSession(existing.id, completed = false)
            }

            val safeDuration = durationMinutes.coerceIn(15, 180)
            val safeAllowed = allowedPackages.distinct().take(4)
            val endWall = nowWall + (safeDuration * 60_000L)
            val endElapsed = nowElapsed + (safeDuration * 60_000L)
            val resetHour = prefs.getPreferences().dailyResetHour
            val dateKey = TimeFormatters.todayDateKey(resetHour, nowWall)

            val entity = FocusSessionEntity(
                dateKey = dateKey,
                startWallClockMs = nowWall,
                endWallClockMs = endWall,
                startElapsedMs = nowElapsed,
                endElapsedMs = endElapsed,
                durationMinutes = safeDuration,
                allowedPackagesCsv = safeAllowed.joinToString(","),
                isActive = true,
                completed = false,
                bootCountAtStart = bootCount,
                allowEarlyCancel = allowEarlyCancel
            )
            val id = db.focusSessionDao().insert(entity)
            val active = entity.copy(id = id).toDomain()
            cachedActiveSession = active

            prefs.updateFocusSelection(safeDuration, safeAllowed.toSet(), allowEarlyCancel)
            AlarmScheduler.scheduleFocusEnd(context, endWall)
            StudyTimerService.startForFocus(context, endWall)
            active
        }

    suspend fun endFocusSession(completedNaturally: Boolean): Boolean = withContext(Dispatchers.IO) {
        val entity = db.focusSessionDao().getActiveSession() ?: return@withContext false
        val domain = entity.toDomain()
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val bootCount = BootCountProvider.currentBootCount(context)

        // Hard enforcement: locked sessions cannot be ended early before deadline hits 0.
        if (!completedNaturally && !TimerEngine.canEndFocusSessionEarly(domain, nowElapsed, nowWall, bootCount)) {
            return@withContext false
        }

        db.focusSessionDao().finishSession(entity.id, completed = completedNaturally)
        cachedActiveSession = null
        AlarmScheduler.cancelFocusEnd(context)
        StudyTimerService.syncServiceState(context)

        val durationSec = if (completedNaturally) {
            entity.durationMinutes * 60L
        } else {
            ((nowWall - entity.startWallClockMs).coerceAtLeast(0L) / 1000L)
        }
        studyRepository.recordStudySession(
            subjectId = null,
            startTimeMs = entity.startWallClockMs,
            endTimeMs = if (completedNaturally) entity.endWallClockMs else nowWall,
            durationSeconds = durationSec,
            sessionType = StudySessionType.FOCUS_MODE,
            completed = completedNaturally
        )
        if (completedNaturally && prefs.getPreferences().notificationsEnabled) {
            notifications.showFocusSessionComplete()
        }
        true
    }

    /**
     * Checks monotonic deadline (with reboot wall-clock fallback) and unlocks automatically if expired.
     * Returns remaining millis if still active, or 0 if expired/inactive.
     */
    suspend fun reconcileActiveSession(restartForegroundIfActive: Boolean = false): Long =
        withContext(Dispatchers.IO) {
            val active = getActiveSession() ?: return@withContext 0L
            val nowElapsed = SystemClock.elapsedRealtime()
            val nowWall = System.currentTimeMillis()
            val bootCount = BootCountProvider.currentBootCount(context)
            val remaining = TimerEngine.remainingFocusMillis(active, nowElapsed, nowWall, bootCount)
            if (remaining <= 0L) {
                endFocusSession(completedNaturally = true)
                0L
            } else {
                val targetEndWall = nowWall + remaining
                AlarmScheduler.scheduleFocusEnd(context, targetEndWall)
                if (restartForegroundIfActive) {
                    StudyTimerService.startForFocus(context, targetEndWall)
                }
                remaining
            }
        }

    suspend fun hasLockedActiveSession(): Boolean = withContext(Dispatchers.IO) {
        val active = getActiveSession() ?: return@withContext false
        !TimerEngine.canEndFocusSessionEarly(
            active,
            SystemClock.elapsedRealtime(),
            System.currentTimeMillis(),
            BootCountProvider.currentBootCount(context)
        )
    }

    private fun FocusSessionEntity.toDomain(): FocusSession = FocusSession(
        id = id,
        dateKey = dateKey,
        startWallClockMs = startWallClockMs,
        endWallClockMs = endWallClockMs,
        startElapsedMs = startElapsedMs,
        endElapsedMs = endElapsedMs,
        durationMinutes = durationMinutes,
        allowedPackages = allowedPackagesCsv.split(',').filter { it.isNotBlank() },
        isActive = isActive,
        completed = completed,
        bootCountAtStart = bootCountAtStart,
        allowEarlyCancel = allowEarlyCancel
    )
}
