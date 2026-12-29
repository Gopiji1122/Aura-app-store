package com.aura.music.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aura.music.core.database.PlaylistWithCount
import com.aura.music.core.database.TrackEntity
import com.aura.music.core.media.ArtworkLoader
import com.aura.music.core.media.ScanProgress
import com.aura.music.core.model.AlbumSummary
import com.aura.music.core.theme.AuraTheme
import com.aura.music.ui.components.AuraBrandLogo
import com.aura.music.ui.components.TrackArtworkImage
import java.util.Calendar

@Composable
fun HomeScreen(
    allTracks: List<TrackEntity>,
    recentlyPlayed: List<TrackEntity>,
    recentlyAdded: List<TrackEntity>,
    mostPlayed: List<TrackEntity>,
    favorites: List<TrackEntity>,
    playlists: List<PlaylistWithCount>,
    lastTrack: TrackEntity?,
    scanProgress: ScanProgress,
    hasStoragePermission: Boolean,
    artworkLoader: ArtworkLoader,
    onRequestPermission: () -> Unit,
    onScanLibrary: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlayTracks: (List<TrackEntity>, Int) -> Unit,
    onOpenCollection: (String) -> Unit,
    onOpenLibraryTab: (Int) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onOpenPlaylistsTab: () -> Unit,
    contentPadding: PaddingValues
) {
    val colors = AuraTheme.colors
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good Morning!"
            in 12..16 -> "Good Afternoon!"
            else -> "Good Evening!"
        }
    }

    val recentAlbums = remember(recentlyPlayed, allTracks) {
        val source = recentlyPlayed.ifEmpty { allTracks }
        source.groupBy { it.album }
            .map { (album, list) ->
                AlbumSummary(
                    name = album,
                    artist = list.first().artist,
                    trackCount = allTracks.count { it.album == album },
                    sampleTrackId = list.first().id,
                    totalDurationMs = list.sumOf { it.durationMs },
                    lastPlayedAt = list.maxOf { it.lastPlayedAt }
                )
            }
            .take(12)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            top = 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 18.dp
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Header Bar matching reference image
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AuraBrandLogo(size = 32.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Aura Music Player",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onOpenSearch) {
                    Icon(Icons.Rounded.Search, "Search", tint = colors.textPrimary)
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, "Settings", tint = colors.textPrimary)
                }
            }
        }

        // Hero Greeting & Continue Listening Card with subtle vinyl & waveform graphic
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(148.dp)
                    .clickable {
                        when {
                            lastTrack != null -> onPlayTracks(listOf(lastTrack) + recentlyPlayed.filter { it.id != lastTrack.id }, 0)
                            allTracks.isNotEmpty() -> onPlayTracks(allTracks, 0)
                            !hasStoragePermission -> onRequestPermission()
                            else -> onScanLibrary()
                        }
                    },
                shape = RoundedCornerShape(22.dp),
                color = colors.cardSurface,
                border = BorderStroke(1.dp, colors.accentPrimary.copy(alpha = 0.35f))
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Subtle accent tint wash on the right edge (clean, no harsh glow)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        colors.accentPrimary.copy(alpha = if (colors.isDark) 0.28f else 0.16f),
                                        colors.cardSurface
                                    )
                                )
                            )
                    )
                    // Minimal vinyl disc + audio waveform bars
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width * 0.90f, size.height * 0.5f)
                        val radius = size.height * 0.58f
                        drawCircle(color = Color(0xFF0A0A0C), radius = radius, center = center)
                        drawCircle(
                            color = colors.accentPrimary.copy(alpha = 0.20f),
                            radius = radius * 0.80f,
                            center = center,
                            style = Stroke(width = 1.5f)
                        )
                        drawCircle(
                            color = colors.accentPrimary.copy(alpha = 0.26f),
                            radius = radius * 0.62f,
                            center = center,
                            style = Stroke(width = 1.5f)
                        )
                        drawCircle(color = colors.accentPrimary, radius = radius * 0.24f, center = center)
                        drawCircle(color = Color(0xFF0A0A0C), radius = radius * 0.08f, center = center)

                        val barHeights = listOf(0.18f, 0.30f, 0.45f, 0.26f, 0.58f, 0.38f, 0.66f, 0.42f, 0.52f, 0.28f, 0.40f, 0.22f)
                        val startX = size.width * 0.30f
                        val gap = 14f
                        val baseY = size.height * 0.78f
                        barHeights.forEachIndexed { idx, frac ->
                            val bh = size.height * frac * 0.45f
                            drawRoundRect(
                                color = colors.accentPrimary.copy(alpha = 0.45f),
                                topLeft = Offset(startX + idx * gap, baseY - bh / 2f),
                                size = Size(6f, bh),
                                cornerRadius = CornerRadius(3f, 3f)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.fillMaxWidth(0.72f)) {
                            Text(
                                text = greeting,
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.textPrimary,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = when {
                                    lastTrack != null -> "Continue: ${lastTrack.title}"
                                    !hasStoragePermission -> "Grant audio access to browse local music"
                                    allTracks.isEmpty() -> "Tap to scan your offline audio folders"
                                    else -> "Enjoy your favourite music"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentPrimary),
                                contentAlignment = Alignment.Center
                            ) {
                                if (scanProgress.isScanning) {
                                    CircularProgressIndicator(
                                        color = colors.onAccent,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play",
                                        tint = colors.onAccent,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            if (scanProgress.isScanning) {
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = scanProgress.statusText.ifBlank { "Scanning..." },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Permission or Empty Library Prompt Card
        if (!hasStoragePermission || allTracks.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(1.dp, colors.hairlineBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(colors.accentContainer, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Refresh, null, tint = colors.accentPrimary)
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (!hasStoragePermission) "Allow Local Audio Access" else "No audio files indexed yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = if (!hasStoragePermission)
                                    "100% offline. Files never leave your device."
                                else
                                    "Scan device folders or add custom folders in Settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = if (!hasStoragePermission) onRequestPermission else onScanLibrary,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentPrimary,
                                contentColor = colors.onAccent
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(if (!hasStoragePermission) "Allow" else "Scan")
                        }
                    }
                }
            }
        }

        // Recently Played horizontal row
        if (recentlyPlayed.isNotEmpty() || allTracks.isNotEmpty()) {
            val rowTracks = recentlyPlayed.ifEmpty { allTracks.take(10) }
            item {
                SectionHeader(
                    title = if (recentlyPlayed.isNotEmpty()) "Recently Played" else "Jump Back In",
                    actionText = "See All",
                    onAction = { onOpenCollection(if (recentlyPlayed.isNotEmpty()) "recent" else "recently_added") }
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(rowTracks.take(12), key = { "rp_${it.id}" }) { track ->
                        SquareArtCard(
                            artworkLoader = artworkLoader,
                            track = track,
                            title = track.title,
                            subtitle = track.artist,
                            onClick = { onPlayTracks(rowTracks, rowTracks.indexOf(track)) }
                        )
                    }
                }
            }
        }

        // "Your Library" 2×2 Grid matching reference image
        item {
            SectionHeader(title = "Your Library", actionText = null, onAction = {})
            Spacer(modifier = Modifier.height(10.dp))
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    LibraryTileCard(
                        icon = Icons.Rounded.Favorite,
                        label = "Favourites",
                        count = "${favorites.size}",
                        onClick = { onOpenCollection("favorites") },
                        modifier = Modifier.weight(1f)
                    )
                    LibraryTileCard(
                        icon = Icons.Rounded.BarChart,
                        label = "Most Played",
                        count = "${mostPlayed.size}",
                        onClick = { onOpenCollection("most_played") },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    LibraryTileCard(
                        icon = Icons.Rounded.AccessTime,
                        label = "Recently Added",
                        count = "${recentlyAdded.size}",
                        onClick = { onOpenCollection("recently_added") },
                        modifier = Modifier.weight(1f)
                    )
                    LibraryTileCard(
                        icon = Icons.Rounded.QueueMusic,
                        label = "Playlists",
                        count = "${playlists.size}",
                        onClick = onOpenPlaylistsTab,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Quick Access chips: Songs, Albums, Artists, Folders
        item {
            SectionHeader(title = "Quick Access", actionText = null, onAction = {})
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickAccessChip(Icons.Rounded.MusicNote, "Songs", { onOpenLibraryTab(0) }, Modifier.weight(1f))
                QuickAccessChip(Icons.Rounded.Album, "Albums", { onOpenLibraryTab(1) }, Modifier.weight(1f))
                QuickAccessChip(Icons.Rounded.Person, "Artists", { onOpenLibraryTab(2) }, Modifier.weight(1f))
                QuickAccessChip(Icons.Rounded.Folder, "Folders", { onOpenLibraryTab(3) }, Modifier.weight(1f))
            }
        }

        // Recently Played Albums
        if (recentAlbums.isNotEmpty()) {
            item {
                SectionHeader("Recently Played Albums", "See All") { onOpenLibraryTab(1) }
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(recentAlbums, key = { "alb_${it.name}" }) { album ->
                        val sample = allTracks.firstOrNull { it.id == album.sampleTrackId }
                        SquareArtCard(
                            artworkLoader = artworkLoader,
                            track = sample,
                            title = album.name,
                            subtitle = "${album.trackCount} songs",
                            onClick = { onOpenAlbum(album.name) }
                        )
                    }
                }
            }
        }

        // Favourite Songs strip
        if (favorites.isNotEmpty()) {
            item {
                SectionHeader("Favourite Songs", "See All") { onOpenCollection("favorites") }
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(favorites.take(12), key = { "fav_${it.id}" }) { track ->
                        SquareArtCard(
                            artworkLoader = artworkLoader,
                            track = track,
                            title = track.title,
                            subtitle = track.artist,
                            onClick = { onPlayTracks(favorites, favorites.indexOf(track)) }
                        )
                    }
                }
            }
        }

        // Recently Created Playlists
        if (playlists.isNotEmpty()) {
            item {
                SectionHeader("Recently Created Playlists", "See All", onOpenPlaylistsTab)
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(playlists.take(10), key = { "pl_${it.id}" }) { pl ->
                        Surface(
                            modifier = Modifier
                                .width(140.dp)
                                .clickable { onOpenPlaylist(pl.id) },
                            shape = RoundedCornerShape(16.dp),
                            color = colors.cardSurface,
                            border = BorderStroke(1.dp, colors.hairlineBorder)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(Color(pl.colorHex).copy(alpha = 0.22f), RoundedCornerShape(11.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.QueueMusic, null, tint = Color(pl.colorHex))
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    pl.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${pl.songCount} Songs",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, actionText: String?, onAction: () -> Unit) {
    val colors = AuraTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary
        )
        if (actionText != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(actionText, style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
                Icon(Icons.Rounded.ChevronRight, null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun SquareArtCard(
    artworkLoader: ArtworkLoader,
    track: TrackEntity?,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = AuraTheme.colors
    Column(
        modifier = Modifier
            .width(114.dp)
            .clickable(onClick = onClick)
    ) {
        TrackArtworkImage(
            artworkLoader = artworkLoader,
            trackId = track?.id,
            contentUri = track?.contentUri,
            seedTitle = title,
            modifier = Modifier.size(114.dp),
            cornerRadius = 15.dp,
            maxSizePx = 280,
            iconSize = 32.dp
        )
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LibraryTileCard(
    icon: ImageVector,
    label: String,
    count: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AuraTheme.colors
    Surface(
        modifier = modifier
            .height(58.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(15.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.hairlineBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = colors.accentPrimary, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    count,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun QuickAccessChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AuraTheme.colors
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.hairlineBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, null, tint = colors.accentPrimary, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(5.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
        }
    }
}
