package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.import.AudioImporter
import com.example.data.import.DemoTrackSeeder
import com.example.data.local.EqPreset
import com.example.data.local.FolderGroup
import com.example.data.local.PlayHistoryEntity
import com.example.data.local.PlaylistWithTracks
import com.example.data.local.QueueWithTracks
import com.example.data.local.RepeatModeOption
import com.example.data.local.SleepTimerState
import com.example.data.local.SmartPlaylistType
import com.example.data.local.TrackBookmarkEntity
import com.example.data.local.TrackEntity
import com.example.data.local.TrackSortOption
import com.example.data.lyrics.LrcParser
import com.example.data.lyrics.LyricLine
import com.example.data.preferences.PlayerPreferences
import com.example.data.preferences.PlayerPreferencesRepository
import com.example.data.repository.BeatzRepository
import com.example.playback.PlaybackController
import com.example.playback.PlaybackSnapshot
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class BeatzTab(val label: String) {
    NOW_PLAYING("Playing"),
    QUEUES("Queues"),
    FOLDERS("Folders"),
    SONGS("Songs"),
    PLAYLISTS("Playlists")
}

data class BeatzUiState(
    val isLoading: Boolean = true,
    val isImporting: Boolean = false,
    val activeTab: BeatzTab = BeatzTab.NOW_PLAYING,
    val searchQuery: String = "",
    val selectedFolderPath: String? = null,
    val selectedPlaylistId: Long? = null,
    val selectedSmartPlaylist: SmartPlaylistType? = null,
    val selectedArtistFilter: String? = null,
    val selectedAlbumFilter: String? = null,
    val allTracks: List<TrackEntity> = emptyList(),
    val filteredTracks: List<TrackEntity> = emptyList(),
    val availableArtists: List<String> = emptyList(),
    val availableAlbums: List<String> = emptyList(),
    val favoriteTracks: List<TrackEntity> = emptyList(),
    val recentlyPlayedTracks: List<TrackEntity> = emptyList(),
    val mostPlayedTracks: List<TrackEntity> = emptyList(),
    val folders: List<FolderGroup> = emptyList(),
    val queues: List<QueueWithTracks> = emptyList(),
    val activeQueueId: Long = 0L,
    val playlists: List<PlaylistWithTracks> = emptyList(),
    val lyricsByTrackId: Map<Long, String> = emptyMap(),
    val bookmarksByTrackId: Map<Long, List<TrackBookmarkEntity>> = emptyMap(),
    val preferences: PlayerPreferences = PlayerPreferences(),
    val playback: PlaybackSnapshot = PlaybackSnapshot(),
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val isMiniPlayerDismissed: Boolean = false
) {
    val activeQueue: QueueWithTracks?
        get() = queues.firstOrNull { it.queue.id == activeQueueId } ?: queues.firstOrNull()

    val currentTrack: TrackEntity?
        get() {
            val queueTracks = activeQueue?.tracks.orEmpty()
            if (queueTracks.isEmpty()) return null
            val mediaId = playback.currentMediaId?.toLongOrNull()
            if (mediaId != null) {
                queueTracks.firstOrNull { it.id == mediaId }?.let { return it }
            }
            val safeIdx = (activeQueue?.queue?.activeTrackIndex ?: 0).coerceIn(0, queueTracks.lastIndex)
            return queueTracks.getOrNull(safeIdx)
        }

    val currentTrackRawLrc: String
        get() = currentTrack?.let { lyricsByTrackId[it.id].orEmpty() }.orEmpty()

    val currentTrackLyrics: List<LyricLine>
        get() = LrcParser.parse(currentTrackRawLrc)

    val currentTrackBookmarks: List<TrackBookmarkEntity>
        get() = currentTrack?.let { bookmarksByTrackId[it.id].orEmpty() }.orEmpty()

    val activeLyricIndex: Int
        get() = LrcParser.activeLineIndex(currentTrackLyrics, effectivePositionMs + preferences.lyricOffsetMs)

    val effectivePositionMs: Long
        get() {
            if (playback.isPlaying || playback.positionMs > 0L) return playback.positionMs
            return activeQueue?.queue?.lastPositionMs ?: 0L
        }

    val effectiveDurationMs: Long
        get() = playback.durationMs.takeIf { it > 0L } ?: (currentTrack?.durationMs ?: 0L)
}

