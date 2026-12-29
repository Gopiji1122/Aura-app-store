package com.studytracker.app.domain.logic

import com.studytracker.app.domain.model.BlockReason
import com.studytracker.app.domain.model.RestrictionMode

data class EnforcementDecision(
    val shouldBlock: Boolean,
    val reason: BlockReason? = null,
    val remainingFocusMillis: Long = 0L,
    val appLimitMinutes: Int? = null
)

data class AppRuleSnapshot(
    val packageName: String,
    val dailyLimitMinutes: Int,
    val restrictionMode: RestrictionMode,
    val usedTodayMillis: Long
)

/**
 * Pure Kotlin enforcement policy used by StudyTimerService (UsageStatsManager foreground guard).
 * Guarantees:
 *  - Self package is never blocked (prevents recursion).
 *  - Essential system, phone, emergency, SMS, launcher, and safe recovery (Settings) packages are never blocked.
 *  - Debounces duplicate window events within [debounceWindowMs].
 */
class FocusEnforcementEngine(
    private val debounceWindowMs: Long = 400L,
    private val logDebounceWindowMs: Long = 3_000L
) {
    private var lastEventPackage: String? = null
    private var lastEventTimestampMs: Long = 0L
    private val lastLoggedByPackage = HashMap<String, Long>()

    fun evaluate(
        foregroundPackage: String,
        selfPackage: String,
        essentialPackages: Set<String>,
        isFocusModeActive: Boolean,
        focusRemainingMillis: Long,
        allowedFocusPackages: Set<String>,
        appRule: AppRuleSnapshot?,
        isGlobalLimitReached: Boolean,
        restrictAtGlobalLimit: Boolean,
        nowElapsedMs: Long
    ): EnforcementDecision {
        if (foregroundPackage.isBlank()) return EnforcementDecision(false)
        if (foregroundPackage == selfPackage) return EnforcementDecision(false)
        if (foregroundPackage in essentialPackages) return EnforcementDecision(false)

        if (foregroundPackage == lastEventPackage &&
            (nowElapsedMs - lastEventTimestampMs) in 0 until debounceWindowMs
        ) {
            return EnforcementDecision(false)
        }
        lastEventPackage = foregroundPackage
        lastEventTimestampMs = nowElapsedMs

        // Priority 1: Active Strict Study Mode
        if (isFocusModeActive && focusRemainingMillis > 0L) {
            return if (foregroundPackage in allowedFocusPackages) {
                EnforcementDecision(false)
            } else {
                EnforcementDecision(
                    shouldBlock = true,
                    reason = BlockReason.STUDY_MODE,
                    remainingFocusMillis = focusRemainingMillis
                )
            }
        }

        // Priority 2: Individual Strict App Limit
        if (appRule != null &&
            appRule.restrictionMode == RestrictionMode.STRICT &&
            appRule.dailyLimitMinutes > 0 &&
            appRule.usedTodayMillis >= appRule.dailyLimitMinutes * 60_000L
        ) {
            return EnforcementDecision(
                shouldBlock = true,
                reason = BlockReason.APP_LIMIT,
                appLimitMinutes = appRule.dailyLimitMinutes
            )
        }

        // Priority 3: Optional Global Daily Limit Restriction
        if (isGlobalLimitReached && restrictAtGlobalLimit) {
            return EnforcementDecision(
                shouldBlock = true,
                reason = BlockReason.GLOBAL_LIMIT
            )
        }

        return EnforcementDecision(false)
    }

    fun shouldRecordBlockedAttempt(packageName: String, nowElapsedMs: Long): Boolean {
        val last = lastLoggedByPackage[packageName] ?: return true.also {
            lastLoggedByPackage[packageName] = nowElapsedMs
        }
        return if (nowElapsedMs - last >= logDebounceWindowMs || nowElapsedMs < last) {
            lastLoggedByPackage[packageName] = nowElapsedMs
            true
        } else {
            false
        }
    }

    fun resetDebounce() {
        lastEventPackage = null
        lastEventTimestampMs = 0L
    }
}
