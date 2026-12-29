package com.aura.music

import com.aura.music.core.database.FolderRuleEntity
import com.aura.music.core.database.TrackEntity
import com.aura.music.core.media.FolderRuleEngine
import com.aura.music.core.media.TrackSorter
import com.aura.music.core.model.FolderStatus
import com.aura.music.core.model.SortOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderRuleEngineTest {

    @Test
    fun noRules_doesNotAutoExcludeAnyFolder() {
        assertFalse(FolderRuleEngine.isFolderExcluded("/storage/emulated/0/WhatsApp/Media/WhatsApp Audio", emptyList()))
        assertFalse(FolderRuleEngine.isFolderExcluded("/storage/emulated/0/Telegram", emptyList()))
        assertFalse(FolderRuleEngine.isFolderExcluded("/storage/emulated/0/Download", emptyList()))
        assertFalse(FolderRuleEngine.isFolderExcluded("/storage/emulated/0/Ringtones", emptyList()))
    }

    @Test
    fun excludingParentFolder_excludesAllNestedSubfolders() {
        val rules = listOf(
            FolderRuleEntity("/storage/emulated/0/Music", "Music", status = FolderStatus.INCLUDED),
            FolderRuleEntity("/storage/emulated/0/WhatsApp", "WhatsApp", status = FolderStatus.IGNORED)
        )
        assertTrue(FolderRuleEngine.isFolderExcluded("/storage/emulated/0/WhatsApp", rules))
        assertTrue(FolderRuleEngine.isFolderExcluded("/storage/emulated/0/WhatsApp/Media/WhatsApp Audio", rules))
        assertTrue(FolderRuleEngine.isFolderExcluded("/storage/emulated/0/whatsapp/media/nested/2026/", rules))
        assertFalse(FolderRuleEngine.isFolderExcluded("/storage/emulated/0/WhatsAppExtra", rules))
        assertFalse(FolderRuleEngine.isFolderExcluded("/storage/emulated/0/Music/Rock", rules))
    }

    @Test
    fun ignoredParent_overridesIncludedChild() {
        val rules = listOf(
            FolderRuleEntity("/storage/emulated/0/Recordings", "Recordings", status = FolderStatus.IGNORED),
            FolderRuleEntity("/storage/emulated/0/Recordings/Keep", "Keep", status = FolderStatus.INCLUDED)
        )
        assertTrue(FolderRuleEngine.isFolderExcluded("/storage/emulated/0/Recordings/Keep", rules))
    }

    @Test
    fun normalizePath_handlesSlashesAndTrailingSeparators() {
        assertEquals("/storage/emulated/0/Music", FolderRuleEngine.normalizePath("  /storage\\emulated//0/Music/// "))
        assertEquals("Music", FolderRuleEngine.displayNameForPath("/storage/emulated/0/Music/"))
    }

    @Test
    fun trackSorter_sortsCorrectly() {
        val t1 = fakeTrack("1", "Zephyr", "Beta", 240_000, added = 10, played = 100)
        val t2 = fakeTrack("2", "Aurora", "Alpha", 180_000, added = 30, played = 50)
        val t3 = fakeTrack("3", "Midnight", "Gamma", 300_000, added = 20, played = 200)

        assertEquals(listOf("2", "3", "1"), TrackSorter.sort(listOf(t1, t2, t3), SortOrder.TITLE, true).map { it.id })
        assertEquals(listOf("2", "3", "1"), TrackSorter.sort(listOf(t1, t2, t3), SortOrder.RECENTLY_ADDED, false).map { it.id })
        assertEquals(listOf("3", "1", "2"), TrackSorter.sort(listOf(t1, t2, t3), SortOrder.RECENTLY_PLAYED, false).map { it.id })
        assertEquals(listOf("2", "1", "3"), TrackSorter.sort(listOf(t1, t2, t3), SortOrder.DURATION, true).map { it.id })
        assertEquals(listOf("2", "1", "3"), TrackSorter.sort(listOf(t1, t2, t3), SortOrder.ARTIST, true).map { it.id })
    }

    private fun fakeTrack(
        id: String,
        title: String,
        artist: String,
        durationMs: Long,
        added: Long,
        played: Long
    ) = TrackEntity(
        id = id,
        contentUri = "content://media/$id",
        relativePath = "Music/",
        folderPath = "/storage/emulated/0/Music",
        fileName = "$title.mp3",
        title = title,
        artist = artist,
        album = "Album",
        albumArtist = artist,
        genre = "Pop",
        year = 2025,
        trackNumber = 1,
        durationMs = durationMs,
        sizeBytes = 1024L,
        mimeType = "audio/mpeg",
        dateAddedSec = added,
        lastPlayedAt = played
    )
}
