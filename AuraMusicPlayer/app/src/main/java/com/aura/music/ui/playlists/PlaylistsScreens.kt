package com.aura.music.ui.playlists

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.aura.music.core.database.PlaylistEntity
import com.aura.music.core.database.PlaylistWithCount
import com.aura.music.core.database.TrackEntity
import com.aura.music.core.media.ArtworkLoader
import com.aura.music.core.media.FolderRuleEngine
import com.aura.music.core.theme.AuraTheme
import com.aura.music.ui.components.TrackArtworkImage

private val playlistPaletteOptions = listOf(
    0xFFFF9100L to "music_note",
    0xFFEF4444L to "favorite",
    0xFF10B981L to "eco",
    0xFFA855F7L to "queue",
    0xFF2979FFL to "car",
    0xFFEC4899L to "fitness"
)

fun playlistIconForKey(key: String): ImageVector = when (key) {
    "favorite" -> Icons.Rounded.Favorite
    "fitness" -> Icons.Rounded.FitnessCenter
    "eco" -> Icons.Rounded.Eco
    "car" -> Icons.Rounded.DirectionsCar
    "queue" -> Icons.Rounded.QueueMusic
    else -> Icons.Rounded.MusicNote
}

@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistWithCount>,
    favoritesCount: Int,
    recentCount: Int,
    mostPlayedCount: Int,
    onOpenSearch: () -> Unit,
    onOpenSmartCollection: (String) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onCreatePlaylist: (name: String, iconKey: String, colorHex: Long) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    contentPadding: PaddingValues
) {
    val colors = AuraTheme.colors
    var showCreate by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<PlaylistWithCount?>(null) }
    var deleteTarget by remember { mutableStateOf<PlaylistWithCount?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showSearchBar by remember { mutableStateOf(false) }

    val filtered = remember(playlists, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) playlists else playlists.filter { it.name.lowercase().contains(q) }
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
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Playlists",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { showSearchBar = !showSearchBar; if (!showSearchBar) searchQuery = "" }) {
                Icon(Icons.Rounded.Search, "Search playlists", tint = colors.textPrimary)
            }
            IconButton(onClick = { showCreate = true }) {
                Icon(Icons.Rounded.Add, "Create playlist", tint = colors.accentPrimary, modifier = Modifier.size(28.dp))
            }
        }

        if (showSearchBar) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Filter playlists...", color = colors.textTertiary) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accentPrimary,
                    unfocusedBorderColor = colors.hairlineBorder,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary
                )
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Smart built-in playlists matching reference card style
            item {
                PlaylistCard(
                    title = "My Favourites",
                    subtitle = "$favoritesCount Songs",
                    icon = Icons.Rounded.Favorite,
                    tileColor = Color(0xFFEF4444),
                    onClick = { onOpenSmartCollection("favorites") },
                    trailing = null
                )
            }
            item {
                PlaylistCard(
                    title = "Most Played",
                    subtitle = "$mostPlayedCount Songs",
                    icon = Icons.Rounded.BarChart,
                    tileColor = colors.accentPrimary,
                    onClick = { onOpenSmartCollection("most_played") },
                    trailing = null
                )
            }
            item {
                PlaylistCard(
                    title = "Recently Played",
                    subtitle = "$recentCount Songs",
                    icon = Icons.Rounded.AccessTime,
                    tileColor = Color(0xFF10B981),
                    onClick = { onOpenSmartCollection("recent") },
                    trailing = null
                )
            }

            if (filtered.isNotEmpty()) {
                item {
                    Text(
                        "Your Playlists",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                    )
                }
                items(filtered, key = { it.id }) { pl ->
                    var menuOpen by remember { mutableStateOf(false) }
                    PlaylistCard(
                        title = pl.name,
                        subtitle = "${pl.songCount} Songs",
                        icon = playlistIconForKey(pl.iconKey),
                        tileColor = Color(pl.colorHex),
                        onClick = { onOpenPlaylist(pl.id) },
                        trailing = {
                            Box {
                                IconButton(onClick = { menuOpen = true }) {
                                    Icon(Icons.Rounded.MoreVert, "Options", tint = colors.textSecondary)
                                }
                                DropdownMenu(
                                    expanded = menuOpen,
                                    onDismissRequest = { menuOpen = false },
                                    containerColor = colors.elevatedSurface
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Rename", color = colors.textPrimary) },
                                        leadingIcon = { Icon(Icons.Rounded.Edit, null, tint = colors.accentPrimary) },
                                        onClick = { menuOpen = false; renameTarget = pl }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete playlist", color = colors.danger) },
                                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = colors.danger) },
                                        onClick = { menuOpen = false; deleteTarget = pl }
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    if (showCreate) {
        CreatePlaylistDialog(
            onCreate = { name, iconKey, colorHex ->
                onCreatePlaylist(name, iconKey, colorHex)
                showCreate = false
            },
            onDismiss = { showCreate = false }
        )
    }

    renameTarget?.let { target ->
        RenamePlaylistDialog(
            initialName = target.name,
            onConfirm = { newName ->
                onRenamePlaylist(target.id, newName)
                renameTarget = null
            },
            onDismiss = { renameTarget = null }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = colors.cardSurface,
            title = { Text("Delete \"${target.name}\"?", color = colors.textPrimary) },
            text = { Text("Your original audio files will never be deleted or modified.", color = colors.textSecondary) },
            confirmButton = {
                TextButton(onClick = { onDeletePlaylist(target.id); deleteTarget = null }) {
                    Text("Delete", color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun PlaylistCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tileColor: Color,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)?
) {
    val colors = AuraTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.hairlineBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(tileColor.copy(alpha = 0.24f), RoundedCornerShape(13.dp))
                    .border(1.dp, tileColor.copy(alpha = 0.45f), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = tileColor, modifier = Modifier.size(24.dp))
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, maxLines = 1)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
            trailing?.invoke()
        }
    }
}

@Composable
fun PlaylistDetailScreen(
    playlist: PlaylistEntity?,
    playlistTracks: List<TrackEntity>,
    allLibraryTracks: List<TrackEntity>,
    currentTrackId: String?,
    isPlaying: Boolean,
    artworkLoader: ArtworkLoader,
    onBack: () -> Unit,
    onPlayTracks: (List<TrackEntity>, Int) -> Unit,
    onShufflePlay: (List<TrackEntity>) -> Unit,
    onAddTracks: (List<String>) -> Unit,
    onRemoveTrack: (String) -> Unit,
    onReorderTracks: (List<String>) -> Unit,
    onRenamePlaylist: (String) -> Unit,
    onDeletePlaylist: () -> Unit,
    contentPadding: PaddingValues
) {
    val colors = AuraTheme.colors
    var showAddSongsDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }

    val playableTracks = remember(playlistTracks) { playlistTracks.filter { it.isAvailable && !it.isExcluded } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = colors.textPrimary)
            }
            Text(
                playlist?.name ?: "Playlist",
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { showAddSongsDialog = true }) {
                Icon(Icons.Rounded.PlaylistAdd, "Add songs", tint = colors.accentPrimary)
            }
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Rounded.MoreVert, "More", tint = colors.textPrimary)
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }, containerColor = colors.elevatedSurface) {
                    DropdownMenuItem(
                        text = { Text("Rename", color = colors.textPrimary) },
                        onClick = { showMenu = false; showRenameDialog = true }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete playlist", color = colors.danger) },
                        onClick = { showMenu = false; showDeleteConfirm = true }
                    )
                }
            }
        }

        if (playableTracks.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { onPlayTracks(playableTracks, 0) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary, contentColor = colors.onAccent)
                ) {
                    Icon(Icons.Rounded.PlayArrow, null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Play All")
                }
                OutlinedButton(
                    onClick = { onShufflePlay(playableTracks) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.accentPrimary)
                ) {
                    Icon(Icons.Rounded.Shuffle, null, tint = colors.accentPrimary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Shuffle", color = colors.accentPrimary)
                }
            }
        }

        if (playlistTracks.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No songs added yet", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(onClick = { showAddSongsDialog = true }, border = BorderStroke(1.dp, colors.accentPrimary)) {
                        Text("Add Songs or Folders", color = colors.accentPrimary)
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 20.dp)
            ) {
                itemsIndexed(playlistTracks, key = { _, t -> t.id }) { idx, track ->
                    val isCurr = track.id == currentTrackId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = track.isAvailable && !track.isExcluded) {
                                val pIdx = playableTracks.indexOfFirst { it.id == track.id }
                                if (pIdx >= 0) onPlayTracks(playableTracks, pIdx)
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackArtworkImage(
                            artworkLoader = artworkLoader,
                            trackId = track.id,
                            contentUri = track.contentUri,
                            seedTitle = track.album,
                            modifier = Modifier.size(46.dp),
                            cornerRadius = 10.dp,
                            maxSizePx = 160
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    track.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isCurr) colors.accentPrimary else if (track.isExcluded) colors.textTertiary else colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (track.isExcluded || !track.isAvailable) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        if (track.isExcluded) "Excluded" else "Missing",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.danger,
                                        modifier = Modifier
                                            .background(colors.dangerContainer, RoundedCornerShape(5.dp))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(track.artist, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1)
                        }
                        if (idx > 0) {
                            IconButton(onClick = {
                                val ids = playlistTracks.map { it.id }.toMutableList()
                                val item = ids.removeAt(idx)
                                ids.add(idx - 1, item)
                                onReorderTracks(ids)
                            }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.ArrowUpward, "Move up", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (idx < playlistTracks.lastIndex) {
                            IconButton(onClick = {
                                val ids = playlistTracks.map { it.id }.toMutableList()
                                val item = ids.removeAt(idx)
                                ids.add(idx + 1, item)
                                onReorderTracks(ids)
                            }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.ArrowDownward, "Move down", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(onClick = { onRemoveTrack(track.id) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, "Remove", tint = colors.danger, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showAddSongsDialog) {
        AddSongsOrFoldersDialog(
            allTracks = allLibraryTracks,
            existingIds = playlistTracks.map { it.id }.toSet(),
            onAdd = { ids ->
                onAddTracks(ids)
                showAddSongsDialog = false
            },
            onDismiss = { showAddSongsDialog = false }
        )
    }

    if (showRenameDialog && playlist != null) {
        RenamePlaylistDialog(
            initialName = playlist.name,
            onConfirm = { name -> onRenamePlaylist(name); showRenameDialog = false },
            onDismiss = { showRenameDialog = false }
        )
    }

    if (showDeleteConfirm && playlist != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colors.cardSurface,
            title = { Text("Delete \"${playlist.name}\"?", color = colors.textPrimary) },
            text = { Text("Audio files on your device will remain untouched.", color = colors.textSecondary) },
            confirmButton = {
                TextButton(onClick = { onDeletePlaylist(); showDeleteConfirm = false; onBack() }) {
                    Text("Delete", color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel", color = colors.textSecondary) }
            }
        )
    }
}

@Composable
private fun AddSongsOrFoldersDialog(
    allTracks: List<TrackEntity>,
    existingIds: Set<String>,
    onAdd: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AuraTheme.colors
    var tab by remember { mutableStateOf(0) } // 0 = Songs, 1 = Folders, 2 = Albums
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val candidates = remember(allTracks, existingIds) { allTracks.filter { it.id !in existingIds } }
    val folders = remember(candidates) { candidates.groupBy { FolderRuleEngine.normalizePath(it.folderPath) }.entries.toList() }
    val albums = remember(candidates) { candidates.groupBy { it.album }.entries.toList() }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = colors.cardSurface,
            border = BorderStroke(1.dp, colors.hairlineBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp).height(460.dp)) {
                Text("Add to Playlist", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Songs", "Folders", "Albums").forEachIndexed { idx, label ->
                        Surface(
                            modifier = Modifier.clickable { tab = idx },
                            shape = RoundedCornerShape(50),
                            color = if (tab == idx) colors.accentPrimary else colors.elevatedSurface
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (tab == idx) colors.onAccent else colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.weight(1f)) {
                    when (tab) {
                        0 -> items(candidates, key = { it.id }) { t ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedIds = if (t.id in selectedIds) selectedIds - t.id else selectedIds + t.id
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = t.id in selectedIds,
                                    onCheckedChange = {
                                        selectedIds = if (t.id in selectedIds) selectedIds - t.id else selectedIds + t.id
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = colors.accentPrimary)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(t.title, color = colors.textPrimary, maxLines = 1, style = MaterialTheme.typography.bodyMedium)
                                    Text(t.artist, color = colors.textSecondary, maxLines = 1, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        1 -> items(folders, key = { it.key }) { (path, tracks) ->
                            val ids = tracks.map { it.id }
                            val allChecked = ids.all { it in selectedIds }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedIds = if (allChecked) selectedIds - ids.toSet() else selectedIds + ids }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Folder, null, tint = colors.accentPrimary)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(FolderRuleEngine.displayNameForPath(path), color = colors.textPrimary, style = MaterialTheme.typography.bodyMedium)
                                    Text("${tracks.size} Songs", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                                }
                                Checkbox(
                                    checked = allChecked,
                                    onCheckedChange = { selectedIds = if (allChecked) selectedIds - ids.toSet() else selectedIds + ids },
                                    colors = CheckboxDefaults.colors(checkedColor = colors.accentPrimary)
                                )
                            }
                        }
                        2 -> items(albums, key = { it.key }) { (album, tracks) ->
                            val ids = tracks.map { it.id }
                            val allChecked = ids.all { it in selectedIds }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedIds = if (allChecked) selectedIds - ids.toSet() else selectedIds + ids }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(album, color = colors.textPrimary, style = MaterialTheme.typography.bodyMedium)
                                    Text("${tracks.size} Songs", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                                }
                                Checkbox(
                                    checked = allChecked,
                                    onCheckedChange = { selectedIds = if (allChecked) selectedIds - ids.toSet() else selectedIds + ids },
                                    colors = CheckboxDefaults.colors(checkedColor = colors.accentPrimary)
                                )
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) }
                    Button(
                        onClick = { onAdd(selectedIds.toList()) },
                        enabled = selectedIds.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary, contentColor = colors.onAccent)
                    ) { Text("Add (${selectedIds.size})") }
                }
            }
        }
    }
}

@Composable
private fun CreatePlaylistDialog(
    onCreate: (String, String, Long) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AuraTheme.colors
    var name by remember { mutableStateOf("") }
    var selectedIdx by remember { mutableStateOf(0) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = colors.cardSurface,
            border = BorderStroke(1.dp, colors.hairlineBorder)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("New Playlist", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accentPrimary,
                        unfocusedBorderColor = colors.hairlineBorder,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    )
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text("Badge Icon & Colour", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    playlistPaletteOptions.forEachIndexed { idx, (hex, key) ->
                        val c = Color(hex)
                        val active = idx == selectedIdx
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(c.copy(alpha = 0.25f))
                                .border(if (active) 2.dp else 1.dp, if (active) c else colors.hairlineBorder, CircleShape)
                                .clickable { selectedIdx = idx },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(playlistIconForKey(key), null, tint = c, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) }
                    Button(
                        onClick = {
                            if (name.isNotBlank()) {
                                val (hex, key) = playlistPaletteOptions[selectedIdx]
                                onCreate(name.trim(), key, hex)
                            }
                        },
                        enabled = name.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary, contentColor = colors.onAccent)
                    ) { Text("Create") }
                }
            }
        }
    }
}

@Composable
private fun RenamePlaylistDialog(initialName: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    val colors = AuraTheme.colors
    var name by remember { mutableStateOf(initialName) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(22.dp), color = colors.cardSurface, border = BorderStroke(1.dp, colors.hairlineBorder)) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("Rename Playlist", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accentPrimary,
                        unfocusedBorderColor = colors.hairlineBorder,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    )
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) }
                    Button(
                        onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary, contentColor = colors.onAccent)
                    ) { Text("Save") }
                }
            }
        }
    }
}
