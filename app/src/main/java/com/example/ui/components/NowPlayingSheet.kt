package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.LyricsData
import com.example.data.model.RepeatMode as AuraRepeatMode
import com.example.data.model.Song
import com.example.data.model.formatDuration
import com.example.playback.PlaybackState
import com.example.ui.theme.LocalAuraPalette
import com.example.ui.theme.ObsidianBackground

@Composable
fun NowPlayingSheet(
    playbackState: PlaybackState,
    lyrics: LyricsData?,
    isFavorite: Boolean,
    isEqEnabled: Boolean,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenTrackMenu: (Song) -> Unit,
    onPickLrcFile: () -> Unit,
    onSaveCustomLyrics: (String) -> Unit
) {
    val song = playbackState.currentSong ?: return
    val aura = LocalAuraPalette.current

    var showLyricsMode by remember { mutableStateOf(false) }
    var showLyricsEditorDialog by remember { mutableStateOf(false) }
    var scrubbingPositionMs by remember { mutableLongStateOf(-1L) }

    BackHandler {
        if (showLyricsMode) {
            showLyricsMode = false
        } else {
            onDismiss()
        }
    }

    // Living Apple Music ambient glow drift
    val bgTransition = rememberInfiniteTransition(label = "ambient_mesh")
    val glowDrift by bgTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_drift"
    )

    val effectivePosMs = if (scrubbingPositionMs >= 0L) scrubbingPositionMs else playbackState.positionMs
    val durationMs = playbackState.durationMs.coerceAtLeast(1L)
    val progressFraction = (effectivePosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)

    // Apple Music artwork scale physics (expands on play, gently rests when paused)
    val artworkScale by animateFloatAsState(
        targetValue = if (playbackState.isPlaying) 1f else 0.91f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "artwork_scale"
    )

    // PixelPlay Expressive Play/Pause corner morph (circle paused -> squircle playing)
    val playCorner by animateDpAsState(
        targetValue = if (playbackState.isPlaying) 24.dp else 40.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "play_morph_corner"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        aura.ambientTop.copy(alpha = 0.95f),
                        aura.ambientMid.copy(alpha = 0.88f),
                        ObsidianBackground
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(800f * (0.4f + glowDrift * 0.6f), 1900f)
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        aura.accent.copy(alpha = 0.24f),
                        Color.Transparent
                    ),
                    center = Offset(300f + glowDrift * 400f, 380f),
                    radius = 900f
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("now_playing_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: Dismiss pill, Sleep Timer status, More menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.12f)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("now_playing_dismiss")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Minimize player",
                            tint = Color.White
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (showLyricsMode) "SYNCED LYRICS" else "NOW PLAYING",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.68f),
                        letterSpacing = 1.4.sp
                    )
                    if (playbackState.sleepTimer.isActive) {
                        val label = if (playbackState.sleepTimer.stopAtEndOfTrack) {
                            "Sleep: End of Track"
                        } else {
                            "Sleep: ${formatDuration(playbackState.sleepTimer.remainingSeconds * 1000L)}"
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = aura.accent,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            text = song.album,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 180.dp)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.12f)
                ) {
                    IconButton(
                        onClick = { onOpenTrackMenu(song) },
                        modifier = Modifier.testTag("now_playing_more")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreHoriz,
                            contentDescription = "More song options",
                            tint = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Main Canvas: Apple Music Artwork Showcase OR Synced Lyrics View
            AnimatedContent(
                targetState = showLyricsMode,
                transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(220)) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "now_playing_mode"
            ) { lyricsVisible ->
                if (!lyricsVisible) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.9f)
                                .aspectRatio(1f)
                                .scale(artworkScale)
                                .shadow(
                                    elevation = if (playbackState.isPlaying) 28.dp else 12.dp,
                                    shape = RoundedCornerShape(30.dp),
                                    ambientColor = aura.accent,
                                    spotColor = aura.accent
                                )
                        ) {
                            AuraArtwork(
                                artworkUri = song.artworkUri,
                                contentDescription = "${song.title} album art",
                                shape = RoundedCornerShape(30.dp),
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Spacer(modifier = Modifier.height(26.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = song.artist,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Surface(
                                onClick = { onToggleFavorite(song) },
                                shape = CircleShape,
                                color = if (isFavorite) aura.accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.12f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isFavorite) aura.accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("now_playing_favorite")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                                        tint = if (isFavorite) aura.accent else Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    AppleMusicLyricsCanvas(
                        song = song,
                        lyrics = lyrics,
                        currentPositionMs = effectivePosMs,
                        accentColor = aura.accent,
                        onSeekToLine = onSeekTo,
                        onPickLrcFile = onPickLrcFile,
                        onOpenEditor = { showLyricsEditorDialog = true }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // PixelPlay Animated Wavy SeekBar + Apple Music tabular timecodes
            WavySeekBar(
                progress = progressFraction,
                isPlaying = playbackState.isPlaying,
                activeColor = Color.White,
                inactiveColor = Color.White.copy(alpha = 0.22f),
                thumbColor = Color.White,
                onSeekPreview = { fraction ->
                    scrubbingPositionMs = (fraction * durationMs).toLong()
                },
                onSeekFinished = { fraction ->
                    val target = (fraction * durationMs).toLong()
                    scrubbingPositionMs = -1L
                    onSeekTo(target)
                }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDuration(effectivePosMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.72f)
                )
                Text(
                    text = "-${formatDuration((durationMs - effectivePosMs).coerceAtLeast(0L))}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.72f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Primary Playback Controls Row (PixelPlay Expressive Morphing Center Button)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier.testTag("now_playing_shuffle")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = "Toggle shuffle",
                        tint = if (playbackState.shuffleEnabled) aura.accent else Color.White.copy(alpha = 0.62f),
                        modifier = Modifier.size(23.dp)
                    )
                }

                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier
                        .size(54.dp)
                        .testTag("now_playing_prev")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = "Previous track",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp)
                    )
                }

                Surface(
                    onClick = onTogglePlayPause,
                    shape = RoundedCornerShape(playCorner),
                    color = Color.White,
                    shadowElevation = 14.dp,
                    modifier = Modifier
                        .size(width = if (playbackState.isPlaying) 84.dp else 76.dp, height = 74.dp)
                        .testTag("now_playing_play_pause")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                            tint = ObsidianBackground,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier
                        .size(54.dp)
                        .testTag("now_playing_next")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = "Next track",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp)
                    )
                }

                IconButton(
                    onClick = onCycleRepeat,
                    modifier = Modifier.testTag("now_playing_repeat")
                ) {
                    Icon(
                        imageVector = if (playbackState.repeatMode == AuraRepeatMode.ONE) {
                            Icons.Filled.RepeatOne
                        } else {
                            Icons.Filled.Repeat
                        },
                        contentDescription = "Cycle repeat mode",
                        tint = if (playbackState.repeatMode != AuraRepeatMode.OFF) {
                            aura.accent
                        } else {
                            Color.White.copy(alpha = 0.62f)
                        },
                        modifier = Modifier.size(23.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Frosted Glass Bottom Utility Dock: Lyrics, Equalizer, Sleep Timer, Up Next Queue
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.11f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassDockButton(
                        icon = Icons.Filled.Lyrics,
                        label = "Lyrics",
                        isActive = showLyricsMode,
                        activeColor = aura.accent,
                        onClick = { showLyricsMode = !showLyricsMode },
                        modifier = Modifier.testTag("dock_lyrics_button")
                    )
                    GlassDockButton(
                        icon = Icons.Filled.Equalizer,
                        label = "EQ",
                        isActive = isEqEnabled,
                        activeColor = aura.accent,
                        onClick = onOpenEqualizer,
                        modifier = Modifier.testTag("dock_eq_button")
                    )
                    GlassDockButton(
                        icon = Icons.Filled.Bedtime,
                        label = "Timer",
                        isActive = playbackState.sleepTimer.isActive,
                        activeColor = aura.accent,
                        onClick = onOpenSleepTimer,
                        modifier = Modifier.testTag("dock_timer_button")
                    )
                    GlassDockButton(
                        icon = Icons.AutoMirrored.Filled.QueueMusic,
                        label = "Queue",
                        isActive = false,
                        activeColor = aura.accent,
                        onClick = onOpenQueue,
                        modifier = Modifier.testTag("dock_queue_button")
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }

    if (showLyricsEditorDialog) {
        CustomLyricsDialog(
            songTitle = song.title,
            onDismiss = { showLyricsEditorDialog = false },
            onSave = { text ->
                onSaveCustomLyrics(text)
                showLyricsEditorDialog = false
            }
        )
    }
}

@Composable
private fun AppleMusicLyricsCanvas(
    song: Song,
    lyrics: LyricsData?,
    currentPositionMs: Long,
    accentColor: Color,
    onSeekToLine: (Long) -> Unit,
    onPickLrcFile: () -> Unit,
    onOpenEditor: () -> Unit
) {
    val listState = rememberLazyListState()

    val activeIndex = remember(lyrics, currentPositionMs) {
        if (lyrics == null || !lyrics.isSynced || lyrics.lines.isEmpty()) {
            -1
        } else {
            lyrics.lines.indexOfLast { line ->
                val ts = line.timestampMs ?: Long.MAX_VALUE
                ts <= currentPositionMs + 200L
            }
        }
    }

    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0) {
            listState.animateScrollToItem(index = (activeIndex - 2).coerceAtLeast(0))
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Compact Apple Music header inside Lyrics Mode
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AuraArtwork(
                artworkUri = song.artworkUri,
                contentDescription = song.title,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(52.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (lyrics != null) {
                Surface(
                    onClick = onPickLrcFile,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = ".LRC",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (lyrics == null || lyrics.lines.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Filled.Lyrics,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.size(46.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "No Offline Lyrics Found",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Place a matching .lrc file beside this audio track, attach a local .lrc file, or paste lyrics manually.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.68f),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(22.dp))
                Button(
                    onClick = onPickLrcFile,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.White),
                    modifier = Modifier.testTag("attach_lrc_button")
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Attach .lrc / .txt File")
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onOpenEditor,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    modifier = Modifier.testTag("paste_lyrics_button")
                ) {
                    Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Paste Lyrics Manually")
                }
            }
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("lyrics_list")
            ) {
                itemsIndexed(lyrics.lines) { idx, line ->
                    val isCurrent = !lyrics.isSynced || idx == activeIndex
                    val isPast = lyrics.isSynced && idx < activeIndex
                    val lineAlpha = when {
                        isCurrent -> 1f
                        isPast -> 0.34f
                        else -> 0.52f
                    }
                    Text(
                        text = line.text,
                        style = if (isCurrent && lyrics.isSynced) {
                            MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                lineHeight = 34.sp
                            )
                        } else {
                            MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                lineHeight = 30.sp
                            )
                        },
                        color = Color.White.copy(alpha = lineAlpha),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = line.timestampMs != null) {
                                line.timestampMs?.let(onSeekToLine)
                            }
                            .padding(vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassDockButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (isActive) activeColor.copy(alpha = 0.28f) else Color.Transparent,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) Color.White else Color.White.copy(alpha = 0.78f),
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isActive) Color.White else Color.White.copy(alpha = 0.78f)
            )
        }
    }
}

@Composable
private fun CustomLyricsDialog(
    songTitle: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var lyricsInput by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Lyrics", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Paste plain lyrics or LRC timestamps (e.g., [00:15.00] First line) for \"$songTitle\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = lyricsInput,
                    onValueChange = { lyricsInput = it },
                    minLines = 6,
                    maxLines = 10,
                    placeholder = { Text("[00:12.00] Paste lyrics here...") },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(lyricsInput) },
                enabled = lyricsInput.isNotBlank(),
                shape = CircleShape
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
