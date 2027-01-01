package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.local.FolderGroup
import com.example.data.local.TrackEntity
import com.example.ui.components.AutoScrollToActiveEffect
import com.example.ui.components.CollectionHeroHeader
import com.example.ui.components.TrackRow
import com.example.ui.theme.glassContainerColor
import com.example.ui.theme.glassDividerColor
import com.example.ui.theme.glassPanel

private data class FolderTreeNode(
    val fullPath: String,
    val name: String,
    val totalTracksCount: Int,
    val directTracksCount: Int,
    val allTracks: List<TrackEntity>
)

private fun normalizeFolderPath(raw: String): String =
    raw.trim().trim('/').replace(Regex("/+"), "/")

@Composable
fun FoldersScreen(
    folders: List<FolderGroup>,
    selectedFolderPath: String?,
    currentTrackId: Long?,
    isPlaying: Boolean,
    lyricsTrackIds: Set<Long>,
    hasSavedFolders: Boolean,
    onOpenFolder: (String?) -> Unit,
    onImportFolder: () -> Unit,
    onRescanFolders: () -> Unit,
    onPlayTracksNow: (List<TrackEntity>, Int) -> Unit,
    onQueueFolder: (FolderGroup) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onAddToPlaylist: (TrackEntity) -> Unit,
    onBulkAddToQueue: (List<TrackEntity>) -> Unit,
    onBulkAddToPlaylist: (List<TrackEntity>) -> Unit,
    onBulkEditTags: (List<TrackEntity>) -> Unit,
    onBulkDeleteTracks: (List<TrackEntity>) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onEditInfo: (TrackEntity) -> Unit,
    onDeleteTrack: (TrackEntity) -> Unit,
    onExcludeFolder: (FolderGroup) -> Unit = {},
    hasAudioPermission: Boolean = false,
    onScanDeviceMusic: () -> Unit = {},
    compactListMode: Boolean = false,
    onJumpToAlbum: (String) -> Unit = {},
    onJumpToArtist: (String) -> Unit = {},
    onOpenFileInfo: (TrackEntity) -> Unit = {}
) {
    val activeFolder = selectedFolderPath?.let { path -> folders.firstOrNull { it.folderPath == path } }
    var browsePrefix by remember { mutableStateOf("") }

    if (activeFolder != null) {
        var selectionMode by remember(activeFolder.folderPath) { mutableStateOf(false) }
        var selectedIds by remember(activeFolder.folderPath) { mutableStateOf(setOf<Long>()) }
        val selectedTracks = activeFolder.tracks.filter { it.id in selectedIds }

        BackHandler {
            if (selectionMode) {
                selectionMode = false
                selectedIds = emptySet()
            } else {
                onOpenFolder(null)
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (selectionMode) {
                            selectionMode = false
                            selectedIds = emptySet()
                        } else {
                            onOpenFolder(null)
                        }
                    },
                    modifier = Modifier.testTag("folder_back_button")
                ) {
                    Icon(
                        imageVector = if (selectionMode) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = if (selectionMode) "Exit selection" else "Back to folders",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (selectionMode) {
                    Text(
                        text = "${selectedIds.size} selected",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        selectedIds = if (selectedIds.size == activeFolder.tracks.size) emptySet()
                        else activeFolder.tracks.map { it.id }.toSet()
                    }) {
                        Text(if (selectedIds.size == activeFolder.tracks.size) "None" else "All")
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(onClick = { selectionMode = true }) {
                        Icon(
                            imageVector = Icons.Default.Checklist,
                            contentDescription = "Select tracks",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onExcludeFolder(activeFolder) },
                        modifier = Modifier.testTag("folder_exclude_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.VisibilityOff,
                            contentDescription = "Hide folder from library",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!selectionMode) {
                CollectionHeroHeader(
                    title = activeFolder.folderName,
                    subtitlePrefix = activeFolder.folderPath,
                    tracks = activeFolder.tracks,
                    fallbackIcon = Icons.Default.FolderOpen,
                    onPlayAll = { onPlayTracksNow(activeFolder.tracks, 0) },
                    onShufflePlay = {
                        if (activeFolder.tracks.isNotEmpty()) onPlayTracksNow(activeFolder.tracks.shuffled(), 0)
                    },
                    onQueueAll = { onQueueFolder(activeFolder) },
                    playButtonTestTag = "folder_play_all_button",
                    shuffleButtonTestTag = "folder_shuffle_button",
                    queueButtonTestTag = "folder_queue_all_button"
                )
            }

            val leafNormalized = remember(activeFolder.folderPath) {
                normalizeFolderPath(activeFolder.folderPath)
            }
            FolderBreadcrumbBar(
                currentPath = leafNormalized,
                hasTracks = activeFolder.tracks.isNotEmpty(),
                onNavigateTo = { targetPath ->
                    browsePrefix = targetPath
                    if (targetPath != leafNormalized) {
                        onOpenFolder(null)
                    }
                },
                onQueueScope = { onQueueFolder(activeFolder) },
                onPlayScope = { onPlayTracksNow(activeFolder.tracks, 0) },
                playButtonTestTag = "folder_crumb_play_button",
                queueButtonTestTag = "folder_crumb_queue_button"
            )

            AnimatedVisibility(visible = selectionMode && selectedIds.isNotEmpty()) {
                BulkSelectionBar(
                    onPlay = {
                        onPlayTracksNow(selectedTracks, 0)
                        selectionMode = false
                        selectedIds = emptySet()
                    },
                    onQueue = {
                        onBulkAddToQueue(selectedTracks)
                        selectionMode = false
                        selectedIds = emptySet()
                    },
                    onPlaylist = {
                        onBulkAddToPlaylist(selectedTracks)
                        selectionMode = false
                        selectedIds = emptySet()
                    },
                    onEditTags = {
                        onBulkEditTags(selectedTracks)
                        selectionMode = false
                        selectedIds = emptySet()
                    },
                    onDelete = {
                        onBulkDeleteTracks(selectedTracks)
                        selectionMode = false
                        selectedIds = emptySet()
                    }
                )
            }

            val folderListState = rememberLazyListState()
            val activeInFolderIdx = remember(activeFolder.tracks, currentTrackId) {
                if (currentTrackId == null) -1
                else activeFolder.tracks.indexOfFirst { it.id == currentTrackId }
            }
            AutoScrollToActiveEffect(
                listState = folderListState,
                scopeKey = activeFolder.folderPath,
                activeIndex = activeInFolderIdx,
                itemCount = activeFolder.tracks.size,
                enabled = !selectionMode,
                previousContextCount = 2
            )

            LazyColumn(
                state = folderListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                itemsIndexed(activeFolder.tracks, key = { _, t -> t.id }) { index, track ->
                    val isSelected = track.id in selectedIds
                    TrackRow(
                        track = track,
                        isActive = track.id == currentTrackId,
                        isPlaying = track.id == currentTrackId && isPlaying,
                        hasSyncedLyrics = track.id in lyricsTrackIds,
                        isSelectionMode = selectionMode,
                        isSelected = isSelected,
                        compact = compactListMode,
                        onClick = {
                            if (selectionMode) {
                                selectedIds = if (isSelected) selectedIds - track.id else selectedIds + track.id
                            } else {
                                onPlayTracksNow(activeFolder.tracks, index)
                            }
                        },
                        onLongClick = {
                            selectionMode = true
                            selectedIds = selectedIds + track.id
                        },
                        onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onToggleFavorite = { onToggleFavorite(track) },
                        onEditInfo = { onEditInfo(track) },
                        onDeleteFromLibrary = { onDeleteTrack(track) },
                        onJumpToAlbum = { onJumpToAlbum(track.displayAlbum) },
                        onJumpToArtist = { onJumpToArtist(track.displayArtist) },
                        onOpenFileInfo = { onOpenFileInfo(track) }
                    )
                }
            }
        }
    } else if (folders.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "No folders imported yet",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Scan all audio folders (including Downloads) with one permission prompt, or pick a subfolder to match .lrc lyrics.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onScanDeviceMusic,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("folders_scan_device_button")
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Scan Device Music")
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onImportFolder,
                modifier = Modifier.testTag("folders_empty_import_button")
            ) {
                Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Pick Subfolder (+ .lrc)")
            }
        }
    } else {
        // Compute nested subfolder hierarchy from folderPath segments
        val childSubfolders = remember(folders, browsePrefix) {
            val map = linkedMapOf<String, MutableList<TrackEntity>>()
            val directCounts = mutableMapOf<String, Int>()
            folders.forEach { fg ->
                val norm = normalizeFolderPath(fg.folderPath)
                if (browsePrefix.isEmpty()) {
                    val seg = norm.substringBefore('/').ifEmpty { fg.folderName }
                    val list = map.getOrPut(seg) { mutableListOf() }
                    list.addAll(fg.tracks)
                    if (!norm.contains('/')) directCounts[seg] = (directCounts[seg] ?: 0) + fg.tracks.size
                } else if (norm.startsWith("$browsePrefix/")) {
                    val remainder = norm.removePrefix("$browsePrefix/")
                    val seg = remainder.substringBefore('/')
                    val full = "$browsePrefix/$seg"
                    val list = map.getOrPut(full) { mutableListOf() }
                    list.addAll(fg.tracks)
                    if (!remainder.contains('/')) directCounts[full] = (directCounts[full] ?: 0) + fg.tracks.size
                }
            }
            map.entries.map { (fullPath, tracks) ->
                FolderTreeNode(
                    fullPath = fullPath,
                    name = fullPath.substringAfterLast('/'),
                    totalTracksCount = tracks.size,
                    directTracksCount = directCounts[fullPath] ?: 0,
                    allTracks = tracks
                )
            }.sortedBy { it.name.lowercase() }
        }

        val directFolderAtPrefix = remember(folders, browsePrefix) {
            if (browsePrefix.isEmpty()) null
            else folders.firstOrNull { normalizeFolderPath(it.folderPath) == browsePrefix }
        }

        val breadcrumbs = remember(browsePrefix) {
            if (browsePrefix.isEmpty()) emptyList()
            else {
                val parts = browsePrefix.split('/')
                parts.indices.map { i -> parts.take(i + 1).joinToString("/") to parts[i] }
            }
        }

        val scopeTracks = remember(childSubfolders) {
            childSubfolders.flatMap { it.allTracks }
        }
        val scopeLabel = remember(browsePrefix) {
            if (browsePrefix.isEmpty()) "All Folders" else browsePrefix.substringAfterLast('/')
        }

        if (browsePrefix.isNotEmpty()) {
            BackHandler {
                browsePrefix = if (browsePrefix.contains('/')) browsePrefix.substringBeforeLast('/') else ""
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            FolderBreadcrumbBar(
                currentPath = browsePrefix,
                hasTracks = scopeTracks.isNotEmpty(),
                onNavigateTo = { targetPath -> browsePrefix = targetPath },
                onQueueScope = {
                    if (scopeTracks.isNotEmpty()) {
                        onQueueFolder(FolderGroup(browsePrefix.ifEmpty { "All" }, scopeLabel, scopeTracks))
                    }
                },
                onPlayScope = {
                    if (scopeTracks.isNotEmpty()) {
                        onPlayTracksNow(scopeTracks, 0)
                    }
                },
                playButtonTestTag = "folders_scope_play_all_button",
                queueButtonTestTag = "folders_scope_queue_all_button"
            )

            if (hasSavedFolders || hasAudioPermission || browsePrefix.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (browsePrefix.isEmpty()) "${folders.size} FOLDER(S) • ${scopeTracks.size} TRACK(S)"
                        else "${childSubfolders.size} SUBFOLDER(S) • ${scopeTracks.size} TRACK(S)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (hasSavedFolders || hasAudioPermission) {
                        TextButton(
                            onClick = onRescanFolders,
                            modifier = Modifier.testTag("rescan_folders_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Rescan Folders", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(childSubfolders, key = { "node_${it.fullPath}" }) { node ->
                    val exactFolder = folders.firstOrNull { normalizeFolderPath(it.folderPath) == node.fullPath }
                    val hasChildren = folders.any { normalizeFolderPath(it.folderPath).startsWith("${node.fullPath}/") }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassPanel(
                                shape = RoundedCornerShape(12.dp),
                                fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                                fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
                            )
                            .clickable {
                                if (hasChildren) {
                                    browsePrefix = node.fullPath
                                } else if (exactFolder != null) {
                                    onOpenFolder(exactFolder.folderPath)
                                } else {
                                    browsePrefix = node.fullPath
                                }
                            }
                            .testTag("folder_card_${node.name}")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (hasChildren) Icons.Default.FolderOpen else Icons.Default.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = node.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (hasChildren) "${node.fullPath} • ${node.totalTracksCount} track(s) in subfolders"
                                    else "${node.fullPath} • ${node.totalTracksCount} track(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = {
                                    val fg = exactFolder ?: FolderGroup(node.fullPath, node.name, node.allTracks)
                                    onQueueFolder(fg)
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                    contentDescription = "Add folder to queue",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = { onPlayTracksNow(node.allTracks, 0) }) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Play folder",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }

                if (directFolderAtPrefix != null && directFolderAtPrefix.tracks.isNotEmpty()) {
                    item(key = "direct_header") {
                        Text(
                            text = "TRACKS IN ${directFolderAtPrefix.folderName.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    }
                    itemsIndexed(directFolderAtPrefix.tracks, key = { _, t -> "dt_${t.id}" }) { index, track ->
                        TrackRow(
                            track = track,
                            isActive = track.id == currentTrackId,
                            isPlaying = track.id == currentTrackId && isPlaying,
                            hasSyncedLyrics = track.id in lyricsTrackIds,
                            compact = compactListMode,
                            onClick = { onPlayTracksNow(directFolderAtPrefix.tracks, index) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onEditInfo = { onEditInfo(track) },
                            onDeleteFromLibrary = { onDeleteTrack(track) },
                            onJumpToAlbum = { onJumpToAlbum(track.displayAlbum) },
                            onJumpToArtist = { onJumpToArtist(track.displayArtist) },
                            onOpenFileInfo = { onOpenFileInfo(track) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderBreadcrumbBar(
    currentPath: String,
    hasTracks: Boolean,
    onNavigateTo: (String) -> Unit,
    onQueueScope: () -> Unit,
    onPlayScope: () -> Unit,
    playButtonTestTag: String,
    queueButtonTestTag: String
) {
    val crumbs = remember(currentPath) {
        if (currentPath.isEmpty()) emptyList()
        else {
            val parts = currentPath.split('/').filter { it.isNotBlank() }
            parts.indices.map { i -> parts.take(i + 1).joinToString("/") to parts[i] }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
            .testTag("folder_breadcrumb_bar"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LazyRow(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(end = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item(key = "crumb_root") {
                FilterChip(
                    selected = crumbs.isEmpty(),
                    onClick = { onNavigateTo("") },
                    label = { Text("All", maxLines = 1) },
                    modifier = Modifier.testTag("folder_breadcrumb_root")
                )
            }
            itemsIndexed(crumbs, key = { _, pair -> pair.first }) { idx, (fullPath, label) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    FilterChip(
                        selected = idx == crumbs.lastIndex,
                        onClick = { onNavigateTo(fullPath) },
                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("folder_breadcrumb_$label")
                    )
                }
            }
        }
        IconButton(
            onClick = onQueueScope,
            enabled = hasTracks,
            modifier = Modifier.testTag(queueButtonTestTag)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                contentDescription = "Add current folder to queue",
                tint = if (hasTracks) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outline
            )
        }
        IconButton(
            onClick = onPlayScope,
            enabled = hasTracks,
            modifier = Modifier.testTag(playButtonTestTag)
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Play current folder",
                tint = if (hasTracks) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
            )
        }
    }
}
