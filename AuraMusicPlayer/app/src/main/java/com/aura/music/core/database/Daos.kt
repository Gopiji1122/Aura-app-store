package com.aura.music.core.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.aura.music.core.model.FolderStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks WHERE isAvailable = 1 AND isExcluded = 0 ORDER BY title COLLATE NOCASE ASC")
    fun observeVisibleTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isAvailable = 1 AND isExcluded = 0 ORDER BY title COLLATE NOCASE ASC")
    suspend fun getVisibleTracks(): List<TrackEntity>

    @Query("SELECT * FROM tracks")
    suspend fun getAllTracks(): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    suspend fun getTrackById(id: String): TrackEntity?

    @Query("SELECT * FROM tracks WHERE id IN (:ids)")
    suspend fun getTracksByIds(ids: List<String>): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE isAvailable = 1 AND isExcluded = 0 AND isFavorite = 1 ORDER BY title COLLATE NOCASE ASC")
    fun observeFavorites(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isAvailable = 1 AND isExcluded = 0 AND lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun observeRecentlyPlayed(limit: Int = 30): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isAvailable = 1 AND isExcluded = 0 ORDER BY dateAddedSec DESC LIMIT :limit")
    fun observeRecentlyAdded(limit: Int = 30): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isAvailable = 1 AND isExcluded = 0 AND playCount > 0 ORDER BY playCount DESC, lastPlayedAt DESC LIMIT :limit")
    fun observeMostPlayed(limit: Int = 30): Flow<List<TrackEntity>>

    @Query(
        """
        SELECT * FROM tracks
        WHERE isAvailable = 1 AND isExcluded = 0
          AND (title LIKE '%' || :query || '%'
               OR artist LIKE '%' || :query || '%'
               OR album LIKE '%' || :query || '%'
               OR genre LIKE '%' || :query || '%'
               OR relativePath LIKE '%' || :query || '%')
        ORDER BY title COLLATE NOCASE ASC
        """
    )
    fun searchVisibleTracks(query: String): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isAvailable = 1 AND isExcluded = 0 AND album = :album ORDER BY trackNumber ASC, title COLLATE NOCASE ASC")
    fun observeTracksByAlbum(album: String): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isAvailable = 1 AND isExcluded = 0 AND artist = :artist ORDER BY album COLLATE NOCASE ASC, trackNumber ASC, title COLLATE NOCASE ASC")
    fun observeTracksByArtist(artist: String): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isAvailable = 1 AND isExcluded = 0 AND genre = :genre ORDER BY title COLLATE NOCASE ASC")
    fun observeTracksByGenre(genre: String): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isAvailable = 1 AND isExcluded = 0 AND folderPath = :folderPath ORDER BY title COLLATE NOCASE ASC")
    fun observeTracksInFolder(folderPath: String): Flow<List<TrackEntity>>

    @Query("SELECT COUNT(*) FROM tracks WHERE isAvailable = 1 AND isExcluded = 0")
    fun observeVisibleTrackCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM tracks WHERE isAvailable = 1 AND isExcluded = 0")
    fun observeVisibleTotalSize(): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tracks: List<TrackEntity>)

    @Query("UPDATE tracks SET isFavorite = :favorite WHERE id = :trackId")
    suspend fun setFavorite(trackId: String, favorite: Boolean)

    @Query("UPDATE tracks SET isFavorite = :favorite WHERE id IN (:trackIds)")
    suspend fun setFavoriteBulk(trackIds: List<String>, favorite: Boolean)

    @Query("UPDATE tracks SET playCount = playCount + 1, lastPlayedAt = :timestamp WHERE id = :trackId")
    suspend fun recordPlay(trackId: String, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE tracks SET resumePositionMs = :positionMs WHERE id = :trackId")
    suspend fun saveResumePosition(trackId: String, positionMs: Long)

    @Query("UPDATE tracks SET isExcluded = :excluded WHERE id = :trackId")
    suspend fun setTrackExcluded(trackId: String, excluded: Boolean)

    @Query("UPDATE tracks SET isAvailable = 0 WHERE id IN (:ids)")
    suspend fun markUnavailable(ids: List<String>)
}

@Dao
interface FolderRuleDao {
    @Query("SELECT * FROM folder_rules ORDER BY displayName COLLATE NOCASE ASC")
    fun observeAllRules(): Flow<List<FolderRuleEntity>>

    @Query("SELECT * FROM folder_rules ORDER BY displayName COLLATE NOCASE ASC")
    suspend fun getAllRules(): List<FolderRuleEntity>

