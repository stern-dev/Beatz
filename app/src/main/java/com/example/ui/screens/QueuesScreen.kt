package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.example.R
import androidx.compose.material.icons.automirrored.filled.Sort
import com.example.data.local.CollectionSortOption
import com.example.data.local.QueueWithTracks
import com.example.data.local.TrackEntity
import com.example.data.lyrics.LrcParser
import com.example.data.repository.BeatzRepository
import com.example.ui.components.TrackRow
import com.example.ui.theme.glassBorderOnly
import com.example.ui.theme.glassContainerColor
import com.example.ui.theme.glassDialogColor
import com.example.ui.theme.glassDividerColor
import com.example.ui.theme.glassPanel

@Composable
fun QueuesScreen(
    queues: List<QueueWithTracks>,
    activeQueueId: Long,
    currentTrackId: Long?,
    isPlaying: Boolean,
    allTracksCount: Int,
    lyricsTrackIds: Set<Long>,
    onSwitchQueue: (Long) -> Unit,
    onCreateQueueClick: () -> Unit,
    onRenameQueueClick: (QueueWithTracks) -> Unit,
    onClearQueue: (Long) -> Unit,
    onDeleteQueue: (Long) -> Unit,
    onPlayQueueItemAt: (Int) -> Unit,
    onMoveTrack: (Int, Int) -> Unit,
    onRemoveTrack: (Int) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onEditInfo: (TrackEntity) -> Unit,
    onAddToPlaylist: (TrackEntity) -> Unit,
    onImportFolder: () -> Unit,
    onImportFiles: () -> Unit,
    onLoadDemoTracks: () -> Unit,
    onSaveAsPlaylist: (QueueWithTracks) -> Unit = {},
    onCloneQueue: (QueueWithTracks) -> Unit = {},
    onMergeQueueClick: (QueueWithTracks) -> Unit = {},
    onFindDuplicatesClick: (QueueWithTracks) -> Unit = {},
    onOpenHistoryClick: () -> Unit = {},
    onSortQueue: (QueueWithTracks, CollectionSortOption) -> Unit = { _, _ -> },
    compactListMode: Boolean = false,
    onJumpToAlbum: (String) -> Unit = {},
    onJumpToArtist: (String) -> Unit = {},
    onJumpToFolder: (String) -> Unit = {},
    onOpenFileInfo: (TrackEntity) -> Unit = {}
) {
    val activeQueue = queues.firstOrNull { it.queue.id == activeQueueId } ?: queues.firstOrNull()
    var reorderMode by remember { mutableStateOf(false) }
    var queueMenuExpanded by remember { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    // Live drag-and-drop state
    var draggingIndex by remember { mutableStateOf<Int?>(null) }
    var dragAccumulatedY by remember { mutableFloatStateOf(0f) }
    val rowHeightPx = with(LocalDensity.current) { 64.dp.toPx() }
    val haptics = LocalHapticFeedback.current

    Column(modifier = Modifier.fillMaxSize()) {
        // Horizontal multi-queue selector strip (up to 10 queues)
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(queues, key = { it.queue.id }) { q ->
                val selected = q.queue.id == activeQueue?.queue?.id
                Surface(
                    onClick = { onSwitchQueue(q.queue.id) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = if (selected) null else androidx.compose.foundation.BorderStroke(
                        1.dp, MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("queue_chip_${q.queue.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = q.queue.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = q.tracks.size.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (queues.size < BeatzRepository.MAX_QUEUES) {
                item(key = "add_queue") {
                    Surface(
                        onClick = onCreateQueueClick,
                        shape = RoundedCornerShape(10.dp),
                        color = glassContainerColor(MaterialTheme.colorScheme.surfaceContainer),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("create_queue_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "New queue",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${queues.size}/${BeatzRepository.MAX_QUEUES}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Active Queue Header Bar
        if (activeQueue != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeQueue.queue.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val savedPosText = if (activeQueue.tracks.isNotEmpty() && activeQueue.queue.lastPositionMs > 0L) {
                        " • Saved at ${LrcParser.formatDuration(activeQueue.queue.lastPositionMs)}"
                    } else ""
                    val reorderHint = if (reorderMode) " • Drag handles to reorder" else ""
                    Text(
                        text = "${activeQueue.tracks.size} track(s)$savedPosText$reorderHint",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (reorderMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (activeQueue.tracks.size > 1) {
                    IconButton(
                        onClick = { reorderMode = !reorderMode },
                        modifier = Modifier.testTag("toggle_reorder_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapVert,
                            contentDescription = "Reorder queue",
                            tint = if (reorderMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { queueMenuExpanded = true },
                        modifier = Modifier.testTag("queue_options_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Queue options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = queueMenuExpanded,
                        onDismissRequest = { queueMenuExpanded = false },
                        containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainerHigh),
                        modifier = Modifier.glassBorderOnly(RoundedCornerShape(4.dp))
                    ) {
                        DropdownMenuItem(
                            text = { Text("Rename Queue") },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                            onClick = {
                                queueMenuExpanded = false
                                onRenameQueueClick(activeQueue)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Save as Playlist") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null) },
                            enabled = activeQueue.tracks.isNotEmpty(),
                            onClick = {
                                queueMenuExpanded = false
                                onSaveAsPlaylist(activeQueue)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Clone Queue") },
                            leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                            onClick = {
                                queueMenuExpanded = false
                                onCloneQueue(activeQueue)
                            }
                        )
                        if (queues.size > 1) {
                            DropdownMenuItem(
                                text = { Text("Merge into Queue…") },
                                leadingIcon = { Icon(Icons.Default.MergeType, contentDescription = null) },
                                enabled = activeQueue.tracks.isNotEmpty(),
                                onClick = {
                                    queueMenuExpanded = false
                                    onMergeQueueClick(activeQueue)
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Find Duplicates") },
                            leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                            enabled = activeQueue.tracks.size > 1,
                            onClick = {
                                queueMenuExpanded = false
                                onFindDuplicatesClick(activeQueue)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Queue Undo History") },
                            leadingIcon = { Icon(Icons.Default.History, contentDescription = null) },
                            onClick = {
                                queueMenuExpanded = false
                                onOpenHistoryClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Sort Queue Permanently…") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null) },
                            enabled = activeQueue.tracks.size > 1,
                            onClick = {
                                queueMenuExpanded = false
                                sortMenuExpanded = true
                            }
                        )
                        HorizontalDivider(color = glassDividerColor())
                        DropdownMenuItem(
                            text = { Text("Clear Tracks") },
                            leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null) },
                            enabled = activeQueue.tracks.isNotEmpty(),
                            onClick = {
                                queueMenuExpanded = false
                                onClearQueue(activeQueue.queue.id)
                            }
                        )
                        if (queues.size > 1) {
                            DropdownMenuItem(
                                text = { Text("Delete Queue", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                },
                                onClick = {
                                    queueMenuExpanded = false
                                    onDeleteQueue(activeQueue.queue.id)
                                }
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false },
                        containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainerHigh),
                        modifier = Modifier.glassBorderOnly(RoundedCornerShape(4.dp))
                    ) {
                        CollectionSortOption.entries.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt.label) },
                                onClick = {
                                    sortMenuExpanded = false
                                    onSortQueue(activeQueue, opt)
                                }
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = glassDividerColor())

        // Content: Hero empty state OR queue tracks
        if (allTracksCount == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    OfflineHeroCard(
                        onImportFolder = onImportFolder,
                        onImportFiles = onImportFiles,
                        onLoadDemoTracks = onLoadDemoTracks
                    )
                }
            }
        } else if (activeQueue == null || activeQueue.tracks.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.GraphicEq,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "This queue is empty",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Browse Folders or All Songs to add tracks to \"${activeQueue?.queue?.name ?: "Queue"}\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onImportFolder) {
                        Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import Folder")
                    }
                    Button(
                        onClick = onImportFiles,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(Icons.Default.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Files")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                itemsIndexed(
                    items = activeQueue.tracks,
                    key = { idx, track -> "${activeQueue.queue.id}_${idx}_${track.id}" }
                ) { index, track ->
                    val isCurrent = track.id == currentTrackId && index == activeQueue.queue.activeTrackIndex ||
                        (currentTrackId == null && index == activeQueue.queue.activeTrackIndex)
                    val isDraggingThis = draggingIndex == index

                    val dragHandleMod = if (reorderMode) {
                        Modifier.pointerInput(activeQueue.queue.id, activeQueue.tracks.size, index) {
                            detectVerticalDragGestures(
                                onDragStart = {
                                    draggingIndex = index
                                    dragAccumulatedY = 0f
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                                onDragCancel = {
                                    draggingIndex = null
                                    dragAccumulatedY = 0f
                                },
                                onDragEnd = {
                                    draggingIndex = null
                                    dragAccumulatedY = 0f
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    val activeDragIdx = draggingIndex ?: return@detectVerticalDragGestures
                                    dragAccumulatedY += dragAmount
                                    if (dragAccumulatedY > rowHeightPx * 0.65f && activeDragIdx < activeQueue.tracks.lastIndex) {
                                        onMoveTrack(activeDragIdx, activeDragIdx + 1)
                                        draggingIndex = activeDragIdx + 1
                                        dragAccumulatedY -= rowHeightPx
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    } else if (dragAccumulatedY < -rowHeightPx * 0.65f && activeDragIdx > 0) {
                                        onMoveTrack(activeDragIdx, activeDragIdx - 1)
                                        draggingIndex = activeDragIdx - 1
                                        dragAccumulatedY += rowHeightPx
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            )
                        }
                    } else null

                    TrackRow(
                        track = track,
                        isActive = isCurrent,
                        isPlaying = isCurrent && isPlaying,
                        hasSyncedLyrics = track.id in lyricsTrackIds,
                        onClick = { onPlayQueueItemAt(index) },
                        showReorderControls = reorderMode,
                        isDragging = isDraggingThis,
                        dragHandleModifier = dragHandleMod,
                        canMoveUp = index > 0,
                        canMoveDown = index < activeQueue.tracks.lastIndex,
                        onMoveUp = { onMoveTrack(index, index - 1) },
                        onMoveDown = { onMoveTrack(index, index + 1) },
                        onRemove = { onRemoveTrack(index) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onToggleFavorite = { onToggleFavorite(track) },
                        onEditInfo = { onEditInfo(track) },
                        compact = compactListMode,
                        onJumpToAlbum = { onJumpToAlbum(track.displayAlbum) },
                        onJumpToArtist = { onJumpToArtist(track.displayArtist) },
                        onJumpToFolder = { onJumpToFolder(track.folderPath) },
                        onOpenFileInfo = { onOpenFileInfo(track) },
                        modifier = Modifier
                            .zIndex(if (isDraggingThis) 10f else 0f)
                            .graphicsLayer {
                                translationY = if (isDraggingThis) dragAccumulatedY else 0f
                                shadowElevation = if (isDraggingThis) 10f else 0f
                            }
                    )
                    HorizontalDivider(
                        color = glassDividerColor(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.padding(start = if (compactListMode) 62.dp else 74.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OfflineHeroCard(
    onImportFolder: () -> Unit,
    onImportFiles: () -> Unit,
    onLoadDemoTracks: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_hero_studio) else null

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .glassPanel(
                shape = RoundedCornerShape(16.dp),
                fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            ) {
                AsyncImage(
                    model = R.drawable.img_hero_studio,
                    contentDescription = "Beatz offline studio waveform",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Text(
                        text = "100% OFFLINE • ZERO CLOUD",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Your Music. Ten Queues.",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Pick local audio folders with automatic .lrc lyrics detection, add individual tracks, or load synthesized offline demo loops to test every feature right now.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onImportFolder,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("hero_import_folder_button")
                    ) {
                        Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import Folder")
                    }
                    OutlinedButton(
                        onClick = onImportFiles,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("hero_import_files_button")
                    ) {
                        Icon(Icons.Default.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Files")
                    }
                }

                Surface(
                    onClick = onLoadDemoTracks,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("load_demo_tracks_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Load Demo Tracks (Offline Synth Loops)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
