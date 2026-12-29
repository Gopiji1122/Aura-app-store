package com.aura.music.core.media

import com.aura.music.core.database.FolderRuleEntity
import com.aura.music.core.database.TrackEntity
import com.aura.music.core.model.FolderStatus
import com.aura.music.core.model.SortOrder

/**
 * Pure-Kotlin hierarchical folder rule engine.
 * - Normalizes slashes and trailing separators.
 * - Excludes a folder AND every nested subfolder beneath it.
 * - Never ships automatic default exclusions; every rule comes from explicit user actions.
 */
object FolderRuleEngine {

    fun normalizePath(rawPath: String): String {
        if (rawPath.isBlank()) return "/"
        val replaced = rawPath.trim().replace('\\', '/')
        val collapsed = replaced.replace(Regex("/+"), "/")
        return when {
            collapsed == "/" -> "/"
            collapsed.endsWith("/") -> collapsed.dropLast(1)
            else -> collapsed
        }
    }

    fun displayNameForPath(normalizedPath: String): String {
        val clean = normalizePath(normalizedPath)
        if (clean == "/") return "Internal Storage"
        return clean.substringAfterLast('/').ifBlank { clean }
    }

    /**
     * Returns true if [candidatePath] equals [parentPath] or is a nested child folder of it.
     */
    fun isSameOrSubfolder(candidatePath: String, parentPath: String): Boolean {
        val candidate = normalizePath(candidatePath).lowercase()
        val parent = normalizePath(parentPath).lowercase()
        if (parent == "/") return candidate.startsWith("/")
        return candidate == parent || candidate.startsWith("$parent/")
    }

    /**
     * Evaluates whether a track living at [folderPath] should be excluded from the visible library.
     * Rules:
     * 1. If ANY IGNORED rule matches [folderPath] (exact or parent folder), return true (excluded).
     * 2. If there are NO rules at all, return false (show discovered audio until user excludes/deselects).
     * 3. If an exact or parent UNSELECTED rule exists and no more-specific INCLUDED rule overrides it, return true.
     */
    fun isFolderExcluded(folderPath: String, rules: List<FolderRuleEntity>): Boolean {
        if (rules.isEmpty()) return false
        val normalized = normalizePath(folderPath)

        val ignoredMatches = rules.filter {
            it.status == FolderStatus.IGNORED && isSameOrSubfolder(normalized, it.folderPath)
        }
        // Parent or exact IGNORED ALWAYS excludes nested children consistently.
        if (ignoredMatches.isNotEmpty()) return true

        val exactOrParentRules = rules
            .filter { isSameOrSubfolder(normalized, it.folderPath) }
            .sortedByDescending { normalizePath(it.folderPath).length }

        val nearestRule = exactOrParentRules.firstOrNull() ?: return false
        return nearestRule.status != FolderStatus.INCLUDED
    }

    /**
     * Computes track counts per discovered folder (excluding nothing yet inside folder discovery counts
     * so users always see how many audio files live in each folder).
     */
    fun countTracksByFolder(folderPaths: List<String>): Map<String, Int> {
        val counts = linkedMapOf<String, Int>()
        for (raw in folderPaths) {
            val normalized = normalizePath(raw)
            counts[normalized] = (counts[normalized] ?: 0) + 1
        }
        return counts
    }

    /**
     * Suggested display examples strictly for UI hint text (never auto-excluded).
     */
    val exampleFolderNames = listOf(
        "WhatsApp Audio",
        "Telegram",
        "Recordings",
        "Downloads",
        "Ringtones"
    )
}

object TrackSorter {
    fun sort(tracks: List<TrackEntity>, order: SortOrder, ascending: Boolean): List<TrackEntity> {
        val comparator = when (order) {
            SortOrder.TITLE -> compareBy<TrackEntity> { it.title.lowercase() }.thenBy { it.artist.lowercase() }
            SortOrder.RECENTLY_ADDED -> compareBy<TrackEntity> { it.dateAddedSec }.thenBy { it.title.lowercase() }
            SortOrder.RECENTLY_PLAYED -> compareBy<TrackEntity> { it.lastPlayedAt }.thenBy { it.title.lowercase() }
            SortOrder.DURATION -> compareBy<TrackEntity> { it.durationMs }.thenBy { it.title.lowercase() }
            SortOrder.ARTIST -> compareBy<TrackEntity> { it.artist.lowercase() }
                .thenBy { it.album.lowercase() }
                .thenBy { it.trackNumber }
                .thenBy { it.title.lowercase() }
        }
        val sorted = tracks.sortedWith(comparator)
        return if (ascending) sorted else sorted.reversed()
    }
}
