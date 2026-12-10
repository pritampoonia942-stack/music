package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.Album
import com.example.data.model.Song
import com.example.ui.components.AuraArtwork
import com.example.ui.components.EmptyOfflineLibraryCard
import com.example.ui.components.ExpressiveSectionHeader
import com.example.ui.components.GlassCardContainer
import com.example.ui.components.SongRowItem
import com.example.ui.theme.LocalAuraPalette
import java.util.Calendar

@Composable
fun HomeScreen(
    allSongs: List<Song>,
    albums: List<Album>,
    recentlyPlayed: List<Song>,
    favoriteSongs: List<Song>,
    favoriteIds: Set<String>,
    currentSongId: String?,
    isPlaying: Boolean,
    hasPermission: Boolean,
    isSleepTimerActive: Boolean,
    isEqEnabled: Boolean,
    bottomPadding: Dp,
    onRequestPermission: () -> Unit,
    onPickFiles: () -> Unit,
    onRescan: () -> Unit,
    onPlayQueue: (List<Song>, Int, Boolean) -> Unit,
    onSongMoreClick: (Song) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onOpenAlbum: (Album) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenThemeSheet: () -> Unit,
    onNavigateToLibrary: () -> Unit
) {
    val aura = LocalAuraPalette.current
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when (hour) {
            in 5..11 -> "Good Morning"
            in 12..16 -> "Good Afternoon"
            in 17..21 -> "Good Evening"
            else -> "Late Night Vibes"
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 12.dp,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // Editorial Apple Music Top Header with PixelPlay Action Pills
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AURAPLAY OFFLINE",
                        style = MaterialTheme.typography.labelMedium,
                        color = aura.accent,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                    ) {
                        IconButton(
                            onClick = onRescan,
                            modifier = Modifier.testTag("home_rescan_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Rescan offline songs",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                    ) {
                        IconButton(
                            onClick = onOpenThemeSheet,
                            modifier = Modifier.testTag("home_theme_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Palette,
                                contentDescription = "Appearance settings",
                                tint = aura.accent
                            )
                        }
                    }
                }
            }
        }

        // PixelPlay Expressive Bento Quick Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickBentoPill(
                        title = "Favorites",
                        subtitle = "${favoriteSongs.size} tracks",
                        icon = Icons.Filled.Favorite,
                        accentColor = aura.accent,
                        onClick = onOpenFavorites,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_bento_favorites")
                    )
                    QuickBentoPill(
                        title = "Equalizer",
                        subtitle = if (isEqEnabled) "Active" else "Off",
                        icon = Icons.Filled.Equalizer,
                        accentColor = aura.secondaryAccent,
                        onClick = onOpenEqualizer,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_bento_equalizer")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickBentoPill(
                        title = "Sleep Timer",
                        subtitle = if (isSleepTimerActive) "Running" else "Set timer",
                        icon = Icons.Filled.Bedtime,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        onClick = onOpenSleepTimer,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_bento_timer")
                    )
                    QuickBentoPill(
                        title = "Import Audio",
                        subtitle = "Pick files",
                        icon = Icons.Filled.FolderOpen,
                        accentColor = aura.accent,
                        onClick = onPickFiles,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_bento_import")
                    )
                }
            }
        }

        if (allSongs.isEmpty()) {
            item {
                EmptyOfflineLibraryCard(
                    hasPermission = hasPermission,
                    onRequestPermission = onRequestPermission,
                    onPickFiles = onPickFiles
                )
            }
        } else {
            // Hero Play All / Shuffle Banner (PixelPlay expressive pill geometry + Apple Music depth)
            item {
                val heroSong = recentlyPlayed.firstOrNull() ?: allSongs.first()
                GlassCardContainer(cornerRadius = 28.dp) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        aura.accent.copy(alpha = 0.24f),
                                        aura.secondaryAccent.copy(alpha = 0.16f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            AuraArtwork(
                                artworkUri = heroSong.artworkUri,
                                contentDescription = "${heroSong.title} artwork",
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.size(86.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${allSongs.size} Offline Tracks Ready",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = aura.accent,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Your Local Mix",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Surface(
                                        onClick = { onPlayQueue(allSongs, 0, true) },
                                        shape = CircleShape,
                                        color = aura.accent,
                                        modifier = Modifier.testTag("home_shuffle_all")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Shuffle,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Shuffle",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = Color.White
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = { onPlayQueue(allSongs, 0, false) },
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                                        modifier = Modifier.testTag("home_play_all")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.PlayArrow,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Text(
                                                text = "Play",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Recently Played Horizontal Strip
            if (recentlyPlayed.isNotEmpty()) {
                item {
                    ExpressiveSectionHeader(
                        title = "Recently Played",
                        subtitle = "Jump right back in"
                    )
                }
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(end = 6.dp)
                    ) {
                        itemsIndexed(recentlyPlayed.take(12), key = { _, s -> "recent_${s.id}" }) { idx, song ->
                            Column(
                                modifier = Modifier
                                    .width(136.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { onPlayQueue(recentlyPlayed, idx, false) }
                                    .testTag("recent_card_${song.id}")
                            ) {
                                AuraArtwork(
                                    artworkUri = song.artworkUri,
                                    contentDescription = "${song.title} artwork",
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = song.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Apple Music Editorial Album Carousel
            if (albums.isNotEmpty()) {
                item {
                    ExpressiveSectionHeader(
                        title = "Albums",
                        subtitle = "${albums.size} collections on device",
                        actionLabel = "See All",
                        onActionClick = onNavigateToLibrary
                    )
                }
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(end = 6.dp)
                    ) {
                        items(albums.take(10), key = { "home_album_${it.id}_${it.name}" }) { album ->
                            Column(
                                modifier = Modifier
                                    .width(156.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .clickable { onOpenAlbum(album) }
                                    .testTag("home_album_${album.id}")
                            ) {
                                AuraArtwork(
                                    artworkUri = album.artworkUri,
                                    contentDescription = "${album.name} album art",
                                    shape = RoundedCornerShape(22.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                )
                                Spacer(modifier = Modifier.height(9.dp))
                                Text(
                                    text = album.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = album.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Quick Picks Song List
            item {
                ExpressiveSectionHeader(
                    title = "Quick Picks",
                    subtitle = "From your offline storage",
                    actionLabel = "All Songs",
                    onActionClick = onNavigateToLibrary
                )
            }
            itemsIndexed(allSongs.take(10), key = { _, song -> "pick_${song.id}" }) { idx, song ->
                SongRowItem(
                    song = song,
                    isCurrentSong = song.id == currentSongId,
                    isPlaying = isPlaying && song.id == currentSongId,
                    isFavorite = song.id in favoriteIds,
                    onClick = { onPlayQueue(allSongs, idx, false) },
                    onMoreClick = { onSongMoreClick(song) },
                    onFavoriteClick = { onToggleFavorite(song) }
                )
            }
        }
    }
}

@Composable
private fun QuickBentoPill(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCardContainer(
        cornerRadius = 22.dp,
        onClick = onClick,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
