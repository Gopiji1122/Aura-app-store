package com.aura.music.core.media

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local fallback playback engine for MIDI (.mid/.midi/.smf) files using Android's built-in
 * MediaPlayer / Sonivox synthesizer (100% offline, used only when a MIDI track is selected).
 */
class MidiPlaybackEngine(private val context: Context) {
    private var mediaPlayer: MediaPlayer? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    var onCompletion: (() -> Unit)? = null
    var onError: ((String) -> Unit)? = null

    val isActive: Boolean get() = mediaPlayer != null

    fun playUri(uri: Uri, startPositionMs: Long = 0L, speed: Float = 1.0f): Boolean {
        stop()
        return runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(context, uri)
                setOnCompletionListener {
                    _isPlaying.value = false
                    _positionMs.value = _durationMs.value
                    onCompletion?.invoke()
                }
                setOnErrorListener { _, what, extra ->
                    _isPlaying.value = false
                    onError?.invoke("MIDI playback failed ($what/$extra). This device may not support this MIDI file.")
                    true
                }
                prepare()
                _durationMs.value = duration.toLong().coerceAtLeast(0L)
                if (startPositionMs > 0L) seekTo(startPositionMs.toInt())
                runCatching {
                    playbackParams = playbackParams.setSpeed(speed.coerceIn(0.5f, 2.0f))
                }
                start()
            }
            mediaPlayer = mp
            _isPlaying.value = true
            _positionMs.value = startPositionMs
            true
        }.getOrElse {
            onError?.invoke("Unable to play MIDI file locally on this device.")
            stop()
            false
        }
    }

    fun pause() {
        runCatching {
            mediaPlayer?.let {
                if (it.isPlaying) {
                    it.pause()
                    _positionMs.value = it.currentPosition.toLong()
                }
            }
        }
        _isPlaying.value = false
    }

    fun resume() {
        runCatching {
            mediaPlayer?.let {
                it.start()
                _isPlaying.value = true
            }
        }
    }

    fun seekTo(positionMs: Long) {
        runCatching {
            mediaPlayer?.let {
                it.seekTo(positionMs.coerceIn(0L, _durationMs.value).toInt())
                _positionMs.value = positionMs.coerceIn(0L, _durationMs.value)
            }
        }
    }

    fun setSpeed(speed: Float) {
        runCatching {
            mediaPlayer?.let {
                val wasPlaying = it.isPlaying
                it.playbackParams = it.playbackParams.setSpeed(speed.coerceIn(0.5f, 2.0f))
                if (!wasPlaying) it.pause()
            }
        }
    }

    fun refreshPosition(): Long {
        val pos = runCatching { mediaPlayer?.currentPosition?.toLong() ?: 0L }.getOrDefault(0L)
        _positionMs.value = pos
        return pos
    }

    fun stop() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        _isPlaying.value = false
        _positionMs.value = 0L
        _durationMs.value = 0L
    }
}
