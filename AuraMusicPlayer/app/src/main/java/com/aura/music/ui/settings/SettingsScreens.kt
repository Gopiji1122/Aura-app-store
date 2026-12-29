package com.aura.music.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.aura.music.BuildConfig
import com.aura.music.core.datastore.AppPreferences
import com.aura.music.core.model.FormatUtils
import com.aura.music.core.model.RepeatModeState
import com.aura.music.core.model.SortOrder
import com.aura.music.core.theme.AccentTheme
import com.aura.music.core.theme.AppearanceMode
import com.aura.music.core.theme.AuraTheme
import com.aura.music.ui.components.SleepTimerDialog
import com.aura.music.ui.components.SortFilterSheet

private data class SettingsEntry(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val onClick: () -> Unit
)

@Composable
fun SettingsScreen(
    prefs: AppPreferences,
    sleepRemainingSeconds: Int?,
    artworkCacheBytes: Long,
    onOpenAppearance: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenLibrarySettings: () -> Unit,
    onOpenPlaybackSettings: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenAbout: () -> Unit,
    contentPadding: PaddingValues
) {
    val colors = AuraTheme.colors
    var search by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }

    val entries = remember(prefs, sleepRemainingSeconds, artworkCacheBytes) {
        listOf(
            SettingsEntry(
                Icons.Rounded.Palette,
                "Appearance",
                "${if (prefs.amoledMode && prefs.appearanceMode != AppearanceMode.LIGHT) "AMOLED Black" else prefs.appearanceMode.displayName}, ${prefs.accentTheme.displayName} Accent",
                onOpenAppearance
            ),
            SettingsEntry(
                Icons.Rounded.VolumeUp,
                "Audio Settings",
                "Equalizer, Bass Boost, Virtualizer, ${"%.2f".format(prefs.playbackSpeed)}×",
                onOpenEqualizer
            ),
            SettingsEntry(
                Icons.Rounded.Folder,
                "Library Settings",
                "Manage Folders, Ignored Folders, Scan, Sort",
                onOpenLibrarySettings
            ),
            SettingsEntry(
                Icons.Rounded.PlayArrow,
                "Playback",
                "Resume session, Shuffle, Repeat, Headphones",
                onOpenPlaybackSettings
            ),
            SettingsEntry(
                Icons.Rounded.Bedtime,
                "Sleep Timer",
                if (sleepRemainingSeconds != null) "Active: ${FormatUtils.formatDuration(sleepRemainingSeconds * 1000L)}" else "Default: ${prefs.defaultSleepMinutes} min",
                onOpenSleepTimer
            ),
            SettingsEntry(
                Icons.Rounded.Notifications,
                "Notifications",
                "Lock-screen & Playback Controls",
                onOpenNotifications
            ),
            SettingsEntry(
                Icons.Rounded.Storage,
                "Storage & Cache",
                "Artwork cache: ${FormatUtils.formatFileSize(artworkCacheBytes)}",
                onOpenStorage
            ),
            SettingsEntry(
                Icons.Rounded.Info,
                "About Aura",
                "v${BuildConfig.VERSION_NAME} • 100% Offline, No Ads",
                onOpenAbout
            )
        )
    }

    val filtered = remember(entries, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) entries else entries.filter {
            it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q)
        }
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
            Text("Settings", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary, modifier = Modifier.weight(1f))
            IconButton(onClick = { showSearch = !showSearch; if (!showSearch) search = "" }) {
                Icon(Icons.Rounded.Search, "Search settings", tint = colors.textPrimary)
            }
        }

        if (showSearch) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search settings...", color = colors.textTertiary) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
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
                top = 6.dp,
                bottom = contentPadding.calculateBottomPadding() + 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.title }) { item ->
                SettingsRowCard(item.icon, item.title, item.subtitle, item.onClick)
            }
        }
    }
}

@Composable
private fun SettingsRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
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
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(colors.accentContainer, RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = colors.accentPrimary, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = colors.textTertiary)
        }
    }
}

