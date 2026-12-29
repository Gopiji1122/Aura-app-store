package com.aura.music.core.media

import com.aura.music.core.model.LyricLine
import com.aura.music.core.model.LyricsDocument
import java.io.InputStream
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

/**
 * Pure-Kotlin offline lyrics parser and embedded tag reader.
 * Supports:
 * - Synced .lrc timestamps ([mm:ss.xx], [mm:ss.xxx], [mm:ss])
 * - Plain text .txt / embedded lyrics
 * - ID3v2.3 / ID3v2.4 USLT frames (MP3 / AIFF)
 * - FLAC Vorbis comment LYRICS / UNSYNCEDLYRICS blocks
 * - MP4 / M4A ©lyr atoms
 */
object LyricsParser {

    private val lrcLineRegex = Regex("""^((?:\[\d{1,2}:\d{2}(?:[.:]\d{1,3})?])+)\s*(.*)$""")
    private val timestampRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")

    fun parse(rawContent: String, sourceLabel: String = "Local Lyrics"): LyricsDocument? {
        val cleaned = rawContent.replace("\r\n", "\n").replace('\r', '\n').trim()
        if (cleaned.isEmpty()) return null

        val syncedLines = mutableListOf<LyricLine>()
        val rawLines = cleaned.split('\n')

        for (line in rawLines) {
            val match = lrcLineRegex.matchEntire(line.trim())
            if (match != null) {
                val tagGroup = match.groupValues[1]
                val lyricText = match.groupValues[2].trim()
                val matches = timestampRegex.findAll(tagGroup)
                for (ts in matches) {
                    val minutes = ts.groupValues[1].toLongOrNull() ?: 0L
                    val seconds = ts.groupValues[2].toLongOrNull() ?: 0L
                    val fracStr = ts.groupValues[3]
                    val fracMs = when (fracStr.length) {
                        0 -> 0L
                        1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                        2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                        else -> fracStr.take(3).toLongOrNull() ?: 0L
                    }
                    val totalMs = minutes * 60_000L + seconds * 1_000L + fracMs
                    syncedLines.add(LyricLine(timestampMs = totalMs, text = lyricText))
                }
            }
        }

        return if (syncedLines.isNotEmpty()) {
            LyricsDocument(
                lines = syncedLines.sortedBy { it.timestampMs ?: Long.MAX_VALUE },
                isSynced = true,
                sourceLabel = sourceLabel
            )
        } else {
            val plainLines = rawLines.map { LyricLine(timestampMs = null, text = it) }
            LyricsDocument(
                lines = plainLines,
                isSynced = false,
                sourceLabel = sourceLabel
            )
        }
    }

    fun activeLineIndex(document: LyricsDocument, positionMs: Long): Int {
        if (!document.isSynced || document.lines.isEmpty()) return -1
        var active = -1
        for (i in document.lines.indices) {
            val ts = document.lines[i].timestampMs ?: continue
            if (ts <= positionMs) active = i else break
        }
        return active
    }

    fun extractEmbeddedLyrics(bytes: ByteArray, fileExtension: String): LyricsDocument? {
        if (bytes.size < 16) return null
        val ext = fileExtension.lowercase()
        val raw = when {
            ext == "mp3" || hasId3Header(bytes) -> parseId3v2Uslt(bytes)
            ext == "flac" || hasFlacHeader(bytes) -> parseFlacVorbisLyrics(bytes)
            ext in setOf("m4a", "mp4", "aac") -> parseMp4Lyrics(bytes)
            else -> parseId3v2Uslt(bytes) ?: parseFlacVorbisLyrics(bytes) ?: parseMp4Lyrics(bytes)
        } ?: return null
        return parse(raw, sourceLabel = "Embedded")
    }

    fun readHeadBytes(stream: InputStream, maxBytes: Int = 512 * 1024): ByteArray {
        val buffer = ByteArray(8192)
        val out = java.io.ByteArrayOutputStream()
        var total = 0
        while (total < maxBytes) {
            val toRead = minOf(buffer.size, maxBytes - total)
            val read = stream.read(buffer, 0, toRead)
            if (read <= 0) break
            out.write(buffer, 0, read)
            total += read
        }
        return out.toByteArray()
    }

    private fun hasId3Header(bytes: ByteArray): Boolean =
        bytes.size >= 10 && bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() && bytes[2] == '3'.code.toByte()

    private fun hasFlacHeader(bytes: ByteArray): Boolean =
        bytes.size >= 4 &&
            bytes[0] == 'f'.code.toByte() &&
            bytes[1] == 'L'.code.toByte() &&
            bytes[2] == 'a'.code.toByte() &&
            bytes[3] == 'C'.code.toByte()

    internal fun parseId3v2Uslt(bytes: ByteArray): String? {
        if (!hasId3Header(bytes)) return null
        val majorVersion = bytes[3].toInt() and 0xFF
        if (majorVersion !in 3..4) return null
        val tagSize = readSynchsafeInt(bytes, 6)
        val limit = minOf(bytes.size, 10 + tagSize)
        var offset = 10

        while (offset + 10 <= limit) {
            val frameId = String(bytes, offset, 4, StandardCharsets.US_ASCII)
            if (frameId.all { it.code == 0 }) break
            val frameSize = if (majorVersion == 4) {
                readSynchsafeInt(bytes, offset + 4)
            } else {
                readInt32BE(bytes, offset + 4)
            }
            if (frameSize <= 0 || offset + 10 + frameSize > bytes.size) break
            if (frameId == "USLT") {
                val payloadStart = offset + 10
                val payloadEnd = payloadStart + frameSize
                if (frameSize > 4) {
                    val encodingByte = bytes[payloadStart].toInt() and 0xFF
                    // Skip 1 byte encoding + 3 bytes language
                    val contentStart = payloadStart + 4
                    val charset = id3Charset(encodingByte)
                    val terminatorLen = if (encodingByte == 1 || encodingByte == 2) 2 else 1
                    val descEnd = findNullTerminator(bytes, contentStart, payloadEnd, terminatorLen)
                    val textStart = if (descEnd >= 0) descEnd + terminatorLen else contentStart
                    if (textStart < payloadEnd) {
                        val decoded = decodeId3Text(bytes, textStart, payloadEnd - textStart, encodingByte, charset)
                        if (decoded.isNotBlank()) return decoded.trim('\u0000', ' ')
                    }
                }
            }
            offset += 10 + frameSize
        }
        return null
    }

