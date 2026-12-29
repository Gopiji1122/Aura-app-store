package com.studytracker.app.data.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Telephony
import android.telecom.TelecomManager
import android.view.inputmethod.InputMethodManager

/**
 * Resolves system-critical packages that must NEVER be blocked during Strict Study Mode
 * or daily screen-time limits: Phone, Emergency, Dialer, SMS/Messages, Default Launcher, SystemUI,
 * PermissionController, PackageInstaller, Keyboard, and Settings (safe recovery route).
 */
object EssentialPackages {

    internal val staticEssential: Set<String> = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.incallui",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.oneplus.dialer",
        "com.oplus.dialer",
        "com.coloros.dialer",
        // SMS & Messages apps (Android / Google / OnePlus / Oppo / ColorOS / Samsung / Xiaomi / Motorola)
        "com.google.android.apps.messaging",
        "com.android.mms",
        "com.android.mms.service",
        "com.android.messaging",
        "com.oneplus.mms",
        "com.oplus.mms",
        "com.coloros.mms",
        "com.samsung.android.messaging",
        "com.miui.sms",
        "com.motorola.messaging",
        "com.android.emergency",
        "com.google.android.apps.safetyhub",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.stk",
        "com.android.providers.telephony",
        "com.google.android.gms",
        "com.oplus.camera",
        "com.android.bluetooth"
    )

    private val launcherOnlyExcludedFromScreenTime = setOf(
        "android",
        "com.android.systemui",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller"
    )

    private const val CACHE_TTL_MS = 60_000L

    @Volatile
    private var cachedEssential: Set<String>? = null

    @Volatile
    private var cachedEssentialAtMs: Long = 0L

    @Volatile
    private var cachedScreenTimeExcluded: Set<String>? = null

    fun getEssentialPackages(context: Context, forceRefresh: Boolean = false): Set<String> {
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            val cached = cachedEssential
            if (cached != null && (now - cachedEssentialAtMs) in 0L..CACHE_TTL_MS) {
                return cached
            }
        }

        val pm = context.packageManager
        val result = HashSet<String>(staticEssential)
        result.add(context.packageName)

        // Default & installed home launchers
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        runCatching {
            pm.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
                .mapNotNull { it.activityInfo?.packageName }
                .forEach { result.add(it) }
            pm.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo?.packageName?.let { result.add(it) }
        }

        // Default dialer & Telecom dialer apps
        runCatching {
            val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            telecom?.defaultDialerPackage?.let { result.add(it) }
        }
        runCatching {
            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:"))
            pm.queryIntentActivities(dialIntent, PackageManager.MATCH_DEFAULT_ONLY)
                .mapNotNull { it.activityInfo?.packageName }
                .forEach { result.add(it) }
        }

        // Default SMS app & installed SMS/Messaging apps
        var dynamicSmsResolved = false
        runCatching {
            Telephony.Sms.getDefaultSmsPackage(context)?.takeIf { it.isNotBlank() }?.let {
                result.add(it)
                dynamicSmsResolved = true
            }
        }

        val smsIntents = listOf(
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_SENDTO, Uri.parse("sms:")),
            Intent(Intent.ACTION_SENDTO, Uri.parse("mmsto:")),
            Intent(Intent.ACTION_SENDTO, Uri.parse("mms:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("sms:")),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING)
        )
        for (intent in smsIntents) {
            runCatching {
                pm.queryIntentActivities(intent, 0)
                    .mapNotNull { it.activityInfo?.packageName }
                    .forEach {
                        result.add(it)
                        dynamicSmsResolved = true
                    }
            }
        }

        // Enabled input methods (keyboards)
        runCatching {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.enabledInputMethodList?.forEach { result.add(it.packageName) }
        }

        // Only cache with TTL if SMS resolved cleanly (avoids locking in an empty set during early boot).
        if (dynamicSmsResolved) {
            cachedEssential = result
            cachedEssentialAtMs = now
        }
        return result
    }

    /**
     * Packages excluded when summing daily screen time (matches Digital Wellbeing:
     * excludes SystemUI, home launcher, and permission dialogs).
     */
    fun getScreenTimeExcludedPackages(context: Context): Set<String> {
        cachedScreenTimeExcluded?.let { return it }
        val result = HashSet<String>(launcherOnlyExcludedFromScreenTime)
        val pm = context.packageManager
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        runCatching {
            pm.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
                .mapNotNull { it.activityInfo?.packageName }
                .forEach { result.add(it) }
        }
        runCatching {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.enabledInputMethodList?.forEach { result.add(it.packageName) }
        }
        cachedScreenTimeExcluded = result
        return result
    }

    fun invalidate() {
        cachedEssential = null
        cachedEssentialAtMs = 0L
        cachedScreenTimeExcluded = null
    }
}