@Composable
private fun SettingsSubScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    val colors = AuraTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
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
            Text(title, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            content()
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun AppearanceSettingsScreen(
    prefs: AppPreferences,
    onBack: () -> Unit,
    onSelectAccent: (AccentTheme) -> Unit,
    onSelectMode: (AppearanceMode) -> Unit,
    onToggleAmoled: (Boolean) -> Unit,
    onResetTheme: () -> Unit
) {
    val colors = AuraTheme.colors
    SettingsSubScaffold(title = "Appearance", onBack = onBack) {
        Text("Accent Colour", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Text(
            "Updates every button, slider, progress bar, equalizer, icon, and indicator immediately.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentTheme.entries.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    pair.forEach { theme ->
                        val selected = theme == prefs.accentTheme
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSelectAccent(theme) },
                            shape = RoundedCornerShape(16.dp),
                            color = colors.cardSurface,
                            border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) theme.primary else colors.hairlineBorder)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(theme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(Icons.Rounded.Check, null, tint = theme.onPrimary, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    // Live mini bar preview
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                                        Box(Modifier.width(4.dp).height(10.dp).background(theme.primary.copy(alpha = 0.5f), RoundedCornerShape(2.dp)))
                                        Box(Modifier.width(4.dp).height(18.dp).background(theme.primary, RoundedCornerShape(2.dp)))
                                        Box(Modifier.width(4.dp).height(13.dp).background(theme.bright, RoundedCornerShape(2.dp)))
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(theme.displayName, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                Text(
                                    if (theme == AccentTheme.ORANGE) "Default" else "Saved locally",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) theme.primary else colors.textTertiary
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text("Theme Mode", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            AppearanceMode.entries.forEach { mode ->
                val selected = mode == prefs.appearanceMode
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelectMode(mode) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) colors.accentPrimary else colors.cardSurface,
                    border = BorderStroke(1.dp, if (selected) colors.accentPrimary else colors.hairlineBorder)
                ) {
                    Text(
                        mode.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) colors.onAccent else colors.textPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }

        SettingsSwitchCard(
            title = "AMOLED Black Mode",
            subtitle = "Use true #000000 pitch-black background in dark mode",
            checked = prefs.amoledMode,
            onCheckedChange = onToggleAmoled
        )

        Spacer(modifier = Modifier.height(4.dp))
        OutlinedButton(
            onClick = onResetTheme,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, colors.hairlineBorder)
        ) {
            Icon(Icons.Rounded.Refresh, null, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Reset Theme to Default (AMOLED + Orange)", color = colors.textPrimary)
        }
    }
}

@Composable
fun LibrarySettingsScreen(
    prefs: AppPreferences,
    includedFoldersCount: Int,
    ignoredFoldersCount: Int,
    isScanning: Boolean,
    onBack: () -> Unit,
    onOpenManageFolders: () -> Unit,
    onOpenIgnoredFolders: () -> Unit,
    onRefreshLibrary: () -> Unit,
    onSetAutoScan: (Boolean) -> Unit,
    onSetMinDurationSec: (Int) -> Unit,
    onChangeSort: (SortOrder, Boolean) -> Unit
) {
    val colors = AuraTheme.colors
    var showSortSheet by remember { mutableStateOf(false) }

    SettingsSubScaffold(title = "Library Settings", onBack = onBack) {
        SettingsRowCard(
            Icons.Rounded.Folder,
            "Manage Folders",
            "$includedFoldersCount folders selected • Add, scan, select/deselect",
            onOpenManageFolders
        )
        SettingsRowCard(
            Icons.Rounded.Block,
            "Ignored Folders",
            "$ignoredFoldersCount folders excluded (including subfolders)",
            onOpenIgnoredFolders
        )
        SettingsRowCard(
            Icons.Rounded.Sort,
            "Default Sorting",
            "${prefs.sortOrder.displayName} (${if (prefs.sortAscending) "Ascending" else "Descending"})",
            { showSortSheet = true }
        )
        SettingsSwitchCard(
            title = "Auto-Scan on Startup",
            subtitle = "Refresh included folders quietly when Aura launches",
            checked = prefs.autoScanOnStartup,
            onCheckedChange = onSetAutoScan
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.cardSurface,
            border = BorderStroke(1.dp, colors.hairlineBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Minimum Track Duration: ${if (prefs.minDurationSec == 0) "Off (show all)" else "${prefs.minDurationSec}s"}",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary
                )
                Text(
                    "Set to 0s to display short clips and sound effects as well.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Slider(
                    value = prefs.minDurationSec.toFloat(),
                    onValueChange = { onSetMinDurationSec(it.toInt()) },
                    valueRange = 0f..60f,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.accentPrimary,
                        activeTrackColor = colors.accentPrimary,
                        inactiveTrackColor = colors.elevatedSurface
                    )
                )
            }
        }

        Button(
            onClick = onRefreshLibrary,
            enabled = !isScanning,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary, contentColor = colors.onAccent)
        ) {
            Icon(Icons.Rounded.Refresh, null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (isScanning) "Scanning..." else "Refresh Music Library", fontWeight = FontWeight.SemiBold)
        }
    }

    if (showSortSheet) {
        SortFilterSheet(
            currentOrder = prefs.sortOrder,
            ascending = prefs.sortAscending,
            onSelect = onChangeSort,
            onDismiss = { showSortSheet = false }
        )
    }
}

