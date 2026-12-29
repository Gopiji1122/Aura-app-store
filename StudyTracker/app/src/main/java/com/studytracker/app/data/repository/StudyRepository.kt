package com.studytracker.app.data.repository

import android.content.Context
import android.os.SystemClock
import com.studytracker.app.data.local.db.NotificationLogEntity
import com.studytracker.app.data.local.db.StudySessionEntity
import com.studytracker.app.data.local.db.StudyTrackerDatabase
import com.studytracker.app.data.local.db.SubjectEntity
import com.studytracker.app.data.local.prefs.UserPreferencesStore
import com.studytracker.app.data.system.BootCountProvider
import com.studytracker.app.domain.logic.StreakCalculator
import com.studytracker.app.domain.logic.TimerEngine
import com.studytracker.app.domain.model.ActiveTimerSnapshot
import com.studytracker.app.domain.model.StudySession
import com.studytracker.app.domain.model.StudySessionType
import com.studytracker.app.domain.model.Subject
import com.studytracker.app.domain.model.TimerPhase
import com.studytracker.app.domain.notification.NotificationHelper
import com.studytracker.app.util.AlarmScheduler
import com.studytracker.app.util.TimeFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class StudyRepository(
    private val context: Context,
    private val db: StudyTrackerDatabase,
    private val prefs: UserPreferencesStore,
    private val notifications: NotificationHelper
) {
    val activeTimerFlow: Flow<ActiveTimerSnapshot> = prefs.activeTimerFlow

    fun observeSubjectsWithProgress(): Flow<List<Subject>> {
        return prefs.preferencesFlow
            .map { TimeFormatters.todayDateKey(it.dailyResetHour) }
            .flatMapLatest { todayKey ->
                combine(
                    db.subjectDao().observeAllSubjects(),
                    db.studySessionDao().observeRecentSessions(500)
                ) { entities, sessions ->
                    val todaySecondsBySubj = HashMap<Long, Long>()
                    val totalSecondsBySubj = HashMap<Long, Long>()
                    for (s in sessions) {
                        val sid = s.subjectId ?: continue
                        totalSecondsBySubj[sid] = (totalSecondsBySubj[sid] ?: 0L) + s.durationSeconds
                        if (s.dateKey == todayKey) {
                            todaySecondsBySubj[sid] = (todaySecondsBySubj[sid] ?: 0L) + s.durationSeconds
                        }
                    }
                    entities.map { e ->
                        Subject(
                            id = e.id,
                            name = e.name,
                            colorHex = e.colorHex,
                            dailyGoalMinutes = e.dailyGoalMinutes,
                            weeklyGoalMinutes = e.weeklyGoalMinutes,
                            todayMinutes = ((todaySecondsBySubj[e.id] ?: 0L) / 60L).toInt(),
                            totalMinutes = ((totalSecondsBySubj[e.id] ?: 0L) / 60L).toInt()
                        )
                    }
                }
            }
            .flowOn(Dispatchers.IO)
    }

    fun observeRecentSessions(limit: Int = 30): Flow<List<StudySession>> {
        return combine(
            db.studySessionDao().observeRecentSessions(limit),
            db.subjectDao().observeAllSubjects()
        ) { sessions, subjects ->
            val subjMap = subjects.associateBy { it.id }
            sessions.map { e ->
                StudySession(
                    id = e.id,
                    subjectId = e.subjectId,
                    subjectName = e.subjectId?.let { subjMap[it]?.name } ?: e.subjectNameSnapshot,
                    dateKey = e.dateKey,
                    startTimeMs = e.startTimeMs,
                    endTimeMs = e.endTimeMs,
                    durationSeconds = e.durationSeconds,
                    sessionType = StudySessionType.fromKey(e.sessionTypeKey),
                    completed = e.completed
                )
            }
        }.flowOn(Dispatchers.IO)
    }

    fun observeTodayStudyMinutes(resetHour: Int): Flow<Int> =
        db.studySessionDao()
            .observeTotalStudySecondsForDay(TimeFormatters.todayDateKey(resetHour))
            .map { (it / 60L).toInt() }

    fun observeCompletedSessionsToday(resetHour: Int): Flow<Int> =
        db.studySessionDao().observeCompletedCountForDay(TimeFormatters.todayDateKey(resetHour))

    suspend fun getMinutesByDateLastDays(days: Int, resetHour: Int): Map<LocalDate, Int> =
        withContext(Dispatchers.IO) {
            val today = TimeFormatters.parseDateKey(TimeFormatters.todayDateKey(resetHour))
            val startKey = TimeFormatters.dateKeyFor(today.minusDays(days.toLong()))
            val endKey = TimeFormatters.dateKeyFor(today)
            val sessions = db.studySessionDao().getSessionsInRange(startKey, endKey)
            val secondsMap = HashMap<LocalDate, Long>()
            for (s in sessions) {
                val d = TimeFormatters.parseDateKey(s.dateKey)
                secondsMap[d] = (secondsMap[d] ?: 0L) + s.durationSeconds
            }
            secondsMap.mapValues { (it.value / 60L).toInt() }
        }

    suspend fun getStreakDays(resetHour: Int): Int = withContext(Dispatchers.IO) {
        val today = TimeFormatters.parseDateKey(TimeFormatters.todayDateKey(resetHour))
        val minutesByDate = getMinutesByDateLastDays(365, resetHour)
        StreakCalculator.calculateStreakDays(minutesByDate, today)
    }

    suspend fun addSubject(name: String, colorHex: Long, dailyGoalMin: Int): Result<Long> =
        withContext(Dispatchers.IO) {
            val clean = name.trim()
            if (clean.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Name required"))
            runCatching {
                db.subjectDao().insertSubject(
                    SubjectEntity(
                        name = clean,
                        colorHex = colorHex,
                        dailyGoalMinutes = dailyGoalMin.coerceIn(5, 720),
                        weeklyGoalMinutes = (dailyGoalMin.coerceIn(5, 720) * 7),
                        createdAtMs = System.currentTimeMillis()
                    )
                )
            }
        }

    suspend fun updateSubject(subject: Subject): Result<Unit> = withContext(Dispatchers.IO) {
        val clean = subject.name.trim()
        if (clean.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Name required"))
        runCatching {
            val existing = db.subjectDao().getSubjectById(subject.id) ?: return@runCatching
            db.subjectDao().updateSubject(
                existing.copy(
                    name = clean,
                    colorHex = subject.colorHex,
                    dailyGoalMinutes = subject.dailyGoalMinutes.coerceIn(5, 720),
                    weeklyGoalMinutes = (subject.dailyGoalMinutes.coerceIn(5, 720) * 7)
                )
            )
        }
    }

    suspend fun deleteSubject(subjectId: Long) = withContext(Dispatchers.IO) {
        val entity = db.subjectDao().getSubjectById(subjectId) ?: return@withContext
        db.subjectDao().deleteSubject(entity)
    }

    suspend fun startTimer(
        sessionType: StudySessionType,
        subjectId: Long?,
        countdownMinutes: Int,
        pomodoroWorkMinutes: Int,
        pomodoroBreakMinutes: Int
    ) = withContext(Dispatchers.IO) {
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val bootCount = BootCountProvider.currentBootCount(context)
        val workMs = pomodoroWorkMinutes.coerceIn(1, 240) * 60_000L
        val breakMs = pomodoroBreakMinutes.coerceIn(1, 60) * 60_000L
        val targetMs = when (sessionType) {
            StudySessionType.STOPWATCH -> 0L
            StudySessionType.COUNTDOWN -> countdownMinutes.coerceIn(1, 480) * 60_000L
            StudySessionType.POMODORO -> workMs
            StudySessionType.FOCUS_MODE -> countdownMinutes.coerceIn(15, 180) * 60_000L
        }
        val snapshot = ActiveTimerSnapshot(
            isActive = true,
            isPaused = false,
            sessionType = sessionType,
            phase = TimerPhase.STUDY,
            subjectId = subjectId,
            startWallClockMs = nowWall,
            segmentStartElapsedMs = nowElapsed,
            segmentStartWallMs = nowWall,
            accumulatedActiveMs = 0L,
            targetDurationMs = targetMs,
            workDurationMs = workMs,
            breakDurationMs = breakMs,
            bootCountAtStart = bootCount
        )
        prefs.saveActiveTimer(snapshot)
        if (targetMs > 0L) {
            AlarmScheduler.scheduleStudyTimerEnd(context, nowWall + targetMs)
        }
    }

    suspend fun pauseTimer() = withContext(Dispatchers.IO) {
        val snap = prefs.getActiveTimer()
        if (!snap.isActive || snap.isPaused) return@withContext
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val bootCount = BootCountProvider.currentBootCount(context)
        val elapsed = TimerEngine.elapsedStudyMillis(snap, nowElapsed, nowWall, bootCount)
        prefs.saveActiveTimer(
            snap.copy(
                isPaused = true,
                accumulatedActiveMs = elapsed
            )
        )
        AlarmScheduler.cancelStudyTimerEnd(context)
    }

    suspend fun resumeTimer() = withContext(Dispatchers.IO) {
        val snap = prefs.getActiveTimer()
        if (!snap.isActive || !snap.isPaused) return@withContext
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val bootCount = BootCountProvider.currentBootCount(context)
        val updated = snap.copy(
            isPaused = false,
            segmentStartElapsedMs = nowElapsed,
            segmentStartWallMs = nowWall,
            bootCountAtStart = bootCount
        )
        prefs.saveActiveTimer(updated)
        if (updated.targetDurationMs > 0L) {
            val remaining = (updated.targetDurationMs - updated.accumulatedActiveMs).coerceAtLeast(1_000L)
            AlarmScheduler.scheduleStudyTimerEnd(context, nowWall + remaining)
        }
    }

    /**
     * Completes or stops the active timer, persists the session cleanly without duplicates,
     * checks daily goal completion notifications, and transitions Pomodoro into break phase if completed.
     */
    suspend fun stopAndSaveTimer(completedNaturally: Boolean): Boolean = withContext(Dispatchers.IO) {
        val snap = prefs.getActiveTimer()
        if (!snap.isActive) return@withContext false

        AlarmScheduler.cancelStudyTimerEnd(context)
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val bootCount = BootCountProvider.currentBootCount(context)
        val elapsedMs = if (completedNaturally && snap.targetDurationMs > 0L) {
            snap.targetDurationMs
        } else {
            TimerEngine.elapsedStudyMillis(snap, nowElapsed, nowWall, bootCount)
        }
        val durationSeconds = (elapsedMs / 1000L).coerceAtLeast(0L)
        val userPrefs = prefs.getPreferences()

        if (snap.phase == TimerPhase.STUDY && durationSeconds >= 10L) {
            recordStudySession(
                subjectId = snap.subjectId,
                startTimeMs = snap.startWallClockMs.takeIf { it > 0L } ?: (nowWall - elapsedMs),
                endTimeMs = nowWall,
                durationSeconds = durationSeconds,
                sessionType = snap.sessionType,
                completed = completedNaturally || snap.sessionType == StudySessionType.STOPWATCH
            )
            if (completedNaturally && userPrefs.notificationsEnabled) {
                notifications.showStudySessionComplete(durationSeconds)
            }
        }

        // If a Pomodoro study phase finished naturally, switch cleanly to Break phase!
        if (completedNaturally &&
            snap.sessionType == StudySessionType.POMODORO &&
            snap.phase == TimerPhase.STUDY
        ) {
            if (userPrefs.breakRemindersEnabled && userPrefs.notificationsEnabled) {
                notifications.showBreakReminder((snap.breakDurationMs / 60_000L).toInt())
            }
            val breakSnap = snap.copy(
                isActive = true,
                isPaused = false,
                phase = TimerPhase.BREAK,
                startWallClockMs = nowWall,
                segmentStartElapsedMs = nowElapsed,
                segmentStartWallMs = nowWall,
                accumulatedActiveMs = 0L,
                targetDurationMs = snap.breakDurationMs,
                bootCountAtStart = bootCount
            )
            prefs.saveActiveTimer(breakSnap)
            AlarmScheduler.scheduleStudyTimerEnd(context, nowWall + snap.breakDurationMs)
            return@withContext true
        }

        prefs.clearActiveTimer()
        durationSeconds >= 10L
    }

    suspend fun resetTimer() = withContext(Dispatchers.IO) {
        AlarmScheduler.cancelStudyTimerEnd(context)
        prefs.clearActiveTimer()
    }

    suspend fun recordStudySession(
        subjectId: Long?,
        startTimeMs: Long,
        endTimeMs: Long,
        durationSeconds: Long,
        sessionType: StudySessionType,
        completed: Boolean
    ) = withContext(Dispatchers.IO) {
        if (durationSeconds < 10L) return@withContext
        val userPrefs = prefs.getPreferences()
        val dateKey = TimeFormatters.todayDateKey(userPrefs.dailyResetHour, startTimeMs)
        val subjectName = subjectId?.let { db.subjectDao().getSubjectById(it)?.name }
        val safeEnd = maxOf(endTimeMs, startTimeMs)

        val inserted = db.studySessionDao().insertSession(
            StudySessionEntity(
                subjectId = subjectId,
                subjectNameSnapshot = subjectName,
                dateKey = dateKey,
                startTimeMs = startTimeMs,
                endTimeMs = safeEnd,
                durationSeconds = durationSeconds,
                sessionTypeKey = sessionType.key,
                completed = completed
            )
        )
        if (inserted > 0L && userPrefs.notificationsEnabled) {
            val todayTotalSec = db.studySessionDao().getTotalStudySecondsForDay(dateKey)
            val goalSec = userPrefs.dailyStudyGoalMinutes * 60L
            if (goalSec > 0L && todayTotalSec >= goalSec) {
                val dedupeKey = "study_goal_100"
                if (!db.notificationLogDao().exists(dateKey, dedupeKey)) {
                    notifications.showDailyGoalAchieved(userPrefs.dailyStudyGoalMinutes)
                    db.notificationLogDao().insert(
                        NotificationLogEntity(dateKey, dedupeKey, System.currentTimeMillis())
                    )
                }
            }
        }
    }

    suspend fun deleteSession(sessionId: Long) = withContext(Dispatchers.IO) {
        db.studySessionDao().deleteSession(sessionId)
    }

    /**
     * Checks on app launch / reboot / alarm if a running countdown or Pomodoro phase already elapsed.
     */
    suspend fun checkAndHandleExpiredTimer() = withContext(Dispatchers.IO) {
        val snap = prefs.getActiveTimer()
        if (!snap.isActive || snap.isPaused || snap.targetDurationMs <= 0L) return@withContext
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val bootCount = BootCountProvider.currentBootCount(context)
        val remaining = TimerEngine.remainingTimerMillis(snap, nowElapsed, nowWall, bootCount)
        if (remaining <= 0L) {
            stopAndSaveTimer(completedNaturally = true)
        } else {
            // Re-arm alarm (especially useful after reboot or timezone change)
            AlarmScheduler.scheduleStudyTimerEnd(context, nowWall + remaining)
        }
    }
}
