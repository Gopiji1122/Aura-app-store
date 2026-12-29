package com.aura.music.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aura.music.core.database.TrackEntity
import com.aura.music.core.media.ArtworkLoader
import com.aura.music.core.model.FormatUtils
import com.aura.music.core.theme.AuraTheme
import com.aura.music.ui.navigation.AuraRoutes
import kotlin.math.abs

/**
 * Sleek circular/rounded headphones brand emblem matching the reference header,
 * tinted dynamically by the user's selected accent color.
 */
@Composable
fun AuraBrandLogo(modifier: Modifier = Modifier, size: Dp = 30.dp) {
    val colors = AuraTheme.colors
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.accentContainer)
            .border(1.5.dp, colors.accentPrimary, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.62f)) {
            val w = this.size.width
            val h = this.size.height
            drawArc(
                color = colors.accentPrimary,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(w * 0.14f, h * 0.1f),
                size = Size(w * 0.72f, h * 0.72f),
                style = Stroke(width = w * 0.14f, cap = StrokeCap.Round)
            )
            drawRoundRect(
                color = colors.accentPrimary,
                topLeft = Offset(w * 0.08f, h * 0.44f),
                size = Size(w * 0.22f, h * 0.40f),
                cornerRadius = CornerRadius(w * 0.1f, w * 0.1f)
            )
            drawRoundRect(
                color = colors.accentPrimary,
                topLeft = Offset(w * 0.70f, h * 0.44f),
                size = Size(w * 0.22f, h * 0.40f),
                cornerRadius = CornerRadius(w * 0.1f, w * 0.1f)
            )
        }
    }
}

/**
 * Local-only embedded album artwork image with refined dark charcoal fallback art.
 */
@Composable
fun TrackArtworkImage(
    artworkLoader: ArtworkLoader,
    trackId: String?,
    contentUri: String?,
    seedTitle: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    maxSizePx: Int = 384,
    iconSize: Dp = 24.dp
) {
    val colors = AuraTheme.colors
    var bitmap by remember(trackId) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(trackId, contentUri, maxSizePx) {
        bitmap = if (!trackId.isNullOrBlank() && !contentUri.isNullOrBlank()) {
            artworkLoader.loadArtwork(trackId, contentUri, maxSizePx)
        } else null
    }

    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = fallbackPaletteFor(seedTitle, colors.accentPrimary, colors.isDark)
                )
            )
            .border(0.5.dp, colors.hairlineBorder.copy(alpha = 0.5f), shape),
        contentAlignment = Alignment.Center
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = seedTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

