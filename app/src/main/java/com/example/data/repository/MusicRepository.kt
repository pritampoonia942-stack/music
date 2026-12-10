package com.example.data.repository

import android.net.Uri
import com.example.data.local.AuraDao
import com.example.data.local.FavoriteEntity
import com.example.data.local.PlayHistoryEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistSongCrossRef
import com.example.data.local.TrackLyricsEntity
import com.example.data.model.LyricsData
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.data.scanner.LocalAudioScanner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine

class MusicRepository(
    private val dao: AuraDao,
    private val scanner: LocalAudioScanner
) {

    private val _mediaStoreSongs = MutableStateFlow<List<Song>>(emptyList())
    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    val allSongs: Flow<List<Song>> = combine(
        _mediaStoreSongs,
        dao.observeImportedTracks()
    ) { mediaSongs, importedEntities ->
        val importedSongs = importedEntities.map { entity ->
            Song(
                id = entity.songId,
                contentUri = Uri.parse(entity.contentUri),
                title = entity.title,
                artist = entity.artist,
                album = entity.album,
                albumId = -1L,
                artworkUri = null,
                durationMs = entity.durationMs,
                dateAddedSec = entity.dateAddedSec,
                filePath = null,
                isImported = true
            )
        }
        val existingUris = mediaSongs.map { it.contentUri.toString() }.toSet()
        mediaSongs + importedSongs.filterNot { it.contentUri.toString() in existingUris }
    }

    val favoriteSongIds: Flow<Set<String>> = dao.observeFavoriteSongIds()
        .combine(MutableStateFlow(Unit)) { list, _ -> list.toSet() }

    val favoriteSongs: Flow<List<Song>> = combine(
        allSongs,
        dao.observeFavoriteSongIds()
    ) { songs, favIds ->
        val songMap = songs.associateBy { it.id }
        favIds.mapNotNull { songMap[it] }
    }

    val recentlyPlayedSongs: Flow<List<Song>> = combine(
        allSongs,
        dao.observePlayHistory()
    ) { songs, history ->
        val songMap = songs.associateBy { it.id }
        history.mapNotNull { songMap[it.songId] }
    }

    val playlists: Flow<List<Playlist>> = combine(
        dao.observePlaylists(),
        dao.observeAllPlaylistSongs(),
        allSongs
    ) { entities, crossRefs, songs ->
        val songMap = songs.associateBy { it.id }
        val grouped = crossRefs.groupBy { it.playlistId }
        entities.map { entity ->
            val playlistSongs = grouped[entity.id].orEmpty().mapNotNull { songMap[it.songId] }
            Playlist(
                id = entity.id,
                name = entity.name,
                createdAt = entity.createdAt,
                songs = playlistSongs
            )
        }
    }

    suspend fun refreshDeviceLibrary() {
        _isScanning.value = true
        try {
            _mediaStoreSongs.value = scanner.scanDeviceSongs()
        } finally {
            _isScanning.value = false
        }
    }

    suspend fun importAudioUris(uris: List<Uri>): Int {
        var importedCount = 0
        uris.forEach { uri ->
            val entity = scanner.extractMetadataFromUri(uri)
            if (entity != null) {
                dao.upsertImportedTrack(entity)
                importedCount++
            }
        }
        return importedCount
    }

    suspend fun toggleFavorite(songId: String, currentlyFavorite: Boolean) {
        if (currentlyFavorite) {
            dao.removeFavorite(songId)
        } else {
            dao.addFavorite(FavoriteEntity(songId = songId))
        }
    }

    suspend fun recordSongPlayed(songId: String) {
        val existing = dao.getHistoryForSong(songId)
        dao.upsertPlayHistory(
            PlayHistoryEntity(
                songId = songId,
                lastPlayedAt = System.currentTimeMillis(),
                playCount = (existing?.playCount ?: 0) + 1
            )
        )
    }

    suspend fun createPlaylist(name: String): Long {
        return dao.insertPlaylist(PlaylistEntity(name = name.trim()))
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        dao.renamePlaylist(playlistId, newName.trim())
    }

    suspend fun deletePlaylist(playlistId: Long) {
        dao.deletePlaylist(playlistId)
    }

    suspend fun addSongToPlaylist(playlistId: Long, songId: String) {
        dao.addSongToPlaylist(PlaylistSongCrossRef(playlistId = playlistId, songId = songId))
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: String) {
        dao.removeSongFromPlaylist(playlistId, songId)
    }

    suspend fun loadLyricsForSong(song: Song): LyricsData? {
        val attached = dao.getAttachedLyrics(song.id)
        if (attached != null && attached.rawLyrics.isNotBlank()) {
            return scanner.parseLyrics(song.id, attached.rawLyrics, attached.sourceLabel)
        }
        return scanner.loadSidecarOrEmbeddedLyrics(song)
    }

    suspend fun attachLyricsFile(songId: String, uri: Uri): LyricsData? {
        val raw = scanner.readTextFromUri(uri) ?: return null
        if (raw.isBlank()) return null
        dao.upsertAttachedLyrics(
            TrackLyricsEntity(
                songId = songId,
                rawLyrics = raw,
                sourceLabel = "Attached .lrc"
            )
        )
        return scanner.parseLyrics(songId, raw, "Attached .lrc")
    }

    suspend fun saveCustomLyrics(songId: String, rawText: String): LyricsData {
        dao.upsertAttachedLyrics(
            TrackLyricsEntity(
                songId = songId,
                rawLyrics = rawText,
                sourceLabel = "Custom Lyrics"
            )
        )
        return scanner.parseLyrics(songId, rawText, "Custom Lyrics")
    }
}