class BeatzViewModel(
    private val repository: BeatzRepository,
    private val preferencesRepo: PlayerPreferencesRepository,
    private val importer: AudioImporter,
    private val demoSeeder: DemoTrackSeeder,
    private val playbackController: PlaybackController
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(BeatzTab.NOW_PLAYING)
    private val _searchQuery = MutableStateFlow("")
    private val _selectedFolderPath = MutableStateFlow<String?>(null)
    private val _selectedPlaylistId = MutableStateFlow<Long?>(null)
    private val _selectedSmartPlaylist = MutableStateFlow<SmartPlaylistType?>(null)
    private val _selectedArtistFilter = MutableStateFlow<String?>(null)
    private val _selectedAlbumFilter = MutableStateFlow<String?>(null)
    private val _isImporting = MutableStateFlow(false)
    private val _isLoading = MutableStateFlow(true)
    private val _sleepTimer = MutableStateFlow(SleepTimerState())
    private val _isMiniPlayerDismissed = MutableStateFlow(false)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _dismissedNotice = MutableSharedFlow<Unit>(extraBufferCapacity = 2)
    val dismissedNotice: SharedFlow<Unit> = _dismissedNotice.asSharedFlow()

    private val _requestNotificationPermission = MutableSharedFlow<Unit>(extraBufferCapacity = 2)
    val requestNotificationPermission: SharedFlow<Unit> = _requestNotificationPermission.asSharedFlow()

    val playHistory: StateFlow<List<PlayHistoryEntity>> = repository.playHistory
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private var sleepJob: Job? = null
    private var initialQueueLoaded = false
    private var initialLandingResolved = false
    private var notifPrompted = false

    private val dataFlow = combine(
        repository.allTracks,
        repository.queuesWithTracks,
        repository.playlistsWithTracks,
        repository.lyricsByTrackId,
        preferencesRepo.preferencesFlow
    ) { tracks, queues, playlists, lyrics, prefs ->
        DataBundle(tracks, queues, playlists, lyrics, prefs)
    }

    private val filterFlow = combine(
        _selectedSmartPlaylist,
        _selectedArtistFilter,
        _selectedAlbumFilter,
        repository.bookmarksByTrackId
    ) { smart, artist, album, bookmarks ->
        FilterBundle(smart, artist, album, bookmarks)
    }

    private val navFlow = combine(
        _selectedTab,
        _searchQuery,
        _selectedFolderPath,
        _selectedPlaylistId,
        _isImporting
    ) { tab, query, folder, playlistId, importing ->
        NavBundle(tab, query, folder, playlistId, importing)
    }

    private val runtimeFlow = combine(
        playbackController.snapshot,
        _sleepTimer,
        _isLoading,
        _isMiniPlayerDismissed
    ) { playback, sleep, loading, dismissed ->
        RuntimeBundle(playback, sleep, loading, dismissed)
    }

    val uiState: StateFlow<BeatzUiState> = combine(
        dataFlow,
        navFlow,
        runtimeFlow,
        filterFlow
    ) { data, nav, runtime, filter ->
        val query = nav.query.trim().lowercase()
        val artistFilter = filter.artistFilter
        val albumFilter = filter.albumFilter
        val searched = data.tracks.filter { track ->
            val matchesQuery = query.isEmpty() ||
                track.displayTitle.lowercase().contains(query) ||
                track.displayArtist.lowercase().contains(query) ||
                track.displayAlbum.lowercase().contains(query) ||
                track.folderName.lowercase().contains(query) ||
                track.folderPath.lowercase().contains(query)
            val matchesArtist = artistFilter == null || track.displayArtist == artistFilter
            val matchesAlbum = albumFilter == null || track.displayAlbum == albumFilter
            matchesQuery && matchesArtist && matchesAlbum
        }

        val sortOption = TrackSortOption.fromName(data.prefs.sortOption)
        val sorted = when (sortOption) {
            TrackSortOption.TITLE -> searched.sortedBy { it.displayTitle.lowercase() }
            TrackSortOption.ARTIST -> searched.sortedBy { it.displayArtist.lowercase() }
            TrackSortOption.DURATION -> searched.sortedBy { it.durationMs }
            TrackSortOption.DATE_ADDED -> searched.sortedBy { it.dateAdded }
        }.let { if (data.prefs.sortAscending) it else it.reversed() }

        val artists = data.tracks.map { it.displayArtist }.distinct().sortedBy { it.lowercase() }
        val albums = data.tracks.map { it.displayAlbum }.distinct().sortedBy { it.lowercase() }
        val favorites = data.tracks.filter { it.isFavorite }.sortedBy { it.displayTitle.lowercase() }
        val recentlyPlayed = data.tracks.filter { it.lastPlayedAt > 0L }.sortedByDescending { it.lastPlayedAt }
        val mostPlayed = data.tracks.filter { it.playCount > 0 }.sortedByDescending { it.playCount }

        val folders = data.tracks
            .groupBy { it.folderPath.ifBlank { "Local Audio" } }
            .entries
            .sortedBy { it.key.lowercase() }
            .map { (path, list) ->
                FolderGroup(
                    folderPath = path,
                    folderName = list.firstOrNull()?.folderName?.ifBlank { path.substringAfterLast('/') } ?: path,
                    tracks = list.sortedBy { it.displayTitle.lowercase() }
                )
            }

        val resolvedActiveQueueId = data.queues
            .firstOrNull { it.queue.id == data.prefs.activeQueueId }?.queue?.id
            ?: data.queues.firstOrNull()?.queue?.id
            ?: 0L

        BeatzUiState(
            isLoading = runtime.isLoading,
            isImporting = nav.isImporting,
            activeTab = nav.tab,
            searchQuery = nav.query,
            selectedFolderPath = nav.folderPath,
            selectedPlaylistId = nav.playlistId,
            selectedSmartPlaylist = filter.smartPlaylist,
            selectedArtistFilter = artistFilter,
            selectedAlbumFilter = albumFilter,
            allTracks = data.tracks,
            filteredTracks = sorted,
            availableArtists = artists,
            availableAlbums = albums,
            favoriteTracks = favorites,
            recentlyPlayedTracks = recentlyPlayed,
            mostPlayedTracks = mostPlayed,
            folders = folders,
            queues = data.queues,
            activeQueueId = resolvedActiveQueueId,
            playlists = data.playlists,
            lyricsByTrackId = data.lyrics,
            bookmarksByTrackId = filter.bookmarks,
            preferences = data.prefs,
            playback = runtime.playback,
            sleepTimer = runtime.sleepTimer,
            isMiniPlayerDismissed = runtime.isMiniPlayerDismissed
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BeatzUiState()
    )

    init {
        playbackController.connect()
        playbackController.onTrackTransition = { _, newIndex, endedBySleep ->
            viewModelScope.launch {
                val activeId = uiState.value.activeQueueId
                if (activeId > 0L) {
                    repository.saveQueuePlaybackState(activeId, newIndex, 0L)
                }
                if (endedBySleep && _sleepTimer.value.stopAfterCurrentTrack) {
                    _sleepTimer.value = SleepTimerState()
                    _messages.tryEmit("Sleep timer paused playback")
                }
            }
        }
        playbackController.onTrackPlayed = { trackId ->
            viewModelScope.launch {
                repository.recordTrackPlay(trackId)
            }
        }
        playbackController.onPeriodicPositionSave = { index, posMs ->
            viewModelScope.launch {
                val activeId = uiState.value.activeQueueId
                if (activeId > 0L) {
                    repository.saveQueuePlaybackState(activeId, index, posMs)
                }
            }
        }

        viewModelScope.launch {
            val defaults = repository.ensureDefaultQueues()
            val prefs = preferencesRepo.preferencesFlow.first()
            val resolvedQueueId = if (prefs.activeQueueId == 0L || defaults.none { it.id == prefs.activeQueueId }) {
                defaults.first().id.also { preferencesRepo.setActiveQueueId(it) }
            } else {
                prefs.activeQueueId
            }
            if (!initialLandingResolved) {
                initialLandingResolved = true
                val queuesSnapshot = repository.queuesWithTracks.first()
                val activeQueue = queuesSnapshot.firstOrNull { it.queue.id == resolvedQueueId }
                    ?: queuesSnapshot.firstOrNull()
                if (activeQueue == null || activeQueue.tracks.isEmpty()) {
                    _selectedTab.value = BeatzTab.SONGS
                } else {
                    _selectedTab.value = BeatzTab.NOW_PLAYING
                }
            }
            _isLoading.value = false

            if (prefs.autoRescanOnLaunch && prefs.savedFolderUris.isNotEmpty()) {
                launch {
                    val beforeCount = repository.allTracks.first().size
                    var addedAny = 0
                    for (uriStr in prefs.savedFolderUris) {
                        val result = runCatching { importer.importFolder(Uri.parse(uriStr)) }.getOrNull()
                        if (result != null) addedAny += result.importedCount
                    }
                    val afterCount = repository.allTracks.first().size
                    val netNew = (afterCount - beforeCount).coerceAtLeast(0)
                    if (netNew > 0) {
                        _messages.tryEmit("Auto-rescan added $netNew new track(s)")
                    } else if (addedAny > 0 && beforeCount == 0) {
                        _messages.tryEmit("Auto-rescan loaded $addedAny track(s)")
                    }
                }
            }
        }

        // Sync initial active queue + saved preferences once MediaController connects
        viewModelScope.launch {
            combine(
                playbackController.snapshot,
                repository.queuesWithTracks,
                preferencesRepo.preferencesFlow
            ) { snap, queues, prefs ->
                Triple(snap, queues, prefs)
            }.collect { (snap, queues, prefs) ->
                if (!initialQueueLoaded && snap.isConnected && queues.isNotEmpty()) {
                    initialQueueLoaded = true
                    val target = queues.firstOrNull { it.queue.id == prefs.activeQueueId } ?: queues.first()
                    playbackController.setQueueItems(
                        tracks = target.tracks,
                        startIndex = target.queue.activeTrackIndex,
                        startPositionMs = target.queue.lastPositionMs,
                        autoPlay = false
                    )
                    playbackController.setShuffleEnabled(prefs.shuffleEnabled)
                    playbackController.setRepeatMode(prefs.repeatMode)
                    val q = target.queue
                    val speed = q.savedSpeed ?: prefs.playbackSpeed
                    val pitch = q.savedPitch ?: prefs.playbackPitch
                    val eqEnabled = q.savedEqEnabled ?: prefs.eqEnabled
                    val eqBands = q.savedEqBandsDb
                        ?.split(",")
                        ?.mapNotNull { it.toFloatOrNull() }
                        ?.takeIf { it.size == 5 }
                        ?: prefs.eqBandLevelsDb
                    val bass = q.savedBassBoost ?: prefs.bassBoostStrength
                    val virt = q.savedVirtualizer ?: prefs.virtualizerStrength
                    val loud = q.savedLoudnessMb ?: prefs.loudnessGainMb
                    playbackController.setPlaybackSpeedAndPitch(speed, pitch)
                    playbackController.setSkipSilence(prefs.skipSilenceEnabled)
                    playbackController.setCrossfadeSeconds(prefs.crossfadeSeconds)
                    playbackController.applyEqualizer(eqEnabled, eqBands, bass, virt, loud)
                    playbackController.setVolumeNormalization(prefs.volumeNormalizationEnabled)
                    playbackController.setHeadsetPreferences(prefs.pauseOnDisconnect, prefs.resumeOnConnect)
                }
            }
        }
    }

    // --- Navigation, Sorting & Filters ---
    fun selectTab(tab: BeatzTab) {
        _selectedTab.value = tab
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSortOption(option: TrackSortOption) {
        val prefs = uiState.value.preferences
        val current = TrackSortOption.fromName(prefs.sortOption)
        val nextAsc = if (current == option) !prefs.sortAscending else (option != TrackSortOption.DATE_ADDED)
        viewModelScope.launch { preferencesRepo.setSort(option.name, nextAsc) }
    }

    fun setArtistFilter(artist: String?) {
        _selectedArtistFilter.value = artist
    }

    fun setAlbumFilter(album: String?) {
        _selectedAlbumFilter.value = album
    }

    fun clearLibraryFilters() {
        _selectedArtistFilter.value = null
        _selectedAlbumFilter.value = null
    }

    fun openFolder(folderPath: String?) {
        _selectedFolderPath.value = folderPath
    }

    fun openPlaylist(playlistId: Long?) {
        _selectedSmartPlaylist.value = null
        _selectedPlaylistId.value = playlistId
    }

    fun openSmartPlaylist(type: SmartPlaylistType?) {
        _selectedPlaylistId.value = null
        _selectedSmartPlaylist.value = type
    }

    // --- Import & Demo Seed ---
    fun importFolder(treeUri: Uri) {
        viewModelScope.launch {
            _isImporting.value = true
            try {
                preferencesRepo.addSavedFolderUri(treeUri.toString())
                val result = importer.importFolder(treeUri)
                if (result.importedCount > 0) {
                    val activeId = uiState.value.activeQueueId
                    if (activeId > 0L && uiState.value.activeQueue?.tracks.isNullOrEmpty()) {
                        repository.replaceQueueTracks(activeId, result.trackIds, 0, 0L)
                        syncActiveQueueToPlayer(autoPlay = false)
                    }
                    val lyricNote = if (result.lyricsMatchedCount > 0) {
                        " (${result.lyricsMatchedCount} .lrc matched)"
                    } else ""
                    _messages.tryEmit("Imported ${result.importedCount} tracks$lyricNote")
                } else {
                    _messages.tryEmit("No supported audio files found in folder")
                }
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun rescanSavedFolders() {
        val uris = uiState.value.preferences.savedFolderUris
        if (uris.isEmpty()) {
            _messages.tryEmit("No saved folders to rescan yet")
            return
        }
        viewModelScope.launch {
            _isImporting.value = true
            try {
                var totalImported = 0
                var totalLyrics = 0
                for (uriStr in uris) {
                    val result = runCatching { importer.importFolder(Uri.parse(uriStr)) }.getOrNull()
                    if (result != null) {
                        totalImported += result.importedCount
                        totalLyrics += result.lyricsMatchedCount
                    }
                }
                val lyricNote = if (totalLyrics > 0) " • $totalLyrics .lrc" else ""
                _messages.tryEmit("Rescanned ${uris.size} folder(s): $totalImported tracks checked$lyricNote")
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun importFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isImporting.value = true
            try {
                val result = importer.importFiles(uris)
                if (result.importedCount > 0) {
                    val activeId = uiState.value.activeQueueId
                    if (activeId > 0L && uiState.value.activeQueue?.tracks.isNullOrEmpty()) {
                        repository.replaceQueueTracks(activeId, result.trackIds, 0, 0L)
                        syncActiveQueueToPlayer(autoPlay = false)
                    }
                    _messages.tryEmit("Added ${result.importedCount} audio file(s)")
                } else {
                    _messages.tryEmit("No supported audio files selected")
                }
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun loadDemoTracks() {
        viewModelScope.launch {
            _isImporting.value = true
            try {
                val count = demoSeeder.seedDemoTracks()
                // Refresh active queue in ExoPlayer right away
                _isMiniPlayerDismissed.value = false
                syncActiveQueueToPlayer(autoPlay = false)
                _messages.tryEmit("Loaded $count offline demo tracks into Main, Focus & Workout")
            } finally {
                _isImporting.value = false
            }
        }
    }

    // --- Multi-Queue Management (Up to 10) ---
    fun switchQueue(targetQueueId: Long) {
        val currentState = uiState.value
        if (targetQueueId == currentState.activeQueueId) return
        val target = currentState.queues.firstOrNull { it.queue.id == targetQueueId } ?: return

        viewModelScope.launch {
            val prefs = currentState.preferences
            // Save exact position AND audio memory of outgoing queue before pausing & swapping
            val outgoingId = currentState.activeQueueId
            if (outgoingId > 0L) {
                val pos = playbackController.currentPositionMs()
                val idx = playbackController.currentMediaItemIndex()
                repository.saveQueuePlaybackState(outgoingId, idx, pos)
                repository.updateQueueAudioSettings(
                    queueId = outgoingId,
                    speed = prefs.playbackSpeed,
                    pitch = prefs.playbackPitch,
                    eqEnabled = prefs.eqEnabled,
                    eqPreset = prefs.eqPreset.name,
                    eqBandsDb = prefs.eqBandLevelsDb.take(5).joinToString(",") { "%.2f".format(it) },
                    bassBoost = prefs.bassBoostStrength,
                    virtualizer = prefs.virtualizerStrength,
                    loudnessMb = prefs.loudnessGainMb
                )
            }
            playbackController.pause()
            _isMiniPlayerDismissed.value = false
            preferencesRepo.setActiveQueueId(targetQueueId)

            val freshQueue = repository.getQueueById(targetQueueId) ?: target.queue
            playbackController.setQueueItems(
                tracks = target.tracks,
                startIndex = freshQueue.activeTrackIndex,
                startPositionMs = freshQueue.lastPositionMs,
                autoPlay = false
            )

            // Restore target queue's saved speed, pitch & EQ memory if present
            val nextSpeed = freshQueue.savedSpeed ?: prefs.playbackSpeed
            val nextPitch = freshQueue.savedPitch ?: prefs.playbackPitch
            val nextEqEnabled = freshQueue.savedEqEnabled ?: prefs.eqEnabled
            val nextEqPreset = freshQueue.savedEqPreset?.let { EqPreset.fromName(it) } ?: prefs.eqPreset
            val nextEqBands = freshQueue.savedEqBandsDb
                ?.split(",")
                ?.mapNotNull { it.toFloatOrNull() }
                ?.takeIf { it.size == 5 }
                ?: prefs.eqBandLevelsDb
            val nextBass = freshQueue.savedBassBoost ?: prefs.bassBoostStrength
            val nextVirt = freshQueue.savedVirtualizer ?: prefs.virtualizerStrength
            val nextLoud = freshQueue.savedLoudnessMb ?: prefs.loudnessGainMb

            preferencesRepo.setPlaybackSpeed(nextSpeed)
            preferencesRepo.setPlaybackPitch(nextPitch)
            preferencesRepo.setEqEnabled(nextEqEnabled)
            preferencesRepo.setEqPresetAndBands(nextEqPreset, nextEqBands)
            preferencesRepo.setBassBoostStrength(nextBass)
            preferencesRepo.setVirtualizerStrength(nextVirt)
            preferencesRepo.setLoudnessGainMb(nextLoud)

            playbackController.setPlaybackSpeedAndPitch(nextSpeed, nextPitch)
            playbackController.applyEqualizer(nextEqEnabled, nextEqBands, nextBass, nextVirt, nextLoud)

            val notes = buildList {
                if (freshQueue.lastPositionMs > 0L) add(LrcParser.formatDuration(freshQueue.lastPositionMs))
                if (freshQueue.savedSpeed != null && freshQueue.savedSpeed != 1.0f) add("${nextSpeed}x")
                if (freshQueue.savedEqEnabled == true) add(nextEqPreset.displayName)
            }
            val suffix = if (notes.isNotEmpty()) " • ${notes.joinToString(" • ")}" else ""
            _messages.tryEmit("Queue: ${target.queue.name}$suffix")
        }
    }

    fun createQueue(name: String) {
        viewModelScope.launch {
            val result = repository.createQueue(name)
            result.onSuccess { newId ->
                _messages.tryEmit("Created queue \"${name.trim()}\"")
                switchQueue(newId)
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not create queue")
            }
        }
    }

    fun renameQueue(queueId: Long, newName: String) {
        viewModelScope.launch {
            repository.renameQueue(queueId, newName)
            _messages.tryEmit("Renamed queue to \"${newName.trim()}\"")
        }
    }

    fun deleteQueue(queueId: Long) {
        viewModelScope.launch {
            val deleted = repository.deleteQueue(queueId)
            if (!deleted) {
                _messages.tryEmit("At least one queue is required")
                return@launch
            }
            if (uiState.value.activeQueueId == queueId) {
                val fallback = uiState.value.queues.firstOrNull { it.queue.id != queueId }
                if (fallback != null) {
                    preferencesRepo.setActiveQueueId(fallback.queue.id)
                    playbackController.setQueueItems(
                        fallback.tracks,
                        fallback.queue.activeTrackIndex,
                        fallback.queue.lastPositionMs,
                        autoPlay = false
                    )
                }
            }
            _messages.tryEmit("Queue deleted")
        }
    }

    fun clearQueue(queueId: Long) {
        viewModelScope.launch {
            repository.clearQueue(queueId)
            if (queueId == uiState.value.activeQueueId) {
                playbackController.setQueueItems(emptyList(), 0, 0L, autoPlay = false)
            }
            _messages.tryEmit("Queue cleared")
        }
    }

    fun addTrackToQueue(queueId: Long, track: TrackEntity, playNext: Boolean = false) {
        viewModelScope.launch {
            repository.addTracksToQueue(queueId, listOf(track.id), insertNext = playNext)
            if (queueId == uiState.value.activeQueueId) {
                val keepPos = playbackController.currentPositionMs()
                val keepIdx = playbackController.currentMediaItemIndex()
                val wasPlaying = playbackController.snapshot.value.isPlaying
                val updated = repository.queuesWithTracks.first().firstOrNull { it.queue.id == queueId }
                if (updated != null) {
                    playbackController.setQueueItems(updated.tracks, keepIdx, keepPos, autoPlay = wasPlaying)
                }
            }
            val queueName = uiState.value.queues.firstOrNull { it.queue.id == queueId }?.queue?.name ?: "Queue"
            _messages.tryEmit(if (playNext) "Playing next in $queueName" else "Added to $queueName")
        }
    }

    fun addTracksToActiveQueue(tracks: List<TrackEntity>, label: String) {
        if (tracks.isEmpty()) return
        val activeId = uiState.value.activeQueueId
        if (activeId <= 0L) return
        viewModelScope.launch {
            val wasEmpty = uiState.value.activeQueue?.tracks.isNullOrEmpty()
            val keepPos = playbackController.currentPositionMs()
            val keepIdx = playbackController.currentMediaItemIndex()
            val wasPlaying = playbackController.snapshot.value.isPlaying
            repository.addTracksToQueue(activeId, tracks.map { it.id })
            val updated = repository.queuesWithTracks.first().firstOrNull { it.queue.id == activeId }
            if (updated != null) {
                playbackController.setQueueItems(
                    updated.tracks,
                    if (wasEmpty) 0 else keepIdx,
                    if (wasEmpty) 0L else keepPos,
                    autoPlay = wasPlaying
                )
            }
            _messages.tryEmit("Added ${tracks.size} tracks from $label")
        }
    }

    fun playTracksNow(tracks: List<TrackEntity>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        maybeRequestNotifications()
        _isMiniPlayerDismissed.value = false
        val activeId = uiState.value.activeQueueId
        if (activeId <= 0L) return
        viewModelScope.launch {
            val safeIdx = startIndex.coerceIn(0, tracks.lastIndex)
            repository.replaceQueueTracks(activeId, tracks.map { it.id }, safeIdx, 0L)
            playbackController.setQueueItems(tracks, safeIdx, 0L, autoPlay = true)
        }
    }

    fun playQueueItemAt(index: Int) {
        maybeRequestNotifications()
        _isMiniPlayerDismissed.value = false
        val active = uiState.value.activeQueue ?: return
        if (index !in active.tracks.indices) return
        viewModelScope.launch {
            repository.saveQueuePlaybackState(active.queue.id, index, 0L)
            if (playbackController.snapshot.value.currentMediaId == null) {
                playbackController.setQueueItems(active.tracks, index, 0L, autoPlay = true)
            } else {
                playbackController.playAtIndex(index, 0L)
            }
        }
    }

    fun removeTrackFromQueue(position: Int) {
        val activeId = uiState.value.activeQueueId
        if (activeId <= 0L) return
        viewModelScope.launch {
            val wasPlaying = playbackController.snapshot.value.isPlaying
            repository.removeTrackFromQueue(activeId, position)
            val updated = repository.queuesWithTracks.first().firstOrNull { it.queue.id == activeId }
            if (updated != null) {
                playbackController.setQueueItems(
                    updated.tracks,
                    updated.queue.activeTrackIndex,
                    updated.queue.lastPositionMs,
                    autoPlay = wasPlaying && updated.tracks.isNotEmpty()
                )
            }
        }
    }

    fun moveTrackInQueue(fromIndex: Int, toIndex: Int) {
        val activeId = uiState.value.activeQueueId
        if (activeId <= 0L) return
        viewModelScope.launch {
            val keepPos = playbackController.currentPositionMs()
            val wasPlaying = playbackController.snapshot.value.isPlaying
            repository.moveTrackInQueue(activeId, fromIndex, toIndex)
            val updated = repository.queuesWithTracks.first().firstOrNull { it.queue.id == activeId }
            if (updated != null) {
                playbackController.setQueueItems(
                    updated.tracks,
                    updated.queue.activeTrackIndex,
                    keepPos,
                    autoPlay = wasPlaying
                )
            }
        }
    }

    // --- Transport Controls ---
    fun togglePlayPause() {
        maybeRequestNotifications()
        _isMiniPlayerDismissed.value = false
        val state = uiState.value
        if (state.playback.currentMediaId == null && !state.activeQueue?.tracks.isNullOrEmpty()) {
            val q = state.activeQueue!!
            playbackController.setQueueItems(q.tracks, q.queue.activeTrackIndex, q.queue.lastPositionMs, autoPlay = true)
            return
        }
        if (state.playback.isPlaying) {
            saveActivePositionNow()
        }
        playbackController.togglePlayPause()
    }

    fun dismissMiniPlayer() {
        saveActivePositionNow()
        playbackController.pause()
        _isMiniPlayerDismissed.value = true
        _dismissedNotice.tryEmit(Unit)
    }

    fun resumeMiniPlayer() {
        _isMiniPlayerDismissed.value = false
        val state = uiState.value
        if (state.playback.currentMediaId == null && !state.activeQueue?.tracks.isNullOrEmpty()) {
            val q = state.activeQueue!!
            playbackController.setQueueItems(q.tracks, q.queue.activeTrackIndex, q.queue.lastPositionMs, autoPlay = true)
        } else if (!state.playback.isPlaying) {
            playbackController.togglePlayPause()
        }
    }

    fun skipNext() {
        _isMiniPlayerDismissed.value = false
        playbackController.skipNext()
        saveActivePositionNow()
    }

    fun skipPrevious() {
        _isMiniPlayerDismissed.value = false
        playbackController.skipPrevious()
        saveActivePositionNow()
    }

    fun seekTo(positionMs: Long) {
        playbackController.seekTo(positionMs)
        viewModelScope.launch {
            val activeId = uiState.value.activeQueueId
            if (activeId > 0L) {
                repository.saveQueuePlaybackState(activeId, playbackController.currentMediaItemIndex(), positionMs)
            }
        }
    }

    fun seekBackward10s() {
        playbackController.seekBy(-10_000L)
        saveActivePositionNow()
    }

    fun seekForward10s() {
        playbackController.seekBy(10_000L)
        saveActivePositionNow()
    }

    fun cycleAbLoop() {
        val status = playbackController.cycleAbLoop()
        _messages.tryEmit(status)
    }

    fun clearAbLoop() {
        playbackController.clearAbLoop()
    }

    fun toggleShuffle() {
        val next = !uiState.value.preferences.shuffleEnabled
        viewModelScope.launch {
            preferencesRepo.setShuffleEnabled(next)
            playbackController.setShuffleEnabled(next)
        }
    }

    fun cycleRepeatMode() {
        val next = when (uiState.value.preferences.repeatMode) {
            RepeatModeOption.OFF -> RepeatModeOption.ALL
            RepeatModeOption.ALL -> RepeatModeOption.ONE
            RepeatModeOption.ONE -> RepeatModeOption.OFF
        }
        viewModelScope.launch {
            preferencesRepo.setRepeatMode(next)
            playbackController.setRepeatMode(next)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val prefs = uiState.value.preferences
        viewModelScope.launch {
            preferencesRepo.setPlaybackSpeed(speed)
            playbackController.setPlaybackSpeed(speed)
            persistActiveQueueAudioMemory(prefs.copy(playbackSpeed = speed))
        }
    }

    fun setPlaybackPitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.75f, 1.5f)
        val prefs = uiState.value.preferences
        viewModelScope.launch {
            preferencesRepo.setPlaybackPitch(clamped)
            playbackController.setPlaybackPitch(clamped)
            persistActiveQueueAudioMemory(prefs.copy(playbackPitch = clamped))
        }
    }

    fun toggleSkipSilence() {
        val next = !uiState.value.preferences.skipSilenceEnabled
        viewModelScope.launch {
            preferencesRepo.setSkipSilenceEnabled(next)
            playbackController.setSkipSilence(next)
            _messages.tryEmit(if (next) "Skip silence enabled" else "Skip silence off")
        }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(0, 8)
        viewModelScope.launch {
            preferencesRepo.setCrossfadeSeconds(clamped)
            playbackController.setCrossfadeSeconds(clamped)
            _messages.tryEmit(if (clamped == 0) "Crossfade off" else "Crossfade set to ${clamped}s")
        }
    }

    // --- 5-Band Equalizer, Bass Boost, Virtualizer & Loudness ---
    fun setEqEnabled(enabled: Boolean) {
        val prefs = uiState.value.preferences
        viewModelScope.launch {
            preferencesRepo.setEqEnabled(enabled)
            playbackController.applyEqualizer(
                enabled,
                prefs.eqBandLevelsDb,
                prefs.bassBoostStrength,
                prefs.virtualizerStrength,
                prefs.loudnessGainMb
            )
            persistActiveQueueAudioMemory(prefs.copy(eqEnabled = enabled))
        }
    }

    fun selectEqPreset(preset: EqPreset) {
        val prefs = uiState.value.preferences
        viewModelScope.launch {
            preferencesRepo.setEqEnabled(true)
            preferencesRepo.setEqPresetAndBands(preset, preset.gainsDb)
            playbackController.applyEqualizer(
                true,
                preset.gainsDb,
                prefs.bassBoostStrength,
                prefs.virtualizerStrength,
                prefs.loudnessGainMb
            )
            persistActiveQueueAudioMemory(
                prefs.copy(eqEnabled = true, eqPreset = preset, eqBandLevelsDb = preset.gainsDb)
            )
        }
    }

    fun setEqBandGain(bandIndex: Int, gainDb: Float) {
        if (bandIndex !in 0..4) return
        val prefs = uiState.value.preferences
        val updated = prefs.eqBandLevelsDb.toMutableList()
        while (updated.size < 5) updated.add(0f)
        updated[bandIndex] = gainDb.coerceIn(-12f, 12f)
        viewModelScope.launch {
            preferencesRepo.setEqEnabled(true)
            preferencesRepo.setEqPresetAndBands(EqPreset.CUSTOM, updated)
            playbackController.applyEqualizer(
                true,
                updated,
                prefs.bassBoostStrength,
                prefs.virtualizerStrength,
                prefs.loudnessGainMb
            )
            persistActiveQueueAudioMemory(
                prefs.copy(eqEnabled = true, eqPreset = EqPreset.CUSTOM, eqBandLevelsDb = updated)
            )
        }
    }

    fun setBassBoostStrength(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        val prefs = uiState.value.preferences
        viewModelScope.launch {
            preferencesRepo.setEqEnabled(true)
            preferencesRepo.setBassBoostStrength(clamped)
            playbackController.applyEqualizer(
                true,
                prefs.eqBandLevelsDb,
                clamped,
                prefs.virtualizerStrength,
                prefs.loudnessGainMb
            )
            persistActiveQueueAudioMemory(prefs.copy(eqEnabled = true, bassBoostStrength = clamped))
        }
    }

    fun setVirtualizerStrength(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        val prefs = uiState.value.preferences
        viewModelScope.launch {
            preferencesRepo.setEqEnabled(true)
            preferencesRepo.setVirtualizerStrength(clamped)
            playbackController.applyEqualizer(
                true,
                prefs.eqBandLevelsDb,
                prefs.bassBoostStrength,
                clamped,
                prefs.loudnessGainMb
            )
            persistActiveQueueAudioMemory(prefs.copy(eqEnabled = true, virtualizerStrength = clamped))
        }
    }

    fun setLoudnessGainMb(gainMb: Int) {
        val clamped = gainMb.coerceIn(0, 1000)
        val prefs = uiState.value.preferences
        viewModelScope.launch {
            preferencesRepo.setEqEnabled(true)
            preferencesRepo.setLoudnessGainMb(clamped)
            playbackController.applyEqualizer(
                true,
                prefs.eqBandLevelsDb,
                prefs.bassBoostStrength,
                prefs.virtualizerStrength,
                clamped
            )
            persistActiveQueueAudioMemory(prefs.copy(eqEnabled = true, loudnessGainMb = clamped))
        }
    }

    private suspend fun persistActiveQueueAudioMemory(prefs: PlayerPreferences) {
        val activeId = uiState.value.activeQueueId
        if (activeId <= 0L) return
        repository.updateQueueAudioSettings(
            queueId = activeId,
            speed = prefs.playbackSpeed,
            pitch = prefs.playbackPitch,
            eqEnabled = prefs.eqEnabled,
            eqPreset = prefs.eqPreset.name,
            eqBandsDb = prefs.eqBandLevelsDb.take(5).joinToString(",") { "%.2f".format(it) },
            bassBoost = prefs.bassBoostStrength,
            virtualizer = prefs.virtualizerStrength,
            loudnessMb = prefs.loudnessGainMb
        )
    }

    // --- Favorites & Track Bookmarks ---
    fun toggleFavorite(track: TrackEntity) {
        val next = !track.isFavorite
        viewModelScope.launch {
            repository.setTrackFavorite(track.id, next)
            _messages.tryEmit(if (next) "Added to Favorites" else "Removed from Favorites")
        }
    }

    fun addBookmark(trackId: Long, positionMs: Long, note: String) {
        viewModelScope.launch {
            repository.addBookmark(trackId, positionMs, note)
            _messages.tryEmit("Bookmark saved at ${LrcParser.formatDuration(positionMs)}")
        }
    }

    fun deleteBookmark(bookmarkId: Long) {
        viewModelScope.launch {
            repository.deleteBookmark(bookmarkId)
            _messages.tryEmit("Bookmark removed")
        }
    }

    // --- Lyrics Preferences & Theme ---
    fun nudgeLyricOffset(deltaMs: Long) {
        val next = (uiState.value.preferences.lyricOffsetMs + deltaMs).coerceIn(-10_000L, 10_000L)
        viewModelScope.launch { preferencesRepo.setLyricOffsetMs(next) }
    }

    fun resetLyricOffset() {
        viewModelScope.launch { preferencesRepo.setLyricOffsetMs(0L) }
    }

    fun cycleLyricFontSize() {
        val next = when (uiState.value.preferences.lyricFontSize) {
            "S" -> "M"
            "M" -> "L"
            else -> "S"
        }
        viewModelScope.launch { preferencesRepo.setLyricFontSize(next) }
    }

    fun setAppTheme(themeName: String, displayName: String) {
        viewModelScope.launch {
            preferencesRepo.setAppTheme(themeName)
            _messages.tryEmit("Theme: $displayName")
        }
    }

    fun toggleAmoledBlack() {
        val next = !uiState.value.preferences.amoledBlackEnabled
        viewModelScope.launch {
            preferencesRepo.setAmoledBlackEnabled(next)
            _messages.tryEmit(if (next) "Pure AMOLED Black enabled" else "Standard dark surface enabled")
        }
    }

    fun toggleGlassmorphism() {
        val next = !uiState.value.preferences.glassmorphismEnabled
        viewModelScope.launch {
            preferencesRepo.setGlassmorphismEnabled(next)
            _messages.tryEmit(if (next) "Glassmorphism enabled" else "Classic solid surfaces restored")
        }
    }

    fun toggleVinylArtworkStyle() {
        val next = !uiState.value.preferences.vinylArtworkStyle
        viewModelScope.launch {
            preferencesRepo.setVinylArtworkStyle(next)
            _messages.tryEmit(if (next) "Spinning vinyl artwork enabled" else "Classic square artwork restored")
        }
    }

    fun toggleVolumeNormalization() {
        val next = !uiState.value.preferences.volumeNormalizationEnabled
        viewModelScope.launch {
            preferencesRepo.setVolumeNormalizationEnabled(next)
            playbackController.setVolumeNormalization(next)
            _messages.tryEmit(if (next) "Volume normalization enabled" else "Volume normalization off")
        }
    }

    fun togglePauseOnDisconnect() {
        val prefs = uiState.value.preferences
        val next = !prefs.pauseOnDisconnect
        viewModelScope.launch {
            preferencesRepo.setPauseOnDisconnect(next)
            playbackController.setHeadsetPreferences(next, prefs.resumeOnConnect)
            _messages.tryEmit(if (next) "Auto-pause on disconnect enabled" else "Auto-pause on disconnect off")
        }
    }

    fun toggleResumeOnConnect() {
        val prefs = uiState.value.preferences
        val next = !prefs.resumeOnConnect
        viewModelScope.launch {
            preferencesRepo.setResumeOnConnect(next)
            playbackController.setHeadsetPreferences(prefs.pauseOnDisconnect, next)
            _messages.tryEmit(if (next) "Auto-resume on headset connect enabled" else "Auto-resume on connect off")
        }
    }

    fun toggleAutoRescanOnLaunch() {
        val next = !uiState.value.preferences.autoRescanOnLaunch
        viewModelScope.launch {
            preferencesRepo.setAutoRescanOnLaunch(next)
            _messages.tryEmit(if (next) "Auto-rescan on launch enabled" else "Auto-rescan on launch off")
        }
    }

    // --- Sleep Timer ---
    fun setSleepTimerMinutes(minutes: Int) {
        sleepJob?.cancel()
        playbackController.setStopAfterCurrentTrack(false)
        if (minutes <= 0) {
            _sleepTimer.value = SleepTimerState()
            _messages.tryEmit("Sleep timer turned off")
            return
        }
        val totalSeconds = minutes * 60L
        _sleepTimer.value = SleepTimerState(label = "${minutes}m", remainingSeconds = totalSeconds)
        _messages.tryEmit("Sleep timer set for $minutes min")
        sleepJob = viewModelScope.launch {
            var remaining = totalSeconds
            while (isActive && remaining > 0L) {
                delay(1_000L)
                remaining--
                _sleepTimer.value = SleepTimerState(label = "${minutes}m", remainingSeconds = remaining)
            }
            if (isActive) {
                playbackController.pause()
                saveActivePositionNow()
                _sleepTimer.value = SleepTimerState()
                _messages.tryEmit("Sleep timer paused playback")
            }
        }
    }

    fun setSleepAfterCurrentTrack() {
        sleepJob?.cancel()
        playbackController.setStopAfterCurrentTrack(true)
        _sleepTimer.value = SleepTimerState(label = "End of track", stopAfterCurrentTrack = true)
        _messages.tryEmit("Playback will pause after this track")
    }

    fun cancelSleepTimer() {
        sleepJob?.cancel()
        playbackController.setStopAfterCurrentTrack(false)
        _sleepTimer.value = SleepTimerState()
    }

    // --- Tag & Lyrics Editing ---
    fun saveTrackInfo(trackId: Long, title: String?, artist: String?, album: String?) {
        viewModelScope.launch {
            repository.updateTrackTags(trackId, title, artist, album)
            val refreshed = repository.allTracks.first().firstOrNull { it.id == trackId }
            if (refreshed != null) {
                playbackController.updateCurrentItemMetadata(refreshed)
            }
            _messages.tryEmit("Track info saved locally")
        }
    }

    fun batchUpdateTrackTags(trackIds: List<Long>, artist: String?, album: String?) {
        if (trackIds.isEmpty()) return
        if (artist.isNullOrBlank() && album.isNullOrBlank()) return
        viewModelScope.launch {
            repository.batchUpdateTrackTags(trackIds, artist, album)
            val currentId = uiState.value.currentTrack?.id
            if (currentId != null && currentId in trackIds) {
                val refreshed = repository.allTracks.first().firstOrNull { it.id == currentId }
                if (refreshed != null) {
                    playbackController.updateCurrentItemMetadata(refreshed)
                }
            }
            _messages.tryEmit("Updated tags for ${trackIds.size} track(s)")
        }
    }

    fun deleteTracks(tracks: List<TrackEntity>) {
        if (tracks.isEmpty()) return
        val ids = tracks.map { it.id }
        viewModelScope.launch {
            val currentId = uiState.value.currentTrack?.id
            val removedCurrent = currentId != null && currentId in ids
            val wasPlaying = playbackController.snapshot.value.isPlaying
            repository.deleteTracks(ids)
            val activeId = uiState.value.activeQueueId
            if (activeId > 0L) {
                val updated = repository.queuesWithTracks.first().firstOrNull { it.queue.id == activeId }
                if (updated != null) {
                    val safeIdx = if (updated.tracks.isEmpty()) 0 else updated.queue.activeTrackIndex.coerceIn(0, updated.tracks.lastIndex)
                    val safePos = if (removedCurrent) 0L else updated.queue.lastPositionMs
                    playbackController.setQueueItems(
                        tracks = updated.tracks,
                        startIndex = safeIdx,
                        startPositionMs = safePos,
                        autoPlay = wasPlaying && !removedCurrent && updated.tracks.isNotEmpty()
                    )
                }
            }
            _messages.tryEmit(if (tracks.size == 1) "Removed \"${tracks.first().displayTitle}\" from library" else "Removed ${tracks.size} tracks from library")
        }
    }

    fun removeMissingTracks(context: Context) {
        viewModelScope.launch {
            val removedCount = repository.removeMissingTracks(context)
            if (removedCount > 0) {
                val activeId = uiState.value.activeQueueId
                if (activeId > 0L) {
                    val updated = repository.queuesWithTracks.first().firstOrNull { it.queue.id == activeId }
                    if (updated != null) {
                        val safeIdx = if (updated.tracks.isEmpty()) 0 else updated.queue.activeTrackIndex.coerceIn(0, updated.tracks.lastIndex)
                        playbackController.setQueueItems(
                            tracks = updated.tracks,
                            startIndex = safeIdx,
                            startPositionMs = 0L,
                            autoPlay = false
                        )
                    }
                }
                _messages.tryEmit("Removed $removedCount missing file(s) from library")
            } else {
                _messages.tryEmit("All library files are intact")
            }
        }
    }

    fun saveLyrics(trackId: Long, rawLrc: String) {
        viewModelScope.launch {
            repository.saveLyrics(trackId, rawLrc)
            _messages.tryEmit(if (rawLrc.isBlank()) "Lyrics cleared" else "Lyrics saved locally")
        }
    }

    fun updateTrackCoverArt(trackId: Long, sourceUri: Uri) {
        viewModelScope.launch {
            val savedPath = importer.saveCustomArtwork(trackId, sourceUri)
            if (savedPath != null) {
                repository.updateTrackArtwork(trackId, savedPath)
                val refreshed = repository.allTracks.first().firstOrNull { it.id == trackId }
                if (refreshed != null) {
                    playbackController.updateCurrentItemMetadata(refreshed)
                }
                _messages.tryEmit("Custom cover art updated")
            } else {
                _messages.tryEmit("Could not read selected image")
            }
        }
    }

    fun addTracksToQueue(queueId: Long, tracks: List<TrackEntity>) {
        if (tracks.isEmpty()) return
        viewModelScope.launch {
            repository.addTracksToQueue(queueId, tracks.map { it.id })
            if (queueId == uiState.value.activeQueueId) {
                val keepPos = playbackController.currentPositionMs()
                val keepIdx = playbackController.currentMediaItemIndex()
                val wasPlaying = playbackController.snapshot.value.isPlaying
                val updated = repository.queuesWithTracks.first().firstOrNull { it.queue.id == queueId }
                if (updated != null) {
                    playbackController.setQueueItems(updated.tracks, keepIdx, keepPos, autoPlay = wasPlaying)
                }
            }
            val queueName = uiState.value.queues.firstOrNull { it.queue.id == queueId }?.queue?.name ?: "Queue"
            _messages.tryEmit("Added ${tracks.size} track(s) to $queueName")
        }
    }

    fun addTracksToPlaylist(playlistId: Long, tracks: List<TrackEntity>) {
        if (tracks.isEmpty()) return
        viewModelScope.launch {
            repository.addTracksToPlaylist(playlistId, tracks.map { it.id })
            val name = uiState.value.playlists.firstOrNull { it.playlist.id == playlistId }?.playlist?.name ?: "playlist"
            _messages.tryEmit("Added ${tracks.size} track(s) to $name")
        }
    }

    // --- Playlists ---
    fun createPlaylist(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.createPlaylist(trimmed)
            _messages.tryEmit("Created playlist \"$trimmed\"")
        }
    }

    fun renamePlaylist(playlistId: Long, name: String) {
        viewModelScope.launch {
            repository.renamePlaylist(playlistId, name)
            _messages.tryEmit("Playlist renamed")
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            if (_selectedPlaylistId.value == playlistId) _selectedPlaylistId.value = null
            _messages.tryEmit("Playlist deleted")
        }
    }

    fun addTrackToPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch {
            repository.addTracksToPlaylist(playlistId, listOf(trackId))
            val name = uiState.value.playlists.firstOrNull { it.playlist.id == playlistId }?.playlist?.name ?: "playlist"
            _messages.tryEmit("Added to $name")
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, position: Int) {
        viewModelScope.launch {
            repository.removeTrackFromPlaylist(playlistId, position)
        }
    }

    fun saveActivePositionNow() {
        val activeId = uiState.value.activeQueueId
        if (activeId > 0L) {
            val idx = playbackController.currentMediaItemIndex()
            val pos = playbackController.currentPositionMs()
            viewModelScope.launch {
                repository.saveQueuePlaybackState(activeId, idx, pos)
            }
        }
    }

    private suspend fun syncActiveQueueToPlayer(autoPlay: Boolean) {
        val activeId = uiState.value.activeQueueId
        if (activeId <= 0L) return
        val updated = repository.queuesWithTracks.first().firstOrNull { it.queue.id == activeId } ?: return
        playbackController.setQueueItems(
            tracks = updated.tracks,
            startIndex = updated.queue.activeTrackIndex,
            startPositionMs = updated.queue.lastPositionMs,
            autoPlay = autoPlay
        )
    }

    private fun maybeRequestNotifications() {
        if (!notifPrompted) {
            notifPrompted = true
            _requestNotificationPermission.tryEmit(Unit)
        }
    }

    override fun onCleared() {
        sleepJob?.cancel()
        saveActivePositionNow()
        playbackController.release()
        super.onCleared()
    }

    private data class DataBundle(
        val tracks: List<TrackEntity>,
        val queues: List<QueueWithTracks>,
        val playlists: List<PlaylistWithTracks>,
        val lyrics: Map<Long, String>,
        val prefs: PlayerPreferences
    )

    private data class NavBundle(
        val tab: BeatzTab,
        val query: String,
        val folderPath: String?,
        val playlistId: Long?,
        val isImporting: Boolean
    )

    private data class RuntimeBundle(
        val playback: PlaybackSnapshot,
        val sleepTimer: SleepTimerState,
        val isLoading: Boolean,
        val isMiniPlayerDismissed: Boolean
    )

    private data class FilterBundle(
        val smartPlaylist: SmartPlaylistType?,
        val artistFilter: String?,
        val albumFilter: String?,
        val bookmarks: Map<Long, List<TrackBookmarkEntity>>
    )

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return BeatzViewModel(
                    repository = container.repository,
                    preferencesRepo = container.preferencesRepository,
                    importer = container.audioImporter,
                    demoSeeder = container.demoTrackSeeder,
                    playbackController = container.playbackController
                ) as T
            }
        }
    }
}
