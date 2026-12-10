package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.model.RepeatMode
import com.example.data.model.SleepTimerState
import com.example.data.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackState(
    val currentSong: Song? = null,
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val sleepTimer: SleepTimerState = SleepTimerState()
)

class PlaybackController(
    private val context: Context,
    private val onTrackStarted: (Song) -> Unit
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controller: MediaController? = null
    private var positionJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var songLookup: Map<String, Song> = emptyMap()
    private var lastReportedTrackId: String? = null

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (_playbackState.value.sleepTimer.stopAtEndOfTrack &&
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
            ) {
                controller?.pause()
                cancelSleepTimer()
            }
            syncFromPlayer()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncFromPlayer()
            if (isPlaying) startPositionPolling() else stopPositionPolling()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED && _playbackState.value.sleepTimer.stopAtEndOfTrack) {
                cancelSleepTimer()
            }
            syncFromPlayer()
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            syncFromPlayer()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            syncFromPlayer()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            syncFromPlayer()
        }
    }

    fun connect() {
        if (controller != null) return
        scope.launch {
            runCatching {
                val token = SessionToken(
                    context,
                    ComponentName(context, AuraPlaybackService::class.java)
                )
                val built = MediaController.Builder(context, token).buildAsync().await()
                controller = built
                built.addListener(playerListener)
                syncFromPlayer()
                if (built.isPlaying) startPositionPolling()
            }
        }
    }

    fun updateCatalog(songs: List<Song>) {
        songLookup = songs.associateBy { it.id }
        if (controller != null) {
            syncFromPlayer()
        }
    }

    fun playSongs(songs: List<Song>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (songs.isEmpty()) return
        val c = controller ?: return
        val safeIndex = startIndex.coerceIn(0, songs.lastIndex)
        songLookup = songLookup + songs.associateBy { it.id }

        val mediaItems = songs.map { it.toMediaItem() }
        c.shuffleModeEnabled = shuffle
        c.setMediaItems(mediaItems, safeIndex, 0L)
        c.prepare()
        c.play()
        syncFromPlayer()
    }

    fun togglePlayPause() {
        val c = controller ?: return
        if (c.isPlaying) {
            c.pause()
        } else {
            if (c.playbackState == Player.STATE_IDLE && c.mediaItemCount > 0) {
                c.prepare()
            }
            c.play()
        }
    }

    fun skipNext() {
        val c = controller ?: return
        if (c.hasNextMediaItem()) {
            c.seekToNextMediaItem()
        } else if (c.mediaItemCount > 0) {
            c.seekTo(0, 0L)
        }
        c.play()
    }

    fun skipPrevious() {
        val c = controller ?: return
        if (c.currentPosition > 3500L) {
            c.seekTo(0L)
        } else if (c.hasPreviousMediaItem()) {
            c.seekToPreviousMediaItem()
        } else {
            c.seekTo(0L)
        }
    }

    fun seekTo(positionMs: Long) {
        val c = controller ?: return
        val clamped = positionMs.coerceIn(0L, c.duration.coerceAtLeast(0L))
        c.seekTo(clamped)
        _playbackState.update { it.copy(positionMs = clamped) }
    }

    fun toggleShuffle() {
        val c = controller ?: return
        c.shuffleModeEnabled = !c.shuffleModeEnabled
        syncFromPlayer()
    }

    fun cycleRepeatMode() {
        val c = controller ?: return
        val next = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        c.repeatMode = next
        syncFromPlayer()
    }

    fun playNext(song: Song) {
        val c = controller ?: return
        songLookup = songLookup + (song.id to song)
        if (c.mediaItemCount == 0) {
            playSongs(listOf(song), 0)
            return
        }
        val insertIndex = (c.currentMediaItemIndex + 1).coerceAtMost(c.mediaItemCount)
        c.addMediaItem(insertIndex, song.toMediaItem())
        syncFromPlayer()
    }

    fun addToQueue(song: Song) {
        val c = controller ?: return
        songLookup = songLookup + (song.id to song)
        if (c.mediaItemCount == 0) {
            playSongs(listOf(song), 0)
            return
        }
        c.addMediaItem(song.toMediaItem())
        syncFromPlayer()
    }

    fun jumpToQueueIndex(index: Int) {
        val c = controller ?: return
        if (index in 0 until c.mediaItemCount) {
            c.seekTo(index, 0L)
            c.play()
            syncFromPlayer()
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val c = controller ?: return
        if (fromIndex in 0 until c.mediaItemCount && toIndex in 0 until c.mediaItemCount && fromIndex != toIndex) {
            c.moveMediaItem(fromIndex, toIndex)
            syncFromPlayer()
        }
    }

    fun removeQueueItem(index: Int) {
        val c = controller ?: return
        if (index in 0 until c.mediaItemCount) {
            c.removeMediaItem(index)
            syncFromPlayer()
        }
    }

    fun startSleepTimerMinutes(minutes: Int) {
        sleepTimerJob?.cancel()
        val totalSeconds = minutes * 60L
        _playbackState.update {
            it.copy(
                sleepTimer = SleepTimerState(
                    isActive = true,
                    remainingSeconds = totalSeconds,
                    stopAtEndOfTrack = false
                )
            )
        }
        sleepTimerJob = scope.launch {
            var remaining = totalSeconds
            while (remaining > 0 && isActive) {
                delay(1000L)
                remaining--
                _playbackState.update {
                    it.copy(
                        sleepTimer = it.sleepTimer.copy(
                            isActive = remaining > 0,
                            remainingSeconds = remaining
                        )
                    )
                }
            }
            if (remaining <= 0) {
                controller?.pause()
                _playbackState.update { it.copy(sleepTimer = SleepTimerState()) }
            }
        }
    }

    fun setSleepTimerEndOfTrack() {
        sleepTimerJob?.cancel()
        _playbackState.update {
            it.copy(
                sleepTimer = SleepTimerState(
                    isActive = true,
                    remainingSeconds = 0L,
                    stopAtEndOfTrack = true
                )
            )
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _playbackState.update { it.copy(sleepTimer = SleepTimerState()) }
    }

    fun release() {
        stopPositionPolling()
        sleepTimerJob?.cancel()
        controller?.removeListener(playerListener)
        controller?.release()
        controller = null
    }

    private fun startPositionPolling() {
        if (positionJob?.isActive == true) return
        positionJob = scope.launch {
            while (isActive) {
                val c = controller ?: break
                val duration = c.duration.takeIf { it > 0L }
                    ?: _playbackState.value.currentSong?.durationMs
                    ?: 0L
                _playbackState.update {
                    it.copy(
                        positionMs = c.currentPosition.coerceAtLeast(0L),
                        durationMs = duration
                    )
                }
                delay(160L)
            }
        }
    }

    private fun stopPositionPolling() {
        positionJob?.cancel()
        positionJob = null
    }

    private fun syncFromPlayer() {
        val c = controller ?: return
        val count = c.mediaItemCount
        val queue = (0 until count).mapNotNull { idx ->
            val item = c.getMediaItemAt(idx)
            songLookup[item.mediaId] ?: item.toFallbackSong()
        }
        val currentIndex = c.currentMediaItemIndex.takeIf { it in queue.indices } ?: -1
        val currentSong = queue.getOrNull(currentIndex)
        val duration = c.duration.takeIf { it > 0L } ?: currentSong?.durationMs ?: 0L
        val mappedRepeat = when (c.repeatMode) {
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            else -> RepeatMode.OFF
        }

        _playbackState.update {
            it.copy(
                currentSong = currentSong,
                queue = queue,
                currentIndex = currentIndex,
                isPlaying = c.isPlaying,
                positionMs = c.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                shuffleEnabled = c.shuffleModeEnabled,
                repeatMode = mappedRepeat
            )
        }

        if (currentSong != null && currentSong.id != lastReportedTrackId) {
            lastReportedTrackId = currentSong.id
            onTrackStarted(currentSong)
        }
    }

    private fun Song.toMediaItem(): MediaItem {
        val extras = Bundle().apply {
            putLong("durationMs", durationMs)
            putLong("albumId", albumId)
            putString("filePath", filePath)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(artworkUri)
            .setExtras(extras)
            .build()

        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(contentUri)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun MediaItem.toFallbackSong(): Song? {
        val uri = localConfiguration?.uri ?: return null
        val extras = mediaMetadata.extras
        return Song(
            id = mediaId,
            contentUri = uri,
            title = mediaMetadata.title?.toString() ?: "Unknown Track",
            artist = mediaMetadata.artist?.toString() ?: "Unknown Artist",
            album = mediaMetadata.albumTitle?.toString() ?: "Unknown Album",
            albumId = extras?.getLong("albumId") ?: -1L,
            artworkUri = mediaMetadata.artworkUri,
            durationMs = extras?.getLong("durationMs") ?: 0L,
            dateAddedSec = 0L,
            filePath = extras?.getString("filePath")
        )
    }
}
