package com.studytracker.app.data.system

import com.studytracker.app.domain.logic.FocusEnforcementEngine
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EssentialPackagesTest {

    @Test
    fun commonSmsAndMessagingAppsAreWhitelisted() {
        val essential = EssentialPackages.staticEssential
        val requiredSmsApps = listOf(
            "com.google.android.apps.messaging",
            "com.android.mms",
            "com.android.messaging",
            "com.oneplus.mms",
            "com.oplus.mms",
            "com.coloros.mms",
            "com.samsung.android.messaging"
        )
        for (pkg in requiredSmsApps) {
            assertTrue("Expected essential SMS package missing: $pkg", pkg in essential)
        }
    }

    @Test
    fun distractionAndSocialChatAppsAreNotEssentialByDefault() {
        val essential = EssentialPackages.staticEssential
        val nonEssential = listOf(
            "com.whatsapp",
            "com.instagram.android",
            "com.google.android.youtube",
            "com.android.vending",
            "org.telegram.messenger"
        )
        for (pkg in nonEssential) {
            assertFalse("Package should not be essential by default: $pkg", pkg in essential)
        }
    }

    @Test
    fun enforcementEngineAllowsGoogleAndOnePlusMessagesDuringStrictFocusMode() {
        val engine = FocusEnforcementEngine()
        val essential = EssentialPackages.staticEssential

        val googleMessages = engine.evaluate(
            foregroundPackage = "com.google.android.apps.messaging",
            selfPackage = "com.studytracker.app",
            essentialPackages = essential,
            isFocusModeActive = true,
            focusRemainingMillis = 1_800_000L,
            allowedFocusPackages = emptySet(),
            appRule = null,
            isGlobalLimitReached = true,
            restrictAtGlobalLimit = true,
            nowElapsedMs = 1_000L
        )
        assertFalse(googleMessages.shouldBlock)

        val onePlusMessages = engine.evaluate(
            foregroundPackage = "com.oneplus.mms",
            selfPackage = "com.studytracker.app",
            essentialPackages = essential,
            isFocusModeActive = true,
            focusRemainingMillis = 1_800_000L,
            allowedFocusPackages = emptySet(),
            appRule = null,
            isGlobalLimitReached = true,
            restrictAtGlobalLimit = true,
            nowElapsedMs = 2_000L
        )
        assertFalse(onePlusMessages.shouldBlock)

        val whatsappBlocked = engine.evaluate(
            foregroundPackage = "com.whatsapp",
            selfPackage = "com.studytracker.app",
            essentialPackages = essential,
            isFocusModeActive = true,
            focusRemainingMillis = 1_800_000L,
            allowedFocusPackages = emptySet(),
            appRule = null,
            isGlobalLimitReached = false,
            restrictAtGlobalLimit = false,
            nowElapsedMs = 3_000L
        )
        assertTrue(whatsappBlocked.shouldBlock)
    }
}
