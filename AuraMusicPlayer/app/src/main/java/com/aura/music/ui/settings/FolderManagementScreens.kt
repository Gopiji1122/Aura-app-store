package com.aura.music.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aura.music.core.database.FolderRuleEntity
import com.aura.music.core.media.FolderRuleEngine
import com.aura.music.core.model.FolderStatus
import com.aura.music.core.theme.AuraTheme

/**
 * Matches the reference image "Folders" screen:
 * - Select/Deselect individual folders, Select All / Deselect All
 * - Add new folders via Android SAF (persisted URI permissions)
 * - Scan individual folder or Scan Selected
 * - Exclude folder to Ignored Folders (never auto-excludes anything!)
 */
@Composable
fun ManageFoldersScreen(
    folderRules: List<FolderRuleEntity>,
    onBack: () -> Unit,
    onToggleFolderStatus: (String, FolderStatus) -> Unit,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onScanSelected: () -> Unit,
    onScanSingleFolder: (String) -> Unit,
    onAddCustomFolderUri: (Uri) -> Unit,
    onOpenIgnoredFolders: () -> Unit
) {
    val colors = AuraTheme.colors
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onAddCustomFolderUri(uri)
        }
    }

    val visibleFolders = remember(folderRules, query) {
        val q = query.trim().lowercase()
        val nonIgnored = folderRules.filter { it.status != FolderStatus.IGNORED }
        if (q.isEmpty()) nonIgnored
        else nonIgnored.filter { it.displayName.lowercase().contains(q) || it.folderPath.lowercase().contains(q) }
    }
    val ignoredCount = remember(folderRules) { folderRules.count { it.status == FolderStatus.IGNORED } }
    val allSelected = visibleFolders.isNotEmpty() && visibleFolders.all { it.status == FolderStatus.INCLUDED }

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
            Text("Manage Folders", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary, modifier = Modifier.weight(1f))
            IconButton(onClick = { showSearch = !showSearch; if (!showSearch) query = "" }) {
                Icon(Icons.Rounded.Search, "Search folders", tint = colors.textPrimary)
            }
            IconButton(onClick = { folderPicker.launch(null) }) {
                Icon(Icons.Rounded.Add, "Add folder", tint = colors.accentPrimary)
            }
        }

        if (showSearch) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Filter folders...", color = colors.textTertiary) },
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

        // Shortcut banner to Ignored Folders
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clickable(onClick = onOpenIgnoredFolders),
            shape = RoundedCornerShape(14.dp),
            color = colors.cardSurface,
            border = BorderStroke(1.dp, colors.hairlineBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Block, null, tint = colors.danger, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    "Ignored Folders ($ignoredCount)",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text("Manage", style = MaterialTheme.typography.labelMedium, color = colors.accentPrimary)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (visibleFolders.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp, horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.Folder, null, tint = colors.accentPrimary.copy(alpha = 0.7f), modifier = Modifier.size(48.dp))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("No folders discovered yet", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Tap + to add a custom folder or tap Scan Selected to index device audio.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
            } else {
                items(visibleFolders, key = { it.folderPath }) { folder ->
                    var menuOpen by remember { mutableStateOf(false) }
                    val isChecked = folder.status == FolderStatus.INCLUDED
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.cardSurface,
                        border = BorderStroke(1.dp, if (isChecked) colors.accentPrimary.copy(alpha = 0.35f) else colors.hairlineBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onToggleFolderStatus(
                                        folder.folderPath,
                                        if (isChecked) FolderStatus.UNSELECTED else FolderStatus.INCLUDED
                                    )
                                }
                                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .background(colors.accentContainer, RoundedCornerShape(11.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Folder, null, tint = colors.accentPrimary, modifier = Modifier.size(22.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(folder.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1)
                                Text(
                                    "${folder.cachedTrackCount} Songs  •  ${folder.folderPath}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    onToggleFolderStatus(
                                        folder.folderPath,
                                        if (checked) FolderStatus.INCLUDED else FolderStatus.UNSELECTED
                                    )
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = colors.accentPrimary,
                                    checkmarkColor = colors.onAccent,
                                    uncheckedColor = colors.textSecondary
                                )
                            )
                            Box {
                                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.MoreVert, "Folder options", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = colors.elevatedSurface) {
                                    DropdownMenuItem(
                                        text = { Text("Scan this folder", color = colors.textPrimary) },
                                        leadingIcon = { Icon(Icons.Rounded.Refresh, null, tint = colors.accentPrimary) },
                                        onClick = { menuOpen = false; onScanSingleFolder(folder.folderPath) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Exclude (Ignore Folder)", color = colors.danger) },
                                        leadingIcon = { Icon(Icons.Rounded.Block, null, tint = colors.danger) },
                                        onClick = { menuOpen = false; onToggleFolderStatus(folder.folderPath, FolderStatus.IGNORED) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom bar matching reference: Select All / Deselect All + Scan Selected
        Surface(
            color = colors.navBarSurface,
            border = BorderStroke(0.5.dp, colors.hairlineBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = if (allSelected) onDeselectAll else onSelectAll,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.hairlineBorder)
                ) {
                    Text(if (allSelected) "Deselect All" else "Select All", color = colors.textPrimary)
                }
                Button(
                    onClick = onScanSelected,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary, contentColor = colors.onAccent)
                ) {
                    Text("Scan Selected", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/**
 * Matches the reference image "Ignore Folders" screen:
 * - Clearly informs users that excluded folders & subfolders are not scanned or searchable.
 * - Restores excluded folders safely without deleting or modifying original audio files.
 * - Never auto-populates exclusions without user permission.
 */
@Composable
fun IgnoredFoldersScreen(
    folderRules: List<FolderRuleEntity>,
    onBack: () -> Unit,
    onRestoreFolder: (String) -> Unit,
    onIgnoreFolderPath: (String) -> Unit,
    onAddCustomFolderToIgnore: (Uri) -> Unit
) {
    val colors = AuraTheme.colors
    val context = LocalContext.current
    var showPickIncluded by remember { mutableStateOf(false) }

    val ignored = remember(folderRules) { folderRules.filter { it.status == FolderStatus.IGNORED } }
    val candidatesToExclude = remember(folderRules) { folderRules.filter { it.status != FolderStatus.IGNORED } }

    val treePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            onAddCustomFolderToIgnore(uri)
        }
    }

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
            Text("Ignored Folders", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary, modifier = Modifier.weight(1f))
            IconButton(onClick = { treePicker.launch(null) }) {
                Icon(Icons.Rounded.Add, "Exclude custom folder", tint = colors.accentPrimary)
            }
        }

        Text(
            text = "These folders (and any nested subfolders) will not be scanned for audio files or appear in library search. Playlists keep their entries safely.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (ignored.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.cardSurface,
                        border = BorderStroke(1.dp, colors.hairlineBorder)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text("No folders ignored", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Aura never excludes folders automatically. You can manually ignore folders such as ${FolderRuleEngine.exampleFolderNames.joinToString(", ")} whenever you choose.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            } else {
                items(ignored, key = { it.folderPath }) { folder ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.cardSurface,
                        border = BorderStroke(1.dp, colors.hairlineBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Block, null, tint = colors.danger, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(folder.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                Text(
                                    folder.folderPath,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onRestoreFolder(folder.folderPath) }) {
                                Icon(Icons.Rounded.DeleteOutline, "Restore folder", tint = colors.danger)
                            }
                        }
                    }
                }
            }

            if (showPickIncluded && candidatesToExclude.isNotEmpty()) {
                item {
                    Text(
                        "Tap a discovered folder to exclude it:",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.accentPrimary,
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }
                items(candidatesToExclude, key = { "cand_${it.folderPath}" }) { folder ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onIgnoreFolderPath(folder.folderPath)
                                showPickIncluded = false
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = colors.elevatedSurface
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Folder, null, tint = colors.accentPrimary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(folder.displayName, color = colors.textPrimary, style = MaterialTheme.typography.bodyMedium)
                                Text("${folder.cachedTrackCount} Songs • ${folder.folderPath}", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (candidatesToExclude.isNotEmpty()) {
                OutlinedButton(
                    onClick = { showPickIncluded = !showPickIncluded },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.accentPrimary)
                ) {
                    Text(if (showPickIncluded) "Hide Discovered Folders" else "Exclude Existing Folder", color = colors.accentPrimary)
                }
            }
            Button(
                onClick = { treePicker.launch(null) },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.cardSurface, contentColor = colors.textPrimary),
                border = BorderStroke(1.dp, colors.hairlineBorder)
            ) {
                Text("Add Folder")
            }
        }
    }
}
