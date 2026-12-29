package com.aura.music

import com.aura.music.core.media.AudioEffectsManager
import com.aura.music.core.model.EqPreset
import org.junit.Assert.assertEquals
import org.junit.Test

class AudioEffectsManagerTest {

    @Test
    fun interpolateLevels_preservesEndpointsAndExpands5To10Bands() {
        val fiveBand = listOf(600, 300, 0, -200, 400)
        val tenBand = AudioEffectsManager.interpolateLevels(fiveBand, 10)
        assertEquals(10, tenBand.size)
        assertEquals(600, tenBand.first())
        assertEquals(400, tenBand.last())
    }

    @Test
    fun interpolateLevels_normalPresetStaysFlat() {
        val result = AudioEffectsManager.interpolateLevels(EqPreset.NORMAL.bandsMb, 10)
        assertEquals(List(10) { 0 }, result)
    }

    @Test
    fun interpolateLevels_sameSizeReturnsUnchanged() {
        val fiveBand = EqPreset.ROCK.bandsMb
        assertEquals(fiveBand, AudioEffectsManager.interpolateLevels(fiveBand, 5))
    }
}