    @Query("SELECT * FROM folder_rules WHERE status = :status ORDER BY displayName COLLATE NOCASE ASC")
    fun observeRulesByStatus(status: FolderStatus): Flow<List<FolderRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: FolderRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rules: List<FolderRuleEntity>)

    @Query("UPDATE folder_rules SET status = :status WHERE folderPath = :folderPath")
    suspend fun updateStatus(folderPath: String, status: FolderStatus)

    @Query("UPDATE folder_rules SET status = :status")
    suspend fun updateAllStatuses(status: FolderStatus)

    @Query("DELETE FROM folder_rules WHERE folderPath = :folderPath")
    suspend fun deleteByPath(folderPath: String)
}

@Dao
interface PlaylistDao {
    @Query(
        """
        SELECT p.id, p.name, p.iconKey, p.colorHex, p.createdAt, p.updatedAt,
               COUNT(pt.trackId) AS songCount
        FROM playlists p
        LEFT JOIN playlist_tracks pt ON p.id = pt.playlistId
        GROUP BY p.id
        ORDER BY p.updatedAt DESC
        """
    )
    fun observePlaylistsWithCounts(): Flow<List<PlaylistWithCount>>

    @Query("SELECT * FROM playlists WHERE id = :playlistId LIMIT 1")
    fun observePlaylist(playlistId: Long): Flow<PlaylistEntity?>

    @Query("SELECT * FROM playlists WHERE id = :playlistId LIMIT 1")
    suspend fun getPlaylist(playlistId: Long): PlaylistEntity?

    @Query(
        """
        SELECT t.* FROM playlist_tracks pt
        INNER JOIN tracks t ON t.id = pt.trackId
        WHERE pt.playlistId = :playlistId
        ORDER BY pt.position ASC
        """
    )
    fun observePlaylistTracks(playlistId: Long): Flow<List<TrackEntity>>

    @Query("SELECT trackId FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun getPlaylistTrackIds(playlistId: Long): List<String>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun getNextPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Update
    suspend fun updatePlaylist(playlist: PlaylistEntity)

    @Delete
    suspend fun deletePlaylist(playlist: PlaylistEntity)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun clearPlaylistTracks(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTrackRefs(refs: List<PlaylistTrackCrossRef>)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String)

    @Query("UPDATE playlists SET updatedAt = :timestamp WHERE id = :playlistId")
    suspend fun touchPlaylist(playlistId: Long, timestamp: Long = System.currentTimeMillis())

    @Transaction
    suspend fun addTracksToPlaylist(playlistId: Long, trackIds: List<String>) {
        val existing = getPlaylistTrackIds(playlistId).toSet()
        var nextPos = getNextPosition(playlistId)
        val refs = trackIds.filter { it !in existing }.map { id ->
            PlaylistTrackCrossRef(
                playlistId = playlistId,
                trackId = id,
                position = nextPos++
            )
        }
        if (refs.isNotEmpty()) {
            insertTrackRefs(refs)
            touchPlaylist(playlistId)
        }
    }

    @Transaction
    suspend fun reorderPlaylist(playlistId: Long, orderedTrackIds: List<String>) {
        clearPlaylistTracks(playlistId)
        val refs = orderedTrackIds.mapIndexed { index, id ->
            PlaylistTrackCrossRef(playlistId = playlistId, trackId = id, position = index)
        }
        if (refs.isNotEmpty()) {
            insertTrackRefs(refs)
        }
        touchPlaylist(playlistId)
    }

    @Transaction
    suspend fun deletePlaylistCompletely(playlist: PlaylistEntity) {
        clearPlaylistTracks(playlist.id)
        deletePlaylist(playlist)
    }
}

@Dao
interface QueueDao {
    @Query(
        """
        SELECT t.* FROM queue_items q
        INNER JOIN tracks t ON t.id = q.trackId
        WHERE t.isAvailable = 1 AND t.isExcluded = 0
        ORDER BY q.position ASC
        """
    )
    suspend fun getQueueTracks(): List<TrackEntity>

    @Query("DELETE FROM queue_items")
    suspend fun clearQueue()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<QueueItemEntity>)

    @Transaction
    suspend fun replaceQueue(trackIds: List<String>) {
        clearQueue()
        if (trackIds.isNotEmpty()) {
            insertAll(trackIds.mapIndexed { index, id -> QueueItemEntity(index, id) })
        }
    }
}

@Dao
interface LyricsDao {
    @Query("SELECT * FROM imported_lyrics WHERE trackId = :trackId LIMIT 1")
    suspend fun getImportedLyrics(trackId: String): ImportedLyricsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveImportedLyrics(entity: ImportedLyricsEntity)

    @Query("DELETE FROM imported_lyrics WHERE trackId = :trackId")
    suspend fun deleteImportedLyrics(trackId: String)
}
