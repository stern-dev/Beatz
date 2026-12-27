package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PlaylistWithTracks
import com.example.data.local.SmartPlaylistType
import com.example.data.local.TrackEntity
import com.example.ui.components.TrackRow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.glassBorderOnly
import com.example.ui.theme.glassDialogColor
import com.example.ui.theme.glassDividerColor
import com.example.ui.theme.glassPanel

@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistWithTracks>,
    selectedPlaylistId: Long?,
    selectedSmartPlaylist: SmartPlaylistType?,
    favoriteTracks: List<TrackEntity>,
    recentlyPlayedTracks: List<TrackEntity>,
    mostPlayedTracks: List<TrackEntity>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    lyricsTrackIds: Set<Long>,
    onOpenPlaylist: (Long?) -> Unit,
    onOpenSmartPlaylist: (SmartPlaylistType?) -> Unit,
    onCreatePlaylistClick: () -> Unit,
    onRenamePlaylistClick: (PlaylistWithTracks) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onPlayTracksNow: (List<TrackEntity>, Int) -> Unit,
    onQueuePlaylist: (PlaylistWithTracks) -> Unit,
    onQueueTracks: (List<TrackEntity>, String) -> Unit,
    onRemoveFromPlaylist: (Long, Int) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onEditInfo: (TrackEntity) -> Unit,
    wrapSubtitle: String = "View your monthly & yearly listening stats",
    onOpenWrap: () -> Unit = {}
) {
    val activePlaylist = selectedPlaylistId?.let { id -> playlists.firstOrNull { it.playlist.id == id } }

    if (selectedSmartPlaylist != null) {
        val smartTracks = when (selectedSmartPlaylist) {
            SmartPlaylistType.FAVORITES -> favoriteTracks
            SmartPlaylistType.RECENTLY_PLAYED -> recentlyPlayedTracks
            SmartPlaylistType.MOST_PLAYED -> mostPlayedTracks
        }
        BackHandler { onOpenSmartPlaylist(null) }

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onOpenSmartPlaylist(null) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to playlists")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedSmartPlaylist.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${smartTracks.size} track(s) • Smart list",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { onQueueTracks(smartTracks, selectedSmartPlaylist.title) },
                    enabled = smartTracks.isNotEmpty()
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = "Add smart list to queue",
                        tint = if (smartTracks.isNotEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outline
                    )
                }
                IconButton(
                    onClick = { onPlayTracksNow(smartTracks, 0) },
                    enabled = smartTracks.isNotEmpty()
                ) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = "Play smart list",
                        tint = if (smartTracks.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    )
                }
            }
            HorizontalDivider(color = glassDividerColor())

            if (smartTracks.isEmpty()) {
                val emptyHint = when (selectedSmartPlaylist) {
                    SmartPlaylistType.FAVORITES -> "Tap the heart icon on any track in Now Playing or a track menu to add favorites."
                    SmartPlaylistType.RECENTLY_PLAYED -> "Songs you listen to will appear here automatically."
                    SmartPlaylistType.MOST_PLAYED -> "Your most replayed tracks will rank here automatically."
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("No songs yet", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = emptyHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    itemsIndexed(smartTracks, key = { idx, t -> "smart_${idx}_${t.id}" }) { index, track ->
                        TrackRow(
                            track = track,
                            isActive = track.id == currentTrackId,
                            isPlaying = track.id == currentTrackId && isPlaying,
                            hasSyncedLyrics = track.id in lyricsTrackIds,
                            onClick = { onPlayTracksNow(smartTracks, index) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onEditInfo = { onEditInfo(track) }
                        )
                        HorizontalDivider(
                            color = glassDividerColor(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            modifier = Modifier.padding(start = 74.dp)
                        )
                    }
                }
            }
        }
        return
    }

    if (activePlaylist != null) {
        BackHandler { onOpenPlaylist(null) }

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onOpenPlaylist(null) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to playlists")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activePlaylist.playlist.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${activePlaylist.tracks.size} track(s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { onQueuePlaylist(activePlaylist) }) {
                    Icon(
                        Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = "Add playlist to queue",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { onPlayTracksNow(activePlaylist.tracks, 0) },
                    enabled = activePlaylist.tracks.isNotEmpty()
                ) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = "Play playlist",
                        tint = if (activePlaylist.tracks.isNotEmpty()) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline
                    )
                }
            }
            HorizontalDivider(color = glassDividerColor())

            if (activePlaylist.tracks.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("No songs in this playlist", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tap the menu on any song in Queues, Folders, or All Songs to add it here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    itemsIndexed(activePlaylist.tracks, key = { idx, t -> "${idx}_${t.id}" }) { index, track ->
                        TrackRow(
                            track = track,
                            isActive = track.id == currentTrackId,
                            isPlaying = track.id == currentTrackId && isPlaying,
                            hasSyncedLyrics = track.id in lyricsTrackIds,
                            onClick = { onPlayTracksNow(activePlaylist.tracks, index) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onEditInfo = { onEditInfo(track) },
                            onRemove = { onRemoveFromPlaylist(activePlaylist.playlist.id, index) }
                        )
                        HorizontalDivider(
                            color = glassDividerColor(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            modifier = Modifier.padding(start = 74.dp)
                        )
                    }
                }
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${playlists.size} PLAYLIST(S)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onCreatePlaylistClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("create_playlist_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Playlist")
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Featured Monthly & Yearly Wrap entry card
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    )
                                )
                            )
                            .glassPanel(
                                shape = RoundedCornerShape(16.dp),
                                strong = true,
                                fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.1f),
                                fallbackBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            )
                            .clickable(onClick = onOpenWrap)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("playlists_open_wrap_card")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Monthly & Yearly Wrap",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = wrapSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Open Wrap",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Pinned Smart Playlists
                item {
                    Text(
                        text = "SMART LISTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SmartPlaylistCard(
                            title = "Favorites",
                            count = favoriteTracks.size,
                            icon = Icons.Default.Favorite,
                            onClick = { onOpenSmartPlaylist(SmartPlaylistType.FAVORITES) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("smart_playlist_favorites")
                        )
                        SmartPlaylistCard(
                            title = "Recent",
                            count = recentlyPlayedTracks.size,
                            icon = Icons.Default.History,
                            onClick = { onOpenSmartPlaylist(SmartPlaylistType.RECENTLY_PLAYED) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("smart_playlist_recent")
                        )
                        SmartPlaylistCard(
                            title = "Most Played",
                            count = mostPlayedTracks.size,
                            icon = Icons.Default.TrendingUp,
                            onClick = { onOpenSmartPlaylist(SmartPlaylistType.MOST_PLAYED) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("smart_playlist_most_played")
                        )
                    }
                }

                item {
                    Text(
                        text = "YOUR PLAYLISTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                if (playlists.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .glassPanel(
                                    shape = RoundedCornerShape(12.dp),
                                    fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                                    fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
                                )
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(38.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("No custom playlists yet", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Create one above to group tracks offline.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(playlists, key = { it.playlist.id }) { p ->
                        var menuOpen by remember { mutableStateOf(false) }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .glassPanel(
                                    shape = RoundedCornerShape(12.dp),
                                    fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                                    fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
                                )
                                .clickable { onOpenPlaylist(p.playlist.id) }
                                .testTag("playlist_card_${p.playlist.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = p.playlist.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${p.tracks.size} track(s)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onPlayTracksNow(p.tracks, 0) },
                                    enabled = p.tracks.isNotEmpty()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = "Play playlist",
                                        tint = if (p.tracks.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                    )
                                }
                                Box {
                                    IconButton(onClick = { menuOpen = true }) {
                                        Icon(Icons.Default.MoreVert, contentDescription = "Playlist options")
                                    }
                                    DropdownMenu(
                                        expanded = menuOpen,
                                        onDismissRequest = { menuOpen = false },
                                        containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainerHigh),
                                        modifier = Modifier.glassBorderOnly(RoundedCornerShape(4.dp))
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Rename") },
                                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                            onClick = {
                                                menuOpen = false
                                                onRenamePlaylistClick(p)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Send to Active Queue") },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                                            enabled = p.tracks.isNotEmpty(),
                                            onClick = {
                                                menuOpen = false
                                                onQueuePlaylist(p)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = {
                                                Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                            },
                                            onClick = {
                                                menuOpen = false
                                                onDeletePlaylist(p.playlist.id)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartPlaylistCard(
    title: String,
    count: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .glassPanel(
                shape = RoundedCornerShape(12.dp),
                fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$count tracks",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
