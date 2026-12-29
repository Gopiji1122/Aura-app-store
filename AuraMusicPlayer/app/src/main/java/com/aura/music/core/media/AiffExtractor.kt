package com.aura.music.core.media

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.SeekPoint
import androidx.media3.extractor.TrackOutput
import kotlin.math.pow

/**
 * Lightweight local Media3 Extractor for uncompressed PCM AIFF / AIFC audio files.
 * Decodes big-endian AIFF sample frames into little-endian PCM buffers preserving full quality.
 */
@UnstableApi
class AiffExtractor : Extractor {

    private var extractorOutput: ExtractorOutput? = null
    private var trackOutput: TrackOutput? = null
    private var headerParsed = false
    private var dataStartPos = 0L
    private var dataSizeBytes = 0L
    private var bytesPerFrame = 0
    private var sampleRate = 44100
    private var channels = 2
    private var bitsPerSample = 16
    private var totalFrames = 0L
    private var bytesReadFromData = 0L
    private var durationUs = C.TIME_UNSET
    private var pendingSeekFilePos: Long? = null

    override fun sniff(input: ExtractorInput): Boolean {
        val header = ByteArray(12)
        input.peekFully(header, 0, 12)
        val isForm = header[0] == 'F'.code.toByte() && header[1] == 'O'.code.toByte() &&
            header[2] == 'R'.code.toByte() && header[3] == 'M'.code.toByte()
        val isAiff = header[8] == 'A'.code.toByte() && header[9] == 'I'.code.toByte() &&
            header[10] == 'F'.code.toByte() && (header[11] == 'F'.code.toByte() || header[11] == 'C'.code.toByte())
        return isForm && isAiff
    }

    override fun init(output: ExtractorOutput) {
        extractorOutput = output
    }

    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
        if (!headerParsed) {
            if (!parseHeaders(input)) return Extractor.RESULT_END_OF_INPUT
            headerParsed = true
        }
        pendingSeekFilePos?.let { target ->
            pendingSeekFilePos = null
            if (input.position != target) {
                seekPosition.position = target
                return Extractor.RESULT_SEEK
            }
        }
        val out = trackOutput ?: return Extractor.RESULT_END_OF_INPUT
        val remaining = dataSizeBytes - bytesReadFromData
        if (remaining <= 0L) return Extractor.RESULT_END_OF_INPUT

        val bytesPerSample = (bitsPerSample / 8).coerceAtLeast(1)
        val chunkTarget = minOf(remaining, (4096L / bytesPerFrame) * bytesPerFrame).toInt()
            .coerceAtLeast(bytesPerFrame)
        val readBuf = ByteArray(minOf(chunkTarget.toLong(), remaining).toInt())
        val read = input.read(readBuf, 0, readBuf.size)
        if (read == C.RESULT_END_OF_INPUT) return Extractor.RESULT_END_OF_INPUT

        // Convert big-endian PCM samples to little-endian PCM expected by Android AudioTrack
        val usable = (read / bytesPerSample) * bytesPerSample
        if (bytesPerSample == 2) {
            var i = 0
            while (i + 1 < usable) {
                val hi = readBuf[i]
                readBuf[i] = readBuf[i + 1]
                readBuf[i + 1] = hi
                i += 2
            }
        } else if (bytesPerSample == 3) {
            var i = 0
            while (i + 2 < usable) {
                val b0 = readBuf[i]
                readBuf[i] = readBuf[i + 2]
                readBuf[i + 2] = b0
                i += 3
            }
        } else if (bytesPerSample == 4) {
            var i = 0
            while (i + 3 < usable) {
                val b0 = readBuf[i]
                val b1 = readBuf[i + 1]
                readBuf[i] = readBuf[i + 3]
                readBuf[i + 1] = readBuf[i + 2]
                readBuf[i + 2] = b1
                readBuf[i + 3] = b0
                i += 4
            }
        }

        val framePos = bytesReadFromData / bytesPerFrame
        val timeUs = (framePos * C.MICROS_PER_SECOND) / sampleRate
        bytesReadFromData += read

