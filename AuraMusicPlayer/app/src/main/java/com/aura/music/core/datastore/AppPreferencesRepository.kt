package com.aura.music.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aura.music.core.model.EqPreset
import com.aura.music.core.model.EqualizerState
import com.aura.music.core.model.RepeatModeState
import com.aura.music.core.model.SortOrder
import com.aura.music.core.theme.AccentTheme
import com.aura.music.core.theme.AppearanceMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.auraDataStore: DataStore<Preferences> by preferencesDataStore(name = "aura_prefs")

data class AppPreferences(
    val accentTheme: AccentTheme = AccentTheme.DEFAULT,
    val appearanceMode: AppearanceMode = AppearanceMode.DARK,
    val amoledMode: Boolean = true,
    val sortOrder: SortOrder = SortOrder.TITLE,
    val sortAscending: Boolean = true,
    val minDurationSec: Int = 0,
    val autoScanOnStartup: Boolean = true,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val resumeLastSession: Boolean = true,
    val pauseOnHeadphoneDisconnect: Boolean = true,
    val gaplessEnabled: Boolean = true,
    val playbackSpeed: Float = 1.0f,
    val defaultSleepMinutes: Int = 30,
    val lastTrackId: String? = null,
    val lastPositionMs: Long = 0L,
    val lastQueueIndex: Int = 0,
    val compactNotification: Boolean = false,
    val showArtworkOnLockScreen: Boolean = true,
    val equalizer: EqualizerState = EqualizerState()
)

class AppPreferencesRepository(private val context: Context) {

    private object Keys {
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val APPEARANCE_MODE = stringPreferencesKey("appearance_mode")
        val AMOLED_MODE = booleanPreferencesKey("amoled_mode")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val SORT_ASC = booleanPreferencesKey("sort_ascending")
        val MIN_DURATION_SEC = intPreferencesKey("min_duration_sec")
        val AUTO_SCAN = booleanPreferencesKey("auto_scan_startup")
        val SHUFFLE = booleanPreferencesKey("shuffle_enabled")
        val REPEAT = stringPreferencesKey("repeat_mode")
        val RESUME_SESSION = booleanPreferencesKey("resume_last_session")
        val PAUSE_NOISY = booleanPreferencesKey("pause_headphone_disconnect")
        val GAPLESS = booleanPreferencesKey("gapless_enabled")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val DEFAULT_SLEEP_MIN = intPreferencesKey("default_sleep_minutes")
        val LAST_TRACK_ID = stringPreferencesKey("last_track_id")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val LAST_QUEUE_INDEX = intPreferencesKey("last_queue_index")
        val COMPACT_NOTIFICATION = booleanPreferencesKey("compact_notification")
        val LOCKSCREEN_ART = booleanPreferencesKey("show_lockscreen_art")

        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_BANDS = stringPreferencesKey("eq_bands_csv")
        val EQ_BASS_ENABLED = booleanPreferencesKey("eq_bass_enabled")
        val EQ_BASS_STRENGTH = intPreferencesKey("eq_bass_strength")
        val EQ_VIRT_ENABLED = booleanPreferencesKey("eq_virt_enabled")
        val EQ_VIRT_STRENGTH = intPreferencesKey("eq_virt_strength")
        val EQ_TEN_BAND = booleanPreferencesKey("eq_ten_band")
    }

