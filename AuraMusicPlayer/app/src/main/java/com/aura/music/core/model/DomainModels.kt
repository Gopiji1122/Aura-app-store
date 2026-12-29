package com.aura.music.core.model

enum class SortOrder(val id: String, val displayName: String) {
    TITLE("title", "Name"),
    RECENTLY_ADDED("recently_added", "Recently Added"),
    RECENTLY_PLAYED("recently_played", "Recently Played"),
    DURATION("duration", "Duration"),
    ARTIST("artist", "Artist");

    companion object {
        fun fromId(id: String?): SortOrder = entries.firstOrNull { it.id == id } ?: TITLE
    }
}

enum class RepeatModeState(val id: String) {
    OFF("off"),
    ALL("all"),
    ONE("one");

    fun next(): RepeatModeState = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }

    companion object {
        fun fromId(id: String?): RepeatModeState = entries.firstOrNull { it.id == id } ?: OFF
    }
}

enum class FolderStatus {
    INCLUDED,
    IGNORED,
    UNSELECTED
}

enum class EqPreset(val id: String, val displayName: String, val bandsMb: List<Int>) {
    NORMAL("normal", "Normal", listOf(0, 0, 0, 0, 0)),
    BASS_BOOST("bass_boost", "Bass Boost", listOf(600, 350, 0, 0, 100)),
    ROCK("rock", "Rock", listOf(450, 200, -150, 300, 500)),
    POP("pop", "Pop", listOf(-100, 250, 450, 200, -100)),
    CLASSICAL("classical", "Classical", listOf(400, 250, -100, 250, 400)),
    JAZZ("jazz", "Jazz", listOf(350, 200, -150, 250, 350)),
    VOCAL("vocal", "Vocal", listOf(-200, 100, 500, 350, -100)),
    ELECTRONIC("electronic", "Electronic", listOf(500, 300, -100, 250, 550)),
    CUSTOM("custom", "Custom", listOf(0, 0, 0, 0, 0));

    companion object {
        fun fromId(id: String?): EqPreset = entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

data class AlbumSummary(
    val name: String,
    val artist: String,
    val trackCount: Int,
    val sampleTrackId: String?,
    val totalDurationMs: Long,
    val lastPlayedAt: Long
)

data class ArtistSummary(
    val name: String,
    val albumCount: Int,
    val trackCount: Int,
    val sampleTrackId: String?
)

data class GenreSummary(
    val name: String,
    val trackCount: Int,
    val sampleTrackId: String?
)

data class FolderSummary(
    val folderPath: String,
    val displayName: String,
    val trackCount: Int,
    val status: FolderStatus,
    val safTreeUri: String?,
    val addedByUser: Boolean
)

data class LyricLine(
    val timestampMs: Long?,
    val text: String
)

data class LyricsDocument(
    val lines: List<LyricLine>,
    val isSynced: Boolean,
    val sourceLabel: String
)

data class EqualizerState(
    val enabled: Boolean = false,
    val preset: EqPreset = EqPreset.NORMAL,
    val bandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val bassBoostEnabled: Boolean = false,
    val bassBoostStrength: Int = 350,
    val virtualizerEnabled: Boolean = false,
    val virtualizerStrength: Int = 300,
    val useTenBandIfSupported: Boolean = false
)

data class EqualizerCapabilities(
    val equalizerSupported: Boolean = false,
    val bandCount: Int = 5,
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val centerFreqsHz: List<Int> = listOf(60, 230, 910, 3600, 14000),
    val tenBandSupported: Boolean = false,
    val bassBoostSupported: Boolean = false,
    val virtualizerSupported: Boolean = false
)

data class FormatUtils(val unused: Unit = Unit) {
    companion object {
        fun formatDuration(durationMs: Long): String {
            if (durationMs <= 0L) return "0:00"
            val totalSeconds = durationMs / 1000L
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return if (hours > 0L) {
                "%d:%02d:%02d".format(hours, minutes, seconds)
            } else {
                "%d:%02d".format(minutes, seconds)
            }
        }

        fun formatFileSize(bytes: Long): String {
            if (bytes < 1024L) return "$bytes B"
            val kb = bytes / 1024.0
            if (kb < 1024.0) return "%.1f KB".format(kb)
            val mb = kb / 1024.0
            if (mb < 1024.0) return "%.1f MB".format(mb)
            return "%.2f GB".format(mb / 1024.0)
        }

        fun formatHz(hz: Int): String {
            return if (hz >= 1000) {
                val khz = hz / 1000.0
                if (khz % 1.0 == 0.0) "${khz.toInt()}k" else "%.1fk".format(khz)
            } else {
                "$hz"
            }
        }
    }
}
