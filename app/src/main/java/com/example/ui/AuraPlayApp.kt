package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.Song
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.EqualizerSheet
import com.example.ui.components.GlassMiniPlayer
import com.example.ui.components.NowPlayingSheet
import com.example.ui.components.QueueManagerSheet
import com.example.ui.components.SleepTimerSheet
import com.example.ui.components.ThemeSettingsSheet
import com.example.ui.components.TrackOptionsSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PlaylistNameDialog
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.theme.AuraPlayTheme
import com.example.ui.theme.LocalAuraPalette
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.viewmodel.AuraViewModel

enum class AuraDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home),
    LIBRARY("Library", Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic),
    PLAYLISTS("Playlists", Icons.AutoMirrored.Filled.QueueMusic, Icons.AutoMirrored.Outlined.QueueMusic),
    SEARCH("Search", Icons.Filled.Search, Icons.Outlined.Search)
}

@Composable
fun AuraPlayApp(viewModel: AuraViewModel = viewModel()) {
    val context = LocalContext.current

    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val dynamicColorEnabled by viewModel.dynamicColorEnabled.collectAsStateWithLifecycle()
    val dynamicPalette by viewModel.dynamicPalette.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val eqState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val allSongs by viewModel.allSongs.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteSongIds.collectAsStateWithLifecycle()
    val favoriteSongs by viewModel.favoriteSongs.collectAsStateWithLifecycle()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val sortOption by viewModel.sortOption.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val hasPermission by viewModel.hasAudioPermission.collectAsStateWithLifecycle()
    val currentLyrics by viewModel.currentLyrics.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val audioGranted = results[audioPermission] == true ||
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        viewModel.onPermissionStatusChanged(audioGranted)
    }

    val requestAudioAccess: () -> Unit = {
        val perms = buildList {
            add(audioPermission)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        permissionLauncher.launch(perms)
    }

    // Zero-permission SAF picker for offline audio files
    val audioFilesPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importLocalAudioFiles(uris)
        }
    }

    // Zero-permission SAF picker for .lrc / .txt lyrics files
    val lyricsFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.attachLyricsForCurrentSong(uri)
        }
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            audioPermission
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onPermissionStatusChanged(granted)
    }

    // Navigation & Overlay States
    var currentDestination by remember { mutableStateOf(AuraDestination.HOME) }
    var selectedAlbum by remember { mutableStateOf<Album?>(null) }
    var selectedArtist by remember { mutableStateOf<Artist?>(null) }
    var showFavoritesDetail by remember { mutableStateOf(false) }
    var selectedPlaylistId by remember { mutableStateOf<Long?>(null) }

    var showNowPlaying by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }

    var trackForOptions by remember { mutableStateOf<Song?>(null) }
    var trackForAddToPlaylist by remember { mutableStateOf<Song?>(null) }
    var createPlaylistWithTrack by remember { mutableStateOf<Song?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    AuraPlayTheme(
        themeMode = themeMode,
        dynamicPalette = dynamicPalette,
        dynamicColorEnabled = dynamicColorEnabled
    ) {
        val aura = LocalAuraPalette.current
        val isDark = LocalIsDarkTheme.current
        val hasActiveTrack = playbackState.currentSong != null

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            aura.accent.copy(alpha = if (isDark) 0.14f else 0.08f),
                            Color.Transparent,
                            Color.Transparent
                        )
                    )
                )
        ) {
            val isWideScreen = maxWidth >= 600.dp
            val contentBottomPadding = when {
                isWideScreen && hasActiveTrack -> 108.dp
                isWideScreen -> 28.dp
                hasActiveTrack -> 178.dp
                else -> 106.dp
            }

            Row(modifier = Modifier.fillMaxSize()) {
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))
                        AuraDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    currentDestination = dest
                                    selectedAlbum = null
                                    selectedArtist = null
                                    showFavoritesDetail = false
                                    selectedPlaylistId = null
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelMedium) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    indicatorColor = aura.accent
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .statusBarsPadding()
                ) {
                    when (currentDestination) {
                        AuraDestination.HOME -> {
                            HomeScreen(
                                allSongs = allSongs,
                                albums = albums,
                                recentlyPlayed = recentlyPlayed,
                                favoriteSongs = favoriteSongs,
                                favoriteIds = favoriteIds,
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                hasPermission = hasPermission,
                                isSleepTimerActive = playbackState.sleepTimer.isActive,
                                isEqEnabled = eqState.isEnabled,
                                bottomPadding = contentBottomPadding,
                                onRequestPermission = {
                                    if (hasPermission) viewModel.scanDeviceAudio() else requestAudioAccess()
                                },
                                onPickFiles = { audioFilesPicker.launch(arrayOf("audio/*")) },
                                onRescan = {
                                    if (hasPermission) viewModel.scanDeviceAudio() else requestAudioAccess()
                                },
                                onPlayQueue = { songs, idx, shuffle ->
                                    viewModel.playQueue(songs, idx, shuffle)
                                },
                                onSongMoreClick = { trackForOptions = it },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onOpenAlbum = { album ->
                                    selectedAlbum = album
                                    selectedArtist = null
                                    currentDestination = AuraDestination.LIBRARY
                                },
                                onOpenFavorites = {
                                    showFavoritesDetail = true
                                    selectedPlaylistId = null
                                    currentDestination = AuraDestination.PLAYLISTS
                                },
                                onOpenEqualizer = { showEqualizerSheet = true },
                                onOpenSleepTimer = { showSleepTimerSheet = true },
                                onOpenThemeSheet = { showThemeSheet = true },
                                onNavigateToLibrary = {
                                    selectedAlbum = null
                                    selectedArtist = null
                                    currentDestination = AuraDestination.LIBRARY
                                }
                            )
                        }

                        AuraDestination.LIBRARY -> {
                            LibraryScreen(
                                allSongs = allSongs,
                                albums = albums,
                                artists = artists,
                                favoriteIds = favoriteIds,
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                hasPermission = hasPermission,
                                sortOption = sortOption,
                                selectedAlbum = selectedAlbum,
                                selectedArtist = selectedArtist,
                                bottomPadding = contentBottomPadding,
                                onSelectAlbum = { selectedAlbum = it },
                                onSelectArtist = { selectedArtist = it },
                                onSortChange = { viewModel.updateSortOption(it) },
                                onRequestPermission = {
                                    if (hasPermission) viewModel.scanDeviceAudio() else requestAudioAccess()
                                },
                                onPickFiles = { audioFilesPicker.launch(arrayOf("audio/*")) },
                                onPlayQueue = { songs, idx, shuffle ->
                                    viewModel.playQueue(songs, idx, shuffle)
                                },
                                onSongMoreClick = { trackForOptions = it },
                                onToggleFavorite = { viewModel.toggleFavorite(it) }
                            )
                        }

                        AuraDestination.PLAYLISTS -> {
                            PlaylistsScreen(
                                playlists = playlists,
                                favoriteSongs = favoriteSongs,
                                favoriteIds = favoriteIds,
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                showFavoritesDetail = showFavoritesDetail,
                                selectedPlaylistId = selectedPlaylistId,
                                bottomPadding = contentBottomPadding,
                                onOpenFavorites = { showFavoritesDetail = it },
                                onSelectPlaylist = { selectedPlaylistId = it },
                                onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                                onRenamePlaylist = { id, name -> viewModel.renamePlaylist(id, name) },
                                onDeletePlaylist = { id -> viewModel.deletePlaylist(id) },
                                onPlayQueue = { songs, idx, shuffle ->
                                    viewModel.playQueue(songs, idx, shuffle)
                                },
                                onSongMoreClick = { trackForOptions = it },
                                onToggleFavorite = { viewModel.toggleFavorite(it) }
                            )
                        }

                        AuraDestination.SEARCH -> {
                            SearchScreen(
                                query = searchQuery,
                                allSongs = allSongs,
                                albums = albums,
                                artists = artists,
                                favoriteIds = favoriteIds,
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                bottomPadding = contentBottomPadding,
                                onQueryChange = { viewModel.updateSearchQuery(it) },
                                onPlayQueue = { songs, idx, shuffle ->
                                    viewModel.playQueue(songs, idx, shuffle)
                                },
                                onSongMoreClick = { trackForOptions = it },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onOpenAlbum = { album ->
                                    selectedAlbum = album
                                    selectedArtist = null
                                    currentDestination = AuraDestination.LIBRARY
                                },
                                onOpenArtist = { artist ->
                                    selectedArtist = artist
                                    selectedAlbum = null
                                    currentDestination = AuraDestination.LIBRARY
                                }
                            )
                        }
                    }

                    // Floating Bottom Dock: Apple Music Glass Mini-Player + PixelPlay Floating Pill Nav Bar
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .widthIn(max = 560.dp)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SnackbarHost(hostState = snackbarHostState)

                        playbackState.currentSong?.let { activeSong ->
                            val progress = if (playbackState.durationMs > 0L) {
                                (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat())
                                    .coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            GlassMiniPlayer(
                                song = activeSong,
                                isPlaying = playbackState.isPlaying,
                                progressFraction = progress,
                                onExpand = { showNowPlaying = true },
                                onTogglePlayPause = { viewModel.togglePlayPause() },
                                onSkipNext = { viewModel.skipNext() }
                            )
                        }

                        if (!isWideScreen) {
                            PixelGlassBottomNavBar(
                                currentDestination = currentDestination,
                                onSelect = { dest ->
                                    currentDestination = dest
                                    selectedAlbum = null
                                    selectedArtist = null
                                    showFavoritesDetail = false
                                    selectedPlaylistId = null
                                }
                            )
                        }
                    }
                }
            }

            // Full-screen Apple Music + PixelPlay Now Playing Overlay
            AnimatedVisibility(
                visible = showNowPlaying && playbackState.currentSong != null,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
            ) {
                val activeSong = playbackState.currentSong
                NowPlayingSheet(
                    playbackState = playbackState,
                    lyrics = currentLyrics,
                    isFavorite = activeSong != null && activeSong.id in favoriteIds,
                    isEqEnabled = eqState.isEnabled,
                    onDismiss = { showNowPlaying = false },
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onSkipNext = { viewModel.skipNext() },
                    onSkipPrevious = { viewModel.skipPrevious() },
                    onSeekTo = { viewModel.seekTo(it) },
                    onToggleShuffle = { viewModel.toggleShuffle() },
                    onCycleRepeat = { viewModel.cycleRepeatMode() },
                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                    onOpenQueue = { showQueueSheet = true },
                    onOpenEqualizer = { showEqualizerSheet = true },
                    onOpenSleepTimer = { showSleepTimerSheet = true },
                    onOpenTrackMenu = { trackForOptions = it },
                    onPickLrcFile = { lyricsFilePicker.launch(arrayOf("text/*", "application/octet-stream", "*/*")) },
                    onSaveCustomLyrics = { viewModel.saveCustomLyricsForCurrentSong(it) }
                )
            }

            // Interactive Bottom Sheets
            if (showQueueSheet) {
                QueueManagerSheet(
                    queue = playbackState.queue,
                    currentIndex = playbackState.currentIndex,
                    isPlaying = playbackState.isPlaying,
                    onDismiss = { showQueueSheet = false },
                    onJumpTo = { viewModel.jumpToQueueIndex(it) },
                    onMoveItem = { from, to -> viewModel.moveQueueItem(from, to) },
                    onRemoveItem = { viewModel.removeQueueItem(it) }
                )
            }

            if (showEqualizerSheet) {
                EqualizerSheet(
                    eqState = eqState,
                    onDismiss = { showEqualizerSheet = false },
                    onToggleEnabled = { viewModel.setEqualizerEnabled(it) },
                    onSelectPreset = { viewModel.selectEqPreset(it) },
                    onBandLevelChange = { idx, mb -> viewModel.setEqBandLevel(idx, mb) },
                    onBassBoostChange = { viewModel.setBassBoostStrength(it) }
                )
            }

            if (showSleepTimerSheet) {
                SleepTimerSheet(
                    timerState = playbackState.sleepTimer,
                    onDismiss = { showSleepTimerSheet = false },
                    onSelectMinutes = { viewModel.startSleepTimerMinutes(it) },
                    onSelectEndOfTrack = { viewModel.setSleepTimerEndOfTrack() },
                    onCancelTimer = { viewModel.cancelSleepTimer() }
                )
            }

            if (showThemeSheet) {
                ThemeSettingsSheet(
                    themeMode = themeMode,
                    dynamicColorEnabled = dynamicColorEnabled,
                    onDismiss = { showThemeSheet = false },
                    onThemeModeChange = { viewModel.setThemeMode(it) },
                    onDynamicColorChange = { viewModel.setDynamicColorEnabled(it) }
                )
            }

            trackForOptions?.let { song ->
                TrackOptionsSheet(
                    song = song,
                    isFavorite = song.id in favoriteIds,
                    onDismiss = { trackForOptions = null },
                    onPlayNext = { viewModel.playNext(song) },
                    onAddToQueue = { viewModel.addToQueue(song) },
                    onToggleFavorite = { viewModel.toggleFavorite(song) },
                    onAddToPlaylist = { trackForAddToPlaylist = song }
                )
            }

            trackForAddToPlaylist?.let { song ->
                AddToPlaylistSheet(
                    song = song,
                    playlists = playlists,
                    onDismiss = { trackForAddToPlaylist = null },
                    onSelectPlaylist = { playlist -> viewModel.addSongToPlaylist(playlist, song) },
                    onCreateNewPlaylist = { createPlaylistWithTrack = song }
                )
            }

            createPlaylistWithTrack?.let { song ->
                PlaylistNameDialog(
                    title = "New Playlist",
                    initialName = "",
                    confirmLabel = "Create & Add",
                    onDismiss = { createPlaylistWithTrack = null },
                    onConfirm = { name ->
                        viewModel.createPlaylist(name, song)
                        createPlaylistWithTrack = null
                    }
                )
            }
        }
    }
}

@Composable
private fun PixelGlassBottomNavBar(
    currentDestination: AuraDestination,
    onSelect: (AuraDestination) -> Unit
) {
    val aura = LocalAuraPalette.current
    val isDark = LocalIsDarkTheme.current
    val glassBg = if (isDark) Color(0xEB15161F) else Color(0xF5FFFFFF)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)

    Surface(
        shape = RoundedCornerShape(30.dp),
        color = glassBg,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bottom_nav_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AuraDestination.entries.forEach { dest ->
                val selected = dest == currentDestination
                Surface(
                    onClick = { onSelect(dest) },
                    shape = CircleShape,
                    color = if (selected) aura.accent.copy(alpha = if (isDark) 0.24f else 0.14f) else Color.Transparent,
                    modifier = Modifier.testTag("nav_tab_${dest.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = if (selected) 16.dp else 13.dp,
                            vertical = 10.dp
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = dest.label,
                            tint = if (selected) aura.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        if (selected) {
                            Text(
                                text = dest.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = aura.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