    val preferencesFlow: Flow<AppPreferences> = context.auraDataStore.data.map { p ->
        val rawBands = p[Keys.EQ_BANDS]
        val parsedBands = rawBands?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.takeIf { it.isNotEmpty() }
            ?: listOf(0, 0, 0, 0, 0)

        AppPreferences(
            accentTheme = AccentTheme.fromId(p[Keys.ACCENT_THEME]),
            appearanceMode = AppearanceMode.fromId(p[Keys.APPEARANCE_MODE]),
            amoledMode = p[Keys.AMOLED_MODE] ?: true,
            sortOrder = SortOrder.fromId(p[Keys.SORT_ORDER]),
            sortAscending = p[Keys.SORT_ASC] ?: true,
            minDurationSec = (p[Keys.MIN_DURATION_SEC] ?: 0).coerceIn(0, 300),
            autoScanOnStartup = p[Keys.AUTO_SCAN] ?: true,
            shuffleEnabled = p[Keys.SHUFFLE] ?: false,
            repeatMode = RepeatModeState.fromId(p[Keys.REPEAT]),
            resumeLastSession = p[Keys.RESUME_SESSION] ?: true,
            pauseOnHeadphoneDisconnect = p[Keys.PAUSE_NOISY] ?: true,
            gaplessEnabled = p[Keys.GAPLESS] ?: true,
            playbackSpeed = (p[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
            defaultSleepMinutes = (p[Keys.DEFAULT_SLEEP_MIN] ?: 30).coerceIn(1, 240),
            lastTrackId = p[Keys.LAST_TRACK_ID],
            lastPositionMs = (p[Keys.LAST_POSITION_MS] ?: 0L).coerceAtLeast(0L),
            lastQueueIndex = (p[Keys.LAST_QUEUE_INDEX] ?: 0).coerceAtLeast(0),
            compactNotification = p[Keys.COMPACT_NOTIFICATION] ?: false,
            showArtworkOnLockScreen = p[Keys.LOCKSCREEN_ART] ?: true,
            equalizer = EqualizerState(
                enabled = p[Keys.EQ_ENABLED] ?: false,
                preset = EqPreset.fromId(p[Keys.EQ_PRESET]),
                bandLevelsMb = parsedBands,
                bassBoostEnabled = p[Keys.EQ_BASS_ENABLED] ?: false,
                bassBoostStrength = (p[Keys.EQ_BASS_STRENGTH] ?: 350).coerceIn(0, 1000),
                virtualizerEnabled = p[Keys.EQ_VIRT_ENABLED] ?: false,
                virtualizerStrength = (p[Keys.EQ_VIRT_STRENGTH] ?: 300).coerceIn(0, 1000),
                useTenBandIfSupported = p[Keys.EQ_TEN_BAND] ?: false
            )
        )
    }

    suspend fun setAccentTheme(theme: AccentTheme) {
        context.auraDataStore.edit { it[Keys.ACCENT_THEME] = theme.id }
    }

    suspend fun setAppearanceMode(mode: AppearanceMode) {
        context.auraDataStore.edit { it[Keys.APPEARANCE_MODE] = mode.id }
    }

    suspend fun setAmoledMode(enabled: Boolean) {
        context.auraDataStore.edit { it[Keys.AMOLED_MODE] = enabled }
    }

    suspend fun resetThemeToDefault() {
        context.auraDataStore.edit {
            it[Keys.ACCENT_THEME] = AccentTheme.DEFAULT.id
            it[Keys.APPEARANCE_MODE] = AppearanceMode.DARK.id
            it[Keys.AMOLED_MODE] = true
        }
    }

    suspend fun setSort(order: SortOrder, ascending: Boolean) {
        context.auraDataStore.edit {
            it[Keys.SORT_ORDER] = order.id
            it[Keys.SORT_ASC] = ascending
        }
    }

    suspend fun setMinDurationSec(seconds: Int) {
        context.auraDataStore.edit { it[Keys.MIN_DURATION_SEC] = seconds.coerceIn(0, 300) }
    }

    suspend fun setAutoScanOnStartup(enabled: Boolean) {
        context.auraDataStore.edit { it[Keys.AUTO_SCAN] = enabled }
    }

    suspend fun setShuffle(enabled: Boolean) {
        context.auraDataStore.edit { it[Keys.SHUFFLE] = enabled }
    }

    suspend fun setRepeatMode(mode: RepeatModeState) {
        context.auraDataStore.edit { it[Keys.REPEAT] = mode.id }
    }

    suspend fun setResumeLastSession(enabled: Boolean) {
        context.auraDataStore.edit { it[Keys.RESUME_SESSION] = enabled }
    }

    suspend fun setPauseOnHeadphoneDisconnect(enabled: Boolean) {
        context.auraDataStore.edit { it[Keys.PAUSE_NOISY] = enabled }
    }

    suspend fun setGaplessEnabled(enabled: Boolean) {
        context.auraDataStore.edit { it[Keys.GAPLESS] = enabled }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.auraDataStore.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setDefaultSleepMinutes(minutes: Int) {
        context.auraDataStore.edit { it[Keys.DEFAULT_SLEEP_MIN] = minutes.coerceIn(1, 240) }
    }

    suspend fun setCompactNotification(compact: Boolean) {
        context.auraDataStore.edit { it[Keys.COMPACT_NOTIFICATION] = compact }
    }

    suspend fun setShowArtworkOnLockScreen(show: Boolean) {
        context.auraDataStore.edit { it[Keys.LOCKSCREEN_ART] = show }
    }

    suspend fun saveLastSession(trackId: String?, positionMs: Long, queueIndex: Int) {
        context.auraDataStore.edit {
            if (trackId != null) {
                it[Keys.LAST_TRACK_ID] = trackId
            } else {
                it.remove(Keys.LAST_TRACK_ID)
            }
            it[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
            it[Keys.LAST_QUEUE_INDEX] = queueIndex.coerceAtLeast(0)
        }
    }

    suspend fun saveEqualizerState(state: EqualizerState) {
        context.auraDataStore.edit {
            it[Keys.EQ_ENABLED] = state.enabled
            it[Keys.EQ_PRESET] = state.preset.id
            it[Keys.EQ_BANDS] = state.bandLevelsMb.joinToString(",")
            it[Keys.EQ_BASS_ENABLED] = state.bassBoostEnabled
            it[Keys.EQ_BASS_STRENGTH] = state.bassBoostStrength.coerceIn(0, 1000)
            it[Keys.EQ_VIRT_ENABLED] = state.virtualizerEnabled
            it[Keys.EQ_VIRT_STRENGTH] = state.virtualizerStrength.coerceIn(0, 1000)
            it[Keys.EQ_TEN_BAND] = state.useTenBandIfSupported
        }
    }
}
