package com.aura.music.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.aura.music.core.model.FolderStatus

@Entity(
    tableName = "tracks",
    indices = [
        Index("folderPath"),
        Index("album"),
        Index("artist"),
        Index("genre"),
        Index("isExcluded"),
        Index("isFavorite"),
        Index("lastPlayedAt")
    ]
)
data class TrackEntity(
    @PrimaryKey val id: String,
    val contentUri: String,
    val relativePath: String,
    val folderPath: String,
    val fileName: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumArtist: String,
    val genre: String,
    val year: Int,
    val trackNumber: Int,
    val durationMs: Long,
    val sizeBytes: Long,
    val mimeType: String,
    val dateAddedSec: Long,
    val isSafDocument: Boolean = false,
    val isAvailable: Boolean = true,
    val isExcluded: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val isFavorite: Boolean = false,
    val resumePositionMs: Long = 0L
)

@Entity(tableName = "folder_rules")
data class FolderRuleEntity(
    @PrimaryKey val folderPath: String,
    val displayName: String,
    val safTreeUri: String? = null,
    val status: FolderStatus = FolderStatus.INCLUDED,
    val addedByUser: Boolean = false,
    val cachedTrackCount: Int = 0
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val iconKey: String = "music_note",
    val colorHex: Long = 0xFFFF9100L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Deliberately omits foreign-key cascade delete on trackId so playlists stay intact
 * even when tracks live in excluded folders or are temporarily unavailable.
 */
@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    indices = [Index("playlistId"), Index("position")]
)
data class PlaylistTrackCrossRef(
    val playlistId: Long,
    val trackId: String,
    val position: Int,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "queue_items")
data class QueueItemEntity(
    @PrimaryKey val position: Int,
    val trackId: String
)

@Entity(tableName = "imported_lyrics")
data class ImportedLyricsEntity(
    @PrimaryKey val trackId: String,
    val rawContent: String,
    val isSynced: Boolean,
    val sourceLabel: String,
    val importedAt: Long = System.currentTimeMillis()
)

data class PlaylistWithCount(
    val id: Long,
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val songCount: Int
)
