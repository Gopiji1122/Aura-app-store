package com.aura.music.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aura.music.core.database.TrackEntity
import com.aura.music.core.media.ArtworkLoader
import com.aura.music.core.media.FolderRuleEngine
import com.aura.music.core.media.TrackSorter
import com.aura.music.core.model.AlbumSummary
import com.aura.music.core.model.ArtistSummary
import com.aura.music.core.model.FolderSummary
import com.aura.music.core.model.GenreSummary
import com.aura.music.core.model.SortOrder
import com.aura.music.core.theme.AuraTheme
import com.aura.music.ui.components.SortFilterSheet
import com.aura.music.ui.components.TrackArtworkImage
import com.aura.music.ui.components.TrackRow

@Composable
fun LibraryScreen(
    initialTab: Int,
    tracks: List<TrackEntity>,
    currentTrackId: String?,
    isPlaying: Boolean,
    sortOrder: SortOrder,
    sortAscending: Boolean,
    artworkLoader: ArtworkLoader,
    onChangeSort: (SortOrder, Boolean) -> Unit,
    onRescan: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenManageFolders: () -> Unit,
    onPlayTracks: (List<TrackEntity>, Int) -> Unit,
    onTrackMoreClick: (TrackEntity) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenGenre: (String) -> Unit,
    onOpenFolder: (String) -> Unit,
    onBulkAddToPlaylist: (List<TrackEntity>) -> Unit,
    onBulkAddToQueue: (List<TrackEntity>) -> Unit,
    onBulkFavorite: (List<TrackEntity>) -> Unit,
    contentPadding: PaddingValues
) {
    val colors = AuraTheme.colors
    var selectedTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 4)) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var selectedTrackIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val selectionMode = selectedTrackIds.isNotEmpty()

    val tabs = remember { listOf("Songs", "Albums", "Artists", "Folders", "Genres") }

    val sortedTracks = remember(tracks, sortOrder, sortAscending) {
        TrackSorter.sort(tracks, sortOrder, sortAscending)
    }

    val albums = remember(tracks, sortOrder, sortAscending) {
        val list = tracks.groupBy { it.album }.map { (name, items) ->
            AlbumSummary(
                name = name,
                artist = items.first().albumArtist.ifBlank { items.first().artist },
                trackCount = items.size,
                sampleTrackId = items.first().id,
                totalDurationMs = items.sumOf { it.durationMs },
                lastPlayedAt = items.maxOf { it.lastPlayedAt }
            )
        }
        val sorted = when (sortOrder) {
            SortOrder.RECENTLY_PLAYED -> list.sortedByDescending { it.lastPlayedAt }
            SortOrder.DURATION -> list.sortedBy { it.totalDurationMs }
            SortOrder.ARTIST -> list.sortedBy { it.artist.lowercase() }
            else -> list.sortedBy { it.name.lowercase() }
        }
        if (sortAscending || sortOrder == SortOrder.RECENTLY_PLAYED) sorted else sorted.reversed()
    }

    val artists = remember(tracks) {
        tracks.groupBy { it.artist }.map { (name, items) ->
            ArtistSummary(
                name = name,
                albumCount = items.map { it.album }.distinct().size,
                trackCount = items.size,
                sampleTrackId = items.first().id
            )
        }.sortedBy { it.name.lowercase() }
    }

    val folders = remember(tracks) {
        tracks.groupBy { FolderRuleEngine.normalizePath(it.folderPath) }.map { (path, items) ->
            FolderSummary(
                folderPath = path,
                displayName = FolderRuleEngine.displayNameForPath(path),
                trackCount = items.size,
                status = com.aura.music.core.model.FolderStatus.INCLUDED,
                safTreeUri = null,
                addedByUser = false
            )
        }.sortedBy { it.displayName.lowercase() }
    }

    val genres = remember(tracks) {
        tracks.groupBy { it.genre.ifBlank { "Unknown Genre" } }.map { (name, items) ->
            GenreSummary(
                name = name,
                trackCount = items.size,
                sampleTrackId = items.first().id
            )
        }.sortedBy { it.name.lowercase() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectionMode) "${selectedTrackIds.size} Selected" else "Music Library",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                if (selectionMode) {
                    IconButton(onClick = { selectedTrackIds = emptySet() }) {
                        Icon(Icons.Rounded.Close, "Exit selection", tint = colors.textPrimary)
                    }
                } else {
                    IconButton(onClick = onOpenSearch) {
                        Icon(Icons.Rounded.Search, "Search", tint = colors.textPrimary)
                    }
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, "Library options", tint = colors.textPrimary)
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            containerColor = colors.elevatedSurface
                        ) {
                            DropdownMenuItem(
                                text = { Text("Sort & Filter", color = colors.textPrimary) },
                                leadingIcon = { Icon(Icons.Rounded.Sort, null, tint = colors.accentPrimary) },
                                onClick = { showOverflowMenu = false; showSortSheet = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Refresh Library", color = colors.textPrimary) },
                                leadingIcon = { Icon(Icons.Rounded.Refresh, null, tint = colors.accentPrimary) },
                                onClick = { showOverflowMenu = false; onRescan() }
                            )
                            DropdownMenuItem(
                                text = { Text("Manage Folders", color = colors.textPrimary) },
                                leadingIcon = { Icon(Icons.Rounded.Folder, null, tint = colors.accentPrimary) },
                                onClick = { showOverflowMenu = false; onOpenManageFolders() }
                            )
                        }
                    }
                }
            }

            // Pill tabs matching reference image
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(tabs) { index, title ->
                    val selected = index == selectedTab
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                selectedTab = index
                                selectedTrackIds = emptySet()
                            },
                        shape = RoundedCornerShape(50),
                        color = if (selected) colors.accentPrimary else colors.cardSurface,
                        border = BorderStroke(1.dp, if (selected) colors.accentPrimary else colors.hairlineBorder)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) colors.onAccent else colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val listBottomPad = contentPadding.calculateBottomPadding() + if (selectionMode) 82.dp else 16.dp

            if (tracks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = listBottomPad),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Rounded.LibraryMusic,
                            contentDescription = null,
                            tint = colors.accentPrimary.copy(alpha = 0.7f),
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Your offline library is empty", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Scan your device folders to load audio files.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            } else {
                when (selectedTab) {
                    0 -> LazyColumn(contentPadding = PaddingValues(bottom = listBottomPad)) {
                        itemsIndexed(sortedTracks, key = { _, t -> t.id }) { idx, track ->
                            val isSelected = track.id in selectedTrackIds
                            TrackRow(
                                track = track,
                                artworkLoader = artworkLoader,
                                isCurrent = track.id == currentTrackId,
                                isPlaying = isPlaying,
                                isSelected = isSelected,
                                selectionMode = selectionMode,
                                onClick = {
                                    if (selectionMode) {
                                        selectedTrackIds = if (isSelected) selectedTrackIds - track.id else selectedTrackIds + track.id
                                    } else {
                                        onPlayTracks(sortedTracks, idx)
                                    }
                                },
                                onLongClick = {
                                    selectedTrackIds = selectedTrackIds + track.id
                                },
                                onMoreClick = { onTrackMoreClick(track) }
                            )
                        }
                    }

                    1 -> LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = listBottomPad),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(albums, key = { it.name }) { album ->
                            val sample = tracks.firstOrNull { it.id == album.sampleTrackId }
                            Surface(
                                modifier = Modifier.clickable { onOpenAlbum(album.name) },
                                shape = RoundedCornerShape(16.dp),
                                color = colors.cardSurface,
                                border = BorderStroke(1.dp, colors.hairlineBorder)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    TrackArtworkImage(
                                        artworkLoader = artworkLoader,
                                        trackId = sample?.id,
                                        contentUri = sample?.contentUri,
                                        seedTitle = album.name,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(140.dp),
                                        cornerRadius = 12.dp,
                                        maxSizePx = 360,
                                        iconSize = 36.dp
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        album.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${album.artist} • ${album.trackCount}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    2 -> LazyColumn(contentPadding = PaddingValues(bottom = listBottomPad)) {
                        items(artists, key = { it.name }) { artist ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenArtist(artist.name) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(colors.accentContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Person, null, tint = colors.accentPrimary, modifier = Modifier.size(24.dp))
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(artist.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, maxLines = 1)
                                    Text(
                                        "${artist.albumCount} Albums  •  ${artist.trackCount} Songs",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    3 -> LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = listBottomPad),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(folders, key = { it.folderPath }) { folder ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenFolder(folder.folderPath) },
                                shape = RoundedCornerShape(16.dp),
                                color = colors.cardSurface,
                                border = BorderStroke(1.dp, colors.hairlineBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .background(colors.accentContainer, RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Folder, null, tint = colors.accentPrimary, modifier = Modifier.size(24.dp))
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(folder.displayName, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, maxLines = 1)
                                        Text(
                                            "${folder.trackCount} Songs  •  ${folder.folderPath}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    4 -> LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = listBottomPad),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(genres, key = { it.name }) { genre ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenGenre(genre.name) },
                                shape = RoundedCornerShape(16.dp),
                                color = colors.cardSurface,
                                border = BorderStroke(1.dp, colors.hairlineBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .background(colors.accentContainer, RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.MusicNote, null, tint = colors.accentPrimary)
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(genre.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                        Text("${genre.trackCount} Songs", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Multi-select floating pill bar matching reference image ("8 Songs Selected" + play button)
        if (selectionMode) {
            val selectedTracks = sortedTracks.filter { it.id in selectedTrackIds }
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = contentPadding.calculateBottomPadding() + 10.dp),
                shape = RoundedCornerShape(50),
                color = colors.elevatedSurface,
                border = BorderStroke(1.dp, colors.accentPrimary.copy(alpha = 0.55f)),
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${selectedTracks.size} Songs Selected",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onBulkFavorite(selectedTracks); selectedTrackIds = emptySet() }) {
                        Icon(Icons.Rounded.FavoriteBorder, "Favourite selected", tint = colors.textPrimary)
                    }
                    IconButton(onClick = { onBulkAddToQueue(selectedTracks); selectedTrackIds = emptySet() }) {
                        Icon(Icons.Rounded.QueueMusic, "Queue selected", tint = colors.textPrimary)
                    }
                    IconButton(onClick = { onBulkAddToPlaylist(selectedTracks); selectedTrackIds = emptySet() }) {
                        Icon(Icons.Rounded.PlaylistAdd, "Add to playlist", tint = colors.textPrimary)
                    }
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(colors.accentPrimary)
                            .clickable {
                                onPlayTracks(selectedTracks, 0)
                                selectedTrackIds = emptySet()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.PlayArrow, "Play selected", tint = colors.onAccent)
                    }
                }
            }
        }
    }

    if (showSortSheet) {
        SortFilterSheet(
            currentOrder = sortOrder,
            ascending = sortAscending,
            onSelect = onChangeSort,
            onDismiss = { showSortSheet = false }
        )
    }
}
