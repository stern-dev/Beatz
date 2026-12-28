package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PlaylistWithTracks
import com.example.data.local.SmartPlaylistEntity
import com.example.data.local.TrackEntity
import com.example.data.lyrics.LrcParser
import com.example.ui.theme.glassDividerColor

private enum class UnifiedSearchFilter(val label: String) {
    ALL("All"),
    TRACKS("Tracks"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    GENRES("Genres"),
    FOLDERS("Folders"),
    PLAYLISTS("Playlists"),
    LYRICS("Lyrics")
}

private data class LyricMatchItem(
    val track: TrackEntity,
    val lineText: String,
    val timestampMs: Long?
)

@Composable
fun UnifiedSearchOverlay(
    allTracks: List<TrackEntity>,
    playlists: List<PlaylistWithTracks>,
    smartPlaylists: List<SmartPlaylistEntity>,
    lyricsByTrackId: Map<Long, String>,
    recentSearches: List<String>,
    onCommitRecentSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onPlayTrack: (TrackEntity) -> Unit,
    onPlayTrackAtTimestamp: (TrackEntity, Long) -> Unit,
    onJumpToAlbum: (String) -> Unit,
    onJumpToArtist: (String) -> Unit,
    onJumpToGenre: (String) -> Unit,
    onJumpToFolder: (String) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onOpenPlaylistsTab: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(UnifiedSearchFilter.ALL) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    BackHandler(onBack = onDismiss)

    val trimmed = query.trim().lowercase()

    val matchedTracks = remember(allTracks, trimmed, filter) {
        if (trimmed.isEmpty() || (filter != UnifiedSearchFilter.ALL && filter != UnifiedSearchFilter.TRACKS)) emptyList()
        else allTracks.filter {
            it.displayTitle.lowercase().contains(trimmed) ||
                it.displayArtist.lowercase().contains(trimmed) ||
                it.displayAlbum.lowercase().contains(trimmed) ||
                it.fileName.lowercase().contains(trimmed)
        }.take(if (filter == UnifiedSearchFilter.ALL) 6 else 50)
    }

    val matchedAlbums = remember(allTracks, trimmed, filter) {
        if (trimmed.isEmpty() || (filter != UnifiedSearchFilter.ALL && filter != UnifiedSearchFilter.ALBUMS)) emptyList()
        else allTracks
            .groupBy { it.displayAlbum }
            .filter { (name, _) -> name.lowercase().contains(trimmed) }
            .entries
            .sortedBy { it.key.lowercase() }
            .map { it.key to it.value.size }
            .take(if (filter == UnifiedSearchFilter.ALL) 4 else 30)
    }

    val matchedArtists = remember(allTracks, trimmed, filter) {
        if (trimmed.isEmpty() || (filter != UnifiedSearchFilter.ALL && filter != UnifiedSearchFilter.ARTISTS)) emptyList()
        else allTracks
            .groupBy { it.displayArtist }
            .filter { (name, _) -> name.lowercase().contains(trimmed) }
            .entries
            .sortedBy { it.key.lowercase() }
            .map { it.key to it.value.size }
            .take(if (filter == UnifiedSearchFilter.ALL) 4 else 30)
    }

    val matchedGenres = remember(allTracks, trimmed, filter) {
        if (trimmed.isEmpty() || (filter != UnifiedSearchFilter.ALL && filter != UnifiedSearchFilter.GENRES)) emptyList()
        else allTracks
            .filter { it.displayGenre.isNotBlank() }
            .groupBy { it.displayGenre }
            .filter { (name, _) -> name.lowercase().contains(trimmed) }
            .entries
            .sortedBy { it.key.lowercase() }
            .map { it.key to it.value.size }
            .take(if (filter == UnifiedSearchFilter.ALL) 3 else 25)
    }

    val matchedFolders = remember(allTracks, trimmed, filter) {
        if (trimmed.isEmpty() || (filter != UnifiedSearchFilter.ALL && filter != UnifiedSearchFilter.FOLDERS)) emptyList()
        else allTracks
            .groupBy { it.folderPath }
            .filter { (path, tracks) ->
                path.lowercase().contains(trimmed) ||
                    tracks.firstOrNull()?.folderName?.lowercase()?.contains(trimmed) == true
            }
            .entries
            .sortedBy { it.value.firstOrNull()?.folderName?.lowercase() ?: "" }
            .map { (path, tracks) ->
                Triple(path, tracks.firstOrNull()?.folderName ?: path, tracks.size)
            }
            .take(if (filter == UnifiedSearchFilter.ALL) 3 else 25)
    }

    val matchedPlaylists = remember(playlists, trimmed, filter) {
        if (trimmed.isEmpty() || (filter != UnifiedSearchFilter.ALL && filter != UnifiedSearchFilter.PLAYLISTS)) emptyList()
        else playlists.filter { it.playlist.name.lowercase().contains(trimmed) }
            .take(if (filter == UnifiedSearchFilter.ALL) 4 else 25)
    }

    val matchedSmartLists = remember(smartPlaylists, trimmed, filter) {
        if (trimmed.isEmpty() || (filter != UnifiedSearchFilter.ALL && filter != UnifiedSearchFilter.PLAYLISTS)) emptyList()
        else smartPlaylists.filter { it.name.lowercase().contains(trimmed) }
            .take(if (filter == UnifiedSearchFilter.ALL) 3 else 20)
    }

    val matchedLyrics = remember(allTracks, lyricsByTrackId, trimmed, filter) {
        if (trimmed.length < 2 || (filter != UnifiedSearchFilter.ALL && filter != UnifiedSearchFilter.LYRICS)) emptyList()
        else {
            val trackMap = allTracks.associateBy { it.id }
            val hits = mutableListOf<LyricMatchItem>()
            for ((trackId, raw) in lyricsByTrackId) {
                val track = trackMap[trackId] ?: continue
                if (!raw.lowercase().contains(trimmed)) continue
                val lines = LrcParser.parse(raw)
                val firstHit = lines.firstOrNull { it.text.lowercase().contains(trimmed) }
                if (firstHit != null) {
                    hits.add(
                        LyricMatchItem(
                            track = track,
                            lineText = firstHit.text,
                            timestampMs = firstHit.timestampMs.takeIf { it >= 0L }
                        )
                    )
                }
                if (hits.size >= (if (filter == UnifiedSearchFilter.ALL) 4 else 30)) break
            }
            hits
        }
    }

    val totalHits = matchedTracks.size + matchedAlbums.size + matchedArtists.size +
        matchedGenres.size + matchedFolders.size + matchedPlaylists.size +
        matchedSmartLists.size + matchedLyrics.size

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("unified_search_overlay")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Search top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("unified_search_close_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Close search"
                    )
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search tracks, artists, folders, lyrics…") },
                    singleLine = true,
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                        .focusRequester(focusRequester)
                        .testTag("unified_search_input")
                )
            }

            // Category filter chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(UnifiedSearchFilter.entries) { cat ->
                    FilterChip(
                        selected = filter == cat,
                        onClick = { filter = cat },
                        label = { Text(cat.label) },
                        modifier = Modifier.testTag("unified_search_chip_${cat.name.lowercase()}")
                    )
                }
            }

            HorizontalDivider(color = glassDividerColor())

            if (trimmed.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (recentSearches.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "RECENT SEARCHES",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(onClick = onClearRecentSearches) {
                                Text("Clear", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(recentSearches) { recent ->
                                FilterChip(
                                    selected = false,
                                    onClick = { query = recent },
                                    leadingIcon = {
                                        Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text(recent) }
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "Instant offline library search",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Find songs, albums, artists, genres, folders, playlists & lyric lines.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else if (totalHits == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No matches in ${filter.label} for \"$query\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    if (matchedTracks.isNotEmpty()) {
                        item(key = "hdr_tracks") { SearchSectionHeader("TRACKS", matchedTracks.size) }
                        items(matchedTracks, key = { "trk_${it.id}" }) { track ->
                            SearchResultRow(
                                icon = Icons.Default.MusicNote,
                                title = track.displayTitle,
                                subtitle = "${track.displayArtist} • ${track.displayAlbum} • ${LrcParser.formatDuration(track.durationMs)}",
                                onClick = {
                                    onCommitRecentSearch(query)
                                    onPlayTrack(track)
                                    onDismiss()
                                }
                            )
                        }
                    }
                    if (matchedAlbums.isNotEmpty()) {
                        item(key = "hdr_albums") { SearchSectionHeader("ALBUMS", matchedAlbums.size) }
                        items(matchedAlbums, key = { "alb_${it.first}" }) { (name, count) ->
                            SearchResultRow(
                                icon = Icons.Default.Album,
                                title = name,
                                subtitle = "$count track(s)",
                                onClick = {
                                    onCommitRecentSearch(query)
                                    onJumpToAlbum(name)
                                    onDismiss()
                                }
                            )
                        }
                    }
                    if (matchedArtists.isNotEmpty()) {
                        item(key = "hdr_artists") { SearchSectionHeader("ARTISTS", matchedArtists.size) }
                        items(matchedArtists, key = { "art_${it.first}" }) { (name, count) ->
                            SearchResultRow(
                                icon = Icons.Default.Person,
                                title = name,
                                subtitle = "$count track(s)",
                                onClick = {
                                    onCommitRecentSearch(query)
                                    onJumpToArtist(name)
                                    onDismiss()
                                }
                            )
                        }
                    }
                    if (matchedGenres.isNotEmpty()) {
                        item(key = "hdr_genres") { SearchSectionHeader("GENRES", matchedGenres.size) }
                        items(matchedGenres, key = { "gen_${it.first}" }) { (name, count) ->
                            SearchResultRow(
                                icon = Icons.AutoMirrored.Filled.Label,
                                title = name,
                                subtitle = "$count track(s)",
                                onClick = {
                                    onCommitRecentSearch(query)
                                    onJumpToGenre(name)
                                    onDismiss()
                                }
                            )
                        }
                    }
                    if (matchedFolders.isNotEmpty()) {
                        item(key = "hdr_folders") { SearchSectionHeader("FOLDERS", matchedFolders.size) }
                        items(matchedFolders, key = { "fld_${it.first}" }) { (path, name, count) ->
                            SearchResultRow(
                                icon = Icons.Default.Folder,
                                title = name,
                                subtitle = "$count track(s) • $path",
                                onClick = {
                                    onCommitRecentSearch(query)
                                    onJumpToFolder(path)
                                    onDismiss()
                                }
                            )
                        }
                    }
                    if (matchedPlaylists.isNotEmpty() || matchedSmartLists.isNotEmpty()) {
                        item(key = "hdr_playlists") {
                            SearchSectionHeader("PLAYLISTS & SMART LISTS", matchedPlaylists.size + matchedSmartLists.size)
                        }
                        items(matchedPlaylists, key = { "pl_${it.playlist.id}" }) { pl ->
                            SearchResultRow(
                                icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                                title = pl.playlist.name,
                                subtitle = "${pl.tracks.size} track(s)",
                                onClick = {
                                    onCommitRecentSearch(query)
                                    onOpenPlaylist(pl.playlist.id)
                                    onDismiss()
                                }
                            )
                        }
                        items(matchedSmartLists, key = { "spl_${it.id}" }) { sp ->
                            SearchResultRow(
                                icon = Icons.Default.AutoAwesome,
                                title = sp.name,
                                subtitle = "Smart Playlist",
                                onClick = {
                                    onCommitRecentSearch(query)
                                    onOpenPlaylistsTab()
                                    onDismiss()
                                }
                            )
                        }
                    }
                    if (matchedLyrics.isNotEmpty()) {
                        item(key = "hdr_lyrics") { SearchSectionHeader("LYRICS", matchedLyrics.size) }
                        items(matchedLyrics, key = { "lyr_${it.track.id}_${it.timestampMs ?: -1L}" }) { hit ->
                            val tsText = hit.timestampMs?.let { "${LrcParser.formatDuration(it)} • " } ?: ""
                            SearchResultRow(
                                icon = Icons.Default.Lyrics,
                                title = "\"${hit.lineText}\"",
                                subtitle = "$tsText${hit.track.displayTitle} — ${hit.track.displayArtist}",
                                onClick = {
                                    onCommitRecentSearch(query)
                                    if (hit.timestampMs != null) {
                                        onPlayTrackAtTimestamp(hit.track, hit.timestampMs)
                                    } else {
                                        onPlayTrack(hit.track)
                                    }
                                    onDismiss()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSectionHeader(label: String, count: Int) {
    Text(
        text = "$label ($count)",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp)
    )
}

@Composable
private fun SearchResultRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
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
