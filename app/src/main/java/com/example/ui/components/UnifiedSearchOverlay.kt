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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.produceState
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
import com.example.ui.theme.glassBarColor
import com.example.ui.theme.glassDividerColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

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

private data class IndexedTrackEntry(
    val track: TrackEntity,
    val titleLower: String,
    val artistLower: String,
    val albumLower: String,
    val fileNameLower: String
)

private data class IndexedGroupEntry(
    val key: String,
    val keyLower: String,
    val label: String,
    val labelLower: String,
    val count: Int
)

private data class IndexedLyricEntry(
    val track: TrackEntity,
    val rawLower: String,
    val rawLrc: String
)

private data class OfflineSearchIndex(
    val tracks: List<IndexedTrackEntry> = emptyList(),
    val albums: List<IndexedGroupEntry> = emptyList(),
    val artists: List<IndexedGroupEntry> = emptyList(),
    val genres: List<IndexedGroupEntry> = emptyList(),
    val folders: List<IndexedGroupEntry> = emptyList(),
    val playlists: List<Pair<PlaylistWithTracks, String>> = emptyList(),
    val smartPlaylists: List<Pair<SmartPlaylistEntity, String>> = emptyList(),
    val lyrics: List<IndexedLyricEntry> = emptyList()
)

private data class SearchResultsState(
    val tracks: List<TrackEntity> = emptyList(),
    val albums: List<Pair<String, Int>> = emptyList(),
    val artists: List<Pair<String, Int>> = emptyList(),
    val genres: List<Pair<String, Int>> = emptyList(),
    val folders: List<Triple<String, String, Int>> = emptyList(),
    val playlists: List<PlaylistWithTracks> = emptyList(),
    val smartPlaylists: List<SmartPlaylistEntity> = emptyList(),
    val lyrics: List<LyricMatchItem> = emptyList(),
    val isSearching: Boolean = false
) {
    val totalHits: Int
        get() = tracks.size + albums.size + artists.size + genres.size +
            folders.size + playlists.size + smartPlaylists.size + lyrics.size
}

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

    // Build pre-normalized search index once off the main thread for fast 50k+ library searches
    val searchIndex by produceState(
        initialValue = OfflineSearchIndex(),
        key1 = allTracks,
        key2 = playlists,
        key3 = smartPlaylists to lyricsByTrackId
    ) {
        value = withContext(Dispatchers.Default) {
            buildOfflineSearchIndex(allTracks, playlists, smartPlaylists, lyricsByTrackId)
        }
    }

    val trimmed = query.trim().lowercase()

    // Debounced off-main-thread query execution
    val results by produceState(
        initialValue = SearchResultsState(),
        key1 = searchIndex,
        key2 = trimmed,
        key3 = filter
    ) {
        if (trimmed.isEmpty()) {
            value = SearchResultsState()
            return@produceState
        }
        value = value.copy(isSearching = true)
        delay(90L)
        value = withContext(Dispatchers.Default) {
            executeSearch(searchIndex, trimmed, filter)
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("unified_search_overlay")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Results area sits above the thumb dock so top hits remain within easy reach
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    trimmed.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.Bottom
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
                                Spacer(modifier = Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(recentSearches) { recent ->
                                        FilterChip(
                                            selected = false,
                                            onClick = { query = recent },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Default.History,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            label = { Text(recent) }
                                        )
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                        modifier = Modifier.size(36.dp)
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

                    !results.isSearching && results.totalHits == 0 -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 32.dp, vertical = 24.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Text(
                                text = "No matches in ${filter.label} for \"$query\".",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Bottom,
                            contentPadding = PaddingValues(top = 8.dp, bottom = 10.dp)
                        ) {
                            if (results.tracks.isNotEmpty()) {
                                item(key = "hdr_tracks") { SearchSectionHeader("TRACKS", results.tracks.size) }
                                items(results.tracks, key = { "trk_${it.id}" }) { track ->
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
                            if (results.albums.isNotEmpty()) {
                                item(key = "hdr_albums") { SearchSectionHeader("ALBUMS", results.albums.size) }
                                items(results.albums, key = { "alb_${it.first}" }) { (name, count) ->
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
                            if (results.artists.isNotEmpty()) {
                                item(key = "hdr_artists") { SearchSectionHeader("ARTISTS", results.artists.size) }
                                items(results.artists, key = { "art_${it.first}" }) { (name, count) ->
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
                            if (results.genres.isNotEmpty()) {
                                item(key = "hdr_genres") { SearchSectionHeader("GENRES", results.genres.size) }
                                items(results.genres, key = { "gen_${it.first}" }) { (name, count) ->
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
                            if (results.folders.isNotEmpty()) {
                                item(key = "hdr_folders") { SearchSectionHeader("FOLDERS", results.folders.size) }
                                items(results.folders, key = { "fld_${it.first}" }) { (path, name, count) ->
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
                            if (results.playlists.isNotEmpty() || results.smartPlaylists.isNotEmpty()) {
                                item(key = "hdr_playlists") {
                                    SearchSectionHeader(
                                        "PLAYLISTS & SMART LISTS",
                                        results.playlists.size + results.smartPlaylists.size
                                    )
                                }
                                items(results.playlists, key = { "pl_${it.playlist.id}" }) { pl ->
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
                                items(results.smartPlaylists, key = { "spl_${it.id}" }) { sp ->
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
                            if (results.lyrics.isNotEmpty()) {
                                item(key = "hdr_lyrics") { SearchSectionHeader("LYRICS", results.lyrics.size) }
                                items(results.lyrics, key = { "lyr_${it.track.id}_${it.timestampMs ?: -1L}" }) { hit ->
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

            // Bottom-anchored thumb dock resting directly above the keyboard
            HorizontalDivider(color = glassDividerColor())
            Surface(
                color = glassBarColor(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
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

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp, end = 10.dp, bottom = 8.dp),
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
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(focusRequester)
                                .testTag("unified_search_input")
                        )
                    }
                }
            }
        }
    }
}

private fun buildOfflineSearchIndex(
    allTracks: List<TrackEntity>,
    playlists: List<PlaylistWithTracks>,
    smartPlaylists: List<SmartPlaylistEntity>,
    lyricsByTrackId: Map<Long, String>
): OfflineSearchIndex {
    val trackEntries = ArrayList<IndexedTrackEntry>(allTracks.size)
    val trackById = HashMap<Long, TrackEntity>(allTracks.size)
    val albumCounts = HashMap<String, Int>()
    val artistCounts = HashMap<String, Int>()
    val genreCounts = HashMap<String, Int>()
    val folderMeta = HashMap<String, Pair<String, Int>>()

    for (track in allTracks) {
        trackById[track.id] = track
        val dispTitle = track.displayTitle
        val dispArtist = track.displayArtist
        val dispAlbum = track.displayAlbum
        val dispGenre = track.displayGenre

        trackEntries.add(
            IndexedTrackEntry(
                track = track,
                titleLower = dispTitle.lowercase(),
                artistLower = dispArtist.lowercase(),
                albumLower = dispAlbum.lowercase(),
                fileNameLower = track.fileName.lowercase()
            )
        )

        albumCounts[dispAlbum] = (albumCounts[dispAlbum] ?: 0) + 1
        artistCounts[dispArtist] = (artistCounts[dispArtist] ?: 0) + 1
        if (dispGenre.isNotBlank()) {
            genreCounts[dispGenre] = (genreCounts[dispGenre] ?: 0) + 1
        }
        val existingFolder = folderMeta[track.folderPath]
        if (existingFolder == null) {
            folderMeta[track.folderPath] = track.folderName to 1
        } else {
            folderMeta[track.folderPath] = existingFolder.first to (existingFolder.second + 1)
        }
    }

    val albums = albumCounts.entries
        .map { (name, count) ->
            val low = name.lowercase()
            IndexedGroupEntry(key = name, keyLower = low, label = name, labelLower = low, count = count)
        }
        .sortedBy { it.labelLower }

    val artists = artistCounts.entries
        .map { (name, count) ->
            val low = name.lowercase()
            IndexedGroupEntry(key = name, keyLower = low, label = name, labelLower = low, count = count)
        }
        .sortedBy { it.labelLower }

    val genres = genreCounts.entries
        .map { (name, count) ->
            val low = name.lowercase()
            IndexedGroupEntry(key = name, keyLower = low, label = name, labelLower = low, count = count)
        }
        .sortedBy { it.labelLower }

    val folders = folderMeta.entries
        .map { (path, pair) ->
            IndexedGroupEntry(
                key = path,
                keyLower = path.lowercase(),
                label = pair.first,
                labelLower = pair.first.lowercase(),
                count = pair.second
            )
        }
        .sortedBy { it.labelLower }

    val indexedPlaylists = playlists.map { it to it.playlist.name.lowercase() }
    val indexedSmart = smartPlaylists.map { it to it.name.lowercase() }
    val indexedLyrics = ArrayList<IndexedLyricEntry>(lyricsByTrackId.size)
    for ((trackId, raw) in lyricsByTrackId) {
        val track = trackById[trackId] ?: continue
        if (raw.isBlank()) continue
        indexedLyrics.add(IndexedLyricEntry(track = track, rawLower = raw.lowercase(), rawLrc = raw))
    }

    return OfflineSearchIndex(
        tracks = trackEntries,
        albums = albums,
        artists = artists,
        genres = genres,
        folders = folders,
        playlists = indexedPlaylists,
        smartPlaylists = indexedSmart,
        lyrics = indexedLyrics
    )
}

private fun executeSearch(
    index: OfflineSearchIndex,
    trimmed: String,
    filter: UnifiedSearchFilter
): SearchResultsState {
    val isAll = filter == UnifiedSearchFilter.ALL

    val tracks = if (isAll || filter == UnifiedSearchFilter.TRACKS) {
        val cap = if (isAll) 6 else 50
        val out = ArrayList<TrackEntity>(cap)
        for (entry in index.tracks) {
            if (entry.titleLower.contains(trimmed) ||
                entry.artistLower.contains(trimmed) ||
                entry.albumLower.contains(trimmed) ||
                entry.fileNameLower.contains(trimmed)
            ) {
                out.add(entry.track)
                if (out.size >= cap) break
            }
        }
        out
    } else emptyList()

    val albums = if (isAll || filter == UnifiedSearchFilter.ALBUMS) {
        val cap = if (isAll) 4 else 30
        val out = ArrayList<Pair<String, Int>>(cap)
        for (g in index.albums) {
            if (g.labelLower.contains(trimmed)) {
                out.add(g.label to g.count)
                if (out.size >= cap) break
            }
        }
        out
    } else emptyList()

    val artists = if (isAll || filter == UnifiedSearchFilter.ARTISTS) {
        val cap = if (isAll) 4 else 30
        val out = ArrayList<Pair<String, Int>>(cap)
        for (g in index.artists) {
            if (g.labelLower.contains(trimmed)) {
                out.add(g.label to g.count)
                if (out.size >= cap) break
            }
        }
        out
    } else emptyList()

    val genres = if (isAll || filter == UnifiedSearchFilter.GENRES) {
        val cap = if (isAll) 3 else 25
        val out = ArrayList<Pair<String, Int>>(cap)
        for (g in index.genres) {
            if (g.labelLower.contains(trimmed)) {
                out.add(g.label to g.count)
                if (out.size >= cap) break
            }
        }
        out
    } else emptyList()

    val folders = if (isAll || filter == UnifiedSearchFilter.FOLDERS) {
        val cap = if (isAll) 3 else 25
        val out = ArrayList<Triple<String, String, Int>>(cap)
        for (g in index.folders) {
            if (g.keyLower.contains(trimmed) || g.labelLower.contains(trimmed)) {
                out.add(Triple(g.key, g.label, g.count))
                if (out.size >= cap) break
            }
        }
        out
    } else emptyList()

    val playlists = if (isAll || filter == UnifiedSearchFilter.PLAYLISTS) {
        val cap = if (isAll) 4 else 25
        val out = ArrayList<PlaylistWithTracks>(cap)
        for ((pl, lower) in index.playlists) {
            if (lower.contains(trimmed)) {
                out.add(pl)
                if (out.size >= cap) break
            }
        }
        out
    } else emptyList()

    val smartLists = if (isAll || filter == UnifiedSearchFilter.PLAYLISTS) {
        val cap = if (isAll) 3 else 20
        val out = ArrayList<SmartPlaylistEntity>(cap)
        for ((sp, lower) in index.smartPlaylists) {
            if (lower.contains(trimmed)) {
                out.add(sp)
                if (out.size >= cap) break
            }
        }
        out
    } else emptyList()

    val lyrics = if (trimmed.length >= 2 && (isAll || filter == UnifiedSearchFilter.LYRICS)) {
        val cap = if (isAll) 4 else 30
        val hits = ArrayList<LyricMatchItem>(cap)
        for (entry in index.lyrics) {
            if (!entry.rawLower.contains(trimmed)) continue
            val lines = LrcParser.parse(entry.rawLrc)
            val firstHit = lines.firstOrNull { it.text.lowercase().contains(trimmed) }
            if (firstHit != null) {
                hits.add(
                    LyricMatchItem(
                        track = entry.track,
                        lineText = firstHit.text,
                        timestampMs = firstHit.timestampMs.takeIf { it >= 0L }
                    )
                )
                if (hits.size >= cap) break
            }
        }
        hits
    } else emptyList()

    return SearchResultsState(
        tracks = tracks,
        albums = albums,
        artists = artists,
        genres = genres,
        folders = folders,
        playlists = playlists,
        smartPlaylists = smartLists,
        lyrics = lyrics,
        isSearching = false
    )
}

@Composable
private fun SearchSectionHeader(label: String, count: Int) {
    Text(
        text = "$label ($count)",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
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
