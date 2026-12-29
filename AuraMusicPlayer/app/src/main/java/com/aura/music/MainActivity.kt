package com.aura.music

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.aura.music.core.database.AuraDatabase
import com.aura.music.core.database.ImportedLyricsEntity
import com.aura.music.core.database.PlaylistEntity
import com.aura.music.core.database.TrackEntity
import com.aura.music.core.datastore.AppPreferences
import com.aura.music.core.media.AuraPlaybackService
import com.aura.music.core.media.FolderRuleEngine
import com.aura.music.core.media.LyricsParser
import com.aura.music.core.model.FolderStatus
import com.aura.music.core.model.FormatUtils
import com.aura.music.core.theme.AuraMusicTheme
import com.aura.music.core.theme.AuraTheme
import com.aura.music.ui.components.AddToPlaylistSheet
import com.aura.music.ui.components.AuraBottomNavBar
import com.aura.music.ui.components.AuraMiniPlayer
import com.aura.music.ui.components.SleepTimerDialog
import com.aura.music.ui.components.TrackInfoDialog
import com.aura.music.ui.components.TrackOptionsSheet
import com.aura.music.ui.equalizer.EqualizerScreen
import com.aura.music.ui.home.HomeScreen
import com.aura.music.ui.library.CollectionDetailScreen
import com.aura.music.ui.library.LibraryScreen
import com.aura.music.ui.navigation.AuraRoutes
import com.aura.music.ui.player.NowPlayingScreen
import com.aura.music.ui.playlists.PlaylistDetailScreen
import com.aura.music.ui.playlists.PlaylistsScreen
import com.aura.music.ui.search.SearchScreen
import com.aura.music.ui.settings.AboutSettingsScreen
import com.aura.music.ui.settings.AppearanceSettingsScreen
import com.aura.music.ui.settings.IgnoredFoldersScreen
import com.aura.music.ui.settings.LibrarySettingsScreen
import com.aura.music.ui.settings.ManageFoldersScreen
import com.aura.music.ui.settings.NotificationsSettingsScreen
import com.aura.music.ui.settings.PlaybackSettingsScreen
import com.aura.music.ui.settings.SettingsScreen
import com.aura.music.ui.settings.StorageSettingsScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private var openPlayerOnStart by mutableStateOf(false)
    private var incomingAudioUri by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)

        val container = (application as AuraApplication).container
        setContent {
            val prefs by container.preferencesRepository.preferencesFlow.collectAsState(initial = AppPreferences())
            AuraMusicTheme(
                accentTheme = prefs.accentTheme,
                appearanceMode = prefs.appearanceMode,
                amoledMode = prefs.amoledMode
            ) {
                AuraAppRoot(
                    openPlayerTrigger = openPlayerOnStart,
                    onConsumeOpenPlayer = { openPlayerOnStart = false },
                    incomingAudioUri = incomingAudioUri,
                    onConsumeIncomingUri = { incomingAudioUri = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(AuraPlaybackService.EXTRA_OPEN_PLAYER, false)) {
            openPlayerOnStart = true
        }
        if (intent.action == Intent.ACTION_VIEW && intent.data != null) {
            incomingAudioUri = intent.data
            openPlayerOnStart = true
        }
    }
}

@Composable
private fun AuraAppRoot(
    openPlayerTrigger: Boolean,
    onConsumeOpenPlayer: () -> Unit,
    incomingAudioUri: Uri?,
    onConsumeIncomingUri: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as AuraApplication
    val container = app.container
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val prefs by container.preferencesRepository.preferencesFlow.collectAsState(initial = AppPreferences())
    val playbackState by container.playbackController.state.collectAsState()
    val sleepRemaining by container.playbackController.sleepRemainingSeconds.collectAsState()
    val eqCapabilities by container.playbackController.eqCapabilities.collectAsState()
    val scanProgress by container.libraryScanner.progress.collectAsState()

    val visibleTracks by container.database.trackDao().observeVisibleTracks().collectAsState(initial = emptyList())
    val favorites by container.database.trackDao().observeFavorites().collectAsState(initial = emptyList())
    val recentlyPlayed by container.database.trackDao().observeRecentlyPlayed().collectAsState(initial = emptyList())
    val recentlyAdded by container.database.trackDao().observeRecentlyAdded().collectAsState(initial = emptyList())
    val mostPlayed by container.database.trackDao().observeMostPlayed().collectAsState(initial = emptyList())
    val totalSizeBytes by container.database.trackDao().observeVisibleTotalSize().collectAsState(initial = 0L)
    val folderRules by container.database.folderRuleDao().observeAllRules().collectAsState(initial = emptyList())
    val playlists by container.database.playlistDao().observePlaylistsWithCounts().collectAsState(initial = emptyList())

    var artworkCacheBytes by remember { mutableLongStateOf(0L) }
    var dbSizeBytes by remember { mutableLongStateOf(0L) }

    val audioPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[audioPermission] == true
        hasAudioPermission = granted
        if (granted) {
            scope.launch {
                val count = container.libraryScanner.scanLibrary(minDurationSec = prefs.minDurationSec)
                snackbarHostState.showSnackbar("Indexed $count offline tracks")
            }
        }
    }

    fun requestRequiredPermissions() {
        val perms = buildList {
            add(audioPermission)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    fun triggerScan(targetFolder: String? = null) {
        scope.launch {
            val count = container.libraryScanner.scanLibrary(
                minDurationSec = prefs.minDurationSec,
                targetFolderOnly = targetFolder
            )
            artworkCacheBytes = container.artworkLoader.getCacheSizeBytes()
            snackbarHostState.showSnackbar("Library updated • $count tracks available")
        }
    }

    // Initial startup scan & storage size check
    LaunchedEffect(hasAudioPermission) {
        artworkCacheBytes = container.artworkLoader.getCacheSizeBytes()
        dbSizeBytes = withContext(Dispatchers.IO) {
            context.getDatabasePath(AuraDatabase.DB_NAME).takeIf { it.exists() }?.length() ?: 0L
        }
        if (hasAudioPermission && prefs.autoScanOnStartup) {
            container.libraryScanner.scanLibrary(minDurationSec = prefs.minDurationSec)
        }
    }

    LaunchedEffect(Unit) {
        container.playbackController.playbackErrors.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(incomingAudioUri) {
        incomingAudioUri?.let { uri ->
            container.playbackController.playExternalUri(uri)
            onConsumeIncomingUri()
        }
    }

    LaunchedEffect(openPlayerTrigger) {
        if (openPlayerTrigger) {
            navController.navigate(AuraRoutes.NOW_PLAYING) { launchSingleTop = true }
            onConsumeOpenPlayer()
        }
    }

    // Shared modal state across screens
    var optionsTrack by remember { mutableStateOf<TrackEntity?>(null) }
    var infoTrack by remember { mutableStateOf<TrackEntity?>(null) }
    var addToPlaylistTracks by remember { mutableStateOf<List<TrackEntity>?>(null) }
    var showGlobalSleepDialog by remember { mutableStateOf(false) }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomChrome = currentRoute != null &&
        currentRoute != AuraRoutes.NOW_PLAYING &&
        currentRoute != AuraRoutes.EQUALIZER &&
        currentRoute?.startsWith("settings/") != true

    val colors = AuraTheme.colors

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground),
        containerColor = colors.screenBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomChrome) {
                Column {
                    val activeTrack = playbackState.currentTrack
                    if (activeTrack != null) {
                        AuraMiniPlayer(
                            track = activeTrack,
                            artworkLoader = container.artworkLoader,
                            isPlaying = playbackState.isPlaying,
                            positionMs = playbackState.positionMs,
                            durationMs = playbackState.durationMs,
                            onOpenNowPlaying = {
                                navController.navigate(AuraRoutes.NOW_PLAYING) { launchSingleTop = true }
                            },
                            onTogglePlayPause = container.playbackController::togglePlayPause,
                            onSkipNext = container.playbackController::skipNext,
                            onSkipPrevious = container.playbackController::skipPrevious
                        )
                    }
                    AuraBottomNavBar(
                        currentRoute = currentRoute,
                        onSelectRoute = { target ->
                            navController.navigate(target) {
                                popUpTo(AuraRoutes.HOME) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        val safeContentPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding())

        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = AuraRoutes.HOME
            ) {
                composable(AuraRoutes.HOME) {
                    val lastTrack = playbackState.currentTrack ?: visibleTracks.firstOrNull { it.id == prefs.lastTrackId }
                    HomeScreen(
                        allTracks = visibleTracks,
                        recentlyPlayed = recentlyPlayed,
                        recentlyAdded = recentlyAdded,
                        mostPlayed = mostPlayed,
                        favorites = favorites,
                        playlists = playlists,
                        lastTrack = lastTrack,
                        scanProgress = scanProgress,
                        hasStoragePermission = hasAudioPermission,
                        artworkLoader = container.artworkLoader,
                        onRequestPermission = { requestRequiredPermissions() },
                        onScanLibrary = { triggerScan() },
                        onOpenSearch = { navController.navigate(AuraRoutes.SEARCH) },
                        onOpenSettings = { navController.navigate(AuraRoutes.SETTINGS) },
                        onPlayTracks = { list, idx ->
                            container.playbackController.playTracks(list, idx)
                        },
                        onOpenCollection = { type -> navController.navigate(AuraRoutes.smartCollection(type)) },
                        onOpenLibraryTab = { tab ->
                            navController.navigate(AuraRoutes.libraryTab(tab)) {
                                popUpTo(AuraRoutes.HOME) { saveState = true }
                                launchSingleTop = true
                            }
                        },
                        onOpenAlbum = { album -> navController.navigate(AuraRoutes.albumDetail(album)) },
                        onOpenPlaylist = { id -> navController.navigate(AuraRoutes.playlistDetail(id)) },
                        onOpenPlaylistsTab = {
                            navController.navigate(AuraRoutes.PLAYLISTS) {
                                popUpTo(AuraRoutes.HOME) { saveState = true }
                                launchSingleTop = true
                            }
                        },
                        contentPadding = safeContentPadding
                    )
                }

                composable(
                    route = AuraRoutes.LIBRARY_TAB,
                    arguments = listOf(navArgument("tab") { type = NavType.IntType; defaultValue = 0 })
                ) { entry ->
                    val tab = entry.arguments?.getInt("tab") ?: 0
                    LibraryScreen(
                        initialTab = tab,
                        tracks = visibleTracks,
                        currentTrackId = playbackState.currentTrack?.id,
                        isPlaying = playbackState.isPlaying,
                        sortOrder = prefs.sortOrder,
                        sortAscending = prefs.sortAscending,
                        artworkLoader = container.artworkLoader,
                        onChangeSort = { order, asc ->
                            scope.launch { container.preferencesRepository.setSort(order, asc) }
                        },
                        onRescan = { triggerScan() },
                        onOpenSearch = { navController.navigate(AuraRoutes.SEARCH) },
                        onOpenManageFolders = { navController.navigate(AuraRoutes.SETTINGS_MANAGE_FOLDERS) },
                        onPlayTracks = container.playbackController::playTracks,
                        onTrackMoreClick = { optionsTrack = it },
                        onOpenAlbum = { navController.navigate(AuraRoutes.albumDetail(it)) },
                        onOpenArtist = { navController.navigate(AuraRoutes.artistDetail(it)) },
                        onOpenGenre = { navController.navigate(AuraRoutes.genreDetail(it)) },
                        onOpenFolder = { navController.navigate(AuraRoutes.folderDetail(it)) },
                        onBulkAddToPlaylist = { addToPlaylistTracks = it },
                        onBulkAddToQueue = { list ->
                            container.playbackController.addToQueue(list)
                            scope.launch { snackbarHostState.showSnackbar("Added ${list.size} songs to queue") }
                        },
                        onBulkFavorite = { list ->
                            scope.launch {
                                container.database.trackDao().setFavoriteBulk(list.map { it.id }, true)
                                snackbarHostState.showSnackbar("Added ${list.size} songs to Favourites")
                            }
                        },
                        contentPadding = safeContentPadding
                    )
                }

                composable(AuraRoutes.LIBRARY) {
                    LibraryScreen(
                        initialTab = 0,
                        tracks = visibleTracks,
                        currentTrackId = playbackState.currentTrack?.id,
                        isPlaying = playbackState.isPlaying,
                        sortOrder = prefs.sortOrder,
                        sortAscending = prefs.sortAscending,
                        artworkLoader = container.artworkLoader,
                        onChangeSort = { order, asc ->
                            scope.launch { container.preferencesRepository.setSort(order, asc) }
                        },
                        onRescan = { triggerScan() },
                        onOpenSearch = { navController.navigate(AuraRoutes.SEARCH) },
                        onOpenManageFolders = { navController.navigate(AuraRoutes.SETTINGS_MANAGE_FOLDERS) },
                        onPlayTracks = container.playbackController::playTracks,
                        onTrackMoreClick = { optionsTrack = it },
                        onOpenAlbum = { navController.navigate(AuraRoutes.albumDetail(it)) },
                        onOpenArtist = { navController.navigate(AuraRoutes.artistDetail(it)) },
                        onOpenGenre = { navController.navigate(AuraRoutes.genreDetail(it)) },
                        onOpenFolder = { navController.navigate(AuraRoutes.folderDetail(it)) },
                        onBulkAddToPlaylist = { addToPlaylistTracks = it },
                        onBulkAddToQueue = { list ->
                            container.playbackController.addToQueue(list)
                            scope.launch { snackbarHostState.showSnackbar("Added ${list.size} songs to queue") }
                        },
                        onBulkFavorite = { list ->
                            scope.launch {
                                container.database.trackDao().setFavoriteBulk(list.map { it.id }, true)
                                snackbarHostState.showSnackbar("Added ${list.size} songs to Favourites")
                            }
                        },
                        contentPadding = safeContentPadding
                    )
                }

                composable(AuraRoutes.SEARCH) {
                    SearchScreen(
                        visibleTracks = visibleTracks,
                        currentTrackId = playbackState.currentTrack?.id,
                        isPlaying = playbackState.isPlaying,
                        artworkLoader = container.artworkLoader,
                        onBack = { navController.popBackStack() },
                        onPlayTracks = container.playbackController::playTracks,
                        onTrackMoreClick = { optionsTrack = it },
                        onOpenAlbum = { navController.navigate(AuraRoutes.albumDetail(it)) },
                        onOpenArtist = { navController.navigate(AuraRoutes.artistDetail(it)) },
                        onOpenFolder = { navController.navigate(AuraRoutes.folderDetail(it)) },
                        onOpenGenre = { navController.navigate(AuraRoutes.genreDetail(it)) },
                        contentPadding = safeContentPadding
                    )
                }

                composable(AuraRoutes.ALBUM_DETAIL) { entry ->
                    val album = Uri.decode(entry.arguments?.getString("album").orEmpty())
                    val tracks by container.database.trackDao().observeTracksByAlbum(album).collectAsState(initial = emptyList())
                    CollectionDetailScreen(
                        title = album,
                        subtitle = tracks.firstOrNull()?.artist ?: "Album",
                        tracks = tracks,
                        currentTrackId = playbackState.currentTrack?.id,
                        isPlaying = playbackState.isPlaying,
                        artworkLoader = container.artworkLoader,
                        onBack = { navController.popBackStack() },
                        onPlayTracks = container.playbackController::playTracks,
                        onShufflePlay = { list -> container.playbackController.playTracks(list.shuffled(), 0) },
                        onAddAllToPlaylist = { addToPlaylistTracks = it },
                        onTrackMoreClick = { optionsTrack = it },
                        contentPadding = safeContentPadding
                    )
                }

                composable(AuraRoutes.ARTIST_DETAIL) { entry ->
                    val artist = Uri.decode(entry.arguments?.getString("artist").orEmpty())
                    val tracks by container.database.trackDao().observeTracksByArtist(artist).collectAsState(initial = emptyList())
                    CollectionDetailScreen(
                        title = artist,
                        subtitle = "${tracks.map { it.album }.distinct().size} Albums",
                        tracks = tracks,
                        currentTrackId = playbackState.currentTrack?.id,
                        isPlaying = playbackState.isPlaying,
                        artworkLoader = container.artworkLoader,
                        onBack = { navController.popBackStack() },
                        onPlayTracks = container.playbackController::playTracks,
                        onShufflePlay = { list -> container.playbackController.playTracks(list.shuffled(), 0) },
                        onAddAllToPlaylist = { addToPlaylistTracks = it },
                        onTrackMoreClick = { optionsTrack = it },
                        contentPadding = safeContentPadding
                    )
                }

                composable(AuraRoutes.GENRE_DETAIL) { entry ->
                    val genre = Uri.decode(entry.arguments?.getString("genre").orEmpty())
                    val tracks by container.database.trackDao().observeTracksByGenre(genre).collectAsState(initial = emptyList())
                    CollectionDetailScreen(
                        title = genre,
                        subtitle = "Genre",
                        tracks = tracks,
                        currentTrackId = playbackState.currentTrack?.id,
                        isPlaying = playbackState.isPlaying,
                        artworkLoader = container.artworkLoader,
                        onBack = { navController.popBackStack() },
                        onPlayTracks = container.playbackController::playTracks,
                        onShufflePlay = { list -> container.playbackController.playTracks(list.shuffled(), 0) },
                        onAddAllToPlaylist = { addToPlaylistTracks = it },
                        onTrackMoreClick = { optionsTrack = it },
                        contentPadding = safeContentPadding
                    )
                }

                composable(AuraRoutes.FOLDER_DETAIL) { entry ->
                    val path = FolderRuleEngine.normalizePath(Uri.decode(entry.arguments?.getString("path").orEmpty()))
                    val directTracks by container.database.trackDao().observeTracksInFolder(path).collectAsState(initial = emptyList())
                    val childSubfolders = remember(visibleTracks, path) {
                        visibleTracks
                            .map { FolderRuleEngine.normalizePath(it.folderPath) }
                            .filter { it != path && FolderRuleEngine.isSameOrSubfolder(it, path) }
                            .groupingBy { it }
                            .eachCount()
                            .entries
                            .map { it.key to it.value }
                            .sortedBy { it.first.lowercase() }
                    }
                    CollectionDetailScreen(
                        title = FolderRuleEngine.displayNameForPath(path),
                        subtitle = path,
                        tracks = directTracks,
                        subfolders = childSubfolders,
                        currentTrackId = playbackState.currentTrack?.id,
                        isPlaying = playbackState.isPlaying,
                        artworkLoader = container.artworkLoader,
                        onBack = { navController.popBackStack() },
                        onPlayTracks = container.playbackController::playTracks,
                        onShufflePlay = { list -> container.playbackController.playTracks(list.shuffled(), 0) },
                        onAddAllToPlaylist = { addToPlaylistTracks = it },
                        onOpenSubfolder = { sub -> navController.navigate(AuraRoutes.folderDetail(sub)) },
                        onTrackMoreClick = { optionsTrack = it },
                        contentPadding = safeContentPadding
                    )
                }

                composable(AuraRoutes.SMART_COLLECTION) { entry ->
                    val type = entry.arguments?.getString("type").orEmpty()
                    val (title, subtitle, list) = when (type) {
                        "favorites" -> Triple("Favourite Songs", "Saved locally", favorites)
                        "most_played" -> Triple("Most Played", "Your top local tracks", mostPlayed)
                        "recent" -> Triple("Recently Played", "History on this device", recentlyPlayed)
                        else -> Triple("Recently Added", "Newest local audio", recentlyAdded)
                    }
                    CollectionDetailScreen(
                        title = title,
                        subtitle = subtitle,
                        tracks = list,
                        currentTrackId = playbackState.currentTrack?.id,
                        isPlaying = playbackState.isPlaying,
                        artworkLoader = container.artworkLoader,
                        onBack = { navController.popBackStack() },
                        onPlayTracks = container.playbackController::playTracks,
                        onShufflePlay = { tracks -> container.playbackController.playTracks(tracks.shuffled(), 0) },
                        onAddAllToPlaylist = { addToPlaylistTracks = it },
                        onTrackMoreClick = { optionsTrack = it },
                        contentPadding = safeContentPadding
                    )
                }

                composable(AuraRoutes.NOW_PLAYING) {
                    NowPlayingScreen(
                        state = playbackState,
                        artworkLoader = container.artworkLoader,
                        sleepRemainingSeconds = sleepRemaining,
                        defaultSleepMinutes = prefs.defaultSleepMinutes,
                        onLoadLyrics = { track ->
                            withContext(Dispatchers.IO) {
                                val imported = container.database.lyricsDao().getImportedLyrics(track.id)
                                if (imported != null) {
                                    LyricsParser.parse(imported.rawContent, imported.sourceLabel)
                                } else {
                                    container.metadataExtractor.extractEmbeddedLyrics(Uri.parse(track.contentUri), track.fileName)
                                }
                            }
                        },
                        onImportLyrics = { track, content, label ->
                            val parsed = LyricsParser.parse(content, label)
                            scope.launch {
                                container.database.lyricsDao().saveImportedLyrics(
                                    ImportedLyricsEntity(
                                        trackId = track.id,
                                        rawContent = content,
                                        isSynced = parsed?.isSynced ?: false,
                                        sourceLabel = label
                                    )
                                )
                                snackbarHostState.showSnackbar("Imported lyrics for ${track.title}")
                            }
                        },
                        onBack = { navController.popBackStack() },
                        onTogglePlayPause = container.playbackController::togglePlayPause,
                        onSkipNext = container.playbackController::skipNext,
                        onSkipPrevious = container.playbackController::skipPrevious,
                        onSeekTo = container.playbackController::seekTo,
                        onToggleShuffle = container.playbackController::toggleShuffle,
                        onCycleRepeat = container.playbackController::cycleRepeatMode,
                        onToggleFavorite = container.playbackController::toggleFavorite,
                        onAddToPlaylist = { addToPlaylistTracks = listOf(it) },
                        onOpenEqualizer = { navController.navigate(AuraRoutes.EQUALIZER) },
                        onSetSpeed = container.playbackController::setPlaybackSpeed,
                        onStartSleepTimer = container.playbackController::startSleepTimer,
                        onCancelSleepTimer = container.playbackController::cancelSleepTimer,
                        onJumpQueueIndex = container.playbackController::jumpToQueueIndex,
                        onMoveQueueItem = container.playbackController::moveQueueItem,
                        onRemoveQueueItem = container.playbackController::removeFromQueue,
                        onSaveQueueAsPlaylist = { name ->
                            scope.launch {
                                val plId = container.database.playlistDao().insertPlaylist(PlaylistEntity(name = name))
                                container.database.playlistDao().addTracksToPlaylist(plId, playbackState.queue.map { it.id })
                                snackbarHostState.showSnackbar("Saved queue as \"$name\"")
                            }
                        }
                    )
                }

                composable(AuraRoutes.EQUALIZER) {
                    EqualizerScreen(
                        state = prefs.equalizer,
                        capabilities = eqCapabilities,
                        onBack = { navController.popBackStack() },
                        onUpdateState = container.playbackController::applyEqualizerState,
                        onSelectPreset = { preset -> container.playbackController.selectPreset(prefs.equalizer, preset) },
                        onReset = container.playbackController::resetEqualizer
                    )
                }

                composable(AuraRoutes.PLAYLISTS) {
                    PlaylistsScreen(
                        playlists = playlists,
                        favoritesCount = favorites.size,
                        recentCount = recentlyPlayed.size,
                        mostPlayedCount = mostPlayed.size,
                        onOpenSearch = { navController.navigate(AuraRoutes.SEARCH) },
                        onOpenSmartCollection = { type -> navController.navigate(AuraRoutes.smartCollection(type)) },
                        onOpenPlaylist = { id -> navController.navigate(AuraRoutes.playlistDetail(id)) },
                        onCreatePlaylist = { name, iconKey, colorHex ->
                            scope.launch {
                                container.database.playlistDao().insertPlaylist(
                                    PlaylistEntity(name = name, iconKey = iconKey, colorHex = colorHex)
                                )
                            }
                        },
                        onRenamePlaylist = { id, name ->
                            scope.launch {
                                val existing = container.database.playlistDao().getPlaylist(id) ?: return@launch
                                container.database.playlistDao().updatePlaylist(existing.copy(name = name, updatedAt = System.currentTimeMillis()))
                            }
                        },
                        onDeletePlaylist = { id ->
                            scope.launch {
                                val existing = container.database.playlistDao().getPlaylist(id) ?: return@launch
                                container.database.playlistDao().deletePlaylistCompletely(existing)
                                snackbarHostState.showSnackbar("Deleted playlist (audio files preserved)")
                            }
                        },
                        contentPadding = safeContentPadding
                    )
                }

                composable(
                    route = AuraRoutes.PLAYLIST_DETAIL,
                    arguments = listOf(navArgument("playlistId") { type = NavType.LongType })
                ) { entry ->
                    val plId = entry.arguments?.getLong("playlistId") ?: 0L
                    val playlist by container.database.playlistDao().observePlaylist(plId).collectAsState(initial = null)
                    val plTracks by container.database.playlistDao().observePlaylistTracks(plId).collectAsState(initial = emptyList())
                    PlaylistDetailScreen(
                        playlist = playlist,
                        playlistTracks = plTracks,
                        allLibraryTracks = visibleTracks,
                        currentTrackId = playbackState.currentTrack?.id,
                        isPlaying = playbackState.isPlaying,
                        artworkLoader = container.artworkLoader,
                        onBack = { navController.popBackStack() },
                        onPlayTracks = container.playbackController::playTracks,
                        onShufflePlay = { list -> container.playbackController.playTracks(list.shuffled(), 0) },
                        onAddTracks = { ids ->
                            scope.launch { container.database.playlistDao().addTracksToPlaylist(plId, ids) }
                        },
                        onRemoveTrack = { trackId ->
                            scope.launch { container.database.playlistDao().removeTrackFromPlaylist(plId, trackId) }
                        },
                        onReorderTracks = { orderedIds ->
                            scope.launch { container.database.playlistDao().reorderPlaylist(plId, orderedIds) }
                        },
                        onRenamePlaylist = { name ->
                            scope.launch {
                                playlist?.let {
                                    container.database.playlistDao().updatePlaylist(it.copy(name = name, updatedAt = System.currentTimeMillis()))
                                }
                            }
                        },
                        onDeletePlaylist = {
                            scope.launch {
                                playlist?.let { container.database.playlistDao().deletePlaylistCompletely(it) }
                            }
                        },
                        contentPadding = safeContentPadding
                    )
                }

                composable(AuraRoutes.SETTINGS) {
                    SettingsScreen(
                        prefs = prefs,
                        sleepRemainingSeconds = sleepRemaining,
                        artworkCacheBytes = artworkCacheBytes,
                        onOpenAppearance = { navController.navigate(AuraRoutes.SETTINGS_APPEARANCE) },
                        onOpenEqualizer = { navController.navigate(AuraRoutes.EQUALIZER) },
                        onOpenLibrarySettings = { navController.navigate(AuraRoutes.SETTINGS_LIBRARY) },
                        onOpenPlaybackSettings = { navController.navigate(AuraRoutes.SETTINGS_PLAYBACK) },
                        onOpenSleepTimer = { showGlobalSleepDialog = true },
                        onOpenNotifications = { navController.navigate(AuraRoutes.SETTINGS_NOTIFICATIONS) },
                        onOpenStorage = {
                            scope.launch {
                                artworkCacheBytes = container.artworkLoader.getCacheSizeBytes()
                                dbSizeBytes = withContext(Dispatchers.IO) {
                                    context.getDatabasePath(AuraDatabase.DB_NAME).takeIf { it.exists() }?.length() ?: 0L
                                }
                            }
                            navController.navigate(AuraRoutes.SETTINGS_STORAGE)
                        },
                        onOpenAbout = { navController.navigate(AuraRoutes.SETTINGS_ABOUT) },
                        contentPadding = safeContentPadding
                    )
                }

                composable(AuraRoutes.SETTINGS_APPEARANCE) {
                    AppearanceSettingsScreen(
                        prefs = prefs,
                        onBack = { navController.popBackStack() },
                        onSelectAccent = { theme -> scope.launch { container.preferencesRepository.setAccentTheme(theme) } },
                        onSelectMode = { mode -> scope.launch { container.preferencesRepository.setAppearanceMode(mode) } },
                        onToggleAmoled = { enabled -> scope.launch { container.preferencesRepository.setAmoledMode(enabled) } },
                        onResetTheme = { scope.launch { container.preferencesRepository.resetThemeToDefault() } }
                    )
                }

                composable(AuraRoutes.SETTINGS_LIBRARY) {
                    LibrarySettingsScreen(
                        prefs = prefs,
                        includedFoldersCount = folderRules.count { it.status == FolderStatus.INCLUDED },
                        ignoredFoldersCount = folderRules.count { it.status == FolderStatus.IGNORED },
                        isScanning = scanProgress.isScanning,
                        onBack = { navController.popBackStack() },
                        onOpenManageFolders = { navController.navigate(AuraRoutes.SETTINGS_MANAGE_FOLDERS) },
                        onOpenIgnoredFolders = { navController.navigate(AuraRoutes.SETTINGS_IGNORED_FOLDERS) },
                        onRefreshLibrary = { triggerScan() },
                        onSetAutoScan = { enabled -> scope.launch { container.preferencesRepository.setAutoScanOnStartup(enabled) } },
                        onSetMinDurationSec = { secs -> scope.launch { container.preferencesRepository.setMinDurationSec(secs) } },
                        onChangeSort = { order, asc -> scope.launch { container.preferencesRepository.setSort(order, asc) } }
                    )
                }

                composable(AuraRoutes.SETTINGS_MANAGE_FOLDERS) {
                    ManageFoldersScreen(
                        folderRules = folderRules,
                        onBack = { navController.popBackStack() },
                        onToggleFolderStatus = { path, status ->
                            scope.launch {
                                container.database.folderRuleDao().updateStatus(path, status)
                                container.libraryScanner.reapplyFolderRules()
                            }
                        },
                        onSelectAll = {
                            scope.launch {
                                folderRules.filter { it.status != FolderStatus.IGNORED }.forEach {
                                    container.database.folderRuleDao().updateStatus(it.folderPath, FolderStatus.INCLUDED)
                                }
                                container.libraryScanner.reapplyFolderRules()
                            }
                        },
                        onDeselectAll = {
                            scope.launch {
                                folderRules.filter { it.status != FolderStatus.IGNORED }.forEach {
                                    container.database.folderRuleDao().updateStatus(it.folderPath, FolderStatus.UNSELECTED)
                                }
                                container.libraryScanner.reapplyFolderRules()
                            }
                        },
                        onScanSelected = { triggerScan() },
                        onScanSingleFolder = { path -> triggerScan(targetFolder = path) },
                        onAddCustomFolderUri = { uri ->
                            scope.launch {
                                val rule = container.libraryScanner.registerSafFolder(uri)
                                if (rule != null) triggerScan(targetFolder = rule.folderPath)
                            }
                        },
                        onOpenIgnoredFolders = { navController.navigate(AuraRoutes.SETTINGS_IGNORED_FOLDERS) }
                    )
                }

                composable(AuraRoutes.SETTINGS_IGNORED_FOLDERS) {
                    IgnoredFoldersScreen(
                        folderRules = folderRules,
                        onBack = { navController.popBackStack() },
                        onRestoreFolder = { path ->
                            scope.launch {
                                container.database.folderRuleDao().updateStatus(path, FolderStatus.INCLUDED)
                                container.libraryScanner.reapplyFolderRules()
                                snackbarHostState.showSnackbar("Restored folder — audio files available again")
                            }
                        },
                        onIgnoreFolderPath = { path ->
                            scope.launch {
                                container.database.folderRuleDao().updateStatus(path, FolderStatus.IGNORED)
                                container.libraryScanner.reapplyFolderRules()
                                snackbarHostState.showSnackbar("Folder excluded (including subfolders)")
                            }
                        },
                        onAddCustomFolderToIgnore = { uri ->
                            scope.launch {
                                val rule = container.libraryScanner.registerSafFolder(uri)
                                if (rule != null) {
                                    container.database.folderRuleDao().updateStatus(rule.folderPath, FolderStatus.IGNORED)
                                    container.libraryScanner.reapplyFolderRules()
                                    snackbarHostState.showSnackbar("Added \"${rule.displayName}\" to Ignored Folders")
                                }
                            }
                        }
                    )
                }

                composable(AuraRoutes.SETTINGS_PLAYBACK) {
                    PlaybackSettingsScreen(
                        prefs = prefs,
                        sleepRemainingSeconds = sleepRemaining,
                        onBack = { navController.popBackStack() },
                        onToggleShuffleDefault = { enabled -> scope.launch { container.preferencesRepository.setShuffle(enabled) } },
                        onSelectRepeatDefault = { mode -> scope.launch { container.preferencesRepository.setRepeatMode(mode) } },
                        onToggleResumeSession = { enabled -> scope.launch { container.preferencesRepository.setResumeLastSession(enabled) } },
                        onToggleGapless = { enabled -> scope.launch { container.preferencesRepository.setGaplessEnabled(enabled) } },
                        onToggleHeadphonePause = container.playbackController::updatePauseOnHeadphoneDisconnect,
                        onSetSpeed = container.playbackController::setPlaybackSpeed,
                        onSetDefaultSleepMinutes = { mins -> scope.launch { container.preferencesRepository.setDefaultSleepMinutes(mins) } },
                        onStartSleepTimer = container.playbackController::startSleepTimer,
                        onCancelSleepTimer = container.playbackController::cancelSleepTimer
                    )
                }

                composable(AuraRoutes.SETTINGS_NOTIFICATIONS) {
                    NotificationsSettingsScreen(
                        prefs = prefs,
                        onBack = { navController.popBackStack() },
                        onToggleCompact = { c -> scope.launch { container.preferencesRepository.setCompactNotification(c) } },
                        onToggleLockArt = { s -> scope.launch { container.preferencesRepository.setShowArtworkOnLockScreen(s) } }
                    )
                }

                composable(AuraRoutes.SETTINGS_STORAGE) {
                    StorageSettingsScreen(
                        trackCount = visibleTracks.size,
                        albumCount = visibleTracks.map { it.album }.distinct().size,
                        artistCount = visibleTracks.map { it.artist }.distinct().size,
                        folderCount = visibleTracks.map { FolderRuleEngine.normalizePath(it.folderPath) }.distinct().size,
                        totalLibraryBytes = totalSizeBytes,
                        artworkCacheBytes = artworkCacheBytes,
                        appDbBytes = dbSizeBytes,
                        onBack = { navController.popBackStack() },
                        onClearArtworkCache = {
                            scope.launch {
                                val freed = container.artworkLoader.clearCache()
                                artworkCacheBytes = container.artworkLoader.getCacheSizeBytes()
                                snackbarHostState.showSnackbar("Cleared ${FormatUtils.formatFileSize(freed)} artwork cache")
                            }
                        }
                    )
                }

                composable(AuraRoutes.SETTINGS_ABOUT) {
                    AboutSettingsScreen(onBack = { navController.popBackStack() })
                }
            }
        }
    }

    // Global sheets & dialogs triggered from any screen
    optionsTrack?.let { track ->
        TrackOptionsSheet(
            track = track,
            onDismiss = { optionsTrack = null },
            onPlayNext = { container.playbackController.playNext(track) },
            onAddToQueue = {
                container.playbackController.addToQueue(listOf(track))
                scope.launch { snackbarHostState.showSnackbar("Added to queue") }
            },
            onToggleFavorite = { container.playbackController.toggleFavorite(track.id) },
            onAddToPlaylist = { addToPlaylistTracks = listOf(track) },
            onShowInfo = { infoTrack = track }
        )
    }

    infoTrack?.let { track ->
        TrackInfoDialog(track = track, onDismiss = { infoTrack = null })
    }

    addToPlaylistTracks?.let { tracks ->
        AddToPlaylistSheet(
            playlists = playlists,
            onSelectPlaylist = { plId ->
                scope.launch {
                    container.database.playlistDao().addTracksToPlaylist(plId, tracks.map { it.id })
                    snackbarHostState.showSnackbar("Added ${tracks.size} song(s) to playlist")
                }
            },
            onCreateNewPlaylist = { name ->
                scope.launch {
                    val plId = container.database.playlistDao().insertPlaylist(PlaylistEntity(name = name))
                    container.database.playlistDao().addTracksToPlaylist(plId, tracks.map { it.id })
                    snackbarHostState.showSnackbar("Created \"$name\" with ${tracks.size} song(s)")
                }
            },
            onDismiss = { addToPlaylistTracks = null }
        )
    }

    if (showGlobalSleepDialog) {
        SleepTimerDialog(
            remainingSeconds = sleepRemaining,
            defaultMinutes = prefs.defaultSleepMinutes,
            onStart = container.playbackController::startSleepTimer,
            onCancel = container.playbackController::cancelSleepTimer,
            onDismiss = { showGlobalSleepDialog = false }
        )
    }
}
