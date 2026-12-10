package com.example.data.scanner

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.data.local.ImportedTrackEntity
import com.example.data.model.LyricLine
import com.example.data.model.LyricsData
import com.example.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class LocalAudioScanner(private val context: Context) {

    private val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

    suspend fun scanDeviceSongs(): List<Song> = withContext(Dispatchers.IO) {
        val songs = mutableListOf<Song>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATA
        )

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?"
        val selectionArgs = arrayOf("5000")
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Unknown Track"
                    val rawArtist = cursor.getString(artistCol)
                    val artist = if (rawArtist.isNullOrBlank() || rawArtist == "<unknown>") {
                        "Unknown Artist"
                    } else {
                        rawArtist
                    }
                    val rawAlbum = cursor.getString(albumCol)
                    val album = if (rawAlbum.isNullOrBlank() || rawAlbum == "<unknown>") {
                        "Single"
                    } else {
                        rawAlbum
                    }
                    val albumId = cursor.getLong(albumIdCol)
                    val durationMs = cursor.getLong(durationCol)
                    val dateAddedSec = cursor.getLong(dateCol)
                    val filePath = if (dataCol >= 0) cursor.getString(dataCol) else null

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val artworkUri = if (albumId > 0) {
                        ContentUris.withAppendedId(albumArtBaseUri, albumId)
                    } else {
                        null
                    }

                    songs.add(
                        Song(
                            id = "ms_$id",
                            contentUri = contentUri,
                            title = title,
                            artist = artist,
                            album = album,
                            albumId = albumId,
                            artworkUri = artworkUri,
                            durationMs = durationMs,
                            dateAddedSec = dateAddedSec,
                            filePath = filePath,
                            isImported = false
                        )
                    )
                }
            }
        }
        songs
    }

    suspend fun extractMetadataFromUri(uri: Uri): ImportedTrackEntity? = withContext(Dispatchers.IO) {
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val fileName = queryDisplayName(uri)
                    ?.substringBeforeLast('.')
                    ?.takeIf { it.isNotBlank() }
                    ?: "Imported Track"

                val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.takeIf { it.isNotBlank() } ?: fileName
                val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.takeIf { it.isNotBlank() } ?: "Unknown Artist"
                val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                    ?.takeIf { it.isNotBlank() } ?: "Imported Music"
                val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L

                ImportedTrackEntity(
                    songId = "saf_${uri.toString().hashCode().toUInt()}",
                    contentUri = uri.toString(),
                    title = title,
                    artist = artist,
                    album = album,
                    durationMs = duration,
                    dateAddedSec = System.currentTimeMillis() / 1000L
                )
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrNull()
    }

    suspend fun loadSidecarOrEmbeddedLyrics(song: Song): LyricsData? = withContext(Dispatchers.IO) {
        // 1. Check matching .lrc file alongside the audio file path
        val path = song.filePath
        if (!path.isNullOrBlank()) {
            val audioFile = File(path)
            val lrcFile = File(audioFile.parentFile, "${audioFile.nameWithoutExtension}.lrc")
            if (lrcFile.exists() && lrcFile.canRead()) {
                val raw = runCatching { lrcFile.readText() }.getOrNull()
                if (!raw.isNullOrBlank()) {
                    return@withContext parseLyrics(song.id, raw, "Synced .lrc")
                }
            }
        }

        // 2. Check embedded lyrics tag in audio file if accessible
        val embeddedText = runCatching {
            context.contentResolver.openInputStream(song.contentUri)?.use { stream ->
                // Inspect first 128KB for ID3v2 USLT (unsynced lyrics) or Vorbis LYRICS= frame
                val bytes = ByteArray(131072)
                val read = stream.read(bytes)
                if (read > 0) extractEmbeddedLyricsBytes(bytes, read) else null
            }
        }.getOrNull()

        if (!embeddedText.isNullOrBlank()) {
            return@withContext parseLyrics(song.id, embeddedText, "Embedded Tag")
        }

        null
    }

    suspend fun readTextFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
    }

    fun parseLyrics(songId: String, rawText: String, sourceLabel: String): LyricsData {
        val timestampRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
        val syncedLines = mutableListOf<LyricLine>()
        val plainLines = mutableListOf<LyricLine>()

        rawText.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach

            val matches = timestampRegex.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                val lyricContent = trimmed.replace(timestampRegex, "").trim()
                if (lyricContent.isNotEmpty()) {
                    matches.forEach { match ->
                        val min = match.groupValues[1].toLongOrNull() ?: 0L
                        val sec = match.groupValues[2].toLongOrNull() ?: 0L
                        val fracStr = match.groupValues[3]
                        val ms = when (fracStr.length) {
                            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                            3 -> fracStr.toLongOrNull() ?: 0L
                            else -> 0L
                        }
                        val totalMs = min * 60_000L + sec * 1_000L + ms
                        syncedLines.add(LyricLine(timestampMs = totalMs, text = lyricContent))
                    }
                }
            } else if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) {
                plainLines.add(LyricLine(timestampMs = null, text = trimmed))
            }
        }

        return if (syncedLines.isNotEmpty()) {
            LyricsData(
                songId = songId,
                lines = syncedLines.sortedBy { it.timestampMs ?: 0L },
                isSynced = true,
                sourceLabel = sourceLabel
            )
        } else {
            LyricsData(
                songId = songId,
                lines = plainLines,
                isSynced = false,
                sourceLabel = sourceLabel
            )
        }
    }

    private fun extractEmbeddedLyricsBytes(buffer: ByteArray, length: Int): String? {
        // Lightweight scan for ID3v2 "USLT" frame
        for (i in 0 until (length - 20)) {
            if (buffer[i] == 'U'.code.toByte() &&
                buffer[i + 1] == 'S'.code.toByte() &&
                buffer[i + 2] == 'L'.code.toByte() &&
                buffer[i + 3] == 'T'.code.toByte()
            ) {
                val size = ((buffer[i + 4].toInt() and 0xFF) shl 24) or
                    ((buffer[i + 5].toInt() and 0xFF) shl 16) or
                    ((buffer[i + 6].toInt() and 0xFF) shl 8) or
                    (buffer[i + 7].toInt() and 0xFF)
                val frameStart = i + 10
                if (size in 8..65536 && frameStart + size <= length) {
                    val encoding = buffer[frameStart].toInt() and 0xFF
                    // Skip encoding (1) + lang (3)
                    var pos = frameStart + 4
                    // Skip descriptor null terminator
                    if (encoding == 1 || encoding == 2) {
                        while (pos + 1 < frameStart + size && !(buffer[pos] == 0.toByte() && buffer[pos + 1] == 0.toByte())) {
                            pos += 2
                        }
                        pos += 2
                    } else {
                        while (pos < frameStart + size && buffer[pos] != 0.toByte()) {
                            pos += 1
                        }
                        pos += 1
                    }
                    if (pos < frameStart + size) {
                        val charset = when (encoding) {
                            1, 2 -> Charsets.UTF_16
                            3 -> Charsets.UTF_8
                            else -> Charsets.ISO_8859_1
                        }
                        val extracted = String(buffer, pos, (frameStart + size) - pos, charset).trim('\u0000', ' ', '\n')
                        if (extracted.length > 10) return extracted
                    }
                }
            }
        }
        return null
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }
}
