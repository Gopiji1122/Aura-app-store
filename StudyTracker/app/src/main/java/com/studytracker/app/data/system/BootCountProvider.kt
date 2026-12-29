package com.studytracker.app.data.system

import android.content.Context
import android.provider.Settings

object BootCountProvider {
    fun currentBootCount(context: Context): Int {
        return runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        }.getOrDefault(-1)
    }
}
