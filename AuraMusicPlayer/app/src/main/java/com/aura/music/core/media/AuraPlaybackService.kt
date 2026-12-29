package com.aura.music.core.media

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.aura.music.AuraApplication
import com.aura.music.MainActivity
import com.aura.music.R
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground Media3 MediaSessionService powering background audio playback, lock-screen controls,
 * notification controls, Bluetooth/wired media buttons, headphone disconnect auto-pause,
 * audio focus / phone call handling, gapless queue playback, EQ binding, and Sleep Timer.
 */
@OptIn(UnstableApi::class)
class AuraPlaybackService : MediaSessionService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var exoPlayer: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var sleepTimerJob: Job? = null
    private var positionSaveJob: Job? = null
    private var currentTrackIsFavorite = false

    private val container get() = (application as AuraApplication).container

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()

        val extractorsFactory = ExtractorsFactory {
            val defaults = DefaultExtractorsFactory().createExtractors()
            arrayOf<Extractor>(AiffExtractor(), *defaults)
        }
        val mediaSourceFactory = DefaultMediaSourceFactory(this, extractorsFactory)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus= */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        exoPlayer = player

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_PLAYER, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val session = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityIntent)
            .setCallback(AuraSessionCallback())
            .build()
        mediaSession = session

        attachPlayerListeners(player)
        registerRuntimeCallbacks(player)
        startPeriodicPersistence(player)

        // Attach audio effects once initial preferences load
        serviceScope.launch {
            val prefs = container.preferencesRepository.preferencesFlow.first()
            player.setHandleAudioBecomingNoisy(prefs.pauseOnHeadphoneDisconnect)
            player.shuffleModeEnabled = prefs.shuffleEnabled
            player.repeatMode = when (prefs.repeatMode) {
                com.aura.music.core.model.RepeatModeState.OFF -> Player.REPEAT_MODE_OFF
                com.aura.music.core.model.RepeatModeState.ALL -> Player.REPEAT_MODE_ALL
                com.aura.music.core.model.RepeatModeState.ONE -> Player.REPEAT_MODE_ONE
            }
            player.setPlaybackSpeed(prefs.playbackSpeed)
            bindAudioEffects(player)
            updateCustomLayout()
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = exoPlayer
        persistCurrentPosition(player)
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        persistCurrentPosition(exoPlayer)
        sleepTimerJob?.cancel()
        positionSaveJob?.cancel()
        PlaybackRuntimeHub.onStartSleepTimer = null
        PlaybackRuntimeHub.onCancelSleepTimer = null
        PlaybackRuntimeHub.onUpdateAudioSessionEffects = null
        PlaybackRuntimeHub.onUpdateBecomingNoisy = null
        PlaybackRuntimeHub.onForcePauseExo = null
        PlaybackRuntimeHub.onRefreshNotificationFavorite = null
        container.audioEffectsManager.release()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        exoPlayer = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun attachPlayerListeners(player: ExoPlayer) {
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                PlaybackRuntimeHub.activeAudioSessionId.value = audioSessionId
                bindAudioEffects(player)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val trackId = mediaItem?.mediaId ?: return
                serviceScope.launch {
                    val track = container.database.trackDao().getTrackById(trackId)
                    currentTrackIsFavorite = track?.isFavorite ?: false
                    updateCustomLayout()
                    if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                        reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK ||
                        reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED
                    ) {
                        if (player.isPlaying || player.playWhenReady) {
                            container.database.trackDao().recordPlay(trackId)
                        }
                    }
                    persistCurrentPosition(player)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    val id = player.currentMediaItem?.mediaId
                    if (id != null) {
                        serviceScope.launch {
                            val track = container.database.trackDao().getTrackById(id)
                            if (track != null && (System.currentTimeMillis() - track.lastPlayedAt) > 15_000L) {
                                container.database.trackDao().recordPlay(id)
                            }
                        }
                    }
                } else {
                    persistCurrentPosition(player)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val currentItem = player.currentMediaItem
                val title = currentItem?.mediaMetadata?.title?.toString() ?: "Audio file"
                val uriStr = currentItem?.localConfiguration?.uri?.toString().orEmpty()
                val mime = currentItem?.localConfiguration?.mimeType
                val friendlyMessage = when {
                    MetadataExtractor.isWmaExtension(uriStr, mime) && !MetadataExtractor.isWmaDecoderAvailable() ->
                        "WMA codec is not supported by this device for \"$title\"."
                    else -> "Cannot play \"$title\". The file may be corrupted or unsupported."
                }
                PlaybackRuntimeHub.postError(friendlyMessage)
                // Keep queue responsive by skipping if another item exists
                if (player.hasNextMediaItem()) {
                    player.seekToNextMediaItem()
                    player.prepare()
                }
            }
        })
    }

    private fun registerRuntimeCallbacks(player: ExoPlayer) {
        PlaybackRuntimeHub.onStartSleepTimer = { minutes -> startSleepTimer(minutes) }
        PlaybackRuntimeHub.onCancelSleepTimer = { cancelSleepTimer() }
        PlaybackRuntimeHub.onUpdateAudioSessionEffects = { bindAudioEffects(player) }
        PlaybackRuntimeHub.onUpdateBecomingNoisy = { enabled ->
            player.setHandleAudioBecomingNoisy(enabled)
        }
        PlaybackRuntimeHub.onForcePauseExo = {
            if (player.isPlaying) player.pause()
        }
        PlaybackRuntimeHub.onRefreshNotificationFavorite = {
            serviceScope.launch {
                val id = player.currentMediaItem?.mediaId ?: return@launch
                currentTrackIsFavorite = container.database.trackDao().getTrackById(id)?.isFavorite ?: false
                updateCustomLayout()
            }
        }
    }

    private fun bindAudioEffects(player: ExoPlayer) {
        val sessionId = player.audioSessionId
        if (sessionId <= 0 || sessionId == C.AUDIO_SESSION_ID_UNSET) return
        PlaybackRuntimeHub.activeAudioSessionId.value = sessionId
        serviceScope.launch {
            val prefs = container.preferencesRepository.preferencesFlow.first()
            container.audioEffectsManager.attachToSession(sessionId, prefs.equalizer)
            PlaybackRuntimeHub.eqCapabilities.value = container.audioEffectsManager.capabilities.value
        }
    }

    private fun startPeriodicPersistence(player: ExoPlayer) {
        positionSaveJob?.cancel()
        positionSaveJob = serviceScope.launch {
            while (isActive) {
                delay(5_000L)
                if (player.isPlaying) {
                    persistCurrentPosition(player)
                }
            }
        }
    }

    private fun persistCurrentPosition(player: ExoPlayer?) {
        if (player == null) return
        val id = player.currentMediaItem?.mediaId
        val pos = player.currentPosition.coerceAtLeast(0L)
        val idx = player.currentMediaItemIndex.coerceAtLeast(0)
        serviceScope.launch {
            container.preferencesRepository.saveLastSession(id, pos, idx)
            if (id != null && pos > 0L) {
                container.database.trackDao().saveResumePosition(id, pos)
            }
        }
    }

    private fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        val totalSeconds = (minutes * 60).coerceAtLeast(1)
        PlaybackRuntimeHub.sleepRemainingSeconds.value = totalSeconds
        sleepTimerJob = serviceScope.launch {
            var remaining = totalSeconds
            while (remaining > 0 && isActive) {
                delay(1_000L)
                remaining--
                PlaybackRuntimeHub.sleepRemainingSeconds.value = remaining
            }
            if (remaining <= 0) {
                exoPlayer?.pause()
                PlaybackRuntimeHub.sleepRemainingSeconds.value = null
            }
        }
    }

    private fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        PlaybackRuntimeHub.sleepRemainingSeconds.value = null
    }

    private fun updateCustomLayout() {
        val session = mediaSession ?: return
        val favButton = CommandButton.Builder()
            .setDisplayName(if (currentTrackIsFavorite) "Remove Favourite" else "Favourite")
            .setIconResId(
                if (currentTrackIsFavorite) android.R.drawable.btn_star_big_on
                else android.R.drawable.btn_star_big_off
            )
            .setSessionCommand(SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY))
            .build()
        session.setCustomLayout(listOf(favButton))
    }

    private inner class AuraSessionCallback : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val base = super.onConnect(session, controller)
            val customCommands = base.availableSessionCommands.buildUpon()
                .add(SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.accept(customCommands, base.availablePlayerCommands)
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            if (customCommand.customAction == ACTION_TOGGLE_FAVORITE) {
                val trackId = exoPlayer?.currentMediaItem?.mediaId
                if (trackId != null) {
                    serviceScope.launch {
                        val dao = container.database.trackDao()
                        val track = dao.getTrackById(trackId) ?: return@launch
                        val nextFav = !track.isFavorite
                        dao.setFavorite(trackId, nextFav)
                        currentTrackIsFavorite = nextFav
                        updateCustomLayout()
                        PlaybackRuntimeHub.favoriteToggleRequests.tryEmit(trackId)
                    }
                }
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            return super.onCustomCommand(session, controller, customCommand, args)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.playback_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.playback_channel_description)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "aura_playback_channel"
        const val EXTRA_OPEN_PLAYER = "com.aura.music.OPEN_PLAYER"
        const val ACTION_TOGGLE_FAVORITE = "com.aura.music.TOGGLE_FAVORITE"
    }
}
