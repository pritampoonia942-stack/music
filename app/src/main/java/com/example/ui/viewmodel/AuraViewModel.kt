package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AuraDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.EqPreset
import com.example.data.model.EqualizerState
import com.example.data.model.LyricsData
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.data.model.SongSortOption
import com.example.data.model.ThemeMode
import com.example.data.repository.MusicRepository
import com.example.data.scanner.LocalAudioScanner
import com.example.playback.AudioEffectsManager
import com.example.playback.PlaybackController
import com.example.playback.PlaybackState
import com.example.ui.theme.AlbumPaletteExtractor
import com.example.ui.theme.DynamicAlbumPalette
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AuraViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val database = AuraDatabase.getInstance(appContext)
    private val scanner = LocalAudioScanner(appContext)
    private val repository = MusicRepository(database.auraDao(), scanner)
    private val preferences = PreferencesRepository(appContext)

    private val playbackController = PlaybackController(
        context = appContext,
        onTrackStarted = { song ->
            viewModelScope.launch {
                repository.recordSongPlayed(song.id)
                loadLyricsForSong(song)
            }
        }
    )

    val playbackState: StateFlow<PlaybackState> = playbackController.playbackState
    val equalizerState: StateFlow<EqualizerState> = AudioEffectsManager.state
    val isScanning: StateFlow<Boolean> = repository.isScanning

    val themeMode: StateFlow<ThemeMode> = preferences.themeMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ThemeMode.DARK
    )

    val dynamicColorEnabled: StateFlow<Boolean> = preferences.dynamicColorEnabled.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    private val _sortOption = MutableStateFlow(SongSortOption.TITLE)
    val sortOption: StateFlow<SongSortOption> = _sortOption.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _hasAudioPermission = MutableStateFlow(false)
    val hasAudioPermission: StateFlow<Boolean> = _hasAudioPermission.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _currentLyrics = MutableStateFlow<LyricsData?>(null)
    val currentLyrics: StateFlow<LyricsData?> = _currentLyrics.asStateFlow()

    private val _dynamicPalette = MutableStateFlow(DynamicAlbumPalette.Default)
    val dynamicPalette: StateFlow<DynamicAlbumPalette> = _dynamicPalette.asStateFlow()

    val allSongs: StateFlow<List<Song>> = combine(
        repository.allSongs,
        _sortOption
    ) { songs, sort ->
        when (sort) {
            SongSortOption.TITLE -> songs.sortedBy { it.title.lowercase() }
            SongSortOption.ARTIST -> songs.sortedBy { it.artist.lowercase() }
            SongSortOption.DATE_ADDED -> songs.sortedByDescending { it.dateAddedSec }
            SongSortOption.DURATION -> songs.sortedByDescending { it.durationMs }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val albums: StateFlow<List<Album>> = allSongs.map { songs ->
        songs.groupBy { it.albumId to it.album }
            .map { (key, albumSongs) ->
                val primary = albumSongs.first()
                Album(
                    id = if (key.first > 0) key.first else key.second.hashCode().toLong(),
                    name = primary.album,
                    artist = primary.artist,
                    artworkUri = albumSongs.firstOrNull { it.artworkUri != null }?.artworkUri,
                    songCount = albumSongs.size,
                    songs = albumSongs
                )
            }
            .sortedBy { it.name.lowercase() }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val artists: StateFlow<List<Artist>> = allSongs.map { songs ->
        songs.groupBy { it.artist }
            .map { (artistName, artistSongs) ->
                Artist(
                    name = artistName,
                    albumCount = artistSongs.map { it.album }.distinct().size,
                    songCount = artistSongs.size,
                    artworkUri = artistSongs.firstOrNull { it.artworkUri != null }?.artworkUri,
                    songs = artistSongs
                )
            }
            .sortedBy { it.name.lowercase() }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val favoriteSongIds: StateFlow<Set<String>> = repository.favoriteSongIds.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptySet()
    )

    val favoriteSongs: StateFlow<List<Song>> = repository.favoriteSongs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val recentlyPlayed: StateFlow<List<Song>> = repository.recentlyPlayedSongs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val playlists: StateFlow<List<Playlist>> = repository.playlists.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    init {
        playbackController.connect()

        // Restore stored EQ settings
        viewModelScope.launch {
            val savedEq = preferences.eqPrefs.first()
            AudioEffectsManager.applyStoredPrefs(savedEq)
        }

        // Keep PlaybackController catalog synced
        viewModelScope.launch {
            repository.allSongs.collect { songs ->
                playbackController.updateCatalog(songs)
            }
        }

        // Extract dynamic album art palette whenever the current song changes
        viewModelScope.launch {
            playbackState
                .map { it.currentSong?.artworkUri }
                .distinctUntilChanged()
                .collect { artUri ->
                    _dynamicPalette.value = AlbumPaletteExtractor.extract(appContext, artUri)
                }
        }
    }

    fun onPermissionStatusChanged(granted: Boolean) {
        _hasAudioPermission.value = granted
        if (granted) {
            scanDeviceAudio()
        }
    }

    fun scanDeviceAudio() {
        viewModelScope.launch {
            repository.refreshDeviceLibrary()
        }
    }

    fun importLocalAudioFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            uris.forEach { uri ->
                runCatching {
                    appContext.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            val added = repository.importAudioUris(uris)
            if (added > 0) {
                showMessage("Imported $added offline track${if (added == 1) "" else "s"}")
            }
        }
    }

    fun updateSortOption(option: SongSortOption) {
        _sortOption.value = option
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setDynamicColorEnabled(enabled) }
    }

    // Playback actions
    fun playQueue(songs: List<Song>, startIndex: Int = 0, shuffle: Boolean = false) {
        playbackController.playSongs(songs, startIndex, shuffle)
    }

    fun playSongFromAll(song: Song) {
        val list = allSongs.value
        val index = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        playbackController.playSongs(list.ifEmpty { listOf(song) }, index, shuffle = false)
    }

    fun togglePlayPause() = playbackController.togglePlayPause()
    fun skipNext() = playbackController.skipNext()
    fun skipPrevious() = playbackController.skipPrevious()
    fun seekTo(positionMs: Long) = playbackController.seekTo(positionMs)
    fun toggleShuffle() = playbackController.toggleShuffle()
    fun cycleRepeatMode() = playbackController.cycleRepeatMode()

    fun playNext(song: Song) {
        playbackController.playNext(song)
        showMessage("Playing \"${song.title}\" next")
    }

    fun addToQueue(song: Song) {
        playbackController.addToQueue(song)
        showMessage("Added \"${song.title}\" to Up Next")
    }

    fun jumpToQueueIndex(index: Int) = playbackController.jumpToQueueIndex(index)
    fun moveQueueItem(fromIndex: Int, toIndex: Int) = playbackController.moveQueueItem(fromIndex, toIndex)
    fun removeQueueItem(index: Int) = playbackController.removeQueueItem(index)

    // Favorites & Playlists
    fun toggleFavorite(song: Song) {
        viewModelScope.launch {
            val isFav = song.id in favoriteSongIds.value
            repository.toggleFavorite(song.id, isFav)
            showMessage(if (isFav) "Removed from Favorites" else "Added to Favorites")
        }
    }

    fun createPlaylist(name: String, initialSong: Song? = null) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repository.createPlaylist(name)
            if (initialSong != null) {
                repository.addSongToPlaylist(id, initialSong.id)
                showMessage("Created \"$name\" and added \"${initialSong.title}\"")
            } else {
                showMessage("Created playlist \"$name\"")
            }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            repository.renamePlaylist(playlistId, newName)
            showMessage("Renamed playlist to \"$newName\"")
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            showMessage("Playlist deleted")
        }
    }

    fun addSongToPlaylist(playlist: Playlist, song: Song) {
        viewModelScope.launch {
            repository.addSongToPlaylist(playlist.id, song.id)
            showMessage("Added to \"${playlist.name}\"")
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, song: Song) {
        viewModelScope.launch {
            repository.removeSongFromPlaylist(playlistId, song.id)
            showMessage("Removed \"${song.title}\"")
        }
    }

    // Lyrics
    private suspend fun loadLyricsForSong(song: Song) {
        _currentLyrics.value = repository.loadLyricsForSong(song)
    }

    fun attachLyricsForCurrentSong(uri: Uri) {
        val song = playbackState.value.currentSong ?: return
        viewModelScope.launch {
            val parsed = repository.attachLyricsFile(song.id, uri)
            if (parsed != null) {
                _currentLyrics.value = parsed
                showMessage("Loaded offline lyrics (${parsed.lines.size} lines)")
            } else {
                showMessage("Could not read lyrics file")
            }
        }
    }

    fun saveCustomLyricsForCurrentSong(rawText: String) {
        val song = playbackState.value.currentSong ?: return
        if (rawText.isBlank()) return
        viewModelScope.launch {
            val parsed = repository.saveCustomLyrics(song.id, rawText)
            _currentLyrics.value = parsed
            showMessage("Saved lyrics for \"${song.title}\"")
        }
    }

    // Equalizer
    fun setEqualizerEnabled(enabled: Boolean) {
        val prefs = AudioEffectsManager.setEnabled(enabled)
        viewModelScope.launch { preferences.saveEqPrefs(prefs) }
    }

    fun selectEqPreset(preset: EqPreset) {
        val prefs = AudioEffectsManager.selectPreset(preset)
        viewModelScope.launch { preferences.saveEqPrefs(prefs) }
    }

    fun setEqBandLevel(bandIndex: Int, levelMb: Int) {
        val prefs = AudioEffectsManager.setBandLevel(bandIndex, levelMb)
        viewModelScope.launch { preferences.saveEqPrefs(prefs) }
    }

    fun setBassBoostStrength(strength: Int) {
        val prefs = AudioEffectsManager.setBassBoost(strength)
        viewModelScope.launch { preferences.saveEqPrefs(prefs) }
    }

    // Sleep Timer
    fun startSleepTimerMinutes(minutes: Int) {
        playbackController.startSleepTimerMinutes(minutes)
        showMessage("Sleep timer set for $minutes min")
    }

    fun setSleepTimerEndOfTrack() {
        playbackController.setSleepTimerEndOfTrack()
        showMessage("Playback will stop after this track")
    }

    fun cancelSleepTimer() {
        playbackController.cancelSleepTimer()
        showMessage("Sleep timer cancelled")
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private fun showMessage(msg: String) {
        _statusMessage.value = msg
    }

    override fun onCleared() {
        playbackController.release()
        super.onCleared()
    }
}