private fun fallbackPaletteFor(seed: String, accent: Color, isDark: Boolean): List<Color> {
    val hash = abs(seed.hashCode()) % 5
    return if (isDark) {
        when (hash) {
            0 -> listOf(Color(0xFF1F1D2B), accent.copy(alpha = 0.45f))
            1 -> listOf(Color(0xFF16242E), Color(0xFF2B4154))
            2 -> listOf(Color(0xFF2A1D24), Color(0xFF4A2E3B))
            3 -> listOf(Color(0xFF1A2821), Color(0xFF2C4738))
            else -> listOf(Color(0xFF23202E), Color(0xFF3E3552))
        }
    } else {
        when (hash) {
            0 -> listOf(accent.copy(alpha = 0.75f), accent.copy(alpha = 0.45f))
            1 -> listOf(Color(0xFF56738E), Color(0xFF8AA4BD))
            2 -> listOf(Color(0xFF8A5D72), Color(0xFFB5869C))
            3 -> listOf(Color(0xFF517A66), Color(0xFF7CA692))
            else -> listOf(Color(0xFF6B6285), Color(0xFF9990B5))
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
    track: TrackEntity,
    artworkLoader: ArtworkLoader,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isSelected: Boolean = false,
    selectionMode: Boolean = false,
    showExcludedBadge: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onMoreClick: () -> Unit
) {
    val colors = AuraTheme.colors
    val rowBg = when {
        isSelected -> colors.accentContainer.copy(alpha = 0.75f)
        isCurrent -> colors.accentContainer.copy(alpha = 0.25f)
        else -> Color.Transparent
    }

    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
    } else {
        Modifier.clickable(onClick = onClick)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .then(clickModifier)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectionMode) {
            Icon(
                imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = if (isSelected) "Selected" else "Not selected",
                tint = if (isSelected) colors.accentPrimary else colors.textTertiary,
                modifier = Modifier
                    .padding(end = 12.dp)
                    .size(22.dp)
            )
        }

        Box(contentAlignment = Alignment.Center) {
            TrackArtworkImage(
                artworkLoader = artworkLoader,
                trackId = track.id,
                contentUri = track.contentUri,
                seedTitle = track.album.ifBlank { track.title },
                modifier = Modifier.size(50.dp),
                cornerRadius = 11.dp,
                maxSizePx = 192,
                iconSize = 22.dp
            )
            if (isCurrent && isPlaying) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Color.Black.copy(alpha = 0.48f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = "Playing",
                        tint = colors.accentPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isCurrent) colors.accentPrimary else if (showExcludedBadge && track.isExcluded) colors.textTertiary else colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (showExcludedBadge && (track.isExcluded || !track.isAvailable)) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (track.isExcluded) "Excluded" else "Missing",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.danger,
                        modifier = Modifier
                            .background(colors.dangerContainer, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${track.artist}  •  ${FormatUtils.formatDuration(track.durationMs)}",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!selectionMode) {
            IconButton(onClick = onMoreClick) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "More options",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Persistent floating mini-player positioned right above the bottom navigation bar.
 * Supports tap to open Now Playing and horizontal swipe to skip Previous / Next.
 */
@Composable
fun AuraMiniPlayer(
    track: TrackEntity,
    artworkLoader: ArtworkLoader,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AuraTheme.colors
    val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    var dragAccumulator by remember { mutableFloatStateOf(0f) }
    val playScale by animateFloatAsState(if (isPlaying) 1.0f else 0.96f, label = "miniPlayScale")

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .pointerInput(track.id) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccumulator = 0f },
                    onHorizontalDrag = { _, amount -> dragAccumulator += amount },
                    onDragEnd = {
                        when {
                            dragAccumulator < -90f -> onSkipNext()
                            dragAccumulator > 90f -> onSkipPrevious()
                        }
                        dragAccumulator = 0f
                    }
                )
            }
            .clickable(onClick = onOpenNowPlaying),
        shape = RoundedCornerShape(16.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.hairlineBorder),
        shadowElevation = 6.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrackArtworkImage(
                    artworkLoader = artworkLoader,
                    trackId = track.id,
                    contentUri = track.contentUri,
                    seedTitle = track.album.ifBlank { track.title },
                    modifier = Modifier.size(44.dp),
                    cornerRadius = 10.dp,
                    maxSizePx = 160,
                    iconSize = 20.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .scale(playScale)
                        .clip(CircleShape)
                        .border(1.5.dp, colors.accentPrimary, CircleShape)
                        .background(colors.accentContainer.copy(alpha = 0.5f))
                        .clickable(onClick = onTogglePlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = colors.accentPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            // Thin accent progress hairline along bottom edge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(colors.elevatedSurface)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(2.5.dp)
                        .background(colors.accentPrimary)
                )
            }
        }
    }
}

private data class NavTabItem(val route: String, val label: String, val icon: ImageVector)

@Composable
fun AuraBottomNavBar(
    currentRoute: String?,
    onSelectRoute: (String) -> Unit
) {
    val colors = AuraTheme.colors
    val items = remember {
        listOf(
            NavTabItem(AuraRoutes.HOME, "Home", Icons.Rounded.Home),
            NavTabItem(AuraRoutes.LIBRARY, "Library", Icons.Rounded.LibraryMusic),
            NavTabItem(AuraRoutes.PLAYLISTS, "Playlists", Icons.Rounded.QueueMusic),
            NavTabItem(AuraRoutes.SETTINGS, "Settings", Icons.Rounded.Settings)
        )
    }

    Surface(
        color = colors.navBarSurface,
        border = BorderStroke(0.5.dp, colors.hairlineBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val isSelected = when {
                    item.route == AuraRoutes.LIBRARY && currentRoute?.startsWith("library") == true -> true
                    currentRoute == item.route -> true
                    item.route == AuraRoutes.SETTINGS && currentRoute?.startsWith("settings/") == true -> true
                    else -> false
                }
                val tint = if (isSelected) colors.accentPrimary else colors.textSecondary
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectRoute(item.route) }
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = tint,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = tint
                    )
                }
            }
        }
    }
}