        val sampleData = androidx.media3.common.util.ParsableByteArray(readBuf, usable)
        out.sampleData(sampleData, usable)
        out.sampleMetadata(timeUs, C.BUFFER_FLAG_KEY_FRAME, usable, 0, null)
        return Extractor.RESULT_CONTINUE
    }

    override fun seek(position: Long, timeUs: Long) {
        if (bytesPerFrame <= 0 || sampleRate <= 0) {
            bytesReadFromData = 0L
            pendingSeekFilePos = null
            return
        }
        val targetFrame = ((timeUs * sampleRate) / C.MICROS_PER_SECOND).coerceIn(0L, totalFrames)
        val byteOffset = (targetFrame * bytesPerFrame).coerceIn(0L, dataSizeBytes)
        bytesReadFromData = byteOffset
        pendingSeekFilePos = dataStartPos + byteOffset
    }

    override fun release() = Unit

    private fun parseHeaders(input: ExtractorInput): Boolean {
        val formHeader = ByteArray(12)
        input.readFully(formHeader, 0, 12)
        var foundComm = false
        var foundSsnd = false
        var position = 12L
        val chunkHeader = ByteArray(8)

        while (!foundSsnd) {
            if (!input.readFully(chunkHeader, 0, 8, /* allowEndOfInput= */ true)) break
            position += 8L
            val chunkId = String(chunkHeader, 0, 4, Charsets.US_ASCII)
            val chunkSize = readUInt32BE(chunkHeader, 4)

            when (chunkId) {
                "COMM" -> {
                    val comm = ByteArray(chunkSize.toInt().coerceAtLeast(18))
                    input.readFully(comm, 0, comm.size)
                    channels = ((comm[0].toInt() and 0xFF) shl 8) or (comm[1].toInt() and 0xFF)
                    totalFrames = readUInt32BE(comm, 2)
                    bitsPerSample = ((comm[6].toInt() and 0xFF) shl 8) or (comm[7].toInt() and 0xFF)
                    sampleRate = parseExtended80(comm, 8).toInt().coerceIn(8000, 192000)
                    bytesPerFrame = channels * (bitsPerSample / 8).coerceAtLeast(1)
                    foundComm = true
                    position += comm.size
                    if (chunkSize % 2L == 1L) {
                        input.skipFully(1)
                        position += 1L
                    }
                }
                "SSND" -> {
                    val ssndHeader = ByteArray(8)
                    input.readFully(ssndHeader, 0, 8)
                    val offsetBytes = readUInt32BE(ssndHeader, 0)
                    if (offsetBytes > 0L) input.skipFully(offsetBytes.toInt())
                    dataStartPos = position + 8L + offsetBytes
                    dataSizeBytes = (chunkSize - 8L - offsetBytes).coerceAtLeast(0L)
                    foundSsnd = true
                }
                else -> {
                    val skip = (chunkSize + (chunkSize % 2L)).toInt()
                    if (skip > 0) input.skipFully(skip)
                    position += skip
                }
            }
        }

        if (!foundComm || !foundSsnd || bytesPerFrame <= 0) return false
        durationUs = (totalFrames * C.MICROS_PER_SECOND) / sampleRate
        val encoding = when (bitsPerSample) {
            8 -> C.ENCODING_PCM_8BIT
            16 -> C.ENCODING_PCM_16BIT
            24 -> C.ENCODING_PCM_24BIT
            32 -> C.ENCODING_PCM_32BIT
            else -> return false
        }

        val format = Format.Builder()
            .setSampleMimeType(MimeTypes.AUDIO_RAW)
            .setChannelCount(channels)
            .setSampleRate(sampleRate)
            .setPcmEncoding(encoding)
            .setMaxInputSize(4096)
            .build()

        val output = extractorOutput ?: return false
        trackOutput = output.track(0, C.TRACK_TYPE_AUDIO).apply { format(format) }
        output.seekMap(object : SeekMap {
            override fun isSeekable(): Boolean = true
            override fun getDurationUs(): Long = durationUs
            override fun getSeekPoints(timeUs: Long): SeekMap.SeekPoints {
                val frame = ((timeUs * sampleRate) / C.MICROS_PER_SECOND).coerceIn(0L, totalFrames)
                val point = SeekPoint(timeUs, dataStartPos + frame * bytesPerFrame)
                return SeekMap.SeekPoints(point)
            }
        })
        output.endTracks()
        return true
    }

    private fun readUInt32BE(b: ByteArray, off: Int): Long =
        ((b[off].toLong() and 0xFF) shl 24) or
            ((b[off + 1].toLong() and 0xFF) shl 16) or
            ((b[off + 2].toLong() and 0xFF) shl 8) or
            (b[off + 3].toLong() and 0xFF)

    private fun parseExtended80(b: ByteArray, off: Int): Double {
        val exponent = (((b[off].toInt() and 0x7F) shl 8) or (b[off + 1].toInt() and 0xFF)) - 16383
        var mantissa = 0.0
        for (i in 0 until 8) {
            mantissa = mantissa * 256.0 + (b[off + 2 + i].toInt() and 0xFF)
        }
        return mantissa * 2.0.pow(exponent - 63)
    }
}
