package com.studytracker.app.service

import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import com.studytracker.app.StudyTrackerApp
import com.studytracker.app.data.local.db.AppRuleEntity
import com.studytracker.app.data.system.BootCountProvider
import com.studytracker.app.data.system.EssentialPackages
import com.studytracker.app.data.system.PermissionChecker
import com.studytracker.app.domain.logic.AppRuleSnapshot
import com.studytracker.app.domain.logic.FocusEnforcementEngine
import com.studytracker.app.domain.logic.TimerEngine
import com.studytracker.app.domain.model.BlockReason
import com.studytracker.app.domain.model.RestrictionMode
import com.studytracker.app.domain.model.UserPreferences
import com.studytracker.app.domain.notification.NotificationHelper
import com.studytracker.app.ui.screens.blocker.RestrictionActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Banking & UPI-safe foreground enforcement service (zero AccessibilityService).
 * - Detects foreground apps via UsageStatsManager.queryEvents() ONLY while the screen is ON.
 * - Pauses monitoring automatically on ACTION_SCREEN_OFF to minimize battery drain.
 * - Uses SYSTEM_ALERT_WINDOW strictly to authorize Android 10+ background launches of
 *   RestrictionActivity (never draws persistent overlays over other apps).
 * - Enforces both active Strict Study Mode sessions (~500ms tick) and strict daily app/global limits (~1000ms tick).
 */
class StudyTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val engine = FocusEnforcementEngine(debounceWindowMs = 450L, logDebounceWindowMs = 3_000L)

    @Volatile
    private var rulesCache: Map<String, AppRuleEntity> = emptyMap()

    @Volatile
    private var prefsCache: UserPreferences = UserPreferences()

    @Volatile
    private var lastUsageRefreshElapsedMs: Long = 0L

    @Volatile
    private var lastKnownForegroundPkg: String? = null

    @Volatile
    private var lastEventTimestampMs: Long = 0L

    @Volatile
    private var isScreenInteractive: Boolean = true

    @Volatile
    private var isForegroundStarted: Boolean = false

    private var monitorJob: Job? = null
    private var observersStarted: Boolean = false

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenInteractive = false
                    stopMonitorLoop()
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    isScreenInteractive = true
                    // Reset lookback slightly on screen wake so current foreground app is caught immediately
                    lastEventTimestampMs = 0L
                    startMonitorLoopIfNeeded()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        isScreenInteractive = pm?.isInteractive ?: true

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenStateReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(screenStateReceiver, filter)
        }

        startObservers()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START_FOCUS
        if (action == ACTION_STOP) {
            stopMonitorLoop()
            stopForeground(STOP_FOREGROUND_REMOVE)
            isForegroundStarted = false
            stopSelf()
            return START_NOT_STICKY
        }

        val app = application as? StudyTrackerApp
        val helper = app?.container?.notifications ?: NotificationHelper(this)
        val notification = when (action) {
            ACTION_START_LIMIT_GUARD -> helper.buildLimitGuardNotification()
            else -> {
                val endWallMs = intent?.getLongExtra(EXTRA_END_WALL_MS, System.currentTimeMillis())
                    ?: System.currentTimeMillis()
                helper.buildFocusActiveNotification(endWallMs)
            }
        }

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NotificationHelper.NOTIF_ID_FOCUS_ACTIVE,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NotificationHelper.NOTIF_ID_FOCUS_ACTIVE, notification)
            }
            isForegroundStarted = true
        }.onFailure {
            stopSelf()
            return START_NOT_STICKY
        }

        if (isScreenInteractive) {
            startMonitorLoopIfNeeded()
        }
        return START_STICKY
    }

    private fun startObservers() {
        if (observersStarted) return
        val app = application as? StudyTrackerApp ?: return
        val container = app.container
        observersStarted = true

        serviceScope.launch {
            container.preferences.preferencesFlow.collectLatest { prefsCache = it }
        }
        serviceScope.launch {
            container.database.appRuleDao().observeAllRules().collectLatest { list ->
                rulesCache = list.associateBy { it.packageName }
            }
        }
        serviceScope.launch {
            container.focusModeRepository.activeSessionFlow.collectLatest { /* keeps cache warm */ }
        }
    }

    private fun startMonitorLoopIfNeeded() {
        if (monitorJob?.isActive == true) return
        monitorJob = serviceScope.launch {
            while (isActive && isScreenInteractive) {
                val intervalMs = runCatching { evaluateForegroundOnce() }.getOrDefault(1_000L)
                if (intervalMs < 0L) {
                    // Nothing left to enforce; stop foreground service cleanly.
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    isForegroundStarted = false
                    stopSelf()
                    break
                }
                delay(intervalMs)
            }
        }
    }

    private fun stopMonitorLoop() {
        monitorJob?.cancel()
        monitorJob = null
    }

    /**
     * Evaluates the current foreground app once and returns the next poll delay in millis,
     * or -1L if neither Focus Mode nor any strict app/global limit is active.
     */
    private suspend fun evaluateForegroundOnce(): Long {
        val app = application as? StudyTrackerApp ?: return -1L
        val container = app.container

        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val bootCount = BootCountProvider.currentBootCount(this)

        val focusSession = container.focusModeRepository.getCachedActiveSession()
            ?: container.focusModeRepository.getActiveSession()
        val focusRemaining = TimerEngine.remainingFocusMillis(focusSession, nowElapsed, nowWall, bootCount)
        val isFocusActive = focusSession != null && focusSession.isActive && focusRemaining > 0L

        if (focusSession != null && focusSession.isActive && focusRemaining <= 0L) {
            container.focusModeRepository.reconcileActiveSession()
        }

        val currentPrefs = prefsCache
        val hasGlobalStrictLimit = currentPrefs.restrictAtGlobalLimit && currentPrefs.dailyScreenLimitMinutes > 0
        val hasAnyStrictAppRule = rulesCache.values.any { rule ->
            RestrictionMode.fromKey(rule.restrictionModeKey) == RestrictionMode.STRICT &&
                (rule.dailyLimitMinutes ?: 0) > 0
        }

        if (!isFocusActive && !hasGlobalStrictLimit && !hasAnyStrictAppRule) {
            return -1L
        }

        val nextDelayMs = if (isFocusActive) FOCUS_POLL_INTERVAL_MS else LIMIT_POLL_INTERVAL_MS

        if (!PermissionChecker.hasUsageStatsPermission(this)) {
            return nextDelayMs
        }

        val foregroundPkg = detectForegroundPackage(nowWall) ?: return nextDelayMs
        val essential = EssentialPackages.getEssentialPackages(this)
        if (foregroundPkg == packageName || foregroundPkg in essential) {
            return nextDelayMs
        }

        // Fast path during active Strict Study Mode (zero DB queries)
        if (focusSession != null && isFocusActive) {
            val decision = engine.evaluate(
                foregroundPackage = foregroundPkg,
                selfPackage = packageName,
                essentialPackages = essential,
                isFocusModeActive = true,
                focusRemainingMillis = focusRemaining,
                allowedFocusPackages = focusSession.allowedPackages.toSet(),
                appRule = null,
                isGlobalLimitReached = false,
                restrictAtGlobalLimit = false,
                nowElapsedMs = nowElapsed
            )
            if (decision.shouldBlock) {
                launchRestriction(foregroundPkg, BlockReason.STUDY_MODE, focusRemaining, null)
                if (engine.shouldRecordBlockedAttempt(foregroundPkg, nowElapsed)) {
                    container.appControlRepository.recordBlockedAttempt(foregroundPkg, BlockReason.STUDY_MODE)
                }
            }
            return FOCUS_POLL_INTERVAL_MS
        }

        // Individual strict app limit or optional global limit enforcement
        val rule = rulesCache[foregroundPkg]
        val needAppCheck = rule != null &&
            RestrictionMode.fromKey(rule.restrictionModeKey) == RestrictionMode.STRICT &&
            (rule.dailyLimitMinutes ?: 0) > 0

        if (!needAppCheck && !hasGlobalStrictLimit) {
            return LIMIT_POLL_INTERVAL_MS
        }

        if (nowElapsed - lastUsageRefreshElapsedMs > USAGE_REFRESH_INTERVAL_MS) {
            lastUsageRefreshElapsedMs = nowElapsed
            container.usageRepository.syncTodayOnly(evaluateAlerts = true)
        }

        val usedToday = if (needAppCheck) {
            container.usageRepository.getPackageUsageToday(foregroundPkg, currentPrefs.dailyResetHour)
        } else 0L

        val globalUsed = if (hasGlobalStrictLimit) {
            container.usageRepository.getTodaySummary(currentPrefs.dailyResetHour)?.totalScreenMillis ?: 0L
        } else 0L
        val globalLimitMs = currentPrefs.dailyScreenLimitMinutes * 60_000L
        val isGlobalReached = hasGlobalStrictLimit && globalUsed >= globalLimitMs

        val appRuleSnap = rule?.dailyLimitMinutes?.let { lim ->
            AppRuleSnapshot(
                packageName = foregroundPkg,
                dailyLimitMinutes = lim,
                restrictionMode = RestrictionMode.fromKey(rule.restrictionModeKey),
                usedTodayMillis = usedToday
            )
        }

        val decision = engine.evaluate(
            foregroundPackage = foregroundPkg,
            selfPackage = packageName,
            essentialPackages = essential,
            isFocusModeActive = false,
            focusRemainingMillis = 0L,
            allowedFocusPackages = emptySet(),
            appRule = appRuleSnap,
            isGlobalLimitReached = isGlobalReached,
            restrictAtGlobalLimit = currentPrefs.restrictAtGlobalLimit,
            nowElapsedMs = SystemClock.elapsedRealtime()
        )
        if (decision.shouldBlock && decision.reason != null) {
            launchRestriction(foregroundPkg, decision.reason, 0L, decision.appLimitMinutes)
            if (engine.shouldRecordBlockedAttempt(foregroundPkg, SystemClock.elapsedRealtime())) {
                container.appControlRepository.recordBlockedAttempt(foregroundPkg, decision.reason)
            }
        }
        return LIMIT_POLL_INTERVAL_MS
    }

    private fun detectForegroundPackage(nowWall: Long): String? {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val queryStart = if (lastEventTimestampMs > 0L) {
            (lastEventTimestampMs - 1_500L).coerceAtLeast(nowWall - 60_000L)
        } else {
            nowWall - INITIAL_LOOKBACK_MS
        }

        var latestPkg = lastKnownForegroundPkg
        var latestTs = lastEventTimestampMs

        runCatching {
            val events = usm.queryEvents(queryStart, nowWall)
            val event = UsageEvents.Event()
            while (events != null && events.hasNextEvent()) {
                events.getNextEvent(event)
                val ts = event.timeStamp
                if (ts < latestTs) continue

                when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        val pkg = event.packageName
                        if (!pkg.isNullOrBlank()) {
                            latestPkg = pkg
                            latestTs = ts
                        }
                    }
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                    UsageEvents.Event.KEYGUARD_SHOWN -> {
                        latestPkg = null
                        latestTs = ts
                    }
                }
            }
        }

        lastKnownForegroundPkg = latestPkg
        if (latestTs > lastEventTimestampMs) {
            lastEventTimestampMs = latestTs
        }
        return latestPkg
    }

    private fun launchRestriction(
        blockedPackage: String,
        reason: BlockReason,
        remainingFocusMillis: Long,
        appLimitMinutes: Int?
    ) {
        val intent = Intent(this, RestrictionActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_NO_ANIMATION
            putExtra(RestrictionActivity.EXTRA_BLOCKED_PACKAGE, blockedPackage)
            putExtra(RestrictionActivity.EXTRA_REASON, reason.key)
            putExtra(RestrictionActivity.EXTRA_REMAINING_MS, remainingFocusMillis)
            appLimitMinutes?.let { putExtra(RestrictionActivity.EXTRA_LIMIT_MIN, it) }
        }
        runCatching { startActivity(intent) }
    }

    override fun onDestroy() {
        stopMonitorLoop()
        runCatching { unregisterReceiver(screenStateReceiver) }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val ACTION_START_FOCUS = "action_start_focus"
        private const val ACTION_START_LIMIT_GUARD = "action_start_limit_guard"
        private const val ACTION_STOP = "action_stop"
        private const val EXTRA_END_WALL_MS = "extra_end_wall_ms"

        private const val FOCUS_POLL_INTERVAL_MS = 500L
        private const val LIMIT_POLL_INTERVAL_MS = 1_000L
        private const val USAGE_REFRESH_INTERVAL_MS = 25_000L
        private const val INITIAL_LOOKBACK_MS = 10L * 60L * 1000L

        fun startForFocus(context: Context, endWallMs: Long) {
            val intent = Intent(context, StudyTimerService::class.java).apply {
                action = ACTION_START_FOCUS
                putExtra(EXTRA_END_WALL_MS, endWallMs)
            }
            runCatching {
                context.startForegroundService(intent)
            }
        }

        fun startForLimitGuard(context: Context) {
            val intent = Intent(context, StudyTimerService::class.java).apply {
                action = ACTION_START_LIMIT_GUARD
            }
            runCatching {
                context.startForegroundService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, StudyTimerService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.stopService(intent) }
        }

        /**
         * Ensures StudyTimerService is running whenever Strict Study Mode OR any strict daily
         * app/global limit requires background enforcement, and stopped otherwise.
         */
        suspend fun syncServiceState(context: Context) {
            val app = context.applicationContext as? StudyTrackerApp ?: return
            val container = app.container

            val activeFocus = container.focusModeRepository.getActiveSession()
            val nowElapsed = SystemClock.elapsedRealtime()
            val nowWall = System.currentTimeMillis()
            val bootCount = BootCountProvider.currentBootCount(context)
            val remaining = TimerEngine.remainingFocusMillis(activeFocus, nowElapsed, nowWall, bootCount)

            if (activeFocus != null && activeFocus.isActive && remaining > 0L) {
                startForFocus(context, nowWall + remaining)
                return
            }

            if (!PermissionChecker.hasUsageStatsPermission(context)) {
                stop(context)
                return
            }

            val prefs = container.preferences.getPreferences()
            val hasGlobalStrict = prefs.restrictAtGlobalLimit && prefs.dailyScreenLimitMinutes > 0
            val hasStrictRule = container.database.appRuleDao().getAllRules().any { rule ->
                RestrictionMode.fromKey(rule.restrictionModeKey) == RestrictionMode.STRICT &&
                    (rule.dailyLimitMinutes ?: 0) > 0
            }

            if (hasGlobalStrict || hasStrictRule) {
                startForLimitGuard(context)
            } else {
                stop(context)
            }
        }
    }
}
