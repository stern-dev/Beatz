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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewHeadline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TrackEntity
import com.example.data.local.TrackSortOption
import com.example.ui.components.AlphabetFastScrollbar
import com.example.ui.components.ArtworkImage
import com.example.ui.components.AutoScrollToActiveEffect
import com.example.ui.components.CollectionHeroHeader
import com.example.ui.components.TrackRow
import com.example.ui.components.buildAlphabetIndex
import com.example.ui.components.formatCollectionDuration
import com.example.ui.theme.glassContainerColor
import com.example.ui.theme.glassDividerColor
import com.example.ui.theme.glassPanel

private enum class SongsBrowseMode(val label: String) {
    TRACKS("Tracks"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    GENRES("Genres"),
    YEARS("Release Years")
}

private data class AlbumSummary(
    val name: String,
    val artist: String,
    val artworkUri: String?,
    val initials: String,
    val tracks: List<TrackEntity>
)

private data class ArtistSummary(
    val name: String,
    val artworkUri: String?,
    val initials: String,
    val albumCount: Int,
    val tracks: List<TrackEntity>
)

private data class GroupSummary(
    val name: String,
    val tracks: List<TrackEntity>
)

@Composable
fun AllSongsScreen(
    allTracksCount: Int,
    filteredTracks: List<TrackEntity>,
    searchQuery: String,
    sortOption: TrackSortOption,
    sortAscending: Boolean,
    availableArtists: List<String>,
    availableAlbums: List<String>,
    selectedArtistFilter: String?,
    selectedAlbumFilter: String?,
    currentTrackId: Long?,
    isPlaying: Boolean,
    lyricsTrackIds: Set<Long>,
    onSearchChange: (String) -> Unit,
    onSelectSort: (TrackSortOption) -> Unit,
    onSelectArtistFilter: (String?) -> Unit,
    onSelectAlbumFilter: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onPlayTracksNow: (List<TrackEntity>, Int) -> Unit,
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
    onImportFiles: () -> Unit,
    onLoadDemoTracks: () -> Unit,
    compactListMode: Boolean = false,
    onToggleCompactList: () -> Unit = {},
    onJumpToAlbum: (String) -> Unit = {},
    onJumpToArtist: (String) -> Unit = {},
    onJumpToFolder: (String) -> Unit = {},
    onOpenFileInfo: (TrackEntity) -> Unit = {}
) {
    var browseMode by remember { mutableStateOf(SongsBrowseMode.TRACKS) }
    var drillAlbumName by remember { mutableStateOf<String?>(null) }
    var drillArtistName by remember { mutableStateOf<String?>(null) }
    var drillGenreName by remember { mutableStateOf<String?>(null) }
    var drillYearName by remember { mutableStateOf<String?>(null) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var showFilterChips by remember { mutableStateOf(false) }

    val albums = remember(filteredTracks) {
        filteredTracks
            .groupBy { it.displayAlbum }
            .entries
            .sortedBy { it.key.lowercase() }
            .map { (albumName, tracks) ->
                val rep = tracks.firstOrNull { !it.artworkUri.isNullOrBlank() } ?: tracks.first()
                AlbumSummary(
                    name = albumName,
                    artist = tracks.map { it.displayArtist }.distinct().let { list ->
                        if (list.size == 1) list.first() else "${list.size} artists"
                    },
                    artworkUri = rep.artworkUri,
                    initials = rep.initials,
                    tracks = tracks.sortedBy { it.displayTitle.lowercase() }
                )
            }
    }

    val artists = remember(filteredTracks) {
        filteredTracks
            .groupBy { it.displayArtist }
            .entries
            .sortedBy { it.key.lowercase() }
            .map { (artistName, tracks) ->
                val rep = tracks.firstOrNull { !it.artworkUri.isNullOrBlank() } ?: tracks.first()
                ArtistSummary(
                    name = artistName,
                    artworkUri = rep.artworkUri,
                    initials = rep.initials,
                    albumCount = tracks.map { it.displayAlbum }.distinct().size,
                    tracks = tracks.sortedBy { it.displayTitle.lowercase() }
                )
            }
    }

    val genres = remember(filteredTracks) {
        filteredTracks
            .groupBy { it.displayGenre.ifBlank { "Unspecified Genre" } }
            .entries
            .sortedBy { if (it.key == "Unspecified Genre") "zzz" else it.key.lowercase() }
            .map { (name, tracks) -> GroupSummary(name, tracks.sortedBy { it.displayTitle.lowercase() }) }
    }

    val years = remember(filteredTracks) {
        filteredTracks
            .groupBy { it.displayYear?.toString() ?: "Unknown Year" }
            .entries
            .sortedByDescending { it.key.toIntOrNull() ?: -1 }
            .map { (name, tracks) -> GroupSummary(name, tracks.sortedBy { it.displayTitle.lowercase() }) }
    }

    val activeDrillAlbum = drillAlbumName?.let { name -> albums.firstOrNull { it.name == name } }
    val activeDrillArtist = drillArtistName?.let { name -> artists.firstOrNull { it.name == name } }
    val activeDrillGenre = drillGenreName?.let { name -> genres.firstOrNull { it.name == name } }
    val activeDrillYear = drillYearName?.let { name -> years.firstOrNull { it.name == name } }

    // Drill-down track list view for an Album, Artist, Genre, or Year
    if (activeDrillAlbum != null || activeDrillArtist != null || activeDrillGenre != null || activeDrillYear != null) {
        val headerTitle = activeDrillAlbum?.name ?: activeDrillArtist?.name ?: activeDrillGenre?.name ?: activeDrillYear!!.name
        val headerSubtitle = when {
            activeDrillAlbum != null -> "${activeDrillAlbum.artist} • ${activeDrillAlbum.tracks.size} track(s)"
            activeDrillArtist != null -> "${activeDrillArtist.albumCount} album(s) • ${activeDrillArtist.tracks.size} track(s)"
            activeDrillGenre != null -> "Genre • ${activeDrillGenre.tracks.size} track(s)"
            else -> "Release Year • ${activeDrillYear!!.tracks.size} track(s)"
        }
        val headerArt = activeDrillAlbum?.artworkUri ?: activeDrillArtist?.artworkUri
            ?: (activeDrillGenre?.tracks ?: activeDrillYear?.tracks)?.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri
        val headerInitials = activeDrillAlbum?.initials ?: activeDrillArtist?.initials
            ?: headerTitle.take(2).uppercase()
        val drillTracks = activeDrillAlbum?.tracks ?: activeDrillArtist?.tracks
            ?: activeDrillGenre?.tracks ?: activeDrillYear!!.tracks
        val selectedDrillTracks = drillTracks.filter { it.id in selectedIds }

        BackHandler {
            if (selectionMode) {
                selectionMode = false
                selectedIds = emptySet()
            } else {
                drillAlbumName = null
                drillArtistName = null
                drillGenreName = null
                drillYearName = null
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = {
                        if (selectionMode) {
                            selectionMode = false
                            selectedIds = emptySet()
                        } else {
                            drillAlbumName = null
                            drillArtistName = null
                            drillGenreName = null
                            drillYearName = null
                        }
                    },
                    modifier = Modifier.testTag("songs_drill_back_button")
                ) {
                    Icon(
                        imageVector = if (selectionMode) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = if (selectionMode) "Exit selection" else "Back",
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
                        selectedIds = if (selectedIds.size == drillTracks.size) emptySet()
                        else drillTracks.map { it.id }.toSet()
                    }) {
                        Text(if (selectedIds.size == drillTracks.size) "None" else "All")
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        selectionMode = true
                        selectedIds = emptySet()
                    }) {
                        Icon(
                            imageVector = Icons.Default.Checklist,
                            contentDescription = "Select tracks",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!selectionMode) {
                val prefixText = when {
                    activeDrillAlbum != null -> activeDrillAlbum.artist
                    activeDrillArtist != null -> "${activeDrillArtist.albumCount} album(s)"
                    activeDrillGenre != null -> "Genre"
                    else -> "Release Year"
                }
                CollectionHeroHeader(
                    title = headerTitle,
                    subtitlePrefix = prefixText,
                    tracks = drillTracks,
                    artworkUri = headerArt,
                    initials = headerInitials,
                    circularArtwork = activeDrillArtist != null,
                    onPlayAll = { onPlayTracksNow(drillTracks, 0) },
                    onShufflePlay = {
                        if (drillTracks.isNotEmpty()) onPlayTracksNow(drillTracks.shuffled(), 0)
                    },
                    playButtonTestTag = "songs_drill_play_all_button",
                    shuffleButtonTestTag = "songs_drill_shuffle_button"
                )
            }

            AnimatedVisibility(visible = selectionMode && selectedIds.isNotEmpty()) {
                BulkSelectionBar(
                    onPlay = {
                        onPlayTracksNow(selectedDrillTracks, 0)
                        selectionMode = false
                        selectedIds = emptySet()
                    },
                    onQueue = {
                        onBulkAddToQueue(selectedDrillTracks)
                        selectionMode = false
                        selectedIds = emptySet()
                    },
                    onPlaylist = {
                        onBulkAddToPlaylist(selectedDrillTracks)
                        selectionMode = false
                        selectedIds = emptySet()
                    },
                    onEditTags = {
                        onBulkEditTags(selectedDrillTracks)
                        selectionMode = false
                        selectedIds = emptySet()
                    },
                    onDelete = {
                        onBulkDeleteTracks(selectedDrillTracks)
                        selectionMode = false
                        selectedIds = emptySet()
                    }
                )
            }

            val drillListState = rememberLazyListState()
            val activeInDrillIdx = remember(drillTracks, currentTrackId) {
                if (currentTrackId == null) -1
                else drillTracks.indexOfFirst { it.id == currentTrackId }
            }
            AutoScrollToActiveEffect(
                listState = drillListState,
                scopeKey = headerTitle,
                activeIndex = activeInDrillIdx,
                itemCount = drillTracks.size,
                enabled = !selectionMode,
                previousContextCount = 2
            )
            val drillLetterIndex = remember(drillTracks) {
                if (drillTracks.size >= 10) buildAlphabetIndex(drillTracks) { it.displayTitle }
                else emptyList()
            }
            val showDrillAz = drillLetterIndex.size >= 3

            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = drillListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        end = if (showDrillAz) 28.dp else 0.dp,
                        bottom = 16.dp
                    )
                ) {
                    itemsIndexed(drillTracks, key = { _, t -> t.id }) { index, track ->
                        val isSelected = track.id in selectedIds
                        TrackRow(
                            track = track,
                            isActive = track.id == currentTrackId,
                            isPlaying = track.id == currentTrackId && isPlaying,
                            hasSyncedLyrics = track.id in lyricsTrackIds,
                            isSelectionMode = selectionMode,
                            isSelected = isSelected,
                            onClick = {
                                if (selectionMode) {
                                    selectedIds = if (isSelected) selectedIds - track.id else selectedIds + track.id
                                } else {
                                    onPlayTracksNow(drillTracks, index)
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
                            compact = compactListMode,
                            onJumpToAlbum = { onJumpToAlbum(track.displayAlbum) },
                            onJumpToArtist = { onJumpToArtist(track.displayArtist) },
                            onJumpToFolder = { onJumpToFolder(track.folderPath) },
                            onOpenFileInfo = { onOpenFileInfo(track) }
                        )
                    }
                }

                if (showDrillAz) {
                    AlphabetFastScrollbar(
                        listState = drillListState,
                        letterIndexMap = drillLetterIndex,
                        testTag = "drill_az_fast_scroller",
                        minLetters = 3
                    )
                }
            }
        }
        return
    }

    val selectedTracks = filteredTracks.filter { it.id in selectedIds }
    val hasActiveFilters = selectedArtistFilter != null || selectedAlbumFilter != null

    Column(modifier = Modifier.fillMaxSize()) {
        if (searchQuery.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = true,
                    onClick = { onSearchChange("") },
                    label = {
                        Text(
                            text = "Filter: $searchQuery",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear filter",
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
                        selectedTrailingIconColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("songs_active_query_chip")
                )
            }
        }

        if (allTracksCount > 0) {
            // Scrollable mode switcher: Tracks | Albums | Artists | Genres | Years
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .glassPanel(
                        shape = RoundedCornerShape(12.dp),
                        strong = true,
                        fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
                    )
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(SongsBrowseMode.entries) { mode ->
                    val selected = browseMode == mode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable {
                                browseMode = mode
                                selectionMode = false
                                selectedIds = emptySet()
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                            .testTag("songs_mode_${mode.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (allTracksCount > 0 && browseMode == SongsBrowseMode.TRACKS) {
            // Sort chips row + Filter toggle
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(TrackSortOption.entries) { option ->
                    val selected = option == sortOption
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectSort(option) },
                        label = { Text(option.label, style = MaterialTheme.typography.labelSmall) },
                        border = null,
                        trailingIcon = if (selected) {
                            {
                                Icon(
                                    imageVector = if (sortAscending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                                    contentDescription = if (sortAscending) "Ascending" else "Descending",
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                            selectedTrailingIconColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("sort_chip_${option.name.lowercase()}")
                    )
                }
                item {
                    FilterChip(
                        selected = showFilterChips || hasActiveFilters,
                        onClick = { showFilterChips = !showFilterChips },
                        label = {
                            Text(
                                text = if (hasActiveFilters) "Filtered" else "Filter",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        border = null,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = "Toggle artist and album filters",
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("songs_filter_toggle_chip")
                    )
                }
                item {
                    FilterChip(
                        selected = compactListMode,
                        onClick = onToggleCompactList,
                        label = {
                            Text(
                                text = if (compactListMode) "Compact" else "Roomy",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (compactListMode) Icons.Default.ViewHeadline else Icons.Default.ViewAgenda,
                                contentDescription = "Toggle list density",
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("songs_compact_toggle_chip")
                    )
                }
            }

            AnimatedVisibility(visible = showFilterChips || hasActiveFilters) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (availableArtists.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item {
                                Text(
                                    text = "ARTIST:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            items(availableArtists) { artist ->
                                val selected = artist == selectedArtistFilter
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectArtistFilter(if (selected) null else artist) },
                                    label = { Text(artist, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                    )
                                )
                            }
                        }
                    }
                    if (availableAlbums.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item {
                                Text(
                                    text = "ALBUM:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            items(availableAlbums) { album ->
                                val selected = album == selectedAlbumFilter
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectAlbumFilter(if (selected) null else album) },
                                    label = { Text(album, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val durLabel = remember(filteredTracks) { formatCollectionDuration(filteredTracks) }
                Text(
                    text = if (selectionMode) "${selectedIds.size} SELECTED"
                    else if (durLabel.isNotBlank()) "${filteredTracks.size} OF $allTracksCount • $durLabel"
                    else "${filteredTracks.size} OF $allTracksCount TRACKS",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selectionMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectionMode) {
                        TextButton(onClick = {
                            selectedIds = if (selectedIds.size == filteredTracks.size) emptySet()
                            else filteredTracks.map { it.id }.toSet()
                        }) {
                            Text(if (selectedIds.size == filteredTracks.size) "None" else "All")
                        }
                        IconButton(onClick = {
                            selectionMode = false
                            selectedIds = emptySet()
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Exit multi-select")
                        }
                    } else if (filteredTracks.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                selectionMode = true
                                selectedIds = emptySet()
                            },
                            modifier = Modifier.testTag("songs_multiselect_button")
                        ) {
                            Icon(
                                Icons.Default.Checklist,
                                contentDescription = "Multi-select tracks",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = { onPlayTracksNow(filteredTracks, 0) },
                            modifier = Modifier.testTag("songs_play_all_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Play All", style = MaterialTheme.typography.labelLarge)
                        }
                        IconButton(
                            onClick = { onPlayTracksNow(filteredTracks.shuffled(), 0) },
                            modifier = Modifier.testTag("songs_shuffle_all_button")
                        ) {
                            Icon(
                                Icons.Default.Shuffle,
                                contentDescription = "Shuffle play all",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
        }

        // Bulk action bar when multi-selecting
        AnimatedVisibility(visible = browseMode == SongsBrowseMode.TRACKS && selectionMode && selectedIds.isNotEmpty()) {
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

        if (allTracksCount == 0) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.AudioFile,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text("Library is empty", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Import local MP3, FLAC, WAV, OGG, or M4A tracks or start with demo loops.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onImportFiles,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text("Add Audio Files")
                    }
                    TextButton(onClick = onLoadDemoTracks) {
                        Text("Load Demo")
                    }
                }
            }
        } else if (filteredTracks.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (searchQuery.isNotBlank()) "No matches for \"$searchQuery\"" else "No tracks match selected filters",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(onClick = {
                    onSearchChange("")
                    onClearFilters()
                }) {
                    Text("Clear Search & Filters")
                }
            }
        } else {
            when (browseMode) {
                SongsBrowseMode.TRACKS -> {
                    val listState = rememberLazyListState()
                    val azEligible = sortOption == TrackSortOption.TITLE || sortOption == TrackSortOption.ARTIST
                    val letterIndexMap = remember(filteredTracks, sortOption, azEligible) {
                        if (!azEligible) emptyList()
                        else buildAlphabetIndex(filteredTracks) { t ->
                            if (sortOption == TrackSortOption.ARTIST) t.displayArtist else t.displayTitle
                        }
                    }
                    val showAzRail = azEligible && letterIndexMap.size >= 2

                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                end = if (showAzRail) 28.dp else 0.dp,
                                bottom = 16.dp
                            )
                        ) {
                            itemsIndexed(filteredTracks, key = { _, t -> t.id }) { index, track ->
                                val isSelected = track.id in selectedIds
                                TrackRow(
                                    track = track,
                                    isActive = track.id == currentTrackId,
                                    isPlaying = track.id == currentTrackId && isPlaying,
                                    hasSyncedLyrics = track.id in lyricsTrackIds,
                                    isSelectionMode = selectionMode,
                                    isSelected = isSelected,
                                    onClick = {
                                        if (selectionMode) {
                                            selectedIds = if (isSelected) selectedIds - track.id else selectedIds + track.id
                                        } else {
                                            onPlayTracksNow(filteredTracks, index)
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
                                    compact = compactListMode,
                                    onJumpToAlbum = { onJumpToAlbum(track.displayAlbum) },
                                    onJumpToArtist = { onJumpToArtist(track.displayArtist) },
                                    onJumpToFolder = { onJumpToFolder(track.folderPath) },
                                    onOpenFileInfo = { onOpenFileInfo(track) }
                                )
                            }
                        }

                        if (showAzRail) {
                            AlphabetFastScrollbar(
                                listState = listState,
                                letterIndexMap = letterIndexMap,
                                testTag = "az_fast_scroller"
                            )
                        }
                    }
                }

                SongsBrowseMode.ALBUMS -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("albums_grid"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(albums, key = { it.name }) { album ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .glassPanel(
                                        shape = RoundedCornerShape(14.dp),
                                        fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                                        fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
                                    )
                                    .clickable { drillAlbumName = album.name }
                                    .padding(10.dp)
                                    .testTag("album_card_${album.name}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ArtworkImage(
                                        artworkUri = album.artworkUri,
                                        initials = album.initials,
                                        contentDescription = "${album.name} album artwork",
                                        size = 156.dp,
                                        cornerRadius = 10.dp,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = album.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${album.artist} • ${album.tracks.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                SongsBrowseMode.ARTISTS -> {
                    val artistListState = rememberLazyListState()
                    val artistLetterIndex = remember(artists) {
                        buildAlphabetIndex(artists) { it.name }
                    }
                    val showArtistAz = artistLetterIndex.size >= 2

                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = artistListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("artists_directory"),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = if (showArtistAz) 36.dp else 16.dp,
                                top = 10.dp,
                                bottom = 16.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(artists, key = { it.name }) { artist ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .glassPanel(
                                            shape = RoundedCornerShape(14.dp),
                                            fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                                            fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
                                        )
                                        .clickable { drillArtistName = artist.name }
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                        .testTag("artist_row_${artist.name}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ArtworkImage(
                                        artworkUri = artist.artworkUri,
                                        initials = artist.initials,
                                        contentDescription = "${artist.name} avatar",
                                        size = 50.dp,
                                        cornerRadius = 25.dp,
                                        modifier = Modifier.clip(CircleShape)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = artist.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${artist.albumCount} album(s) • ${artist.tracks.size} track(s)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { onPlayTracksNow(artist.tracks, 0) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Play ${artist.name}",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        if (showArtistAz) {
                            AlphabetFastScrollbar(
                                listState = artistListState,
                                letterIndexMap = artistLetterIndex,
                                testTag = "artists_az_fast_scroller"
                            )
                        }
                    }
                }

                SongsBrowseMode.GENRES -> {
                    val genresListState = rememberLazyListState()
                    val genreLetterIndex = remember(genres) {
                        buildAlphabetIndex(genres) { it.name }
                    }
                    val showGenreAz = genreLetterIndex.size >= 2

                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = genresListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("genres_list"),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = if (showGenreAz) 36.dp else 16.dp,
                                top = 10.dp,
                                bottom = 16.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(genres, key = { it.name }) { group ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .glassPanel(
                                            shape = RoundedCornerShape(12.dp),
                                            fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                                            fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
                                        )
                                        .clickable { drillGenreName = group.name }
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                        .testTag("genre_row_${group.name}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Label,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = group.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${group.tracks.size} track(s)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onPlayTracksNow(group.tracks, 0) }) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Play ${group.name}",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        if (showGenreAz) {
                            AlphabetFastScrollbar(
                                listState = genresListState,
                                letterIndexMap = genreLetterIndex,
                                testTag = "genres_az_fast_scroller"
                            )
                        }
                    }
                }

                SongsBrowseMode.YEARS -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("years_list"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(years, key = { it.name }) { group ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .glassPanel(
                                        shape = RoundedCornerShape(12.dp),
                                        fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                                        fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
                                    )
                                    .clickable { drillYearName = group.name }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarToday,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = group.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${group.tracks.size} track(s)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onPlayTracksNow(group.tracks, 0) }) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = "Play ${group.name}",
                                        tint = MaterialTheme.colorScheme.primary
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

@Composable
internal fun BulkSelectionBar(
    onPlay: () -> Unit,
    onQueue: () -> Unit,
    onPlaylist: () -> Unit,
    onEditTags: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = glassContainerColor(MaterialTheme.colorScheme.surfaceContainerHigh, strong = true),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                TextButton(onClick = onPlay, modifier = Modifier.height(48.dp)) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Play", style = MaterialTheme.typography.labelMedium)
                }
            }
            item {
                TextButton(onClick = onQueue, modifier = Modifier.height(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Queue", style = MaterialTheme.typography.labelMedium)
                }
            }
            item {
                TextButton(onClick = onPlaylist, modifier = Modifier.height(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Playlist", style = MaterialTheme.typography.labelMedium)
                }
            }
            item {
                TextButton(
                    onClick = onEditTags,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("bulk_edit_tags_button")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Edit Tags", style = MaterialTheme.typography.labelMedium)
                }
            }
            item {
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("bulk_delete_tracks_button")
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Delete", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
