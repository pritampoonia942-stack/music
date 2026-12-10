package com.example.data.model

import android.net.Uri

data class Song(
    val id: String,
    val contentUri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val artworkUri: Uri?,
    val durationMs: Long,
    val dateAddedSec: Long,
    val filePath: String? = null,
    val isImported: Boolean = false
)

data class Album(
    val id: Long,
    val name: String,
    val artist: String,
    val artworkUri: Uri?,
    val songCount: Int,
    val songs: List<Song>
)

data class Artist(
    val name: String,
    val albumCount: Int,
    val songCount: Int,
    val artworkUri: Uri?,
    val songs: List<Song>
)

data class Playlist(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val songs: List<Song>
) {
    val artworkUri: Uri?
        get() = songs.firstOrNull { it.artworkUri != null }?.artworkUri
}

data class LyricLine(
    val timestampMs: Long?,
    val text: String
)

data class LyricsData(
    val songId: String,
    val lines: List<LyricLine>,
    val isSynced: Boolean,
    val sourceLabel: String
)

data class EqBand(
    val index: Int,
    val centerFreqHz: Int,
    val label: String,
    val levelMb: Int,
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500
)

enum class EqPreset(val displayName: String, val bandLevelsMb: List<Int>, val bassStrength: Int) {
    FLAT("Flat", listOf(0, 0, 0, 0, 0), 0),
    BASS_BOOST("Bass Boost", listOf(650, 420, 80, 120, 220), 650),
    POP("Pop", listOf(-120, 260, 450, 240, -100), 220),
    ROCK("Rock", listOf(480, 260, -120, 320, 520), 420),
    JAZZ("Jazz", listOf(320, 180, -80, 240, 380), 200),
    CLASSICAL("Classical", listOf(380, 220, -60, 280, 440), 100),
    VOCAL("Vocal", listOf(-180, 120, 480, 360, 120), 100),
    CUSTOM("Custom", listOf(0, 0, 0, 0, 0), 0)
}

data class EqualizerState(
    val isEnabled: Boolean = false,
    val isHardwareAttached: Boolean = false,
    val selectedPreset: EqPreset = EqPreset.FLAT,
    val bands: List<EqBand> = defaultEqBands(),
    val bassBoostStrength: Int = 0 // 0..1000
)

fun defaultEqBands(levels: List<Int> = listOf(0, 0, 0, 0, 0)): List<EqBand> {
    val freqs = listOf(
        60 to "60Hz",
        230 to "230Hz",
        910 to "910Hz",
        3600 to "3.6kHz",
        14000 to "14kHz"
    )
    return freqs.mapIndexed { idx, (hz, label) ->
        EqBand(
            index = idx,
            centerFreqHz = hz,
            label = label,
            levelMb = levels.getOrElse(idx) { 0 }
        )
    }
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

enum class SongSortOption(val label: String) {
    TITLE("Title A–Z"),
    ARTIST("Artist"),
    DATE_ADDED("Recently Added"),
    DURATION("Duration")
}

data class SleepTimerState(
    val isActive: Boolean = false,
    val remainingSeconds: Long = 0L,
    val stopAtEndOfTrack: Boolean = false
)

fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
