package com.aura.music.core.media

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.aura.music.core.database.QueueDao
import com.aura.music.core.database.TrackDao
import com.aura.music.core.database.TrackEntity
import com.aura.music.core.datastore.AppPreferencesRepository
import com.aura.music.core.model.EqPreset
import com.aura.music.core.model.EqualizerCapabilities
import com.aura.music.core.model.EqualizerState
import com.aura.music.core.model.RepeatModeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val currentTrack: TrackEntity? = null,
    val queue: List<TrackEntity> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val playbackSpeed: Float = 1.0f,
    val isMidiActive: Boolean = false
)

/**
 * Unified UI-facing playback controller connecting asynchronously to AuraPlaybackService via
 * MediaController and transparently bridging MIDI fallback playback when a .mid/.midi track plays.
 */
class PlaybackController(
    private val context: Context,
    private val trackDao: TrackDao,
    private val queueDao: QueueDao,
    private val artworkLoader: ArtworkLoader,
    private val preferencesRepository: AppPreferencesRepository,
    private val audioEffectsManager: AudioEffectsManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaController: MediaController? = null
    private val midiEngine = MidiPlaybackEngine(context)
    private var progressJob: Job? = null
    private var restoredOnce = false

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    val sleepRemainingSeconds: StateFlow<Int?> = PlaybackRuntimeHub.sleepRemainingSeconds
    val eqCapabilities: StateFlow<EqualizerCapabilities> = audioEffectsManager.capabilities
    val playbackErrors: SharedFlow<String> = PlaybackRuntimeHub.playbackErrors

    init {
        midiEngine.onCompletion = {
            scope.launch { handleMidiComplete() }
        }
        midiEngine.onError = { msg ->
            PlaybackRuntimeHub.postError(msg)
        }
        connectService()
        startProgressTicker()
        scope.launch {
            PlaybackRuntimeHub.favoriteToggleRequests.collect { trackId ->
                val updated = trackDao.getTrackById(trackId) ?: return@collect
                val st = _state.value
                _state.value = st.copy(
                    currentTrack = if (st.currentTrack?.id == trackId) updated else st.currentTrack,
                    queue = st.queue.map { if (it.id == trackId) updated else it }
                )
            }
        }
    }

    private fun connectService() {
        val token = SessionToken(context, ComponentName(context, AuraPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                val controller = runCatching { future.get() }.getOrNull() ?: return@addListener
                mediaController = controller
                attachControllerListener(controller)
                scope.launch { restorePreviousSessionIfNeeded(controller) }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private fun attachControllerListener(controller: MediaController) {
        controller.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!midiEngine.isActive) {
                    _state.value = _state.value.copy(isPlaying = isPlaying)
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (!midiEngine.isActive) {
                    syncFromController(controller)
                }
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                _state.value = _state.value.copy(shuffleEnabled = shuffleModeEnabled)
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                val mapped = when (repeatMode) {
                    Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
                    Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
                    else -> RepeatModeState.OFF
                }
                _state.value = _state.value.copy(repeatMode = mapped)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (!midiEngine.isActive) {
                    syncFromController(controller)
                }
            }
        })
    }

    private suspend fun restorePreviousSessionIfNeeded(controller: MediaController) {
        if (restoredOnce) return
        restoredOnce = true
        val prefs = preferencesRepository.preferencesFlow.first()
        _state.value = _state.value.copy(
            shuffleEnabled = prefs.shuffleEnabled,
            repeatMode = prefs.repeatMode,
            playbackSpeed = prefs.playbackSpeed
        )
        if (!prefs.resumeLastSession || controller.mediaItemCount > 0) {
            if (controller.mediaItemCount > 0) syncFromController(controller)
            return
        }
        val savedQueue = queueDao.getQueueTracks()
        if (savedQueue.isEmpty()) return
        val targetIndex = savedQueue.indexOfFirst { it.id == prefs.lastTrackId }
            .takeIf { it >= 0 }
            ?: prefs.lastQueueIndex.coerceIn(0, savedQueue.lastIndex)
        val items = savedQueue.map { toMediaItem(it) }
        controller.setMediaItems(items, targetIndex, prefs.lastPositionMs)
        controller.prepare()
        controller.pause()
        _state.value = _state.value.copy(
            queue = savedQueue,
            currentIndex = targetIndex,
            currentTrack = savedQueue[targetIndex],
            positionMs = prefs.lastPositionMs,
            durationMs = savedQueue[targetIndex].durationMs,
            isPlaying = false,
            isMidiActive = false
        )
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                if (midiEngine.isActive) {
                    val pos = midiEngine.refreshPosition()
                    val dur = midiEngine.durationMs.value.takeIf { it > 0 } ?: (_state.value.currentTrack?.durationMs ?: 0L)
                    _state.value = _state.value.copy(
                        positionMs = pos,
                        durationMs = dur,
                        isPlaying = midiEngine.isPlaying.value
                    )
                } else {
                    mediaController?.let { c ->
                        if (c.mediaItemCount > 0) {
                            val dur = c.duration.takeIf { it > 0L } ?: (_state.value.currentTrack?.durationMs ?: 0L)
                            _state.value = _state.value.copy(
                                positionMs = c.currentPosition.coerceAtLeast(0L),
                                durationMs = dur,
                                isPlaying = c.isPlaying
                            )
                        }
                    }
                }
                delay(400L)
            }
        }
    }

    private fun syncFromController(controller: MediaController) {
        val idx = controller.currentMediaItemIndex
        val currentQueue = _state.value.queue
        val track = currentQueue.getOrNull(idx)
            ?: controller.currentMediaItem?.mediaId?.let { id -> currentQueue.firstOrNull { it.id == id } }
        val dur = controller.duration.takeIf { it > 0L } ?: (track?.durationMs ?: 0L)
        _state.value = _state.value.copy(
            currentIndex = idx.takeIf { it in currentQueue.indices } ?: -1,
            currentTrack = track ?: _state.value.currentTrack,
            isPlaying = controller.isPlaying,
            positionMs = controller.currentPosition.coerceAtLeast(0L),
            durationMs = dur,
            isMidiActive = false
        )
    }

    fun playTracks(tracks: List<TrackEntity>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, tracks.lastIndex)
        val target = tracks[safeIdx]

        // Warn early for unsupported WMA on devices lacking a vendor codec
        if (MetadataExtractor.isWmaExtension(target.fileName, target.mimeType) && !MetadataExtractor.isWmaDecoderAvailable()) {
            PlaybackRuntimeHub.postError("WMA codec isn't available on this device for \"${target.title}\".")
        }

        scope.launch {
            queueDao.replaceQueue(tracks.map { it.id })
            trackDao.recordPlay(target.id)
            val refreshed = trackDao.getTrackById(target.id) ?: target
            val updatedList = tracks.toMutableList().apply { set(safeIdx, refreshed) }

            if (MetadataExtractor.isMidiExtension(target.fileName) || MetadataExtractor.isMidiExtension(target.contentUri)) {
                PlaybackRuntimeHub.onForcePauseExo?.invoke()
                val speed = _state.value.playbackSpeed
                val ok = midiEngine.playUri(Uri.parse(target.contentUri), startPositionMs = 0L, speed = speed)
                _state.value = _state.value.copy(
                    queue = updatedList,
                    currentIndex = safeIdx,
                    currentTrack = refreshed,
                    isPlaying = ok,
                    positionMs = 0L,
                    durationMs = midiEngine.durationMs.value.takeIf { it > 0 } ?: refreshed.durationMs,
                    isMidiActive = ok
                )
                return@launch
            }

            midiEngine.stop()
            val controller = mediaController ?: run {
                PlaybackRuntimeHub.postError("Playback service is still starting. Please tap play again.")
                return@launch
            }
            val items = updatedList.map { toMediaItem(it) }
            controller.setMediaItems(items, safeIdx, 0L)
            controller.prepare()
            controller.play()
            _state.value = _state.value.copy(
                queue = updatedList,
                currentIndex = safeIdx,
                currentTrack = refreshed,
                isPlaying = true,
                positionMs = 0L,
                durationMs = refreshed.durationMs,
                isMidiActive = false
            )
            PlaybackRuntimeHub.onRefreshNotificationFavorite?.invoke()
        }
    }

    fun playNext(track: TrackEntity) {
        val current = _state.value
        val existingQueue = current.queue.toMutableList()
        if (existingQueue.isEmpty()) {
            playTracks(listOf(track), 0)
            return
        }
        val insertIdx = (current.currentIndex + 1).coerceIn(0, existingQueue.size)
        existingQueue.add(insertIdx, track)
        scope.launch {
            queueDao.replaceQueue(existingQueue.map { it.id })
            if (!midiEngine.isActive) {
                mediaController?.addMediaItem(insertIdx, toMediaItem(track))
            }
            _state.value = current.copy(queue = existingQueue)
        }
    }

    fun addToQueue(tracks: List<TrackEntity>) {
        if (tracks.isEmpty()) return
        val current = _state.value
        if (current.queue.isEmpty()) {
            playTracks(tracks, 0)
            return
        }
        val updated = current.queue + tracks
        scope.launch {
            queueDao.replaceQueue(updated.map { it.id })
            if (!midiEngine.isActive) {
                mediaController?.addMediaItems(tracks.map { toMediaItem(it) })
            }
            _state.value = current.copy(queue = updated)
        }
    }

    fun removeFromQueue(index: Int) {
        val current = _state.value
        if (index !in current.queue.indices) return
        val updated = current.queue.toMutableList().also { it.removeAt(index) }
        scope.launch {
            queueDao.replaceQueue(updated.map { it.id })
            if (!midiEngine.isActive) {
                mediaController?.removeMediaItem(index)
            }
            val newIndex = when {
                updated.isEmpty() -> -1
                index < current.currentIndex -> current.currentIndex - 1
                index == current.currentIndex -> current.currentIndex.coerceAtMost(updated.lastIndex)
                else -> current.currentIndex
            }
            _state.value = current.copy(
                queue = updated,
                currentIndex = newIndex,
                currentTrack = updated.getOrNull(newIndex)
            )
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val current = _state.value
        if (fromIndex !in current.queue.indices || toIndex !in current.queue.indices || fromIndex == toIndex) return
        val updated = current.queue.toMutableList()
        val moved = updated.removeAt(fromIndex)
        updated.add(toIndex, moved)
        val newCurrent = when (current.currentIndex) {
            fromIndex -> toIndex
            in (minOf(fromIndex, toIndex)..maxOf(fromIndex, toIndex)) -> {
                if (fromIndex < toIndex) current.currentIndex - 1 else current.currentIndex + 1
            }
            else -> current.currentIndex
        }
        scope.launch {
            queueDao.replaceQueue(updated.map { it.id })
            if (!midiEngine.isActive) {
                mediaController?.moveMediaItem(fromIndex, toIndex)
            }
            _state.value = current.copy(queue = updated, currentIndex = newCurrent)
        }
    }

    fun jumpToQueueIndex(index: Int) {
        val queue = _state.value.queue
        if (index !in queue.indices) return
        val target = queue[index]
        if (MetadataExtractor.isMidiExtension(target.fileName)) {
            playTracks(queue, index)
        } else {
            midiEngine.stop()
            val c = mediaController ?: return
            if (c.mediaItemCount == queue.size) {
                c.seekToDefaultPosition(index)
                c.prepare()
                c.play()
                _state.value = _state.value.copy(currentIndex = index, currentTrack = target, isPlaying = true, isMidiActive = false)
            } else {
                playTracks(queue, index)
            }
        }
    }

    fun clearQueue() {
        midiEngine.stop()
        mediaController?.clearMediaItems()
        scope.launch { queueDao.clearQueue() }
        _state.value = PlaybackUiState(
            shuffleEnabled = _state.value.shuffleEnabled,
            repeatMode = _state.value.repeatMode,
            playbackSpeed = _state.value.playbackSpeed
        )
    }

    fun togglePlayPause() {
        if (midiEngine.isActive) {
            if (midiEngine.isPlaying.value) midiEngine.pause() else midiEngine.resume()
            _state.value = _state.value.copy(isPlaying = midiEngine.isPlaying.value)
            return
        }
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.mediaItemCount == 0 && _state.value.queue.isNotEmpty()) {
                playTracks(_state.value.queue, _state.value.currentIndex.coerceAtLeast(0))
            } else {
                controller.prepare()
                controller.play()
            }
        }
    }

    fun skipNext() {
        val st = _state.value
        if (st.queue.isEmpty()) return
        if (st.isMidiActive) {
            val nextIdx = (st.currentIndex + 1) % st.queue.size
            playTracks(st.queue, nextIdx)
            return
        }
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        } else if (st.repeatMode == RepeatModeState.ALL) {
            controller.seekToDefaultPosition(0)
        }
    }

    fun skipPrevious() {
        val st = _state.value
        if (st.queue.isEmpty()) return
        if (st.positionMs > 3_500L) {
            seekTo(0L)
            return
        }
        if (st.isMidiActive) {
            val prevIdx = if (st.currentIndex > 0) st.currentIndex - 1 else st.queue.lastIndex
            playTracks(st.queue, prevIdx)
            return
        }
        val controller = mediaController ?: return
        if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else {
            controller.seekToDefaultPosition(st.queue.lastIndex)
        }
    }

    fun seekTo(positionMs: Long) {
        if (midiEngine.isActive) {
            midiEngine.seekTo(positionMs)
        } else {
            mediaController?.seekTo(positionMs.coerceAtLeast(0L))
        }
        _state.value = _state.value.copy(positionMs = positionMs.coerceAtLeast(0L))
    }

    fun toggleShuffle() {
        val next = !_state.value.shuffleEnabled
        mediaController?.shuffleModeEnabled = next
        _state.value = _state.value.copy(shuffleEnabled = next)
        scope.launch { preferencesRepository.setShuffle(next) }
    }

    fun cycleRepeatMode() {
        val next = _state.value.repeatMode.next()
        mediaController?.repeatMode = when (next) {
            RepeatModeState.OFF -> Player.REPEAT_MODE_OFF
            RepeatModeState.ALL -> Player.REPEAT_MODE_ALL
            RepeatModeState.ONE -> Player.REPEAT_MODE_ONE
        }
        _state.value = _state.value.copy(repeatMode = next)
        scope.launch { preferencesRepository.setRepeatMode(next) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        mediaController?.setPlaybackSpeed(clamped)
        midiEngine.setSpeed(clamped)
        _state.value = _state.value.copy(playbackSpeed = clamped)
        scope.launch { preferencesRepository.setPlaybackSpeed(clamped) }
    }

    fun toggleFavorite(trackId: String) {
        scope.launch {
            val track = trackDao.getTrackById(trackId) ?: return@launch
            val nextFav = !track.isFavorite
            trackDao.setFavorite(trackId, nextFav)
            val current = _state.value
            val updatedQueue = current.queue.map {
                if (it.id == trackId) it.copy(isFavorite = nextFav) else it
            }
            val updatedCurrent = if (current.currentTrack?.id == trackId) {
                current.currentTrack.copy(isFavorite = nextFav)
            } else current.currentTrack
            _state.value = current.copy(queue = updatedQueue, currentTrack = updatedCurrent)
            PlaybackRuntimeHub.onRefreshNotificationFavorite?.invoke()
        }
    }

    fun startSleepTimer(minutes: Int) {
        PlaybackRuntimeHub.onStartSleepTimer?.invoke(minutes.coerceIn(1, 240))
    }

    fun cancelSleepTimer() {
        PlaybackRuntimeHub.onCancelSleepTimer?.invoke()
    }

    fun applyEqualizerState(eqState: EqualizerState) {
        audioEffectsManager.applyState(eqState)
        PlaybackRuntimeHub.onUpdateAudioSessionEffects?.invoke()
        scope.launch { preferencesRepository.saveEqualizerState(eqState) }
    }

    fun selectPreset(current: EqualizerState, preset: EqPreset) {
        val targetBands = audioEffectsManager.capabilities.value.bandCount
        val bands = if (preset == EqPreset.CUSTOM) current.bandLevelsMb else audioEffectsManager.levelsForPreset(preset, targetBands)
        applyEqualizerState(current.copy(preset = preset, bandLevelsMb = bands))
    }

    fun resetEqualizer() {
        val targetBands = audioEffectsManager.capabilities.value.bandCount
        applyEqualizerState(
            EqualizerState(
                enabled = false,
                preset = EqPreset.NORMAL,
                bandLevelsMb = List(targetBands) { 0 },
                bassBoostEnabled = false,
                bassBoostStrength = 350,
                virtualizerEnabled = false,
                virtualizerStrength = 300,
                useTenBandIfSupported = false
            )
        )
    }

    fun updatePauseOnHeadphoneDisconnect(enabled: Boolean) {
        PlaybackRuntimeHub.onUpdateBecomingNoisy?.invoke(enabled)
        scope.launch { preferencesRepository.setPauseOnHeadphoneDisconnect(enabled) }
    }

    /** Plays a single audio file URI received via external VIEW intent. */
    fun playExternalUri(uri: Uri) {
        scope.launch {
            val existing = trackDao.getAllTracks().firstOrNull { it.contentUri == uri.toString() }
            if (existing != null) {
                playTracks(listOf(existing), 0)
            } else {
                val extractor = MetadataExtractor(context)
                val meta = extractor.extractMetadata(uri)
                val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Local Audio"
                val tempTrack = TrackEntity(
                    id = "ext_${uri.toString().hashCode().toUInt()}",
                    contentUri = uri.toString(),
                    relativePath = "",
                    folderPath = "/",
                    fileName = name,
                    title = meta.title ?: name.substringBeforeLast('.'),
                    artist = meta.artist ?: "Unknown Artist",
                    album = meta.album ?: "External Audio",
                    albumArtist = meta.albumArtist ?: "Unknown Artist",
                    genre = meta.genre ?: "Unknown Genre",
                    year = meta.year,
                    trackNumber = meta.trackNumber,
                    durationMs = meta.durationMs,
                    sizeBytes = 0L,
                    mimeType = meta.mimeType ?: "audio/*",
                    dateAddedSec = System.currentTimeMillis() / 1000L
                )
                playTracks(listOf(tempTrack), 0)
            }
        }
    }

    private fun handleMidiComplete() {
        val st = _state.value
        when (st.repeatMode) {
            RepeatModeState.ONE -> if (st.currentTrack != null) playTracks(st.queue, st.currentIndex)
            RepeatModeState.ALL -> if (st.queue.isNotEmpty()) playTracks(st.queue, (st.currentIndex + 1) % st.queue.size)
            RepeatModeState.OFF -> if (st.currentIndex + 1 < st.queue.size) {
                playTracks(st.queue, st.currentIndex + 1)
            } else {
                _state.value = st.copy(isPlaying = false, positionMs = st.durationMs)
            }
        }
    }

    private fun toMediaItem(track: TrackEntity): MediaItem {
        val cachedArtFile = artworkLoader.getCachedArtworkFile(track.id)
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .setGenre(track.genre)
        if (cachedArtFile != null) {
            metadataBuilder.setArtworkUri(Uri.fromFile(cachedArtFile))
        }
        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(Uri.parse(track.contentUri))
            .setMimeType(track.mimeType.takeIf { it.isNotBlank() && it != "audio/*" })
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }
}
