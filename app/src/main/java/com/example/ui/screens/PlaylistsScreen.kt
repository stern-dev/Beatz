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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import com.example.data.local.SmartPlaylistEntity
import com.example.data.power.SmartPlaylistEngine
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
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.automirrored.filled.Sort
import com.example.data.local.CollectionSortOption
import com.example.data.local.PlaylistWithTracks
import com.example.data.local.SmartPlaylistType
import androidx.compose.runtime.rememberCoroutineScope
import com.example.data.local.TrackEntity
import com.example.ui.components.AutoScrollToActiveEffect
import com.example.ui.components.CollectionHeroHeader
import com.example.ui.components.JumpToPlayingPill
import com.example.ui.components.TrackRow
import com.example.ui.components.rememberActiveTrackDirection
import kotlinx.coroutines.launch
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
    onOpenWrap: () -> Unit = {},
    smartPlaylists: List<SmartPlaylistEntity> = emptyList(),
    allLibraryTracks: List<TrackEntity> = emptyList(),
    onMoveTrackInPlaylist: (Long, Int, Int) -> Unit = { _, _, _ -> },
    onExportPlaylistM3u: (PlaylistWithTracks) -> Unit = {},
    onCreateSmartPlaylistClick: () -> Unit = {},
    onEditSmartPlaylistClick: (SmartPlaylistEntity) -> Unit = {},
    onDeleteSmartPlaylist: (Long) -> Unit = {},
    onSortPlaylist: (PlaylistWithTracks, CollectionSortOption) -> Unit = { _, _ -> },
    compactListMode: Boolean = false,
    onJumpToAlbum: (String) -> Unit = {},
    onJumpToArtist: (String) -> Unit = {},
    onJumpToFolder: (String) -> Unit = {},
    onOpenFileInfo: (TrackEntity) -> Unit = {}
) {
    var activeCustomSmartId by remember { mutableStateOf<Long?>(null) }
    val activeCustomSmart = activeCustomSmartId?.let { id -> smartPlaylists.firstOrNull { it.id == id } }
    val activePlaylist = selectedPlaylistId?.let { id -> playlists.firstOrNull { it.playlist.id == id } }

    if (activeCustomSmart != null) {
        val smartTracks = remember(activeCustomSmart, allLibraryTracks, lyricsTrackIds) {
            SmartPlaylistEngine.evaluate(activeCustomSmart, allLibraryTracks, lyricsTrackIds)
        }
        BackHandler { activeCustomSmartId = null }
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { activeCustomSmartId = null }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to playlists")
                }
                IconButton(onClick = { onEditSmartPlaylistClick(activeCustomSmart) }) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit rules", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            CollectionHeroHeader(
                title = activeCustomSmart.name,
                subtitlePrefix = "Smart Rules",
                tracks = smartTracks,
                fallbackIcon = Icons.Default.AutoAwesome,
                onPlayAll = { onPlayTracksNow(smartTracks, 0) },
                onShufflePlay = {
                    if (smartTracks.isNotEmpty()) onPlayTracksNow(smartTracks.shuffled(), 0)
                },
                onQueueAll = { onQueueTracks(smartTracks, activeCustomSmart.name) },
                playButtonTestTag = "smart_playlist_play_all_button",
                shuffleButtonTestTag = "smart_playlist_shuffle_button"
            )
            Spacer(modifier = Modifier.height(2.dp))
            if (smartTracks.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("No tracks match these rules", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tap the edit icon above to adjust your rules.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val smartListState = rememberLazyListState()
                val smartScope = rememberCoroutineScope()
                val smartActiveIdx = remember(smartTracks, currentTrackId) {
                    if (currentTrackId == null) -1 else smartTracks.indexOfFirst { it.id == currentTrackId }
                }
                AutoScrollToActiveEffect(
                    listState = smartListState,
                    scopeKey = "csmart_${activeCustomSmart.id}",
                    activeIndex = smartActiveIdx,
                    itemCount = smartTracks.size,
                    enabled = true,
                    previousContextCount = 2
                )
                val smartDirection = rememberActiveTrackDirection(
                    listState = smartListState,
                    activeIndex = smartActiveIdx,
                    itemCount = smartTracks.size
                )
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(
                        state = smartListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 72.dp)
                    ) {
                        itemsIndexed(smartTracks, key = { idx, t -> "csmart_${idx}_${t.id}" }) { index, track ->
                            TrackRow(
                                track = track,
                                isActive = track.id == currentTrackId,
                                isPlaying = track.id == currentTrackId && isPlaying,
                                hasSyncedLyrics = track.id in lyricsTrackIds,
                                compact = compactListMode,
                                onClick = { onPlayTracksNow(smartTracks, index) },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onEditInfo = { onEditInfo(track) },
                                onJumpToAlbum = { onJumpToAlbum(track.displayAlbum) },
                                onJumpToArtist = { onJumpToArtist(track.displayArtist) },
                                onJumpToFolder = { onJumpToFolder(track.folderPath) },
                                onOpenFileInfo = { onOpenFileInfo(track) }
                            )
                        }
                    }
                    JumpToPlayingPill(
                        visible = smartTracks.size > 5,
                        activeIndex = smartActiveIdx,
                        direction = smartDirection,
                        onClick = {
                            smartScope.launch {
                                val target = (smartActiveIdx - 2).coerceIn(0, smartTracks.lastIndex)
                                smartListState.animateScrollToItem(target)
                            }
                        },
                        testTag = "smart_playlist_jump_to_playing_pill",
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 14.dp)
                    )
                }
            }
        }
        return
    }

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
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onOpenSmartPlaylist(null) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to playlists")
                }
            }
            val smartIcon = when (selectedSmartPlaylist) {
                SmartPlaylistType.FAVORITES -> Icons.Default.Favorite
                SmartPlaylistType.RECENTLY_PLAYED -> Icons.Default.History
                SmartPlaylistType.MOST_PLAYED -> Icons.Default.TrendingUp
            }
            CollectionHeroHeader(
                title = selectedSmartPlaylist.title,
                subtitlePrefix = "Smart List",
                tracks = smartTracks,
                fallbackIcon = smartIcon,
                onPlayAll = { onPlayTracksNow(smartTracks, 0) },
                onShufflePlay = {
                    if (smartTracks.isNotEmpty()) onPlayTracksNow(smartTracks.shuffled(), 0)
                },
                onQueueAll = { onQueueTracks(smartTracks, selectedSmartPlaylist.title) },
                playButtonTestTag = "builtin_smart_play_all_button",
                shuffleButtonTestTag = "builtin_smart_shuffle_button"
            )
            Spacer(modifier = Modifier.height(2.dp))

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
                val builtinListState = rememberLazyListState()
                val builtinScope = rememberCoroutineScope()
                val builtinActiveIdx = remember(smartTracks, currentTrackId) {
                    if (currentTrackId == null) -1 else smartTracks.indexOfFirst { it.id == currentTrackId }
                }
                AutoScrollToActiveEffect(
                    listState = builtinListState,
                    scopeKey = "smart_${selectedSmartPlaylist.name}",
                    activeIndex = builtinActiveIdx,
                    itemCount = smartTracks.size,
                    enabled = true,
                    previousContextCount = 2
                )
                val builtinDirection = rememberActiveTrackDirection(
                    listState = builtinListState,
                    activeIndex = builtinActiveIdx,
                    itemCount = smartTracks.size
                )
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(
                        state = builtinListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 72.dp)
                    ) {
                        itemsIndexed(smartTracks, key = { idx, t -> "smart_${idx}_${t.id}" }) { index, track ->
                            TrackRow(
                                track = track,
                                isActive = track.id == currentTrackId,
                                isPlaying = track.id == currentTrackId && isPlaying,
                                hasSyncedLyrics = track.id in lyricsTrackIds,
                                compact = compactListMode,
                                onClick = { onPlayTracksNow(smartTracks, index) },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onEditInfo = { onEditInfo(track) },
                                onJumpToAlbum = { onJumpToAlbum(track.displayAlbum) },
                                onJumpToArtist = { onJumpToArtist(track.displayArtist) },
                                onJumpToFolder = { onJumpToFolder(track.folderPath) },
                                onOpenFileInfo = { onOpenFileInfo(track) }
                            )
                        }
                    }
                    JumpToPlayingPill(
                        visible = smartTracks.size > 5,
                        activeIndex = builtinActiveIdx,
                        direction = builtinDirection,
                        onClick = {
                            builtinScope.launch {
                                val target = (builtinActiveIdx - 2).coerceIn(0, smartTracks.lastIndex)
                                builtinListState.animateScrollToItem(target)
                            }
                        },
                        testTag = "builtin_smart_jump_to_playing_pill",
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 14.dp)
                    )
                }
            }
        }
        return
    }

    if (activePlaylist != null) {
        var reorderMode by remember(activePlaylist.playlist.id) { mutableStateOf(false) }
        var sortMenuExpanded by remember(activePlaylist.playlist.id) { mutableStateOf(false) }
        var draggingIndex by remember { mutableStateOf<Int?>(null) }
        var dragAccumulatedY by remember { mutableFloatStateOf(0f) }
        val rowHeightPx = with(LocalDensity.current) { 64.dp.toPx() }
        val haptics = LocalHapticFeedback.current

        BackHandler {
            if (reorderMode) reorderMode = false else onOpenPlaylist(null)
        }

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onOpenPlaylist(null) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to playlists")
                }
                Spacer(modifier = Modifier.weight(1f))
                if (activePlaylist.tracks.size > 1) {
                    Box {
                        IconButton(
                            onClick = { sortMenuExpanded = true },
                            modifier = Modifier.testTag("playlist_sort_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Sort,
                                contentDescription = "Sort playlist permanently",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false },
                            containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainerHigh),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            CollectionSortOption.entries.forEach { opt ->
                                DropdownMenuItem(
                                    text = { Text(opt.label) },
                                    onClick = {
                                        sortMenuExpanded = false
                                        onSortPlaylist(activePlaylist, opt)
                                    }
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = { reorderMode = !reorderMode },
                        modifier = Modifier.testTag("playlist_toggle_reorder_button")
                    ) {
                        Icon(
                            Icons.Default.SwapVert,
                            contentDescription = "Reorder playlist",
                            tint = if (reorderMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            CollectionHeroHeader(
                title = activePlaylist.playlist.name,
                subtitlePrefix = if (reorderMode) "Drag handles to reorder" else "Playlist",
                tracks = activePlaylist.tracks,
                fallbackIcon = Icons.AutoMirrored.Filled.PlaylistPlay,
                onPlayAll = { onPlayTracksNow(activePlaylist.tracks, 0) },
                onShufflePlay = {
                    if (activePlaylist.tracks.isNotEmpty()) onPlayTracksNow(activePlaylist.tracks.shuffled(), 0)
                },
                onQueueAll = { onQueuePlaylist(activePlaylist) },
                playButtonTestTag = "playlist_play_all_button",
                shuffleButtonTestTag = "playlist_shuffle_button",
                queueButtonTestTag = "playlist_queue_all_button"
            )
            Spacer(modifier = Modifier.height(2.dp))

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
                val playlistListState = rememberLazyListState()
                val playlistScope = rememberCoroutineScope()
                val playlistActiveIdx = remember(activePlaylist.tracks, currentTrackId) {
                    if (currentTrackId == null) -1 else activePlaylist.tracks.indexOfFirst { it.id == currentTrackId }
                }
                AutoScrollToActiveEffect(
                    listState = playlistListState,
                    scopeKey = "playlist_${activePlaylist.playlist.id}",
                    activeIndex = playlistActiveIdx,
                    itemCount = activePlaylist.tracks.size,
                    enabled = !reorderMode,
                    previousContextCount = 2
                )
                val playlistDirection = rememberActiveTrackDirection(
                    listState = playlistListState,
                    activeIndex = playlistActiveIdx,
                    itemCount = activePlaylist.tracks.size
                )
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(
                        state = playlistListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 72.dp)
                    ) {
                        itemsIndexed(activePlaylist.tracks, key = { idx, t -> "${idx}_${t.id}" }) { index, track ->
                            val isDragging = draggingIndex == index
                            val dragMod = if (reorderMode) {
                                Modifier.pointerInput(activePlaylist.tracks.size, index) {
                                    detectVerticalDragGestures(
                                        onDragStart = {
                                            draggingIndex = index
                                            dragAccumulatedY = 0f
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onVerticalDrag = { change, dragAmount ->
                                            change.consume()
                                            dragAccumulatedY += dragAmount
                                            val cur = draggingIndex ?: return@detectVerticalDragGestures
                                            if (dragAccumulatedY > rowHeightPx * 0.65f && cur < activePlaylist.tracks.lastIndex) {
                                                onMoveTrackInPlaylist(activePlaylist.playlist.id, cur, cur + 1)
                                                draggingIndex = cur + 1
                                                dragAccumulatedY -= rowHeightPx
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            } else if (dragAccumulatedY < -rowHeightPx * 0.65f && cur > 0) {
                                                onMoveTrackInPlaylist(activePlaylist.playlist.id, cur, cur - 1)
                                                draggingIndex = cur - 1
                                                dragAccumulatedY += rowHeightPx
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        },
                                        onDragEnd = {
                                            draggingIndex = null
                                            dragAccumulatedY = 0f
                                        },
                                        onDragCancel = {
                                            draggingIndex = null
                                            dragAccumulatedY = 0f
                                        }
                                    )
                                }
                            } else Modifier
                            Box(
                                modifier = Modifier
                                    .zIndex(if (isDragging) 1f else 0f)
                                    .graphicsLayer {
                                        translationY = if (isDragging) dragAccumulatedY else 0f
                                        scaleX = if (isDragging) 1.02f else 1f
                                        scaleY = if (isDragging) 1.02f else 1f
                                    }
                            ) {
                                TrackRow(
                                    track = track,
                                    isActive = track.id == currentTrackId,
                                    isPlaying = track.id == currentTrackId && isPlaying,
                                    hasSyncedLyrics = track.id in lyricsTrackIds,
                                    compact = compactListMode,
                                    showReorderControls = reorderMode,
                                    canMoveUp = index > 0,
                                    canMoveDown = index < activePlaylist.tracks.lastIndex,
                                    dragHandleModifier = dragMod,
                                    onMoveUp = { onMoveTrackInPlaylist(activePlaylist.playlist.id, index, index - 1) },
                                    onMoveDown = { onMoveTrackInPlaylist(activePlaylist.playlist.id, index, index + 1) },
                                    onClick = { if (!reorderMode) onPlayTracksNow(activePlaylist.tracks, index) },
                                    onToggleFavorite = { onToggleFavorite(track) },
                                    onEditInfo = { onEditInfo(track) },
                                    onRemove = { onRemoveFromPlaylist(activePlaylist.playlist.id, index) },
                                    onJumpToAlbum = { onJumpToAlbum(track.displayAlbum) },
                                    onJumpToArtist = { onJumpToArtist(track.displayArtist) },
                                    onJumpToFolder = { onJumpToFolder(track.folderPath) },
                                    onOpenFileInfo = { onOpenFileInfo(track) }
                                )
                            }
                        }
                    }
                    JumpToPlayingPill(
                        visible = !reorderMode && activePlaylist.tracks.size > 5,
                        activeIndex = playlistActiveIdx,
                        direction = playlistDirection,
                        onClick = {
                            playlistScope.launch {
                                val target = (playlistActiveIdx - 2).coerceIn(0, activePlaylist.tracks.lastIndex)
                                playlistListState.animateScrollToItem(target)
                            }
                        },
                        testTag = "playlist_jump_to_playing_pill",
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 14.dp)
                    )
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
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Featured Monthly & Yearly Wrap entry card
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    )
                                )
                            )
                            .glassPanel(
                                shape = RoundedCornerShape(18.dp),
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
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "RULE-BASED SMART LISTS (${smartPlaylists.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        androidx.compose.material3.TextButton(
                            onClick = onCreateSmartPlaylistClick,
                            modifier = Modifier.testTag("create_smart_list_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("New Rule")
                        }
                    }
                }

                items(smartPlaylists, key = { "rule_${it.id}" }) { sp ->
                    var spMenu by remember { mutableStateOf(false) }
                    val config = remember(sp.rulesJson) {
                        SmartPlaylistEngine.decodeConfig(sp.rulesJson)
                    }
                    val matchCount = remember(sp, allLibraryTracks, lyricsTrackIds) {
                        SmartPlaylistEngine.evaluate(sp, allLibraryTracks, lyricsTrackIds).size
                    }
                    val meta = config.metaSummary()
                    val subtitleText = buildString {
                        append("$matchCount match(es) • ${if (sp.matchAll) "Match all" else "Match any"}")
                        if (meta.isNotEmpty()) append(" • $meta")
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassPanel(
                                shape = RoundedCornerShape(12.dp),
                                fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                                fallbackBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            )
                            .clickable { activeCustomSmartId = sp.id }
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sp.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = subtitleText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box {
                                IconButton(onClick = { spMenu = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Smart list options")
                                }
                                DropdownMenu(
                                    expanded = spMenu,
                                    onDismissRequest = { spMenu = false },
                                    containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainerHigh),
                                    modifier = Modifier.glassBorderOnly(RoundedCornerShape(16.dp))
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Edit Rules") },
                                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                        onClick = { spMenu = false; onEditSmartPlaylistClick(sp) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                        onClick = { spMenu = false; onDeleteSmartPlaylist(sp.id) }
                                    )
                                }
                            }
                        }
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
                                        modifier = Modifier.glassBorderOnly(RoundedCornerShape(16.dp))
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
                                            text = { Text("Shuffle Track Order") },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null) },
                                            enabled = p.tracks.size > 1,
                                            onClick = {
                                                menuOpen = false
                                                onSortPlaylist(p, CollectionSortOption.SHUFFLE)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Export as M3U") },
                                            leadingIcon = { Icon(Icons.Default.FileDownload, contentDescription = null) },
                                            enabled = p.tracks.isNotEmpty(),
                                            onClick = {
                                                menuOpen = false
                                                onExportPlaylistM3u(p)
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
