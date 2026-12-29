package com.aura.music.ui.player

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.aura.music.core.database.TrackEntity
import com.aura.music.core.media.ArtworkLoader
import com.aura.music.core.media.LyricsParser
import com.aura.music.core.media.PlaybackUiState
import com.aura.music.core.model.FormatUtils
import com.aura.music.core.model.LyricsDocument
import com.aura.music.core.model.RepeatModeState
import com.aura.music.core.theme.AuraTheme
import com.aura.music.ui.components.PlaybackSpeedDialog
import com.aura.music.ui.components.SleepTimerDialog
import com.aura.music.ui.components.TrackArtworkImage
import com.aura.music.ui.components.TrackInfoDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    state: PlaybackUiState,
    artworkLoader: ArtworkLoader,
    sleepRemainingSeconds: Int?,
    defaultSleepMinutes: Int,
    onLoadLyrics: suspend (TrackEntity) -> LyricsDocument?,
    onImportLyrics: (TrackEntity, String, String) -> Unit,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (TrackEntity) -> Unit,
    onOpenEqualizer: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onStartSleepTimer: (Int) -> Unit,
    onCancelSleepTimer: () -> Unit,
    onJumpQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onSaveQueueAsPlaylist: (String) -> Unit
) {
    val colors = AuraTheme.colors
    val context = LocalContext.current
    val track = state.currentTrack

    var showLyrics by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showOverflow by remember { mutableStateOf(false) }
    var showSaveQueueDialog by remember { mutableStateOf(false) }
    var loadedLyrics by remember(track?.id) { mutableStateOf<LyricsDocument?>(null) }
    var lyricsLoading by remember(track?.id) { mutableStateOf(false) }

    var isSeeking by remember { mutableStateOf(false) }
    var seekFraction by remember { mutableFloatStateOf(0f) }

    val lyricsPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null && track != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (!content.isNullOrBlank()) {
                val label = uri.lastPathSegment?.substringAfterLast('/') ?: "Imported Lyrics"
                onImportLyrics(track, content, label)
                loadedLyrics = LyricsParser.parse(content, sourceLabel = label)
                showLyrics = true
            }
        }
    }

    LaunchedEffect(track?.id, showLyrics) {
        if (track != null && showLyrics && loadedLyrics == null) {
            lyricsLoading = true
            loadedLyrics = onLoadLyrics(track)
            lyricsLoading = false
        }
    }

    val artworkScale by animateFloatAsState(
        targetValue = if (state.isPlaying) 1.0f else 0.92f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "artworkScale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = colors.textPrimary)
            }
            Text(
                text = "Now Playing",
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { showLyrics = !showLyrics }) {
                Icon(
                    Icons.Rounded.Lyrics,
                    "Toggle lyrics",
                    tint = if (showLyrics) colors.accentPrimary else colors.textSecondary
                )
            }
            Box {
                IconButton(onClick = { showOverflow = true }) {
                    Icon(Icons.Rounded.MoreVert, "More", tint = colors.textPrimary)
                }
                DropdownMenu(
                    expanded = showOverflow,
                    onDismissRequest = { showOverflow = false },
                    containerColor = colors.elevatedSurface
                ) {
                    DropdownMenuItem(
                        text = { Text("Playback Speed (${"%.2f".format(state.playbackSpeed)}×)", color = colors.textPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.Speed, null, tint = colors.accentPrimary) },
                        onClick = { showOverflow = false; showSpeedDialog = true }
                    )
                    DropdownMenuItem(
                        text = { Text("Import Local Lyrics (.lrc/.txt)", color = colors.textPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.UploadFile, null, tint = colors.accentPrimary) },
                        onClick = {
                            showOverflow = false
                            lyricsPickerLauncher.launch(arrayOf("text/*", "application/octet-stream"))
                        }
                    )
                    if (track != null) {
                        DropdownMenuItem(
                            text = { Text("Audio Information", color = colors.textPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.Info, null, tint = colors.accentPrimary) },
                            onClick = { showOverflow = false; showInfoDialog = true }
                        )
                    }
                }
            }
        }

        if (track == null) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text("No track loaded yet.", style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary)
            }
            return@Column
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Center Stage: Large Album Art (swipe left/right to skip) OR Synced/Plain Lyrics
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = showLyrics,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "artLyricsToggle"
            ) { displayLyrics ->
                if (!displayLyrics) {
                    var dragX by remember { mutableFloatStateOf(0f) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.90f)
                            .aspectRatio(1f)
                            .scale(artworkScale)
                            .pointerInput(track.id) {
                                detectHorizontalDragGestures(
                                    onDragStart = { dragX = 0f },
                                    onHorizontalDrag = { _, amt -> dragX += amt },
                                    onDragEnd = {
                                        when {
                                            dragX < -100f -> onSkipNext()
                                            dragX > 100f -> onSkipPrevious()
                                        }
                                        dragX = 0f
                                    }
                                )
                            }
                    ) {
                        TrackArtworkImage(
                            artworkLoader = artworkLoader,
                            trackId = track.id,
                            contentUri = track.contentUri,
                            seedTitle = track.album.ifBlank { track.title },
                            modifier = Modifier.fillMaxSize(),
                            cornerRadius = 26.dp,
                            maxSizePx = 900,
                            iconSize = 84.dp
                        )
                    }
                } else {
                    LyricsPanel(
                        document = loadedLyrics,
                        loading = lyricsLoading,
                        positionMs = state.positionMs,
                        onImportClick = {
                            lyricsPickerLauncher.launch(arrayOf("text/*", "application/octet-stream"))
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Track Title & Artist • Album
        Text(
            text = track.title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${track.artist}  •  ${track.album}",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        if (state.isMidiActive) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "MIDI Local Synth Playback",
                style = MaterialTheme.typography.labelSmall,
                color = colors.accentBright
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Seekbar + Elapsed / Total Duration
        val duration = state.durationMs.coerceAtLeast(1L)
        val liveFraction = if (isSeeking) seekFraction else (state.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
        Slider(
            value = liveFraction,
            onValueChange = {
                isSeeking = true
                seekFraction = it
            },
            onValueChangeFinished = {
                onSeekTo((seekFraction * duration).toLong())
                isSeeking = false
            },
            colors = SliderDefaults.colors(
                thumbColor = colors.accentPrimary,
                activeTrackColor = colors.accentPrimary,
                inactiveTrackColor = colors.elevatedSurface
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = FormatUtils.formatDuration(if (isSeeking) (seekFraction * duration).toLong() else state.positionMs),
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
            Text(
                text = FormatUtils.formatDuration(state.durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Main Transport Controls Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleShuffle) {
                Icon(
                    Icons.Rounded.Shuffle,
                    "Shuffle",
                    tint = if (state.shuffleEnabled) colors.accentPrimary else colors.textSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }
            IconButton(onClick = onSkipPrevious, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.SkipPrevious, "Previous", tint = colors.textPrimary, modifier = Modifier.size(34.dp))
            }
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(colors.accentPrimary)
                    .clickable(onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    tint = colors.onAccent,
                    modifier = Modifier.size(38.dp)
                )
            }
            IconButton(onClick = onSkipNext, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.SkipNext, "Next", tint = colors.textPrimary, modifier = Modifier.size(34.dp))
            }
            IconButton(onClick = onCycleRepeat) {
                val icon = if (state.repeatMode == RepeatModeState.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
                val tint = if (state.repeatMode == RepeatModeState.OFF) colors.textSecondary else colors.accentPrimary
                Icon(icon, "Repeat", tint = tint, modifier = Modifier.size(24.dp))
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Secondary Utility Bar matching reference image
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            UtilityIconButton(
                icon = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                label = "Fav",
                tint = if (track.isFavorite) colors.accentPrimary else colors.textSecondary,
                onClick = { onToggleFavorite(track.id) }
            )
            UtilityIconButton(
                icon = Icons.Rounded.Speed,
                label = "${"%.1f".format(state.playbackSpeed)}×",
                tint = if (state.playbackSpeed != 1.0f) colors.accentPrimary else colors.textSecondary,
                onClick = { showSpeedDialog = true }
            )
            UtilityIconButton(
                icon = Icons.Rounded.PlaylistAdd,
                label = "Playlist",
                tint = colors.textSecondary,
                onClick = { onAddToPlaylist(track) }
            )
            UtilityIconButton(
                icon = Icons.Rounded.Bedtime,
                label = if (sleepRemainingSeconds != null) FormatUtils.formatDuration(sleepRemainingSeconds * 1000L) else "Timer",
                tint = if (sleepRemainingSeconds != null) colors.accentPrimary else colors.textSecondary,
                onClick = { showSleepDialog = true }
            )
            UtilityIconButton(
                icon = Icons.Rounded.Equalizer,
                label = "EQ",
                tint = colors.textSecondary,
                onClick = onOpenEqualizer
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Bottom "Next Up • N Tracks" Queue Handle matching reference image
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .clickable { showQueueSheet = true },
            shape = RoundedCornerShape(16.dp),
            color = colors.cardSurface,
            border = BorderStroke(1.dp, colors.hairlineBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.QueueMusic, null, tint = colors.accentPrimary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Next Up  •  ${state.queue.size} Tracks",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Rounded.ExpandLess, "Open queue", tint = colors.textSecondary)
            }
        }
    }

    if (showQueueSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.cardSurface,
            contentColor = colors.textPrimary
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Playback Queue (${state.queue.size})", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary, modifier = Modifier.weight(1f))
                    TextButton(onClick = { showSaveQueueDialog = true }) {
                        Icon(Icons.Rounded.Save, null, tint = colors.accentPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Save", color = colors.accentPrimary)
                    }
                }
                HorizontalDivider(color = colors.hairlineBorder)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    itemsIndexed(state.queue, key = { idx, t -> "${t.id}_$idx" }) { idx, item ->
                        val isCurr = idx == state.currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isCurr) colors.accentContainer.copy(alpha = 0.35f) else colors.cardSurface)
                                .clickable { onJumpQueueIndex(idx) }
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrackArtworkImage(
                                artworkLoader = artworkLoader,
                                trackId = item.id,
                                contentUri = item.contentUri,
                                seedTitle = item.album,
                                modifier = Modifier.size(42.dp),
                                cornerRadius = 9.dp,
                                maxSizePx = 128
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isCurr) colors.accentPrimary else colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(item.artist, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1)
                            }
                            if (idx > 0) {
                                IconButton(onClick = { onMoveQueueItem(idx, idx - 1) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.ArrowUpward, "Move up", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (idx < state.queue.lastIndex) {
                                IconButton(onClick = { onMoveQueueItem(idx, idx + 1) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.ArrowDownward, "Move down", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                            IconButton(onClick = { onRemoveQueueItem(idx) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, "Remove", tint = colors.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSleepDialog) {
        SleepTimerDialog(
            remainingSeconds = sleepRemainingSeconds,
            defaultMinutes = defaultSleepMinutes,
            onStart = onStartSleepTimer,
            onCancel = onCancelSleepTimer,
            onDismiss = { showSleepDialog = false }
        )
    }

    if (showSpeedDialog) {
        PlaybackSpeedDialog(
            currentSpeed = state.playbackSpeed,
            onSelectSpeed = onSetSpeed,
            onDismiss = { showSpeedDialog = false }
        )
    }

    if (showInfoDialog && track != null) {
        TrackInfoDialog(track = track, onDismiss = { showInfoDialog = false })
    }

    if (showSaveQueueDialog) {
        SaveQueueDialog(
            onSave = { name ->
                onSaveQueueAsPlaylist(name)
                showSaveQueueDialog = false
            },
            onDismiss = { showSaveQueueDialog = false }
        )
    }
}

@Composable
private fun UtilityIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.height(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
    }
}

@Composable
private fun LyricsPanel(
    document: LyricsDocument?,
    loading: Boolean,
    positionMs: Long,
    onImportClick: () -> Unit
) {
    val colors = AuraTheme.colors
    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(24.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.hairlineBorder)
    ) {
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Loading local lyrics...", color = colors.textSecondary)
            }
            document == null || document.lines.isEmpty() -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.Lyrics, null, tint = colors.accentPrimary, modifier = Modifier.size(44.dp))
                Spacer(modifier = Modifier.height(12.dp))
                Text("No embedded lyrics found", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Aura works 100% offline. Import a local .lrc or .txt lyrics file from your device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onImportClick,
                    border = BorderStroke(1.dp, colors.accentPrimary)
                ) {
                    Icon(Icons.Rounded.UploadFile, null, tint = colors.accentPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Import Lyrics File", color = colors.accentPrimary)
                }
            }
            else -> {
                val activeIdx = remember(document, positionMs) {
                    LyricsParser.activeLineIndex(document, positionMs)
                }
                val listState = rememberLazyListState()
                LaunchedEffect(activeIdx) {
                    if (activeIdx >= 0) {
                        listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
                    }
                }
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (document.isSynced) "Synced Lyrics • ${document.sourceLabel}" else "Lyrics • ${document.sourceLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentPrimary
                        )
                        TextButton(onClick = onImportClick) {
                            Text("Replace", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                        }
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(document.lines) { idx, line ->
                            val isActive = document.isSynced && idx == activeIdx
                            Text(
                                text = line.text.ifBlank { "♪" },
                                style = if (isActive) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    isActive -> colors.accentPrimary
                                    document.isSynced && idx < activeIdx -> colors.textTertiary
                                    else -> colors.textPrimary.copy(alpha = 0.85f)
                                },
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SaveQueueDialog(onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val colors = AuraTheme.colors
    var name by remember { mutableStateOf("Queue Playlist") }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = colors.cardSurface,
            border = BorderStroke(1.dp, colors.hairlineBorder)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("Save Queue as Playlist", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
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
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) }
                    Button(
                        onClick = { if (name.isNotBlank()) onSave(name.trim()) },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary, contentColor = colors.onAccent)
                    ) { Text("Save") }
                }
            }
        }
    }
}