@Composable
fun PlaybackSettingsScreen(
    prefs: AppPreferences,
    sleepRemainingSeconds: Int?,
    onBack: () -> Unit,
    onToggleShuffleDefault: (Boolean) -> Unit,
    onSelectRepeatDefault: (RepeatModeState) -> Unit,
    onToggleResumeSession: (Boolean) -> Unit,
    onToggleGapless: (Boolean) -> Unit,
    onToggleHeadphonePause: (Boolean) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetDefaultSleepMinutes: (Int) -> Unit,
    onStartSleepTimer: (Int) -> Unit,
    onCancelSleepTimer: () -> Unit
) {
    val colors = AuraTheme.colors
    var showSleepDialog by remember { mutableStateOf(false) }

    SettingsSubScaffold(title = "Playback Settings", onBack = onBack) {
        SettingsSwitchCard(
            title = "Resume Last Session",
            subtitle = "Restore queue and exact position on restart",
            checked = prefs.resumeLastSession,
            onCheckedChange = onToggleResumeSession
        )
        SettingsSwitchCard(
            title = "Pause on Headphone Disconnect",
            subtitle = "Auto-pause when wired or Bluetooth audio disconnects",
            checked = prefs.pauseOnHeadphoneDisconnect,
            onCheckedChange = onToggleHeadphonePause
        )
        SettingsSwitchCard(
            title = "Gapless Playback",
            subtitle = "Smooth transitions across ExoPlayer queue tracks",
            checked = prefs.gaplessEnabled,
            onCheckedChange = onToggleGapless
        )
        SettingsSwitchCard(
            title = "Shuffle Default",
            subtitle = "Start playback sessions with shuffle enabled",
            checked = prefs.shuffleEnabled,
            onCheckedChange = onToggleShuffleDefault
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.cardSurface,
            border = BorderStroke(1.dp, colors.hairlineBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Default Repeat Mode", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RepeatModeState.entries.forEach { mode ->
                        val active = prefs.repeatMode == mode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSelectRepeatDefault(mode) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) colors.accentPrimary else colors.elevatedSurface
                        ) {
                            Text(
                                when (mode) {
                                    RepeatModeState.OFF -> "Off"
                                    RepeatModeState.ALL -> "Repeat All"
                                    RepeatModeState.ONE -> "Repeat One"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) colors.onAccent else colors.textPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.cardSurface,
            border = BorderStroke(1.dp, colors.hairlineBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Playback Speed: ${"%.2f".format(prefs.playbackSpeed)}×", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                Slider(
                    value = prefs.playbackSpeed,
                    onValueChange = { onSetSpeed(((it * 20).toInt() / 20f).coerceIn(0.5f, 2.0f)) },
                    valueRange = 0.5f..2.0f,
                    colors = SliderDefaults.colors(thumbColor = colors.accentPrimary, activeTrackColor = colors.accentPrimary, inactiveTrackColor = colors.elevatedSurface)
                )
            }
        }

        SettingsRowCard(
            Icons.Rounded.Bedtime,
            "Sleep Timer",
            if (sleepRemainingSeconds != null) "Active: ${FormatUtils.formatDuration(sleepRemainingSeconds * 1000L)}" else "Default duration: ${prefs.defaultSleepMinutes} min",
            { showSleepDialog = true }
        )
    }

    if (showSleepDialog) {
        SleepTimerDialog(
            remainingSeconds = sleepRemainingSeconds,
            defaultMinutes = prefs.defaultSleepMinutes,
            onStart = { mins -> onSetDefaultSleepMinutes(mins); onStartSleepTimer(mins) },
            onCancel = onCancelSleepTimer,
            onDismiss = { showSleepDialog = false }
        )
    }
}