    private fun parseFlacVorbisLyrics(bytes: ByteArray): String? {
        if (!hasFlacHeader(bytes)) return null
        var offset = 4
        var isLast = false
        while (!isLast && offset + 4 <= bytes.size) {
            val header = bytes[offset].toInt() and 0xFF
            isLast = (header and 0x80) != 0
            val blockType = header and 0x7F
            val length = ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
                ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
                (bytes[offset + 3].toInt() and 0xFF)
            val dataStart = offset + 4
            if (dataStart + length > bytes.size) break
            if (blockType == 4) { // VORBIS_COMMENT
                var pos = dataStart
                if (pos + 4 > dataStart + length) break
                val vendorLen = readInt32LE(bytes, pos)
                pos += 4 + vendorLen
                if (pos + 4 > dataStart + length) break
                val commentCount = readInt32LE(bytes, pos)
                pos += 4
                repeat(commentCount.coerceAtMost(512)) {
                    if (pos + 4 > dataStart + length) return null
                    val cLen = readInt32LE(bytes, pos)
                    pos += 4
                    if (cLen < 0 || pos + cLen > dataStart + length) return null
                    val comment = String(bytes, pos, cLen, StandardCharsets.UTF_8)
                    pos += cLen
                    val eqIdx = comment.indexOf('=')
                    if (eqIdx > 0) {
                        val key = comment.substring(0, eqIdx).uppercase()
                        if (key == "LYRICS" || key == "UNSYNCEDLYRICS") {
                            return comment.substring(eqIdx + 1)
                        }
                    }
                }
            }
            offset = dataStart + length
        }
        return null
    }

    private fun parseMp4Lyrics(bytes: ByteArray): String? {
        val marker = byteArrayOf(0xA9.toByte(), 'l'.code.toByte(), 'y'.code.toByte(), 'r'.code.toByte())
        val idx = indexOfSequence(bytes, marker)
        if (idx < 4 || idx + 16 > bytes.size) return null
        val dataMarker = byteArrayOf('d'.code.toByte(), 'a'.code.toByte(), 't'.code.toByte(), 'a'.code.toByte())
        val dataIdx = indexOfSequence(bytes, dataMarker, from = idx + 4, end = minOf(bytes.size, idx + 48))
        if (dataIdx < 4 || dataIdx + 12 > bytes.size) return null
        val atomSize = readInt32BE(bytes, dataIdx - 4)
        val textStart = dataIdx + 12 // skip 'data' (4) + type (4) + locale (4)
        val textEnd = minOf(bytes.size, dataIdx - 4 + atomSize)
        if (textStart >= textEnd) return null
        return String(bytes, textStart, textEnd - textStart, StandardCharsets.UTF_8).takeIf { it.isNotBlank() }
    }

    private fun id3Charset(encoding: Int): Charset = when (encoding) {
        1 -> Charsets.UTF_16
        2 -> Charsets.UTF_16BE
        3 -> StandardCharsets.UTF_8
        else -> StandardCharsets.ISO_8859_1
    }

    private fun decodeId3Text(
        bytes: ByteArray,
        start: Int,
        len: Int,
        encoding: Int,
        charset: Charset
    ): String {
        val actualLen = if (encoding == 1 && len >= 2 && bytes[start] == 0xFF.toByte() && bytes[start + 1] == 0xFE.toByte()) {
            return String(bytes, start + 2, len - 2, Charsets.UTF_16LE)
        } else if (encoding == 1 && len >= 2 && bytes[start] == 0xFE.toByte() && bytes[start + 1] == 0xFF.toByte()) {
            return String(bytes, start + 2, len - 2, Charsets.UTF_16BE)
        } else len
        return String(bytes, start, actualLen, charset)
    }

    private fun findNullTerminator(bytes: ByteArray, start: Int, end: Int, width: Int): Int {
        var i = start
        while (i + width <= end) {
            if (width == 1 && bytes[i] == 0.toByte()) return i
            if (width == 2 && bytes[i] == 0.toByte() && bytes[i + 1] == 0.toByte()) return i
            i += width
        }
        return -1
    }

    private fun readSynchsafeInt(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0x7F) shl 21) or
            ((b[off + 1].toInt() and 0x7F) shl 14) or
            ((b[off + 2].toInt() and 0x7F) shl 7) or
            (b[off + 3].toInt() and 0x7F)

    private fun readInt32BE(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 24) or
            ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or
            (b[off + 3].toInt() and 0xFF)

    private fun readInt32LE(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)

    private fun indexOfSequence(haystack: ByteArray, needle: ByteArray, from: Int = 0, end: Int = haystack.size): Int {
        val last = end - needle.size
        if (last < from) return -1
        for (i in from..last) {
            var matched = true
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) {
                    matched = false
                    break
                }
            }
            if (matched) return i
        }
        return -1
    }
}
