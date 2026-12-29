package com.studytracker.app.data.system

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import com.studytracker.app.domain.model.AppCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledApp(
    val packageName: String,
    val appName: String,
    val suggestedCategory: AppCategory,
    val isEssential: Boolean
)

class InstalledAppsProvider(private val context: Context) {

    private val iconCache = LruCache<String, Bitmap>(64)

    @Volatile
    private var cachedApps: List<InstalledApp>? = null

    @Volatile
    private var cachedNames: Map<String, String> = emptyMap()

    suspend fun getInstalledApps(forceRefresh: Boolean = false): List<InstalledApp> =
        withContext(Dispatchers.IO) {
            if (!forceRefresh) cachedApps?.let { return@withContext it }
            val pm = context.packageManager
            val essential = EssentialPackages.getEssentialPackages(context, forceRefresh)
            val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

            val resolveInfos = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(
                        mainIntent,
                        PackageManager.ResolveInfoFlags.of(0L)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(mainIntent, 0)
                }
            }.getOrDefault(emptyList())

            val seen = HashSet<String>()
            val list = ArrayList<InstalledApp>(resolveInfos.size)
            val nameMap = HashMap<String, String>(resolveInfos.size)

            for (ri in resolveInfos) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg == context.packageName || !seen.add(pkg)) continue
                val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
                val label = runCatching {
                    ri.loadLabel(pm).toString().trim()
                }.getOrNull().takeUnless { it.isNullOrBlank() } ?: pkg

                nameMap[pkg] = label
                list.add(
                    InstalledApp(
                        packageName = pkg,
                        appName = label,
                        suggestedCategory = guessCategory(pkg, label, appInfo),
                        isEssential = pkg in essential
                    )
                )
            }

            val sorted = list.sortedBy { it.appName.lowercase() }
            cachedApps = sorted
            cachedNames = nameMap
            sorted
        }

    fun getAppName(packageName: String): String {
        cachedNames[packageName]?.let { return it }
        val pm = context.packageManager
        val label = runCatching {
            val ai = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(ai).toString().trim()
        }.getOrNull().takeUnless { it.isNullOrBlank() } ?: packageName
        return label
    }

    fun getAppIconBitmap(packageName: String, sizePx: Int = 96): Bitmap? {
        iconCache.get(packageName)?.let { return it }
        val drawable = runCatching {
            context.packageManager.getApplicationIcon(packageName)
        }.getOrNull() ?: return null
        val bitmap = drawableToBitmap(drawable, sizePx)
        iconCache.put(packageName, bitmap)
        return bitmap
    }

    fun launchApp(packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) ?: return false
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            if (src.width <= sizePx * 2 && src.height <= sizePx * 2) return src
            return Bitmap.createScaledBitmap(src, sizePx, sizePx, true)
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    /**
     * Best-effort initial category hint based on Android ApplicationInfo.category
     * and common package keywords. Always editable manually by the user in App Control.
     */
    private fun guessCategory(pkg: String, label: String, info: ApplicationInfo?): AppCategory {
        val lower = "$pkg ${label.lowercase()}"
        if (info != null) {
            when (info.category) {
                ApplicationInfo.CATEGORY_GAME -> return AppCategory.GAMES
                ApplicationInfo.CATEGORY_SOCIAL -> return AppCategory.SOCIAL
                ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_AUDIO -> return AppCategory.ENTERTAINMENT
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> return AppCategory.PRODUCTIVITY
                ApplicationInfo.CATEGORY_NEWS -> return AppCategory.OTHER
                else -> Unit
            }
        }
        return when {
            listOf("instagram", "facebook", "whatsapp", "snapchat", "twitter", "telegram", "reddit", "discord", "threads", "x.com", "katana")
                .any { it in lower } -> AppCategory.SOCIAL
            listOf("youtube", "netflix", "hotstar", "primevideo", "spotify", "jio", "twitch", "mxplayer", "music", "video", "disney")
                .any { it in lower } -> AppCategory.ENTERTAINMENT
            listOf("game", "pubg", "bgmi", "freefire", "clash", "cod", "minecraft", "chess", "candy")
                .any { it in lower } -> AppCategory.GAMES
            listOf("edu", "study", "academy", "coursera", "udemy", "duolingo", "khan", "physics", "pw", "allen", "gradeup", "testbook", "ncert", "unacademy", "reader", "pdf", "anki", "quiz")
                .any { it in lower } -> AppCategory.EDUCATION
            listOf("docs", "notes", "keep", "notion", "calc", "calendar", "office", "excel", "word", "sheets", "drive", "mail", "gmail", "outlook", "slack", "zoom", "meet", "teams", "todo", "tasks")
                .any { it in lower } -> AppCategory.PRODUCTIVITY
            else -> AppCategory.OTHER
        }
    }
}