@Composable
fun NotificationsSettingsScreen(
    prefs: AppPreferences,
    onBack: () -> Unit,
    onToggleCompact: (Boolean) -> Unit,
    onToggleLockArt: (Boolean) -> Unit
) {
    val colors = AuraTheme.colors
    val context = LocalContext.current
    var hasNotifPerm by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasNotifPerm = granted
    }

    SettingsSubScaffold(title = "Notifications & Lock Screen", onBack = onBack) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.cardSurface,
            border = BorderStroke(1.dp, colors.hairlineBorder)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Notifications, null, tint = if (hasNotifPerm) colors.accentPrimary else colors.danger)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Notification Permission", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                    Text(
                        if (hasNotifPerm) "Granted — lock-screen & notification controls active." else "Required on Android 13+ for playback notifications.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Button(
                        onClick = { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary, contentColor = colors.onAccent)
                    ) { Text("Grant") }
                }
            }
        }
        SettingsSwitchCard(
            title = "Show Album Artwork on Lock Screen",
            subtitle = "Attach cached local embedded art to Media3 session metadata",
            checked = prefs.showArtworkOnLockScreen,
            onCheckedChange = onToggleLockArt
        )
        SettingsSwitchCard(
            title = "Compact Notification Actions",
            subtitle = "Prefer concise media notification controls",
            checked = prefs.compactNotification,
            onCheckedChange = onToggleCompact
        )
    }
}

@Composable
fun StorageSettingsScreen(
    trackCount: Int,
    albumCount: Int,
    artistCount: Int,
    folderCount: Int,
    totalLibraryBytes: Long,
    artworkCacheBytes: Long,
    appDbBytes: Long,
    onBack: () -> Unit,
    onClearArtworkCache: () -> Unit
) {
    val colors = AuraTheme.colors
    SettingsSubScaffold(title = "Storage & Cache", onBack = onBack) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.cardSurface,
            border = BorderStroke(1.dp, colors.hairlineBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Local Library Summary", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                StorageStatRow("Songs", "$trackCount")
                StorageStatRow("Albums", "$albumCount")
                StorageStatRow("Artists", "$artistCount")
                StorageStatRow("Included Folders", "$folderCount")
                StorageStatRow("Total Audio Size", FormatUtils.formatFileSize(totalLibraryBytes))
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.cardSurface,
            border = BorderStroke(1.dp, colors.hairlineBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Application Storage", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                StorageStatRow("Local Database", FormatUtils.formatFileSize(appDbBytes))
                StorageStatRow("Artwork Cache", FormatUtils.formatFileSize(artworkCacheBytes))
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onClearArtworkCache,
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.accentPrimary)
                ) {
                    Icon(Icons.Rounded.DeleteSweep, null, tint = colors.accentPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Clear Artwork Cache", color = colors.accentPrimary)
                }
            }
        }
    }
}

@Composable
private fun StorageStatRow(label: String, value: String) {
    val colors = AuraTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
    }
}

@Composable
fun AboutSettingsScreen(onBack: () -> Unit) {
    val colors = AuraTheme.colors
    SettingsSubScaffold(title = "About Aura", onBack = onBack) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.cardSurface,
            border = BorderStroke(1.dp, colors.hairlineBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Aura Music Player", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                Text("Version ${BuildConfig.VERSION_NAME} (Offline Edition)", style = MaterialTheme.typography.bodyMedium, color = colors.accentPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Play • Organize • Enjoy. Crafted for fast, distraction-free local music playback with zero tracking.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.cardSurface,
            border = BorderStroke(1.dp, colors.accentPrimary.copy(alpha = 0.4f))
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.VerifiedUser, null, tint = colors.accentPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("100% Offline Privacy", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                }
                Text(
                    "• No INTERNET permission in the app manifest.\n• Zero analytics, ads, trackers, or cloud accounts.\n• Playlists, lyrics, preferences, and playback history stay strictly on your device.\n• Original audio files are never moved, altered, or deleted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.cardSurface,
            border = BorderStroke(1.dp, colors.hairlineBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Audio Formats & Playback Engine", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Text(
                    "Native AndroidX Media3 (ExoPlayer) supports MP3, FLAC, WAV, AAC, M4A, OGG, Opus, and AMR. Custom local PCM AIFF extractor included. MIDI uses local Android MediaPlayer synth when available. WMA playback depends on device vendor codec availability and fails gracefully when absent.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.cardSurface,
            border = BorderStroke(1.dp, colors.hairlineBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Open-Source Acknowledgements", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Text(
                    "• AndroidX Core, Lifecycle, Activity & Navigation (Apache 2.0)\n• Jetpack Compose & Material 3 (Apache 2.0)\n• AndroidX Media3 ExoPlayer & Session (Apache 2.0)\n• AndroidX Room & DataStore (Apache 2.0)\n• Kotlin Coroutines (Apache 2.0)",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun SettingsSwitchCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = AuraTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.hairlineBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.onAccent,
                    checkedTrackColor = colors.accentPrimary,
                    uncheckedThumbColor = colors.textSecondary,
                    uncheckedTrackColor = colors.elevatedSurface
                )
            )
        }
    }
}
