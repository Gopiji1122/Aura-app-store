package com.aura.music

import com.aura.music.core.media.LyricsParser
import com.aura.music.core.model.EqPreset
import com.aura.music.core.model.FormatUtils
import com.aura.music.core.theme.AccentTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class LyricsParserTest {

    @Test
    fun parseSyncedLrc_ordersTimestampsAndFindsActiveLine() {
        val raw = """
            [00:12.50]Second line
            [00:04.00]First line
            [01:05.200]Third line
        """.trimIndent()
        val doc = LyricsParser.parse(raw, "Test.lrc")
        assertNotNull(doc)
        assertTrue(doc!!.isSynced)
        assertEquals(3, doc.lines.size)
        assertEquals(4_000L, doc.lines[0].timestampMs)
        assertEquals("First line", doc.lines[0].text)
        assertEquals(12_500L, doc.lines[1].timestampMs)
        assertEquals(65_200L, doc.lines[2].timestampMs)

        assertEquals(-1, LyricsParser.activeLineIndex(doc, 1_000L))
        assertEquals(0, LyricsParser.activeLineIndex(doc, 4_000L))
        assertEquals(1, LyricsParser.activeLineIndex(doc, 30_000L))
        assertEquals(2, LyricsParser.activeLineIndex(doc, 70_000L))
    }

    @Test
    fun parsePlainText_marksUnsynced() {
        val doc = LyricsParser.parse("Hello world\nMusic plays", "Notes.txt")
        assertNotNull(doc)
        assertFalse(doc!!.isSynced)
        assertEquals(2, doc.lines.size)
    }

    @Test
    fun parseId3v2Uslt_extractsUtf8Lyrics() {
        val lyricText = "Feel the music\nAll night long"
        val framePayload = byteArrayOf(3) + // UTF-8 encoding
            "eng".toByteArray(StandardCharsets.US_ASCII) +
            byteArrayOf(0) + // empty description terminator
            lyricText.toByteArray(StandardCharsets.UTF_8)

        val frameSize = framePayload.size
        val frameHeader = "USLT".toByteArray(StandardCharsets.US_ASCII) +
            byteArrayOf(
                ((frameSize shr 24) and 0xFF).toByte(),
                ((frameSize shr 16) and 0xFF).toByte(),
                ((frameSize shr 8) and 0xFF).toByte(),
                (frameSize and 0xFF).toByte(),
                0, 0
            )
        val tagBody = frameHeader + framePayload
        val tagSize = tagBody.size
        val id3Header = "ID3".toByteArray(StandardCharsets.US_ASCII) +
            byteArrayOf(3, 0, 0) + // ID3v2.3
            byteArrayOf(
                ((tagSize shr 21) and 0x7F).toByte(),
                ((tagSize shr 14) and 0x7F).toByte(),
                ((tagSize shr 7) and 0x7F).toByte(),
                (tagSize and 0x7F).toByte()
            )

        val bytes = id3Header + tagBody
        val extracted = LyricsParser.extractEmbeddedLyrics(bytes, "mp3")
        assertNotNull(extracted)
        assertEquals(2, extracted!!.lines.size)
        assertEquals("Feel the music", extracted.lines[0].text)
    }

    @Test
    fun themeAndFormatHelpers_workAsExpected() {
        assertEquals(6, AccentTheme.entries.size)
        assertEquals(AccentTheme.ORANGE, AccentTheme.DEFAULT)
        assertEquals(AccentTheme.ELECTRIC_BLUE, AccentTheme.fromId("electric_blue"))
        assertEquals(AccentTheme.ORANGE, AccentTheme.fromId("unknown"))

        assertEquals(9, EqPreset.entries.size)
        assertEquals("3:45", FormatUtils.formatDuration(225_000L))
        assertEquals("1:02:05", FormatUtils.formatDuration(3_725_000L))
        assertEquals("14k", FormatUtils.formatHz(14000))
        assertEquals("910", FormatUtils.formatHz(910))
    }
}
