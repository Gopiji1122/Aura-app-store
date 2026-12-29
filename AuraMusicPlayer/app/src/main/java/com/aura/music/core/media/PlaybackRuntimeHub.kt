package com.aura.music.core.media

import com.aura.music.core.model.EqualizerCapabilities
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-process reactive bridge shared between AuraPlaybackService and PlaybackController so
 * background sleep timer countdowns, real Android AudioEffect capabilities, and playback error
 * messages stay synchronized across configuration changes and screen-off background playback.
 */
object PlaybackRuntimeHub {
    val sleepRemainingSeconds = MutableStateFlow<Int?>(null)
    val eqCapabilities = MutableStateFlow(EqualizerCapabilities())
    val activeAudioSessionId = MutableStateFlow(0)

    private val _playbackErrors = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val playbackErrors: SharedFlow<String> = _playbackErrors.asSharedFlow()

    val favoriteToggleRequests = MutableSharedFlow<String>(extraBufferCapacity = 4)

    fun postError(message: String) {
        _playbackErrors.tryEmit(message)
    }

    var onStartSleepTimer: ((Int) -> Unit)? = null
    var onCancelSleepTimer: (() -> Unit)? = null
    var onUpdateAudioSessionEffects: (() -> Unit)? = null
    var onUpdateBecomingNoisy: ((Boolean) -> Unit)? = null
    var onForcePauseExo: (() -> Unit)? = null
    var onRefreshNotificationFavorite: (() -> Unit)? = null
}
