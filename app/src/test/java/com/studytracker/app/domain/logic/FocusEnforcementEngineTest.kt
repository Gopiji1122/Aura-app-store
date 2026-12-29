package com.studytracker.app.domain.logic

import com.studytracker.app.domain.model.BlockReason
import com.studytracker.app.domain.model.RestrictionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusEnforcementEngineTest {

    private val essential = setOf("com.android.settings", "com.google.android.dialer", "com.launcher")

    @Test
    fun neverBlocksSelfOrEssentialAppsDuringFocusMode() {
        val engine = FocusEnforcementEngine()
        val selfRes = engine.evaluate(
            foregroundPackage = "com.studytracker.app",
            selfPackage = "com.studytracker.app",
            essentialPackages = essential,
            isFocusModeActive = true,
            focusRemainingMillis = 600_000L,
            allowedFocusPackages = emptySet(),
            appRule = null,
            isGlobalLimitReached = true,
            restrictAtGlobalLimit = true,
            nowElapsedMs = 1_000L
        )
        assertFalse(selfRes.shouldBlock)

        val dialerRes = engine.evaluate(
            foregroundPackage = "com.google.android.dialer",
            selfPackage = "com.studytracker.app",
            essentialPackages = essential,
            isFocusModeActive = true,
            focusRemainingMillis = 600_000L,
            allowedFocusPackages = emptySet(),
            appRule = null,
            isGlobalLimitReached = true,
            restrictAtGlobalLimit = true,
            nowElapsedMs = 1_100L
        )
        assertFalse(dialerRes.shouldBlock)
    }

    @Test
    fun allowsSelectedStudyAppsAndBlocksOthersInFocusMode() {
        val engine = FocusEnforcementEngine()
        val allowed = engine.evaluate(
            foregroundPackage = "com.pdf.reader",
            selfPackage = "com.studytracker.app",
            essentialPackages = essential,
            isFocusModeActive = true,
            focusRemainingMillis = 120_000L,
            allowedFocusPackages = setOf("com.pdf.reader"),
            appRule = null,
            isGlobalLimitReached = false,
            restrictAtGlobalLimit = false,
            nowElapsedMs = 2_000L
        )
        assertFalse(allowed.shouldBlock)

        val blocked = engine.evaluate(
            foregroundPackage = "com.instagram",
            selfPackage = "com.studytracker.app",
            essentialPackages = essential,
            isFocusModeActive = true,
            focusRemainingMillis = 120_000L,
            allowedFocusPackages = setOf("com.pdf.reader"),
            appRule = null,
            isGlobalLimitReached = false,
            restrictAtGlobalLimit = false,
            nowElapsedMs = 3_000L
        )
        assertTrue(blocked.shouldBlock)
        assertEquals(BlockReason.STUDY_MODE, blocked.reason)
    }

    @Test
    fun debouncesRepeatedWindowEvents() {
        val engine = FocusEnforcementEngine(debounceWindowMs = 400L)
        val first = engine.evaluate(
            "com.instagram", "com.studytracker.app", essential,
            true, 60_000L, emptySet(), null, false, false, 10_000L
        )
        val second = engine.evaluate(
            "com.instagram", "com.studytracker.app", essential,
            true, 60_000L, emptySet(), null, false, false, 10_200L
        )
        assertTrue(first.shouldBlock)
        assertFalse(second.shouldBlock)
    }

    @Test
    fun strictAppLimitBlocksButWarningOnlyDoesNot() {
        val engine = FocusEnforcementEngine()
        val warnRule = AppRuleSnapshot("com.yt", 30, RestrictionMode.WARNING_ONLY, 35 * 60_000L)
        val warnDecision = engine.evaluate(
            "com.yt", "com.studytracker.app", essential,
            false, 0L, emptySet(), warnRule, false, false, 1_000L
        )
        assertFalse(warnDecision.shouldBlock)

        val strictRule = AppRuleSnapshot("com.yt", 30, RestrictionMode.STRICT, 30 * 60_000L)
        val strictDecision = engine.evaluate(
            "com.yt", "com.studytracker.app", essential,
            false, 0L, emptySet(), strictRule, false, false, 2_000L
        )
        assertTrue(strictDecision.shouldBlock)
        assertEquals(BlockReason.APP_LIMIT, strictDecision.reason)
    }
}
