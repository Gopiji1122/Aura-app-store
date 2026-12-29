package com.aura.music.core.media

import android.content.Context
import android.media.MediaCodecList
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.aura.music.core.model.LyricsDocument
import java.io.File

data class ExtractedAudioMetadata(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val albumArtist: String? = null,
    val genre: String? = null,
    val year: Int = 0,
    val trackNumber: Int = 0,
    val durationMs: Long = 0L,
    val mimeType: String? = null,
    val bitrateBps: Int = 0
)

class MetadataExtractor(private val context: Context) {

    fun extractMetadata(uri: Uri): ExtractedAudioMetadata {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val rawYear = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)
            val rawTrack = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
            val rawDur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val rawBitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
            ExtractedAudioMetadata(
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() },
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() },
                album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() },
                albumArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)?.takeIf { it.isNotBlank() },
                genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)?.takeIf { it.isNotBlank() },
                year = rawYear?.take(4)?.toIntOrNull() ?: 0,
                trackNumber = rawTrack?.substringBefore('/')?.toIntOrNull() ?: 0,
                durationMs = rawDur?.toLongOrNull() ?: 0L,
                mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE),
                bitrateBps = rawBitrate?.toIntOrNull() ?: 0
            )
        } catch (_: Throwable) {
            ExtractedAudioMetadata()
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun extractEmbeddedArtBytes(uri: Uri): ByteArray? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.embeddedPicture
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun extractEmbeddedLyrics(uri: Uri, fileName: String): LyricsDocument? {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val headBytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                LyricsParser.readHeadBytes(stream, maxBytes = 768 * 1024)
            }
        }.getOrNull() ?: return null

        val embedded = LyricsParser.extractEmbeddedLyrics(headBytes, ext)
        if (embedded != null) return embedded

        // Also check sibling .lrc file when URI maps to a direct file path
        if (uri.scheme == "file" && uri.path != null) {
            val base = File(uri.path!!).absolutePath.substringBeforeLast('.')
            val lrcFile = File("$base.lrc")
            if (lrcFile.exists() && lrcFile.canRead()) {
                val text = runCatching { lrcFile.readText() }.getOrNull()
                if (!text.isNullOrBlank()) return LyricsParser.parse(text, sourceLabel = "Sidecar .lrc")
            }
        }
        return null
    }

    companion object {
        fun isWmaDecoderAvailable(): Boolean {
            return runCatching {
                val codecs = MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos
                codecs.any { info ->
                    !info.isEncoder && info.supportedTypes.any { type ->
                        type.contains("wma", ignoreCase = true) ||
                            type.contains("x-ms-wma", ignoreCase = true)
                    }
                }
            }.getOrDefault(false)
        }

        fun isMidiExtension(fileNameOrUri: String): Boolean {
            val ext = fileNameOrUri.substringBefore('?').substringAfterLast('.', "").lowercase()
            return ext in setOf("mid", "midi", "smf", "rmi")
        }

        fun isWmaExtension(fileNameOrUri: String, mimeType: String?): Boolean {
            val ext = fileNameOrUri.substringBefore('?').substringAfterLast('.', "").lowercase()
            return ext == "wma" || mimeType?.contains("wma", ignoreCase = true) == true
        }

        fun isSupportedAudioExtension(fileName: String): Boolean {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return ext in SUPPORTED_EXTENSIONS
        }

        val SUPPORTED_EXTENSIONS = setOf(
            "mp3", "flac", "wav", "aac", "m4a", "ogg", "opus",
            "amr", "wma", "aiff", "aif", "aifc", "mid", "midi", "smf"
        )
    }
}
