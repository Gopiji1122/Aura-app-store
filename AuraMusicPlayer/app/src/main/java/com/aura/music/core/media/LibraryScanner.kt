package com.aura.music.core.media

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.aura.music.core.database.FolderRuleDao
import com.aura.music.core.database.FolderRuleEntity
import com.aura.music.core.database.TrackDao
import com.aura.music.core.database.TrackEntity
import com.aura.music.core.model.FolderStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

data class ScanProgress(
    val isScanning: Boolean = false,
    val scannedCount: Int = 0,
    val statusText: String = ""
)

/**
 * Fully offline audio library scanner combining MediaStore Audio + user-added SAF DocumentTree folders.
 * - Never deletes, moves, or modifies audio files.
 * - Never auto-excludes WhatsApp Audio, Telegram, Recordings, Downloads, or Ringtones.
 * - Preserves play counts, favorites, resume positions, and playlist references across rescans.
 */
class LibraryScanner(
    private val context: Context,
    private val trackDao: TrackDao,
    private val folderRuleDao: FolderRuleDao,
    private val metadataExtractor: MetadataExtractor
) {
    private val _progress = MutableStateFlow(ScanProgress())
    val progress: StateFlow<ScanProgress> = _progress.asStateFlow()

    suspend fun scanLibrary(minDurationSec: Int = 0, targetFolderOnly: String? = null): Int = withContext(Dispatchers.IO) {
        if (_progress.value.isScanning) return@withContext 0
        _progress.value = ScanProgress(isScanning = true, scannedCount = 0, statusText = "Scanning local audio...")

        try {
            val existingTracks = trackDao.getAllTracks().associateBy { it.id }
            val existingRules = folderRuleDao.getAllRules().toMutableList()
            val rulesByPath = existingRules.associateBy { FolderRuleEngine.normalizePath(it.folderPath) }.toMutableMap()

            val discoveredTracks = mutableListOf<TrackEntity>()
            val discoveredFolderCounts = linkedMapOf<String, Int>()
            val seenIds = mutableSetOf<String>()

            // 1. Scan MediaStore audio files
            scanMediaStore(
                existingTracks = existingTracks,
                minDurationSec = minDurationSec,
                targetFolderOnly = targetFolderOnly,
                outTracks = discoveredTracks,
                outFolderCounts = discoveredFolderCounts,
                seenIds = seenIds
            )

            // 2. Scan user-added SAF folders (with persisted URI permissions)
            val safRules = existingRules.filter { !it.safTreeUri.isNullOrBlank() }
            for (rule in safRules) {
                if (targetFolderOnly != null && !FolderRuleEngine.isSameOrSubfolder(rule.folderPath, targetFolderOnly)) {
                    continue
                }
                val treeUri = runCatching { Uri.parse(rule.safTreeUri!!) }.getOrNull() ?: continue
                scanSafFolder(
                    treeUri = treeUri,
                    baseFolderPath = rule.folderPath,
                    existingTracks = existingTracks,
                    minDurationSec = minDurationSec,
                    outTracks = discoveredTracks,
                    outFolderCounts = discoveredFolderCounts,
                    seenIds = seenIds
                )
            }

            // 3. Ensure every discovered folder has a rule record (defaulting to INCLUDED — zero auto exclusions!)
            val updatedRules = mutableListOf<FolderRuleEntity>()
            for ((rawPath, count) in discoveredFolderCounts) {
                val path = FolderRuleEngine.normalizePath(rawPath)
                val existing = rulesByPath[path]
                val updated = existing?.copy(cachedTrackCount = count)
                    ?: FolderRuleEntity(
                        folderPath = path,
                        displayName = FolderRuleEngine.displayNameForPath(path),
                        status = FolderStatus.INCLUDED,
                        addedByUser = false,
                        cachedTrackCount = count
                    )
                rulesByPath[path] = updated
                updatedRules.add(updated)
            }
            // Keep existing rules even if 0 tracks were found during a single-folder scan
            if (targetFolderOnly == null) {
                for (rule in existingRules) {
                    val norm = FolderRuleEngine.normalizePath(rule.folderPath)
                    if (norm !in discoveredFolderCounts) {
                        updatedRules.add(rule.copy(cachedTrackCount = 0))
                    }
                }
            }
            if (updatedRules.isNotEmpty()) {
                folderRuleDao.upsertAll(updatedRules)
            }

            val allRules = folderRuleDao.getAllRules()

            // 4. Apply folder exclusion rules consistently (parent excludes all nested children!)
            val finalTracks = discoveredTracks.map { track ->
                track.copy(
                    isExcluded = FolderRuleEngine.isFolderExcluded(track.folderPath, allRules),
                    isAvailable = true
                )
            }
            if (finalTracks.isNotEmpty()) {
                trackDao.upsertAll(finalTracks)
            }

            // 5. Mark missing tracks unavailable (DO NOT delete so playlists retain track references!)
            if (targetFolderOnly == null) {
                val missingIds = existingTracks.keys.filter { it !in seenIds }
                if (missingIds.isNotEmpty()) {
                    trackDao.markUnavailable(missingIds)
                }
            }

            finalTracks.count { !it.isExcluded }
        } finally {
            _progress.value = ScanProgress(isScanning = false, scannedCount = 0, statusText = "")
        }
    }

    /**
     * Re-evaluates existing tracks against updated folder inclusion/exclusion rules instantaneously,
     * without requiring a slow full disk metadata pass.
     */
    suspend fun reapplyFolderRules() = withContext(Dispatchers.IO) {
        val rules = folderRuleDao.getAllRules()
        val tracks = trackDao.getAllTracks()
        val updated = tracks.map { track ->
            val excluded = FolderRuleEngine.isFolderExcluded(track.folderPath, rules)
            if (track.isExcluded != excluded) track.copy(isExcluded = excluded) else track
        }.filterIndexed { idx, track -> track !== tracks[idx] }

        if (updated.isNotEmpty()) {
            trackDao.upsertAll(updated)
        }
    }

    suspend fun registerSafFolder(treeUri: Uri): FolderRuleEntity? = withContext(Dispatchers.IO) {
        val doc = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext null
        val displayName = doc.name?.takeIf { it.isNotBlank() } ?: treeUri.lastPathSegment ?: "Custom Folder"
        val logicalPath = FolderRuleEngine.normalizePath("saf://${treeUri.authority}/${treeUri.lastPathSegment ?: displayName}")
        val rule = FolderRuleEntity(
            folderPath = logicalPath,
            displayName = displayName,
            safTreeUri = treeUri.toString(),
            status = FolderStatus.INCLUDED,
            addedByUser = true,
            cachedTrackCount = 0
        )
        folderRuleDao.upsert(rule)
        rule
    }

    private fun scanMediaStore(
        existingTracks: Map<String, TrackEntity>,
        minDurationSec: Int,
        targetFolderOnly: String?,
        outTracks: MutableList<TrackEntity>,
        outFolderCounts: MutableMap<String, Int>,
        seenIds: MutableSet<String>
    ) {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projectionList = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projectionList.add(MediaStore.Audio.Media.RELATIVE_PATH)
        } else {
            @Suppress("DEPRECATION")
            projectionList.add(MediaStore.Audio.Media.DATA)
        }

        val rootDir = Environment.getExternalStorageDirectory().absolutePath
        var count = 0

        runCatching {
            context.contentResolver.query(
                collection,
                projectionList.toTypedArray(),
                null,
                null,
                "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                val yearCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
                val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1
                @Suppress("DEPRECATION")
                val dataCol = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                } else -1

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val fileName = cursor.getString(nameCol) ?: "Audio_$mediaId"
                    val mime = cursor.getString(mimeCol) ?: "audio/*"
                    val durationMs = cursor.getLong(durCol).coerceAtLeast(0L)

                    val isAudioFormat = MetadataExtractor.isSupportedAudioExtension(fileName) ||
                        mime.startsWith("audio/", ignoreCase = true)
                    if (!isAudioFormat) continue

                    val relativePath: String
                    val folderPath: String
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && relCol >= 0) {
                        val rel = cursor.getString(relCol)?.trim('/') ?: ""
                        relativePath = if (rel.isNotEmpty()) "$rel/" else ""
                        folderPath = FolderRuleEngine.normalizePath(
                            if (rel.isNotEmpty()) "$rootDir/$rel" else rootDir
                        )
                    } else if (dataCol >= 0) {
                        val full = cursor.getString(dataCol) ?: ""
                        val parent = File(full).parent ?: rootDir
                        folderPath = FolderRuleEngine.normalizePath(parent)
                        relativePath = folderPath.removePrefix(rootDir).trimStart('/') + "/"
                    } else {
                        folderPath = FolderRuleEngine.normalizePath(rootDir)
                        relativePath = ""
                    }

                    // Always tally raw folder counts so user sees true audio counts per folder
                    outFolderCounts[folderPath] = (outFolderCounts[folderPath] ?: 0) + 1

                    if (targetFolderOnly != null && !FolderRuleEngine.isSameOrSubfolder(folderPath, targetFolderOnly)) {
                        continue
                    }

                    if (minDurationSec > 0 && durationMs > 0 && durationMs < minDurationSec * 1000L) {
                        continue
                    }

                    val trackId = "ms_$mediaId"
                    val uri = ContentUris.withAppendedId(collection, mediaId)
                    val prev = existingTracks[trackId]

                    val rawTitle = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: fileName.substringBeforeLast('.')
                    val rawArtist = cursor.getString(artistCol)?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        ?: "Unknown Artist"
                    val rawAlbum = cursor.getString(albumCol)?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        ?: FolderRuleEngine.displayNameForPath(folderPath)
                    val rawTrackNum = cursor.getInt(trackCol).let { if (it >= 1000) it % 1000 else it }
                    val rawYear = cursor.getInt(yearCol)

                    // Only invoke MediaMetadataRetriever for newly discovered tracks (keeps rescans super fast!)
                    val extracted = if (prev == null) metadataExtractor.extractMetadata(uri) else null

                    val entity = TrackEntity(
                        id = trackId,
                        contentUri = uri.toString(),
                        relativePath = relativePath,
                        folderPath = folderPath,
                        fileName = fileName,
                        title = extracted?.title ?: rawTitle,
                        artist = extracted?.artist ?: rawArtist,
                        album = extracted?.album ?: rawAlbum,
                        albumArtist = extracted?.albumArtist ?: (extracted?.artist ?: rawArtist),
                        genre = extracted?.genre ?: prev?.genre ?: "Unknown Genre",
                        year = extracted?.year?.takeIf { it > 0 } ?: rawYear,
                        trackNumber = extracted?.trackNumber?.takeIf { it > 0 } ?: rawTrackNum,
                        durationMs = durationMs.takeIf { it > 0L } ?: (extracted?.durationMs ?: 0L),
                        sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L),
                        mimeType = extracted?.mimeType ?: mime,
                        dateAddedSec = cursor.getLong(addedCol),
                        isSafDocument = false,
                        isAvailable = true,
                        isExcluded = false,
                        playCount = prev?.playCount ?: 0,
                        lastPlayedAt = prev?.lastPlayedAt ?: 0L,
                        isFavorite = prev?.isFavorite ?: false,
                        resumePositionMs = prev?.resumePositionMs ?: 0L
                    )
                    outTracks.add(entity)
                    seenIds.add(trackId)
                    count++
                    if (count % 15 == 0) {
                        _progress.value = ScanProgress(true, count, "Indexed $count tracks...")
                    }
                }
            }
        }
    }

    private fun scanSafFolder(
        treeUri: Uri,
        baseFolderPath: String,
        existingTracks: Map<String, TrackEntity>,
        minDurationSec: Int,
        outTracks: MutableList<TrackEntity>,
        outFolderCounts: MutableMap<String, Int>,
        seenIds: MutableSet<String>
    ) {
        val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return
        val stack = ArrayDeque<Pair<DocumentFile, String>>()
        stack.addLast(rootDoc to FolderRuleEngine.normalizePath(baseFolderPath))

        while (stack.isNotEmpty()) {
            val (dir, dirPath) = stack.removeFirst()
            val children = runCatching { dir.listFiles() }.getOrNull() ?: continue
            for (child in children) {
                if (child.isDirectory) {
                    val subName = child.name ?: "subfolder"
                    stack.addLast(child to FolderRuleEngine.normalizePath("$dirPath/$subName"))
                } else if (child.isFile) {
                    val name = child.name ?: continue
                    val mime = child.type ?: ""
                    if (!MetadataExtractor.isSupportedAudioExtension(name) && !mime.startsWith("audio/")) continue

                    outFolderCounts[dirPath] = (outFolderCounts[dirPath] ?: 0) + 1
                    val trackId = "saf_${child.uri.toString().hashCode().toUInt()}"
                    if (trackId in seenIds) continue

                    val prev = existingTracks[trackId]
                    val extracted = prev?.let {
                        ExtractedAudioMetadata(it.title, it.artist, it.album, it.albumArtist, it.genre, it.year, it.trackNumber, it.durationMs, it.mimeType)
                    } ?: metadataExtractor.extractMetadata(child.uri)

                    val dur = extracted.durationMs
                    if (minDurationSec > 0 && dur > 0 && dur < minDurationSec * 1000L) continue

                    outTracks.add(
                        TrackEntity(
                            id = trackId,
                            contentUri = child.uri.toString(),
                            relativePath = "${FolderRuleEngine.displayNameForPath(dirPath)}/",
                            folderPath = dirPath,
                            fileName = name,
                            title = extracted.title ?: name.substringBeforeLast('.'),
                            artist = extracted.artist ?: "Unknown Artist",
                            album = extracted.album ?: FolderRuleEngine.displayNameForPath(dirPath),
                            albumArtist = extracted.albumArtist ?: extracted.artist ?: "Unknown Artist",
                            genre = extracted.genre ?: "Unknown Genre",
                            year = extracted.year,
                            trackNumber = extracted.trackNumber,
                            durationMs = dur,
                            sizeBytes = child.length().coerceAtLeast(0L),
                            mimeType = extracted.mimeType ?: mime.ifBlank { "audio/*" },
                            dateAddedSec = child.lastModified() / 1000L,
                            isSafDocument = true,
                            isAvailable = true,
                            isExcluded = false,
                            playCount = prev?.playCount ?: 0,
                            lastPlayedAt = prev?.lastPlayedAt ?: 0L,
                            isFavorite = prev?.isFavorite ?: false,
                            resumePositionMs = prev?.resumePositionMs ?: 0L
                        )
                    )
                    seenIds.add(trackId)
                }
            }
        }
    }
}
