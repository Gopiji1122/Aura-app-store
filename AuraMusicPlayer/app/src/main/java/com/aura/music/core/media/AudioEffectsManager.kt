package com.aura.music.core.media

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.os.Build
import com.aura.music.core.model.EqPreset
import com.aura.music.core.model.EqualizerCapabilities
import com.aura.music.core.model.EqualizerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/**
 * Wraps real Android AudioEffects (5-band hardware Equalizer, API 28+ 10-band DynamicsProcessing,
 * BassBoost, and Virtualizer) bound cleanly to ExoPlayer's audioSessionId.
 * Accurately reports device support without faking unavailable hardware effects.
 */
class AudioEffectsManager {

    private var attachedSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var dynamicsProcessing: DynamicsProcessing? = null

    private var currentState: EqualizerState = EqualizerState()

    private val _capabilities = MutableStateFlow(EqualizerCapabilities())
    val capabilities: StateFlow<EqualizerCapabilities> = _capabilities.asStateFlow()

    private val tenBandFrequenciesHz = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

    fun attachToSession(sessionId: Int, initialState: EqualizerState) {
        currentState = initialState
        if (sessionId <= 0) return
        if (attachedSessionId == sessionId && (equalizer != null || dynamicsProcessing != null)) {
            applyState(initialState)
            return
        }
        release()
        attachedSessionId = sessionId

        var eqSupported = false
        var bandCount = 5
        var minMb = -1500
        var maxMb = 1500
        var freqs = listOf(60, 230, 910, 3600, 14000)

        runCatching {
            val eq = Equalizer(0, sessionId)
            equalizer = eq
            eqSupported = true
            bandCount = eq.numberOfBands.toInt().coerceAtLeast(1)
            val range = eq.bandLevelRange
            minMb = range[0].toInt()
            maxMb = range[1].toInt()
            freqs = (0 until bandCount).map { band ->
                (eq.getCenterFreq(band.toShort()) / 1000).coerceAtLeast(1)
            }
        }

        val tenBandSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && runCatching {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                /* channelCount= */ 2,
                /* preEqInUse= */ true,
                /* preEqBandCount= */ 10,
                /* mbcInUse= */ false,
                /* mbcBandCount= */ 0,
                /* postEqInUse= */ false,
                /* postEqBandCount= */ 0,
                /* limiterInUse= */ false
            ).build()
            val dp = DynamicsProcessing(0, sessionId, config)
            tenBandFrequenciesHz.forEachIndexed { idx, hz ->
                val band = dp.getPreEqBandByChannelIndex(0, idx)
                band.isEnabled = true
                band.cutoffFrequency = hz.toFloat()
                dp.setPreEqBandAllChannelsTo(idx, band)
            }
            dynamicsProcessing = dp
            true
        }.getOrDefault(false)

        val bassSupported = runCatching {
            val bb = BassBoost(0, sessionId)
            bassBoost = bb
            bb.strengthSupported
        }.getOrDefault(false)

        val virtSupported = runCatching {
            val virt = Virtualizer(0, sessionId)
            virtualizer = virt
            virt.strengthSupported
        }.getOrDefault(false)

        _capabilities.value = EqualizerCapabilities(
            equalizerSupported = eqSupported,
            bandCount = if (initialState.useTenBandIfSupported && tenBandSupported) 10 else bandCount,
            minLevelMb = minMb,
            maxLevelMb = maxMb,
            centerFreqsHz = if (initialState.useTenBandIfSupported && tenBandSupported) tenBandFrequenciesHz else freqs,
            tenBandSupported = tenBandSupported,
            bassBoostSupported = bassSupported,
            virtualizerSupported = virtSupported
        )

        applyState(initialState)
    }

    fun applyState(state: EqualizerState) {
        currentState = state
        val caps = _capabilities.value
        val activeTenBand = state.useTenBandIfSupported && caps.tenBandSupported && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

        // Update displayed band count/freqs dynamically when switching 5-band vs 10-band
        val hwBands = equalizer?.numberOfBands?.toInt() ?: 5
        val hwFreqs = equalizer?.let { eq ->
            (0 until hwBands).map { (eq.getCenterFreq(it.toShort()) / 1000).coerceAtLeast(1) }
        } ?: listOf(60, 230, 910, 3600, 14000)

        _capabilities.value = caps.copy(
            bandCount = if (activeTenBand) 10 else hwBands,
            centerFreqsHz = if (activeTenBand) tenBandFrequenciesHz else hwFreqs
        )

        if (activeTenBand && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                equalizer?.enabled = false
                val dp = dynamicsProcessing ?: return@runCatching
                dp.enabled = state.enabled
                val bands = interpolateLevels(state.bandLevelsMb, 10)
                bands.forEachIndexed { idx, mb ->
                    val clampedDb = (mb / 100f).coerceIn(-15f, 15f)
                    val band = dp.getPreEqBandByChannelIndex(0, idx)
                    band.isEnabled = true
                    band.gain = clampedDb
                    dp.setPreEqBandAllChannelsTo(idx, band)
                }
            }
        } else {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    dynamicsProcessing?.enabled = false
                }
                val eq = equalizer ?: return@runCatching
                eq.enabled = state.enabled
                val range = eq.bandLevelRange
                val min = range[0].toInt()
                val max = range[1].toInt()
                val levels = interpolateLevels(state.bandLevelsMb, eq.numberOfBands.toInt())
                levels.forEachIndexed { idx, mb ->
                    eq.setBandLevel(idx.toShort(), mb.coerceIn(min, max).toShort())
                }
            }
        }

        runCatching {
            bassBoost?.let { bb ->
                bb.enabled = state.enabled && state.bassBoostEnabled
                bb.setStrength(state.bassBoostStrength.coerceIn(0, 1000).toShort())
            }
        }

        runCatching {
            virtualizer?.let { virt ->
                virt.enabled = state.enabled && state.virtualizerEnabled
                virt.setStrength(state.virtualizerStrength.coerceIn(0, 1000).toShort())
            }
        }
    }

    fun levelsForPreset(preset: EqPreset, targetBands: Int): List<Int> {
        return interpolateLevels(preset.bandsMb, targetBands)
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { dynamicsProcessing?.release() }
        }
        equalizer = null
        bassBoost = null
        virtualizer = null
        dynamicsProcessing = null
        attachedSessionId = 0
    }

    companion object {
        /** Linearly interpolates band levels (in millibels) between e.g. 5-band presets and 10-band EQ. */
        fun interpolateLevels(source: List<Int>, targetCount: Int): List<Int> {
            if (targetCount <= 0) return emptyList()
            if (source.isEmpty()) return List(targetCount) { 0 }
            if (source.size == targetCount) return source
            if (source.size == 1) return List(targetCount) { source[0] }
            if (targetCount == 1) return listOf(source.first())

            return List(targetCount) { idx ->
                val pos = idx.toDouble() * (source.size - 1) / (targetCount - 1)
                val lo = pos.toInt().coerceIn(0, source.lastIndex)
                val hi = (lo + 1).coerceIn(0, source.lastIndex)
                val frac = pos - lo
                (source[lo] + (source[hi] - source[lo]) * frac).roundToInt()
            }
        }
    }
}
