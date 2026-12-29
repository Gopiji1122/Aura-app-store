package com.aura.music.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aura.music.core.database.TrackEntity
import com.aura.music.core.media.ArtworkLoader
import com.aura.music.core.media.FolderRuleEngine
import com.aura.music.core.media.TrackSorter
import com.aura.music.core.model.SortOrder
import com.aura.music.core.theme.AuraTheme
import com.aura.music.ui.components.SortFilterSheet
import com.aura.music.ui.components.TrackRow

@Composable
fun SearchScreen(
    visibleTracks: List<TrackEntity>, // already excludes ignored folders!
    currentTrackId: String?,
    isPlaying: Boolean,
    artworkLoader: ArtworkLoader,
    onBack: () -> Unit,
    onPlayTracks: (List<TrackEntity>, Int) -> Unit,
    onTrackMoreClick: (TrackEntity) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenGenre: (String) -> Unit,
    contentPadding: PaddingValues
) {
    val colors = AuraTheme.colors
    var query by rememberSaveable { mutableStateOf("") }
    var sortOrder by remember { mutableStateOf(SortOrder.TITLE) }
    var ascending by remember { mutableStateOf(true) }
    var showSort by remember { mutableStateOf(false) }

    val q = query.trim().lowercase()
    val matchingSongs = remember(visibleTracks, q, sortOrder, ascending) {
        val filtered = if (q.isEmpty()) visibleTracks.take(25) else visibleTracks.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q) ||
                it.genre.lowercase().contains(q) ||
                it.fileName.lowercase().contains(q)
        }
        TrackSorter.sort(filtered, sortOrder, ascending)
    }

    val matchingAlbums = remember(visibleTracks, q) {
        if (q.isEmpty()) emptyList()
        else visibleTracks.map { it.album }.distinct().filter { it.lowercase().contains(q) }
    }
    val matchingArtists = remember(visibleTracks, q) {
        if (q.isEmpty()) emptyList()
        else visibleTracks.map { it.artist }.distinct().filter { it.lowercase().contains(q) }
    }
    val matchingFolders = remember(visibleTracks, q) {
        if (q.isEmpty()) emptyList()
        else visibleTracks.map { FolderRuleEngine.normalizePath(it.folderPath) }.distinct().filter {
            it.lowercase().contains(q) || FolderRuleEngine.displayNameForPath(it).lowercase().contains(q)
        }
    }
    val matchingGenres = remember(visibleTracks, q) {
        if (q.isEmpty()) emptyList()
        else visibleTracks.map { it.genre }.distinct().filter { it.lowercase().contains(q) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = colors.textPrimary)
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search songs, albums, artists, folders...", color = colors.textTertiary) },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = colors.accentPrimary) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, "Clear", tint = colors.textSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accentPrimary,
                    unfocusedBorderColor = colors.hairlineBorder,
                    focusedContainerColor = colors.cardSurface,
                    unfocusedContainerColor = colors.cardSurface,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary
                )
            )
            IconButton(onClick = { showSort = true }) {
                Icon(Icons.Rounded.Sort, "Sort", tint = colors.textPrimary)
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 20.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (matchingAlbums.isNotEmpty()) {
                item { GroupLabel("Albums") }
                items(matchingAlbums) { album ->
                    SimpleSearchResultRow(Icons.Rounded.Album, album, "Album") { onOpenAlbum(album) }
                }
            }
            if (matchingArtists.isNotEmpty()) {
                item { GroupLabel("Artists") }
                items(matchingArtists) { artist ->
                    SimpleSearchResultRow(Icons.Rounded.Person, artist, "Artist") { onOpenArtist(artist) }
                }
            }
            if (matchingFolders.isNotEmpty()) {
                item { GroupLabel("Folders") }
                items(matchingFolders) { path ->
                    SimpleSearchResultRow(Icons.Rounded.Folder, FolderRuleEngine.displayNameForPath(path), path) { onOpenFolder(path) }
                }
            }
            if (matchingGenres.isNotEmpty()) {
                item { GroupLabel("Genres") }
                items(matchingGenres) { genre ->
                    SimpleSearchResultRow(Icons.Rounded.MusicNote, genre, "Genre") { onOpenGenre(genre) }
                }
            }

            item { GroupLabel(if (q.isEmpty()) "Library Suggestions" else "Songs (${matchingSongs.size})") }
            if (matchingSongs.isEmpty()) {
                item {
                    Text(
                        "No matching audio found in included folders.",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            } else {
                itemsIndexed(matchingSongs, key = { _, t -> t.id }) { idx, track ->
                    TrackRow(
                        track = track,
                        artworkLoader = artworkLoader,
                        isCurrent = track.id == currentTrackId,
                        isPlaying = isPlaying,
                        onClick = { onPlayTracks(matchingSongs, idx) },
                        onMoreClick = { onTrackMoreClick(track) }
                    )
                }
            }
        }
    }

    if (showSort) {
        SortFilterSheet(
            currentOrder = sortOrder,
            ascending = ascending,
            onSelect = { order, asc -> sortOrder = order; ascending = asc },
            onDismiss = { showSort = false }
        )
    }
}

@Composable
private fun GroupLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = AuraTheme.colors.accentPrimary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
    )
}

@Composable
private fun SimpleSearchResultRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val colors = AuraTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = colors.accentPrimary, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1)
        }
    }
}
