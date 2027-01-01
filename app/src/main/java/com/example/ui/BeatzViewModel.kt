package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.import.AudioImporter
import com.example.data.import.DemoTrackSeeder
import com.example.data.local.AudioDeviceProfileCodec
import com.example.data.local.CollectionSortOption
import com.example.data.local.DeviceAudioProfile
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
import com.example.data.local.QueueSnapshotEntity
import com.example.data.local.SmartPlaylistEntity
import com.example.data.local.CrossfeedMode
import com.example.data.local.ReplayGainMode
import com.example.data.power.BeatzBackupManager
import com.example.data.power.BeatzBackupPayload
import com.example.data.power.DuplicateFinder
import com.example.data.power.M3uPlaylistCodec
import com.example.data.power.ReplayGainScanState
import com.example.data.power.ReplayGainScanner
import com.example.data.power.SmartPlaylistEngine
import com.example.data.preferences.PlayerPreferences
import com.example.data.preferences.PlayerPreferencesRepository
import com.example.data.repository.BeatzRepository
import com.example.playback.PlaybackController
import com.example.playback.PlaybackSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

    val smartPlaylists: StateFlow<List<SmartPlaylistEntity>> = repository.smartPlaylists
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val queueSnapshots: StateFlow<List<QueueSnapshotEntity>> = repository.queueSnapshots
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _undoNotice = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val undoNotice: SharedFlow<String> = _undoNotice.asSharedFlow()

    private val _lastSnapshotId = MutableStateFlow<Long?>(null)

    private var lastActiveTrackIdForPos: Long? = null

    private val _replayGainScanState = MutableStateFlow(ReplayGainScanState())
    val replayGainScanState: StateFlow<ReplayGainScanState> = _replayGainScanState.asStateFlow()
    private var replayGainScanJob: Job? = null
    private var lastPushedReplayGainKey: String? = null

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
        val minDurationMs = data.prefs.minTrackDurationSec.coerceAtLeast(0) * 1000L
        val excluded = data.prefs.excludedFolders
        val visibleTracks = data.tracks.filter { track ->
            val notExcluded = track.folderPath !in excluded
            val meetsMinDur = minDurationMs <= 0L || track.durationMs == 0L || track.durationMs >= minDurationMs
            notExcluded && meetsMinDur
        }

        val query = nav.query.trim().lowercase()
        val artistFilter = filter.artistFilter
        val albumFilter = filter.albumFilter
        val searched = visibleTracks.filter { track ->
            val matchesQuery = query.isEmpty() ||
                track.displayTitle.lowercase().contains(query) ||
                track.displayArtist.lowercase().contains(query) ||
                track.displayAlbum.lowercase().contains(query) ||
                track.displayGenre.lowercase().contains(query) ||
                track.displayAlbumArtist.lowercase().contains(query) ||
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

        val artists = visibleTracks.map { it.displayArtist }.distinct().sortedBy { it.lowercase() }
        val albums = visibleTracks.map { it.displayAlbum }.distinct().sortedBy { it.lowercase() }
        val favorites = visibleTracks.filter { it.isFavorite }.sortedBy { it.displayTitle.lowercase() }
        val recentlyPlayed = visibleTracks.filter { it.lastPlayedAt > 0L }.sortedByDescending { it.lastPlayedAt }
        val mostPlayed = visibleTracks.filter { it.playCount > 0 }.sortedByDescending { it.playCount }

        val folders = visibleTracks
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
        viewModelScope.launch {
            uiState.collect { state ->
                val prefs = state.preferences
                val track = state.currentTrack
                val mode = ReplayGainMode.fromName(prefs.replayGainMode)
                val key = "${track?.id}|${track?.replayGainTrackDb}|${track?.replayGainAlbumDb}|${track?.replayGainPeak}|${mode.name}|${prefs.replayGainPreampDb}|${prefs.replayGainPreventClipping}"
                if (key != lastPushedReplayGainKey) {
                    lastPushedReplayGainKey = key
                    val gainDb = ReplayGainScanner.resolveGainDb(
                        track = track,
                        mode = mode,
                        rgPreampDb = prefs.replayGainPreampDb,
                        preventClipping = prefs.replayGainPreventClipping
                    )
                    playbackController.setReplayGainDb(gainDb)
                }
            }
        }
        playbackController.onTrackTransition = { _, newIndex, endedNaturally ->
            viewModelScope.launch {
                val activeId = uiState.value.activeQueueId
                if (activeId > 0L) {
                    repository.saveQueuePlaybackState(activeId, newIndex, 0L)
                }
                val sleep = _sleepTimer.value
                if (endedNaturally && sleep.stopAfterCurrentTrack) {
                    _sleepTimer.value = SleepTimerState(fadeOutEnabled = uiState.value.preferences.sleepFadeOutEnabled)
                    _messages.tryEmit("Sleep timer paused playback")
                } else if (endedNaturally && sleep.remainingTracks > 0) {
                    val left = sleep.remainingTracks - 1
                    if (left <= 0) {
                        playbackController.pause()
                        saveActivePositionNow()
                        _sleepTimer.value = SleepTimerState(fadeOutEnabled = uiState.value.preferences.sleepFadeOutEnabled)
                        _messages.tryEmit("Sleep timer paused after tracks")
                    } else {
                        playbackController.setStopAfterCurrentTrack(left == 1)
                        _sleepTimer.value = sleep.copy(
                            label = "$left track${if (left == 1) "" else "s"}",
                            remainingTracks = left
                        )
                    }
                }
            }
        }
        playbackController.onRepeatOneCycle = {
            val prefs = uiState.value.preferences
            if (prefs.repeatMode == RepeatModeOption.ONE && prefs.repeatOneTargetCount > 0) {
                val nextRem = repeatOneRemaining - 1
                if (nextRem <= 0) {
                    repeatOneRemaining = 0
                    viewModelScope.launch {
                        preferencesRepo.setRepeatMode(RepeatModeOption.ALL)
                        playbackController.setRepeatMode(RepeatModeOption.ALL)
                        _messages.tryEmit("Finished ${prefs.repeatOneTargetCount}× repeat • continuing queue")
                    }
                } else {
                    repeatOneRemaining = nextRem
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
                val state = uiState.value
                val activeId = state.activeQueueId
                if (activeId > 0L) {
                    repository.saveQueuePlaybackState(activeId, index, posMs)
                }
                val track = state.currentTrack
                if (track != null && shouldRememberPosition(track, state.preferences.rememberPositionMode)) {
                    repository.saveTrackPosition(track.id, posMs, state.effectiveDurationMs)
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

            if (prefs.autoRescanOnLaunch && (prefs.savedFolderUris.isNotEmpty() || importer.hasAudioReadPermission())) {
                launch {
                    val beforeCount = repository.allTracks.first().size
                    var addedAny = 0
                    if (importer.hasAudioReadPermission()) {
                        val msRes = runCatching { importer.scanDeviceAudio() }.getOrNull()
                        if (msRes != null) addedAny += msRes.importedCount
                    }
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
                    val shouldAutoResume = prefs.autoResumeOnLaunch && target.tracks.isNotEmpty()
                    val launchPos = if (shouldAutoResume && prefs.smartResumeRewindSec > 0 && target.queue.lastPositionMs > 0L) {
                        (target.queue.lastPositionMs - prefs.smartResumeRewindSec * 1000L).coerceAtLeast(0L)
                    } else {
                        target.queue.lastPositionMs
                    }
                    playbackController.setQueueItems(
                        tracks = target.tracks,
                        startIndex = target.queue.activeTrackIndex,
                        startPositionMs = launchPos,
                        autoPlay = shouldAutoResume
                    )
                    if (shouldAutoResume && launchPos < target.queue.lastPositionMs) {
                        _messages.tryEmit("Resumed (-${prefs.smartResumeRewindSec}s)")
                    }
                    playbackController.setShuffleEnabled(prefs.shuffleEnabled)
                    playbackController.setRepeatMode(prefs.repeatMode)
                    val q = target.queue
                    val speed = q.savedSpeed ?: prefs.playbackSpeed
                    val pitch = q.savedPitch ?: prefs.playbackPitch
                    val useDeviceEq = prefs.autoSwitchEqByDevice
                    val eqEnabled = if (useDeviceEq) prefs.eqEnabled else (q.savedEqEnabled ?: prefs.eqEnabled)
                    val eqBands = if (useDeviceEq) {
                        prefs.eqBandLevelsDb
                    } else {
                        q.savedEqBandsDb
                            ?.split(",")
                            ?.mapNotNull { it.toFloatOrNull() }
                            ?.takeIf { it.size == 5 }
                            ?: prefs.eqBandLevelsDb
                    }
                    val bass = if (useDeviceEq) prefs.bassBoostStrength else (q.savedBassBoost ?: prefs.bassBoostStrength)
                    val virt = if (useDeviceEq) prefs.virtualizerStrength else (q.savedVirtualizer ?: prefs.virtualizerStrength)
                    val loud = if (useDeviceEq) prefs.loudnessGainMb else (q.savedLoudnessMb ?: prefs.loudnessGainMb)
                    playbackController.setPlaybackSpeedAndPitch(speed, pitch)
                    playbackController.setSkipSilence(prefs.skipSilenceEnabled)
                    playbackController.setCrossfadeSeconds(prefs.crossfadeSeconds)
                    playbackController.applyEqualizer(eqEnabled, eqBands, bass, virt, loud)
                    playbackController.setVolumeNormalization(prefs.volumeNormalizationEnabled)
                    playbackController.setHeadsetPreferences(prefs.pauseOnDisconnect, prefs.resumeOnConnect)
                    playbackController.setPowerPreferences(
                        fadeDurationMs = prefs.fadeDurationMs,
                        headsetDoubleClick = prefs.headsetDoubleClickAction,
                        headsetTripleClick = prefs.headsetTripleClickAction,
                        notificationActionsCsv = prefs.notificationCustomActions,
                        widgetExtraAction = prefs.widgetExtraAction,
                        widgetShowQueueName = prefs.widgetShowQueueName,
                        queueName = target.queue.name
                    )
                    playbackController.setAudioPrecision(
                        preampDb = prefs.preampDb,
                        balance = prefs.audioBalance,
                        mono = prefs.monoAudioEnabled
                    )
                    playbackController.setCrossfeedMode(CrossfeedMode.fromName(prefs.crossfeedMode))
                    playbackController.setReplayGainDb(
                        ReplayGainScanner.resolveGainDb(
                            track = target.tracks.getOrNull(target.queue.activeTrackIndex.coerceIn(0, (target.tracks.size - 1).coerceAtLeast(0))),
                            mode = ReplayGainMode.fromName(prefs.replayGainMode),
                            rgPreampDb = prefs.replayGainPreampDb,
                            preventClipping = prefs.replayGainPreventClipping
                        )
                    )
                    playbackController.setAutoSwitchEqByDevice(prefs.autoSwitchEqByDevice)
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
    fun requiredAudioPermission(): String = importer.requiredAudioPermission()

    fun hasAudioReadPermission(): Boolean = importer.hasAudioReadPermission()

    fun scanDeviceMusic() {
        viewModelScope.launch {
            _isImporting.value = true
            try {
                val beforeCount = repository.allTracks.first().size
                val result = importer.scanDeviceAudio()
                if (result.accessDenied && result.importedCount == 0) {
                    _messages.tryEmit(result.errorMessage ?: "Audio permission required to scan device music")
                    return@launch
                }
                if (result.importedCount > 0) {
                    val activeId = uiState.value.activeQueueId
                    if (activeId > 0L && uiState.value.activeQueue?.tracks.isNullOrEmpty()) {
                        repository.replaceQueueTracks(activeId, result.trackIds, 0, 0L)
                        syncActiveQueueToPlayer(autoPlay = false)
                    }
                    val afterCount = repository.allTracks.first().size
                    val netNew = (afterCount - beforeCount).coerceAtLeast(0)
                    val folderLabel = if (result.folderCount > 0) " across ${result.folderCount} folder(s)" else ""
                    val lyricNote = if (result.lyricsMatchedCount > 0) " • ${result.lyricsMatchedCount} lyrics" else ""
                    val msg = if (beforeCount == 0 || netNew == result.importedCount) {
                        "Found ${result.importedCount} song(s)$folderLabel$lyricNote"
                    } else if (netNew > 0) {
                        "Added $netNew new song(s) • ${result.importedCount} total$folderLabel$lyricNote"
                    } else {
                        "Library up to date • ${result.importedCount} song(s)$folderLabel$lyricNote"
                    }
                    _messages.tryEmit(msg)
                } else {
                    _messages.tryEmit(result.errorMessage ?: "No supported audio files found on device")
                }
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun importFolder(treeUri: Uri) {
        viewModelScope.launch {
            _isImporting.value = true
            try {
                val result = importer.importFolder(treeUri)
                if (result.accessDenied) {
                    _messages.tryEmit(
                        result.errorMessage
                            ?: "Folder access blocked by Android. Try Scan Device Music instead."
                    )
                    return@launch
                }
                // Only persist the folder URI once we know we can actually read it.
                preferencesRepo.addSavedFolderUri(treeUri.toString())
                if (result.importedCount > 0) {
                    val activeId = uiState.value.activeQueueId
                    if (activeId > 0L && uiState.value.activeQueue?.tracks.isNullOrEmpty()) {
                        repository.replaceQueueTracks(activeId, result.trackIds, 0, 0L)
                        syncActiveQueueToPlayer(autoPlay = false)
                    }
                    val notes = buildList {
                        if (result.cueSplitCount > 0) add("${result.cueSplitCount} from CUE")
                        if (result.lyricsMatchedCount > 0) add("${result.lyricsMatchedCount} .lrc matched")
                    }
                    val noteSuffix = if (notes.isNotEmpty()) " (${notes.joinToString(", ")})" else ""
                    _messages.tryEmit("Imported ${result.importedCount} tracks$noteSuffix")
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
        val canScanMediaStore = importer.hasAudioReadPermission()
        if (uris.isEmpty() && !canScanMediaStore) {
            _messages.tryEmit("No saved folders to rescan yet")
            return
        }
        viewModelScope.launch {
            _isImporting.value = true
            try {
                val beforeCount = repository.allTracks.first().size
                var totalChecked = 0
                var totalLyrics = 0
                var totalCue = 0
                if (canScanMediaStore) {
                    val msRes = runCatching { importer.scanDeviceAudio() }.getOrNull()
                    if (msRes != null) {
                        totalChecked += msRes.importedCount
                        totalLyrics += msRes.lyricsMatchedCount
                    }
                }
                for (uriStr in uris) {
                    val result = runCatching { importer.importFolder(Uri.parse(uriStr)) }.getOrNull()
                    if (result != null && !result.accessDenied) {
                        totalChecked += result.importedCount
                        totalLyrics += result.lyricsMatchedCount
                        totalCue += result.cueSplitCount
                    }
                }
                val afterCount = repository.allTracks.first().size
                val netNew = (afterCount - beforeCount).coerceAtLeast(0)
                val extras = buildString {
                    if (totalCue > 0) append(" • $totalCue CUE")
                    if (totalLyrics > 0) append(" • $totalLyrics .lrc")
                }
                val msg = if (netNew > 0) {
                    "Rescan added $netNew new track(s)$extras"
                } else {
                    "Rescanned: $totalChecked track(s) checked$extras"
                }
                _messages.tryEmit(msg)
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
            val wasPlaying = playbackController.snapshot.value.isPlaying
            val shouldContinue = wasPlaying && prefs.keepPlayingOnQueueSwitch && target.tracks.isNotEmpty()
            playbackController.pause()
            _isMiniPlayerDismissed.value = false
            preferencesRepo.setActiveQueueId(targetQueueId)

            val freshQueue = repository.getQueueById(targetQueueId) ?: target.queue
            val safeIdx = freshQueue.activeTrackIndex.coerceIn(0, (target.tracks.size - 1).coerceAtLeast(0))
            val rawPos = if (target.tracks.isEmpty()) 0L else freshQueue.lastPositionMs.coerceAtLeast(0L)
            val resumePos = if (shouldContinue && prefs.smartResumeRewindSec > 0 && rawPos > 0L) {
                (rawPos - prefs.smartResumeRewindSec * 1000L).coerceAtLeast(0L)
            } else {
                rawPos
            }
            playbackController.setQueueItems(
                tracks = target.tracks,
                startIndex = safeIdx,
                startPositionMs = resumePos,
                autoPlay = shouldContinue
            )
            lastPausedAtMs = 0L

            // Restore target queue's saved speed & pitch; device EQ overrides queue EQ when auto-switch is enabled
            val nextSpeed = freshQueue.savedSpeed ?: prefs.playbackSpeed
            val nextPitch = freshQueue.savedPitch ?: prefs.playbackPitch
            preferencesRepo.setPlaybackSpeed(nextSpeed)
            preferencesRepo.setPlaybackPitch(nextPitch)
            playbackController.setPlaybackSpeedAndPitch(nextSpeed, nextPitch)

            val nextEqPreset: EqPreset
            if (!prefs.autoSwitchEqByDevice) {
                val nextEqEnabled = freshQueue.savedEqEnabled ?: prefs.eqEnabled
                nextEqPreset = freshQueue.savedEqPreset?.let { EqPreset.fromName(it) } ?: prefs.eqPreset
                val nextEqBands = freshQueue.savedEqBandsDb
                    ?.split(",")
                    ?.mapNotNull { it.toFloatOrNull() }
                    ?.takeIf { it.size == 5 }
                    ?: prefs.eqBandLevelsDb
                val nextBass = freshQueue.savedBassBoost ?: prefs.bassBoostStrength
                val nextVirt = freshQueue.savedVirtualizer ?: prefs.virtualizerStrength
                val nextLoud = freshQueue.savedLoudnessMb ?: prefs.loudnessGainMb

                preferencesRepo.setEqEnabled(nextEqEnabled)
                preferencesRepo.setEqPresetAndBands(nextEqPreset, nextEqBands)
                preferencesRepo.setBassBoostStrength(nextBass)
                preferencesRepo.setVirtualizerStrength(nextVirt)
                preferencesRepo.setLoudnessGainMb(nextLoud)
                playbackController.applyEqualizer(nextEqEnabled, nextEqBands, nextBass, nextVirt, nextLoud)
            } else {
                nextEqPreset = prefs.eqPreset
            }
            playbackController.setPowerPreferences(queueName = target.queue.name)

            val notes = buildList {
                if (freshQueue.lastPositionMs > 0L) add(LrcParser.formatDuration(freshQueue.lastPositionMs))
                if (freshQueue.savedSpeed != null && freshQueue.savedSpeed != 1.0f) add("${nextSpeed}x")
                if (!prefs.autoSwitchEqByDevice && freshQueue.savedEqEnabled == true) add(nextEqPreset.displayName)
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
            val snapId = repository.captureQueueSnapshot(queueId, "Cleared queue")
            repository.clearQueue(queueId)
            if (queueId == uiState.value.activeQueueId) {
                playbackController.setQueueItems(emptyList(), 0, 0L, autoPlay = false)
            }
            if (snapId != null) {
                _lastSnapshotId.value = snapId
                _undoNotice.tryEmit("Queue cleared")
            } else {
                _messages.tryEmit("Queue cleared")
            }
        }
    }

    fun addTrackToQueue(queueId: Long, track: TrackEntity, playNext: Boolean = false) {
        viewModelScope.launch {
            val actionLabel = if (playNext) "Play Next: ${track.displayTitle}" else "Added: ${track.displayTitle}"
            val snapId = repository.captureQueueSnapshot(queueId, actionLabel)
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
            val msg = if (playNext) "Playing next in $queueName" else "Added to $queueName"
            if (snapId != null) {
                _lastSnapshotId.value = snapId
                _undoNotice.tryEmit(msg)
            } else {
                _messages.tryEmit(msg)
            }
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
            saveCurrentTrackMemoryIfNeeded()
            repository.captureQueueSnapshot(activeId, "Replaced queue")?.let { _lastSnapshotId.value = it }
            val safeIdx = startIndex.coerceIn(0, tracks.lastIndex)
            val targetTrack = tracks[safeIdx]
            val resumePos = if (shouldRememberPosition(targetTrack, uiState.value.preferences.rememberPositionMode) &&
                targetTrack.savedPositionMs > 2_000L
            ) targetTrack.savedPositionMs else 0L
            repository.replaceQueueTracks(activeId, tracks.map { it.id }, safeIdx, resumePos)
            playbackController.setQueueItems(tracks, safeIdx, resumePos, autoPlay = true)
            if (resumePos > 0L) {
                _messages.tryEmit("Resumed at ${LrcParser.formatDuration(resumePos)}")
            }
        }
    }

    fun playQueueItemAt(index: Int) {
        maybeRequestNotifications()
        _isMiniPlayerDismissed.value = false
        val active = uiState.value.activeQueue ?: return
        if (index !in active.tracks.indices) return
        viewModelScope.launch {
            saveCurrentTrackMemoryIfNeeded()
            val targetTrack = active.tracks[index]
            val resumePos = if (shouldRememberPosition(targetTrack, uiState.value.preferences.rememberPositionMode) &&
                targetTrack.savedPositionMs > 2_000L
            ) targetTrack.savedPositionMs else 0L
            repository.saveQueuePlaybackState(active.queue.id, index, resumePos)
            if (playbackController.snapshot.value.currentMediaId == null) {
                playbackController.setQueueItems(active.tracks, index, resumePos, autoPlay = true)
            } else {
                playbackController.playAtIndex(index, resumePos)
            }
            if (resumePos > 0L) {
                _messages.tryEmit("Resumed at ${LrcParser.formatDuration(resumePos)}")
            }
        }
    }

    fun removeTrackFromQueue(position: Int) {
        val activeId = uiState.value.activeQueueId
        if (activeId <= 0L) return
        viewModelScope.launch {
            val wasPlaying = playbackController.snapshot.value.isPlaying
            val snapId = repository.captureQueueSnapshot(activeId, "Removed track")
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
            if (snapId != null) {
                _lastSnapshotId.value = snapId
                _undoNotice.tryEmit("Removed track from queue")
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
        val prefs = state.preferences
        if (state.playback.currentMediaId == null && !state.activeQueue?.tracks.isNullOrEmpty()) {
            val q = state.activeQueue!!
            val safePos = if (prefs.smartResumeRewindSec > 0 && q.queue.lastPositionMs > 0L) {
                (q.queue.lastPositionMs - prefs.smartResumeRewindSec * 1000L).coerceAtLeast(0L)
            } else {
                q.queue.lastPositionMs
            }
            playbackController.setQueueItems(q.tracks, q.queue.activeTrackIndex, safePos, autoPlay = true)
            if (safePos < q.queue.lastPositionMs) {
                _messages.tryEmit("Resumed (-${prefs.smartResumeRewindSec}s)")
            }
            return
        }
        if (state.playback.isPlaying) {
            lastPausedAtMs = System.currentTimeMillis()
            saveActivePositionNow()
            playbackController.togglePlayPause()
        } else {
            val rewound = applySmartResumeRewindIfNeeded(prefs)
            playbackController.togglePlayPause()
            if (rewound > 0) {
                _messages.tryEmit("Resumed (-${rewound}s)")
            }
        }
    }

    fun dismissMiniPlayer() {
        lastPausedAtMs = System.currentTimeMillis()
        saveActivePositionNow()
        playbackController.pause()
        _isMiniPlayerDismissed.value = true
        _dismissedNotice.tryEmit(Unit)
    }

    fun resumeMiniPlayer() {
        _isMiniPlayerDismissed.value = false
        val state = uiState.value
        val prefs = state.preferences
        if (state.playback.currentMediaId == null && !state.activeQueue?.tracks.isNullOrEmpty()) {
            val q = state.activeQueue!!
            val safePos = if (prefs.smartResumeRewindSec > 0 && q.queue.lastPositionMs > 0L) {
                (q.queue.lastPositionMs - prefs.smartResumeRewindSec * 1000L).coerceAtLeast(0L)
            } else {
                q.queue.lastPositionMs
            }
            playbackController.setQueueItems(q.tracks, q.queue.activeTrackIndex, safePos, autoPlay = true)
        } else if (!state.playback.isPlaying) {
            val rewound = applySmartResumeRewindIfNeeded(prefs)
            playbackController.togglePlayPause()
            if (rewound > 0) {
                _messages.tryEmit("Resumed (-${rewound}s)")
            }
        }
    }

    private fun applySmartResumeRewindIfNeeded(prefs: PlayerPreferences): Int {
        val rewindSec = prefs.smartResumeRewindSec
        if (rewindSec <= 0 || lastPausedAtMs <= 0L) {
            lastPausedAtMs = 0L
            return 0
        }
        val elapsedMs = System.currentTimeMillis() - lastPausedAtMs
        lastPausedAtMs = 0L
        val minPauseMs = prefs.smartResumeMinPauseSec * 1000L
        val curPos = playbackController.currentPositionMs()
        if (elapsedMs >= minPauseMs && curPos > 1_000L) {
            val target = (curPos - rewindSec * 1000L).coerceAtLeast(0L)
            playbackController.seekTo(target)
            return rewindSec
        }
        return 0
    }

    fun skipNext() {
        _isMiniPlayerDismissed.value = false
        lastPausedAtMs = 0L
        playbackController.skipNext()
        saveActivePositionNow()
    }

    fun skipPrevious() {
        _isMiniPlayerDismissed.value = false
        lastPausedAtMs = 0L
        playbackController.skipPrevious()
        saveActivePositionNow()
    }

    fun seekTo(positionMs: Long) {
        lastPausedAtMs = 0L
        playbackController.seekTo(positionMs)
        viewModelScope.launch {
            val activeId = uiState.value.activeQueueId
            if (activeId > 0L) {
                repository.saveQueuePlaybackState(activeId, playbackController.currentMediaItemIndex(), positionMs)
            }
        }
    }

    private var repeatOneRemaining: Int = 0
    private var lastPausedAtMs: Long = 0L

    fun seekBackward10s() {
        val delta = uiState.value.preferences.skipIntervalSeconds.coerceIn(5, 60) * 1000L
        playbackController.seekBy(-delta)
        saveActivePositionNow()
    }

    fun seekForward10s() {
        val delta = uiState.value.preferences.skipIntervalSeconds.coerceIn(5, 60) * 1000L
        playbackController.seekBy(delta)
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
        val prefs = uiState.value.preferences
        val next = when (prefs.repeatMode) {
            RepeatModeOption.OFF -> RepeatModeOption.ALL
            RepeatModeOption.ALL -> RepeatModeOption.ONE
            RepeatModeOption.ONE -> RepeatModeOption.OFF
        }
        repeatOneRemaining = if (next == RepeatModeOption.ONE && prefs.repeatOneTargetCount > 0) {
            prefs.repeatOneTargetCount
        } else 0
        viewModelScope.launch {
            preferencesRepo.setRepeatMode(next)
            playbackController.setRepeatMode(next)
        }
    }

    fun setRepeatOneTargetCount(count: Int) {
        val clamped = count.coerceIn(0, 20)
        repeatOneRemaining = if (uiState.value.preferences.repeatMode == RepeatModeOption.ONE && clamped > 0) clamped else 0
        viewModelScope.launch {
            preferencesRepo.setRepeatOneTargetCount(clamped)
            _messages.tryEmit(if (clamped == 0) "Repeat One set to continuous" else "Repeat One set to ${clamped}×")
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

    // --- 5-Band Equalizer, Bass Boost, Virtualizer, Loudness & Per-Device Profiles ---
    fun setEqEnabled(enabled: Boolean) {
        val prefs = uiState.value.preferences
        val updated = prefs.copy(eqEnabled = enabled)
        viewModelScope.launch {
            preferencesRepo.setEqEnabled(enabled)
            playbackController.applyEqualizer(
                enabled,
                prefs.eqBandLevelsDb,
                prefs.bassBoostStrength,
                prefs.virtualizerStrength,
                prefs.loudnessGainMb
            )
            persistEqAndDeviceMemory(updated)
        }
    }

    fun selectEqPreset(preset: EqPreset) {
        val prefs = uiState.value.preferences
        val updated = prefs.copy(eqEnabled = true, eqPreset = preset, eqBandLevelsDb = preset.gainsDb)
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
            persistEqAndDeviceMemory(updated)
        }
    }

    fun setEqBandGain(bandIndex: Int, gainDb: Float) {
        if (bandIndex !in 0..4) return
        val prefs = uiState.value.preferences
        val bands = prefs.eqBandLevelsDb.toMutableList()
        while (bands.size < 5) bands.add(0f)
        bands[bandIndex] = gainDb.coerceIn(-12f, 12f)
        val updated = prefs.copy(eqEnabled = true, eqPreset = EqPreset.CUSTOM, eqBandLevelsDb = bands)
        viewModelScope.launch {
            preferencesRepo.setEqEnabled(true)
            preferencesRepo.setEqPresetAndBands(EqPreset.CUSTOM, bands)
            playbackController.applyEqualizer(
                true,
                bands,
                prefs.bassBoostStrength,
                prefs.virtualizerStrength,
                prefs.loudnessGainMb
            )
            persistEqAndDeviceMemory(updated)
        }
    }

    fun setBassBoostStrength(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        val prefs = uiState.value.preferences
        val updated = prefs.copy(eqEnabled = true, bassBoostStrength = clamped)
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
            persistEqAndDeviceMemory(updated)
        }
    }

    fun setVirtualizerStrength(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        val prefs = uiState.value.preferences
        val updated = prefs.copy(eqEnabled = true, virtualizerStrength = clamped)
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
            persistEqAndDeviceMemory(updated)
        }
    }

    fun setLoudnessGainMb(gainMb: Int) {
        val clamped = gainMb.coerceIn(0, 1000)
        val prefs = uiState.value.preferences
        val updated = prefs.copy(eqEnabled = true, loudnessGainMb = clamped)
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
            persistEqAndDeviceMemory(updated)
        }
    }

    fun setAutoSwitchEqByDevice(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setAutoSwitchEqByDevice(enabled)
            playbackController.setAutoSwitchEqByDevice(enabled)
            _messages.tryEmit(
                if (enabled) "Auto-switch EQ by device enabled"
                else "Using manual / per-queue EQ"
            )
        }
    }

    fun updateDeviceAudioProfile(profile: DeviceAudioProfile) {
        val prefs = uiState.value.preferences
        val isActiveDevice = profile.key == prefs.activeAudioDeviceKey
        val safe = profile.sanitized().copy(lastUsedAt = System.currentTimeMillis())
        viewModelScope.launch {
            preferencesRepo.saveDeviceAudioProfile(
                profile = safe,
                syncActiveAudioPrefs = isActiveDevice && prefs.autoSwitchEqByDevice
            )
            if (isActiveDevice && prefs.autoSwitchEqByDevice) {
                playbackController.applyEqualizer(
                    safe.eqEnabled,
                    safe.bandsDb,
                    safe.bassBoost,
                    safe.virtualizer,
                    safe.loudnessMb
                )
                playbackController.setAudioPrecision(
                    safe.preampDb,
                    safe.balance,
                    safe.monoEnabled
                )
            }
        }
    }

    fun resetDeviceAudioProfile(key: String) {
        val prefs = uiState.value.preferences
        val map = AudioDeviceProfileCodec.parseMap(prefs.deviceAudioProfilesJson)
        val current = map[key] ?: return
        val reset = current.resetToFlat()
        updateDeviceAudioProfile(reset)
        _messages.tryEmit("Reset ${current.displayName} EQ to Flat")
    }

    fun deleteDeviceAudioProfile(key: String) {
        val prefs = uiState.value.preferences
        if (key == AudioDeviceProfileCodec.KEY_SPEAKER || key == AudioDeviceProfileCodec.KEY_WIRED) return
        if (key == prefs.activeAudioDeviceKey) return
        viewModelScope.launch {
            val map = AudioDeviceProfileCodec.parseMap(prefs.deviceAudioProfilesJson)
            val name = map[key]?.displayName ?: "device"
            preferencesRepo.deleteDeviceAudioProfile(key)
            _messages.tryEmit("Removed $name EQ profile")
        }
    }

    fun renameDeviceAudioProfile(key: String, newName: String) {
        val clean = newName.trim().take(36)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            preferencesRepo.renameDeviceAudioProfile(key, clean)
            _messages.tryEmit("Renamed profile to $clean")
        }
    }

    fun exportDeviceProfilesBackup(context: Context, uri: Uri) {
        val prefs = uiState.value.preferences
        viewModelScope.launch {
            val map = AudioDeviceProfileCodec.parseMap(prefs.deviceAudioProfilesJson)
            val profiles = AudioDeviceProfileCodec.orderedList(map, prefs.activeAudioDeviceKey)
            val json = AudioDeviceProfileCodec.exportBackupJson(profiles)
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                        it.write(json)
                    } ?: error("Could not open file")
                    true
                }.getOrDefault(false)
            }
            _messages.tryEmit(
                if (ok) "Backed up ${profiles.size} EQ profile(s)"
                else "Could not export EQ profiles"
            )
        }
    }

    fun importDeviceProfilesBackup(context: Context, uri: Uri) {
        val prefs = uiState.value.preferences
        viewModelScope.launch {
            val raw = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
            }
            if (raw.isNullOrBlank()) {
                _messages.tryEmit("Could not read backup file")
                return@launch
            }
            val parsed = AudioDeviceProfileCodec.importBackupJson(raw)
            parsed.onSuccess { list ->
                val count = preferencesRepo.mergeImportedDeviceProfiles(list)
                val activeMatch = list.firstOrNull { it.key == prefs.activeAudioDeviceKey }
                if (activeMatch != null && prefs.autoSwitchEqByDevice) {
                    playbackController.applyEqualizer(
                        activeMatch.eqEnabled,
                        activeMatch.bandsDb,
                        activeMatch.bassBoost,
                        activeMatch.virtualizer,
                        activeMatch.loudnessMb
                    )
                    playbackController.setAudioPrecision(
                        activeMatch.preampDb,
                        activeMatch.balance,
                        activeMatch.monoEnabled
                    )
                }
                _messages.tryEmit("Restored $count EQ profile(s)")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Invalid EQ profiles file")
            }
        }
    }

    private suspend fun persistEqAndDeviceMemory(prefs: PlayerPreferences) {
        if (prefs.autoSwitchEqByDevice) {
            val map = AudioDeviceProfileCodec.parseMap(prefs.deviceAudioProfilesJson)
            val existing = map[prefs.activeAudioDeviceKey]
            val profile = DeviceAudioProfile(
                key = prefs.activeAudioDeviceKey,
                displayName = existing?.displayName ?: prefs.activeAudioDeviceName,
                category = existing?.category ?: when (prefs.activeAudioDeviceKey) {
                    AudioDeviceProfileCodec.KEY_WIRED -> com.example.data.local.AudioDeviceCategory.WIRED
                    AudioDeviceProfileCodec.KEY_SPEAKER -> com.example.data.local.AudioDeviceCategory.SPEAKER
                    else -> com.example.data.local.AudioDeviceCategory.BLUETOOTH
                },
                eqEnabled = prefs.eqEnabled,
                presetName = prefs.eqPreset.name,
                bandsDb = prefs.eqBandLevelsDb,
                bassBoost = prefs.bassBoostStrength,
                virtualizer = prefs.virtualizerStrength,
                loudnessMb = prefs.loudnessGainMb,
                preampDb = prefs.preampDb,
                balance = prefs.audioBalance,
                monoEnabled = prefs.monoAudioEnabled,
                lastUsedAt = System.currentTimeMillis()
            )
            preferencesRepo.saveDeviceAudioProfile(profile, syncActiveAudioPrefs = false)
        } else {
            persistActiveQueueAudioMemory(prefs)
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

    fun setTrackRating(trackId: Long, rating: Int) {
        val clamped = rating.coerceIn(0, 5)
        viewModelScope.launch {
            repository.setTrackRating(trackId, clamped)
            _messages.tryEmit(if (clamped == 0) "Rating cleared" else "Rated $clamped★")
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

    fun setVisualizerTheme(theme: com.example.ui.theme.VisualizerColorTheme) {
        viewModelScope.launch {
            preferencesRepo.setVisualizerTheme(theme.name)
            _messages.tryEmit("Visualizer: ${theme.displayName}")
        }
    }

    fun cycleVisualizerTheme() {
        val current = com.example.ui.theme.VisualizerColorTheme.fromName(uiState.value.preferences.visualizerTheme)
        val next = current.next()
        viewModelScope.launch {
            preferencesRepo.setVisualizerTheme(next.name)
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
        playbackController.setPlayerVolume(1f)
        val fadeEnabled = uiState.value.preferences.sleepFadeOutEnabled
        if (minutes <= 0) {
            _sleepTimer.value = SleepTimerState(fadeOutEnabled = fadeEnabled)
            _messages.tryEmit("Sleep timer turned off")
            return
        }
        val totalSeconds = minutes * 60L
        _sleepTimer.value = SleepTimerState(
            label = "${minutes}m",
            remainingSeconds = totalSeconds,
            fadeOutEnabled = fadeEnabled
        )
        _messages.tryEmit("Sleep timer set for $minutes min")
        sleepJob = viewModelScope.launch {
            var remaining = totalSeconds
            val fadeWindow = 8L
            while (isActive && remaining > 0L) {
                delay(1_000L)
                remaining--
                if (fadeEnabled && remaining in 0L..fadeWindow) {
                    playbackController.setPlayerVolume((remaining.toFloat() / fadeWindow.toFloat()).coerceIn(0.02f, 1f))
                }
                _sleepTimer.value = SleepTimerState(
                    label = "${minutes}m",
                    remainingSeconds = remaining,
                    fadeOutEnabled = fadeEnabled
                )
            }
            if (isActive) {
                playbackController.pause()
                playbackController.setPlayerVolume(1f)
                saveActivePositionNow()
                _sleepTimer.value = SleepTimerState(fadeOutEnabled = fadeEnabled)
                _messages.tryEmit("Sleep timer paused playback")
            }
        }
    }

    fun setSleepAfterCurrentTrack() {
        sleepJob?.cancel()
        playbackController.setPlayerVolume(1f)
        playbackController.setStopAfterCurrentTrack(true)
        _sleepTimer.value = SleepTimerState(
            label = "End of track",
            stopAfterCurrentTrack = true,
            fadeOutEnabled = uiState.value.preferences.sleepFadeOutEnabled
        )
        _messages.tryEmit("Playback will pause after this track")
    }

    fun setSleepAfterTracks(trackCount: Int) {
        sleepJob?.cancel()
        playbackController.setPlayerVolume(1f)
        val safe = trackCount.coerceIn(1, 20)
        playbackController.setStopAfterCurrentTrack(safe == 1)
        _sleepTimer.value = SleepTimerState(
            label = "$safe track${if (safe == 1) "" else "s"}",
            stopAfterCurrentTrack = safe == 1,
            remainingTracks = safe,
            fadeOutEnabled = uiState.value.preferences.sleepFadeOutEnabled
        )
        _messages.tryEmit("Playback will pause after $safe track(s)")
    }

    fun toggleSleepFadeOut() {
        val next = !uiState.value.preferences.sleepFadeOutEnabled
        viewModelScope.launch {
            preferencesRepo.setSleepFadeOutEnabled(next)
            _sleepTimer.value = _sleepTimer.value.copy(fadeOutEnabled = next)
        }
    }

    fun cancelSleepTimer() {
        sleepJob?.cancel()
        playbackController.setStopAfterCurrentTrack(false)
        playbackController.setPlayerVolume(1f)
        _sleepTimer.value = SleepTimerState(fadeOutEnabled = uiState.value.preferences.sleepFadeOutEnabled)
    }

    // --- Speed, Gestures & Precision Setters ---
    fun setSkipIntervalSeconds(seconds: Int) {
        viewModelScope.launch {
            preferencesRepo.setSkipIntervalSeconds(seconds)
            _messages.tryEmit("Skip interval set to ${seconds}s")
        }
    }

    fun toggleCompactListMode() {
        val next = !uiState.value.preferences.compactListMode
        viewModelScope.launch {
            preferencesRepo.setCompactListMode(next)
        }
    }

    fun setAudioPrecision(preampDb: Float, balance: Float, mono: Boolean) {
        val prefs = uiState.value.preferences
        val updated = prefs.copy(
            preampDb = preampDb.coerceIn(-12f, 12f),
            audioBalance = balance.coerceIn(-1f, 1f),
            monoAudioEnabled = mono
        )
        viewModelScope.launch {
            preferencesRepo.setAudioPrecision(updated.preampDb, updated.audioBalance, updated.monoAudioEnabled)
            playbackController.setAudioPrecision(updated.preampDb, updated.audioBalance, updated.monoAudioEnabled)
            if (updated.autoSwitchEqByDevice) {
                persistEqAndDeviceMemory(updated)
            }
        }
    }

    // --- Audiophile DSP: ReplayGain Loudness & Bauer Crossfeed ---
    fun setReplayGainSettings(mode: ReplayGainMode, preampDb: Float, preventClipping: Boolean) {
        val clamped = preampDb.coerceIn(-6f, 6f)
        viewModelScope.launch {
            preferencesRepo.setReplayGainSettings(mode.name, clamped, preventClipping)
            val gainDb = ReplayGainScanner.resolveGainDb(
                track = uiState.value.currentTrack,
                mode = mode,
                rgPreampDb = clamped,
                preventClipping = preventClipping
            )
            playbackController.setReplayGainDb(gainDb)
        }
    }

    fun setCrossfeedMode(mode: CrossfeedMode) {
        viewModelScope.launch {
            preferencesRepo.setCrossfeedMode(mode.name)
            playbackController.setCrossfeedMode(mode)
        }
    }

    fun scanSingleTrackLoudness(context: Context, track: TrackEntity) {
        viewModelScope.launch {
            val result = ReplayGainScanner.scanTrack(context.applicationContext, track)
            if (result != null) {
                repository.updateTrackReplayGain(
                    trackId = track.id,
                    trackGainDb = result.trackGainDb,
                    albumGainDb = result.albumGainDb,
                    peak = result.peak,
                    analyzedAt = System.currentTimeMillis()
                )
                val sign = if (result.trackGainDb >= 0f) "+" else ""
                val src = if (result.fromEmbeddedTag) "tag" else "BS.1770"
                _messages.tryEmit("Loudness $sign${"%.1f".format(result.trackGainDb)} dB ($src)")
            } else {
                _messages.tryEmit("Could not measure loudness for \"${track.displayTitle}\"")
            }
        }
    }

    fun startReplayGainScan(context: Context, onlyMissing: Boolean) {
        if (replayGainScanJob?.isActive == true) return
        val appContext = context.applicationContext
        replayGainScanJob = viewModelScope.launch {
            val allTracks = withContext(Dispatchers.IO) { repository.getAllTracksOnce() }
            val targets = if (onlyMissing) {
                allTracks.filter { it.replayGainTrackDb == null && it.loudnessAnalyzedAt == null }
            } else {
                allTracks
            }
            if (targets.isEmpty()) {
                _messages.tryEmit("All tracks already have ReplayGain data")
                return@launch
            }
            _replayGainScanState.value = ReplayGainScanState(
                isScanning = true,
                scannedCount = 0,
                totalCount = targets.size
            )
            var embeddedHits = 0
            var analyzedHits = 0
            var errors = 0
            try {
                targets.forEachIndexed { idx, track ->
                    _replayGainScanState.value = _replayGainScanState.value.copy(
                        scannedCount = idx,
                        currentTitle = track.displayTitle,
                        embeddedHits = embeddedHits,
                        analyzedHits = analyzedHits,
                        errors = errors
                    )
                    val result = ReplayGainScanner.scanTrack(appContext, track)
                    if (result != null) {
                        if (result.fromEmbeddedTag) embeddedHits++ else analyzedHits++
                        repository.updateTrackReplayGain(
                            trackId = track.id,
                            trackGainDb = result.trackGainDb,
                            albumGainDb = result.albumGainDb,
                            peak = result.peak,
                            analyzedAt = System.currentTimeMillis()
                        )
                    } else {
                        errors++
                    }
                }

                // Compute album-level energy-averaged ReplayGain for albums without embedded album gain
                val refreshed = withContext(Dispatchers.IO) { repository.getAllTracksOnce() }
                val byAlbum = refreshed.groupBy {
                    "${it.displayAlbum.lowercase()}|${it.displayAlbumArtist.lowercase()}"
                }
                byAlbum.values.forEach { albumTracks ->
                    if (albumTracks.size < 2) return@forEach
                    val needsAlbumGain = albumTracks.any { it.replayGainAlbumDb == null }
                    if (!needsAlbumGain) return@forEach
                    val gains = albumTracks.mapNotNull { it.replayGainTrackDb }
                    val albumGain = ReplayGainScanner.computeAlbumGainDb(gains) ?: return@forEach
                    repository.updateTracksAlbumReplayGain(
                        albumTracks.filter { it.replayGainAlbumDb == null }.map { it.id },
                        albumGain
                    )
                }

                _messages.tryEmit("ReplayGain scan done • $embeddedHits tags, $analyzedHits analyzed${if (errors > 0) ", $errors skipped" else ""}")
            } finally {
                _replayGainScanState.value = ReplayGainScanState(isScanning = false)
            }
        }
    }

    fun cancelReplayGainScan() {
        replayGainScanJob?.cancel()
        replayGainScanJob = null
        _replayGainScanState.value = ReplayGainScanState(isScanning = false)
        _messages.tryEmit("ReplayGain scan cancelled")
    }

    fun clearReplayGainData() {
        viewModelScope.launch {
            repository.clearAllReplayGain()
            _messages.tryEmit("Cleared ReplayGain loudness data")
        }
    }

    // --- Jump To Contextual Navigation ---
    fun jumpToAlbum(album: String) {
        _selectedArtistFilter.value = null
        _selectedAlbumFilter.value = album
        _selectedTab.value = BeatzTab.SONGS
    }

    fun jumpToArtist(artist: String) {
        _selectedAlbumFilter.value = null
        _selectedArtistFilter.value = artist
        _selectedTab.value = BeatzTab.SONGS
    }

    fun jumpToFolder(folderPath: String) {
        _selectedFolderPath.value = folderPath
        _selectedTab.value = BeatzTab.FOLDERS
    }

    // --- Permanent Sorting (Queues & Playlists) ---
    fun sortQueuePermanently(queueId: Long, option: CollectionSortOption) {
        val queue = uiState.value.queues.firstOrNull { it.queue.id == queueId } ?: return
        if (queue.tracks.size < 2) return
        val currentTrackId = uiState.value.currentTrack?.id
        val sortedTracks = sortTracksForCollection(queue.tracks, option)
        val newActiveIdx = currentTrackId?.let { id ->
            sortedTracks.indexOfFirst { it.id == id }.takeIf { it >= 0 }
        } ?: queue.queue.activeTrackIndex.coerceIn(0, sortedTracks.lastIndex)
        viewModelScope.launch {
            val snapId = repository.captureQueueSnapshot(queueId, "Sorted by ${option.label}")
            repository.replaceQueueTracks(queueId, sortedTracks.map { it.id }, newActiveIdx, playbackController.currentPositionMs())
            if (queueId == uiState.value.activeQueueId) {
                syncActiveQueueToPlayer(autoPlay = playbackController.snapshot.value.isPlaying)
            }
            if (snapId != null) {
                _lastSnapshotId.value = snapId
                _undoNotice.tryEmit("Queue sorted: ${option.label}")
            } else {
                _messages.tryEmit("Queue sorted: ${option.label}")
            }
        }
    }

    fun sortPlaylistPermanently(playlistId: Long, option: CollectionSortOption) {
        val playlist = uiState.value.playlists.firstOrNull { it.playlist.id == playlistId } ?: return
        if (playlist.tracks.size < 2) return
        val sortedTracks = sortTracksForCollection(playlist.tracks, option)
        viewModelScope.launch {
            repository.replacePlaylistTracks(playlistId, sortedTracks.map { it.id })
            _messages.tryEmit("Playlist sorted: ${option.label}")
        }
    }

    private fun sortTracksForCollection(tracks: List<TrackEntity>, option: CollectionSortOption): List<TrackEntity> =
        when (option) {
            CollectionSortOption.TITLE -> tracks.sortedBy { it.displayTitle.lowercase() }
            CollectionSortOption.ARTIST -> tracks.sortedWith(
                compareBy<TrackEntity> { it.displayArtist.lowercase() }.thenBy { it.displayTitle.lowercase() }
            )
            CollectionSortOption.ALBUM -> tracks.sortedWith(
                compareBy<TrackEntity> { it.displayAlbum.lowercase() }
                    .thenBy { it.displayTrackNumber ?: Int.MAX_VALUE }
                    .thenBy { it.displayTitle.lowercase() }
            )
            CollectionSortOption.DURATION -> tracks.sortedBy { it.durationMs }
            CollectionSortOption.YEAR -> tracks.sortedWith(
                compareByDescending<TrackEntity> { it.displayYear ?: 0 }.thenBy { it.displayTitle.lowercase() }
            )
            CollectionSortOption.REVERSE -> tracks.reversed()
            CollectionSortOption.SHUFFLE -> tracks.shuffled()
        }

    // --- Tag & Lyrics Editing ---
    fun saveTrackInfo(
        trackId: Long,
        title: String?,
        artist: String?,
        album: String?,
        genre: String? = null,
        year: Int? = null,
        trackNumber: Int? = null,
        albumArtist: String? = null
    ) {
        viewModelScope.launch {
            repository.updateTrackExtendedTags(
                trackId = trackId,
                title = title,
                artist = artist,
                album = album,
                genre = genre,
                year = year,
                trackNumber = trackNumber,
                albumArtist = albumArtist
            )
            val refreshed = repository.allTracks.first().firstOrNull { it.id == trackId }
            if (refreshed != null) {
                playbackController.updateCurrentItemMetadata(refreshed)
            }
            _messages.tryEmit("Track info saved locally")
        }
    }

    fun batchUpdateTrackTags(
        trackIds: List<Long>,
        artist: String?,
        album: String?,
        genre: String? = null,
        year: Int? = null,
        albumArtist: String? = null
    ) {
        if (trackIds.isEmpty()) return
        if (artist.isNullOrBlank() && album.isNullOrBlank() && genre.isNullOrBlank() &&
            year == null && albumArtist.isNullOrBlank()
        ) return
        viewModelScope.launch {
            repository.batchUpdateExtendedTags(trackIds, artist, album, genre, year, albumArtist)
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

    fun resetTrackCoverArt(track: TrackEntity) {
        viewModelScope.launch {
            val restored = importer.restoreDefaultArtwork(track)
            repository.updateTrackArtwork(track.id, restored)
            val refreshed = repository.allTracks.first().firstOrNull { it.id == track.id }
            if (refreshed != null) {
                playbackController.updateCurrentItemMetadata(refreshed)
            }
            _messages.tryEmit(if (restored != null) "Cover art restored" else "Custom cover art removed")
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

    fun moveTrackInPlaylist(playlistId: Long, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            repository.moveTrackInPlaylist(playlistId, fromIndex, toIndex)
        }
    }

    // --- Smart Playlists ---
    fun createSmartPlaylist(name: String, rulesJson: String, matchAll: Boolean) {
        viewModelScope.launch {
            repository.createSmartPlaylist(name, rulesJson, matchAll)
            _messages.tryEmit("Created smart list \"${name.trim()}\"")
        }
    }

    fun updateSmartPlaylist(id: Long, name: String, rulesJson: String, matchAll: Boolean) {
        viewModelScope.launch {
            repository.updateSmartPlaylist(id, name, rulesJson, matchAll)
            _messages.tryEmit("Smart list updated")
        }
    }

    fun deleteSmartPlaylist(id: Long) {
        viewModelScope.launch {
            repository.deleteSmartPlaylist(id)
            _messages.tryEmit("Smart list deleted")
        }
    }

    // --- Queue Undo History, Clone, Merge, Save as Playlist, Dedupe ---
    fun undoLastQueueChange() {
        val snapId = _lastSnapshotId.value ?: return
        viewModelScope.launch {
            val snap = queueSnapshots.value.firstOrNull { it.id == snapId }
                ?: repository.queueSnapshots.first().firstOrNull { it.id == snapId }
                ?: return@launch
            restoreQueueSnapshot(snap)
            _lastSnapshotId.value = null
        }
    }

    fun restoreQueueSnapshot(snapshot: QueueSnapshotEntity) {
        viewModelScope.launch {
            val ok = repository.restoreQueueSnapshot(snapshot)
            if (ok) {
                repository.deleteQueueSnapshot(snapshot.id)
                if (snapshot.queueId == uiState.value.activeQueueId) {
                    val wasPlaying = playbackController.snapshot.value.isPlaying
                    syncActiveQueueToPlayer(autoPlay = wasPlaying)
                }
                _messages.tryEmit("Undone • Restored ${snapshot.queueName}")
            } else {
                _messages.tryEmit("Original queue no longer exists")
            }
        }
    }

    fun cloneQueue(queueId: Long) {
        val src = uiState.value.queues.firstOrNull { it.queue.id == queueId } ?: return
        viewModelScope.launch {
            val res = repository.cloneQueue(queueId, "${src.queue.name} Copy")
            res.onSuccess {
                _messages.tryEmit("Cloned \"${src.queue.name}\"")
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not clone queue")
            }
        }
    }

    fun mergeQueueInto(sourceQueueId: Long, targetQueueId: Long) {
        viewModelScope.launch {
            val added = repository.mergeQueueInto(sourceQueueId, targetQueueId)
            val targetName = uiState.value.queues.firstOrNull { it.queue.id == targetQueueId }?.queue?.name ?: "Queue"
            if (targetQueueId == uiState.value.activeQueueId) {
                syncActiveQueueToPlayer(autoPlay = playbackController.snapshot.value.isPlaying)
            }
            _messages.tryEmit(if (added > 0) "Merged $added track(s) into $targetName" else "All tracks already in $targetName")
        }
    }

    fun saveQueueAsPlaylist(queueId: Long) {
        val src = uiState.value.queues.firstOrNull { it.queue.id == queueId } ?: return
        if (src.tracks.isEmpty()) {
            _messages.tryEmit("Queue is empty")
            return
        }
        viewModelScope.launch {
            repository.saveQueueAsPlaylist(queueId, src.queue.name)
            _messages.tryEmit("Saved \"${src.queue.name}\" as playlist")
        }
    }

    fun removeDuplicatesFromActiveQueue() {
        val active = uiState.value.activeQueue ?: return
        val dupPositions = DuplicateFinder.findQueueDuplicatePositions(active.tracks)
        if (dupPositions.isEmpty()) {
            _messages.tryEmit("No duplicates found in ${active.queue.name}")
            return
        }
        viewModelScope.launch {
            val snapId = repository.captureQueueSnapshot(active.queue.id, "Removed duplicates")
            val unique = active.tracks.filterIndexed { idx, _ -> idx !in dupPositions.toSet() }
            val safeIdx = active.queue.activeTrackIndex.coerceIn(0, (unique.size - 1).coerceAtLeast(0))
            repository.replaceQueueTracks(active.queue.id, unique.map { it.id }, safeIdx, 0L)
            syncActiveQueueToPlayer(autoPlay = playbackController.snapshot.value.isPlaying)
            if (snapId != null) {
                _lastSnapshotId.value = snapId
                _undoNotice.tryEmit("Removed ${dupPositions.size} duplicate(s)")
            }
        }
    }

    // --- A-B Loop Fine Nudge ---
    fun nudgeLoopStart(deltaMs: Long) = playbackController.nudgeLoopStart(deltaMs)
    fun nudgeLoopEnd(deltaMs: Long) = playbackController.nudgeLoopEnd(deltaMs)

    // --- Position Memory Helpers ---
    private fun shouldRememberPosition(track: TrackEntity, modeName: String): Boolean {
        track.rememberPositionOverride?.let { return it }
        return when (modeName) {
            "ALL" -> true
            "LONG_ONLY" -> track.durationMs >= 10L * 60L * 1000L
            else -> false
        }
    }

    private suspend fun saveCurrentTrackMemoryIfNeeded() {
        val state = uiState.value
        val track = state.currentTrack ?: return
        val pos = playbackController.currentPositionMs()
        if (shouldRememberPosition(track, state.preferences.rememberPositionMode) && pos > 0L) {
            repository.saveTrackPosition(track.id, pos, state.effectiveDurationMs)
        }
    }

    fun toggleTrackRememberPosition(track: TrackEntity) {
        viewModelScope.launch {
            val next: Boolean? = when (track.rememberPositionOverride) {
                null -> true
                true -> false
                false -> null
            }
            repository.setTrackRememberPositionOverride(track.id, next)
            val label = when (next) {
                true -> "Always remember position"
                false -> "Never remember position"
                null -> "Follow global setting"
            }
            _messages.tryEmit("${track.displayTitle}: $label")
        }
    }

    // --- Power Preferences ---
    fun setMinTrackDurationSec(seconds: Int) {
        viewModelScope.launch {
            preferencesRepo.setMinTrackDurationSec(seconds)
            _messages.tryEmit(if (seconds == 0) "Showing all track lengths" else "Hiding clips under ${seconds}s")
        }
    }

    fun excludeFolder(folderPath: String, folderName: String) {
        viewModelScope.launch {
            preferencesRepo.addExcludedFolder(folderPath)
            if (_selectedFolderPath.value == folderPath) _selectedFolderPath.value = null
            _messages.tryEmit("Hidden folder \"$folderName\"")
        }
    }

    fun restoreExcludedFolder(folderPath: String) {
        viewModelScope.launch {
            preferencesRepo.removeExcludedFolder(folderPath)
            _messages.tryEmit("Folder restored")
        }
    }

    fun setRememberPositionMode(mode: String) {
        viewModelScope.launch { preferencesRepo.setRememberPositionMode(mode) }
    }

    fun setFadeDurationMs(ms: Int) {
        viewModelScope.launch {
            preferencesRepo.setFadeDurationMs(ms)
            playbackController.setPowerPreferences(fadeDurationMs = ms)
            _messages.tryEmit(if (ms == 0) "Fade disabled" else "Fade set to ${ms}ms")
        }
    }

    fun setHeadsetActions(doubleClick: String, tripleClick: String) {
        viewModelScope.launch {
            preferencesRepo.setHeadsetActions(doubleClick, tripleClick)
            playbackController.setPowerPreferences(headsetDoubleClick = doubleClick, headsetTripleClick = tripleClick)
        }
    }

    fun setPlayerActionOrder(orderCsv: String) {
        viewModelScope.launch { preferencesRepo.setPlayerActionOrder(orderCsv) }
    }

    fun setBottomTabConfig(orderCsv: String, hiddenTabs: Set<String>) {
        viewModelScope.launch { preferencesRepo.setBottomTabConfig(orderCsv, hiddenTabs) }
    }

    fun setNotificationCustomActions(actionsCsv: String) {
        viewModelScope.launch {
            preferencesRepo.setNotificationCustomActions(actionsCsv)
            playbackController.setPowerPreferences(notificationActionsCsv = actionsCsv)
        }
    }

    fun setWidgetConfig(extraAction: String, showQueueName: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setWidgetConfig(extraAction, showQueueName)
            playbackController.setPowerPreferences(
                widgetExtraAction = extraAction,
                widgetShowQueueName = showQueueName,
                queueName = uiState.value.activeQueue?.queue?.name ?: ""
            )
        }
    }

    // --- Backup & M3U ---
    fun exportFullBackup(context: Context, destinationUri: Uri) {
        viewModelScope.launch {
            val prefs = uiState.value.preferences
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val json = repository.exportBackupJson(prefs)
                    context.contentResolver.openOutputStream(destinationUri)?.bufferedWriter()?.use {
                        it.write(json)
                    } ?: error("Cannot write backup")
                }.isSuccess
            }
            _messages.tryEmit(if (ok) "Backup exported successfully" else "Could not export backup")
        }
    }

    suspend fun parseBackupFromUri(context: Context, sourceUri: Uri): Result<BeatzBackupPayload> =
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = context.contentResolver.openInputStream(sourceUri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Could not read file")
                BeatzBackupManager.parseBackupJson(raw).getOrThrow()
            }
        }

    fun restoreBackup(payload: BeatzBackupPayload, replaceExisting: Boolean) {
        viewModelScope.launch {
            val summary = withContext(Dispatchers.IO) {
                repository.restoreBackup(payload, replaceExisting)
            }
            payload.prefsJson?.let { p ->
                if (p.has("minTrackDurationSec")) preferencesRepo.setMinTrackDurationSec(p.optInt("minTrackDurationSec"))
                if (p.has("rememberPositionMode")) preferencesRepo.setRememberPositionMode(p.optString("rememberPositionMode"))
                if (p.has("fadeDurationMs")) preferencesRepo.setFadeDurationMs(p.optInt("fadeDurationMs"))
                if (p.has("headsetDoubleClickAction") && p.has("headsetTripleClickAction")) {
                    preferencesRepo.setHeadsetActions(p.optString("headsetDoubleClickAction"), p.optString("headsetTripleClickAction"))
                }
                if (p.has("playerActionOrder")) preferencesRepo.setPlayerActionOrder(p.optString("playerActionOrder"))
                if (p.has("bottomTabOrder")) {
                    val hidden = mutableSetOf<String>()
                    p.optJSONArray("hiddenBottomTabs")?.let { arr ->
                        for (i in 0 until arr.length()) hidden += arr.optString(i)
                    }
                    preferencesRepo.setBottomTabConfig(p.optString("bottomTabOrder"), hidden)
                }
                if (p.has("notificationCustomActions")) preferencesRepo.setNotificationCustomActions(p.optString("notificationCustomActions"))
                if (p.has("widgetExtraAction")) {
                    preferencesRepo.setWidgetConfig(p.optString("widgetExtraAction"), p.optBoolean("widgetShowQueueName", true))
                }
                if (p.has("excludedFolders")) {
                    val ex = mutableSetOf<String>()
                    p.optJSONArray("excludedFolders")?.let { arr ->
                        for (i in 0 until arr.length()) ex += arr.optString(i)
                    }
                    preferencesRepo.setExcludedFolders(ex)
                }
                if (p.has("visualizerTheme")) {
                    val restored = com.example.ui.theme.VisualizerColorTheme.fromName(p.optString("visualizerTheme"))
                    preferencesRepo.setVisualizerTheme(restored.name)
                }
                if (p.has("replayGainMode") || p.has("replayGainPreampDb") || p.has("replayGainPreventClipping")) {
                    val rgMode = ReplayGainMode.fromName(p.optString("replayGainMode"))
                    val rgPreamp = p.optDouble("replayGainPreampDb", 0.0).toFloat()
                    val rgClip = p.optBoolean("replayGainPreventClipping", true)
                    preferencesRepo.setReplayGainSettings(rgMode.name, rgPreamp, rgClip)
                }
                if (p.has("crossfeedMode")) {
                    val cfMode = CrossfeedMode.fromName(p.optString("crossfeedMode"))
                    preferencesRepo.setCrossfeedMode(cfMode.name)
                    playbackController.setCrossfeedMode(cfMode)
                }
            }
            syncActiveQueueToPlayer(autoPlay = false)
            _messages.tryEmit(summary)
        }
    }

    fun exportPlaylistAsM3u(context: Context, playlist: PlaylistWithTracks, destinationUri: Uri) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val text = M3uPlaylistCodec.exportToM3u(playlist.playlist.name, playlist.tracks)
                    context.contentResolver.openOutputStream(destinationUri)?.bufferedWriter()?.use {
                        it.write(text)
                    } ?: error("Cannot write M3U")
                }.isSuccess
            }
            _messages.tryEmit(if (ok) "Exported \"${playlist.playlist.name}.m3u\"" else "Could not export M3U")
        }
    }

    fun importM3uPlaylist(context: Context, sourceUri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = context.contentResolver.openInputStream(sourceUri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Cannot read M3U")
                    val fallbackName = sourceUri.lastPathSegment?.substringAfterLast('/') ?: "Imported Playlist"
                    val library = repository.allTracks.first()
                    M3uPlaylistCodec.parseAndMatch(raw, fallbackName, library)
                }
            }
            result.onSuccess { match ->
                if (match.matchedTrackIds.isEmpty()) {
                    _messages.tryEmit("No matching library tracks found in M3U")
                } else {
                    val pId = repository.createPlaylist(match.playlistName)
                    repository.addTracksToPlaylist(pId, match.matchedTrackIds)
                    val missNote = if (match.unmatchedCount > 0) " (${match.unmatchedCount} unmatched)" else ""
                    _messages.tryEmit("Imported \"${match.playlistName}\" • ${match.matchedTrackIds.size} tracks$missNote")
                }
            }.onFailure {
                _messages.tryEmit("Could not import M3U playlist")
            }
        }
    }

    fun saveActivePositionNow() {
        val state = uiState.value
        val activeId = state.activeQueueId
        if (activeId > 0L) {
            val idx = playbackController.currentMediaItemIndex()
            val pos = playbackController.currentPositionMs()
            val track = state.currentTrack
            viewModelScope.launch {
                repository.saveQueuePlaybackState(activeId, idx, pos)
                if (track != null && shouldRememberPosition(track, state.preferences.rememberPositionMode)) {
                    repository.saveTrackPosition(track.id, pos, state.effectiveDurationMs)
                }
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

    // --- Ultra-Light Pro Pack Actions ---
    fun removeSelectedTracksFromQueue(positions: Set<Int>) {
        val activeId = uiState.value.activeQueueId
        if (activeId <= 0L || positions.isEmpty()) return
        viewModelScope.launch {
            val wasPlaying = playbackController.snapshot.value.isPlaying
            val snapId = repository.captureQueueSnapshot(activeId, "Removed ${positions.size} track(s)")
            repository.removeTracksFromQueueAtIndices(activeId, positions)
            val updated = repository.queuesWithTracks.first().firstOrNull { it.queue.id == activeId }
            if (updated != null) {
                playbackController.setQueueItems(
                    updated.tracks,
                    updated.queue.activeTrackIndex,
                    updated.queue.lastPositionMs,
                    autoPlay = wasPlaying && updated.tracks.isNotEmpty()
                )
            }
            if (snapId != null) {
                _lastSnapshotId.value = snapId
                _undoNotice.tryEmit("Removed ${positions.size} track(s) from queue")
            }
        }
    }

    fun moveSelectedTracksInQueueToEdge(positions: Set<Int>, toTop: Boolean) {
        val activeId = uiState.value.activeQueueId
        if (activeId <= 0L || positions.isEmpty()) return
        viewModelScope.launch {
            val keepPos = playbackController.currentPositionMs()
            val wasPlaying = playbackController.snapshot.value.isPlaying
            val label = if (toTop) "Moved ${positions.size} to top" else "Moved ${positions.size} to bottom"
            val snapId = repository.captureQueueSnapshot(activeId, label)
            repository.moveTracksInQueueToEdge(activeId, positions, toTop)
            val updated = repository.queuesWithTracks.first().firstOrNull { it.queue.id == activeId }
            if (updated != null) {
                playbackController.setQueueItems(
                    updated.tracks,
                    updated.queue.activeTrackIndex,
                    keepPos,
                    autoPlay = wasPlaying
                )
            }
            if (snapId != null) {
                _lastSnapshotId.value = snapId
                _undoNotice.tryEmit(label)
            }
        }
    }

    fun setRatingForTracks(trackIds: List<Long>, rating: Int) {
        if (trackIds.isEmpty()) return
        viewModelScope.launch {
            repository.setRatingForTracks(trackIds, rating)
            val msg = if (rating == 0) "Cleared rating for ${trackIds.size} track(s)"
            else "Rated ${trackIds.size} track(s) ${rating}★"
            _messages.tryEmit(msg)
        }
    }

    fun setSmartResumeRewindSec(seconds: Int) {
        viewModelScope.launch { preferencesRepo.setSmartResumeRewindSec(seconds) }
    }

    fun setSmartResumeMinPauseSec(seconds: Int) {
        viewModelScope.launch { preferencesRepo.setSmartResumeMinPauseSec(seconds) }
    }

    fun setAutoResumeOnLaunch(enabled: Boolean) {
        viewModelScope.launch { preferencesRepo.setAutoResumeOnLaunch(enabled) }
    }

    fun setKeepPlayingOnQueueSwitch(enabled: Boolean) {
        viewModelScope.launch { preferencesRepo.setKeepPlayingOnQueueSwitch(enabled) }
    }

    fun addRecentSearch(query: String) {
        viewModelScope.launch { preferencesRepo.addRecentSearch(query) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { preferencesRepo.clearRecentSearches() }
    }

    fun playTrackWithSeek(track: TrackEntity, seekMs: Long) {
        val state = uiState.value
        val active = state.activeQueue
        viewModelScope.launch {
            _isMiniPlayerDismissed.value = false
            lastPausedAtMs = 0L
            val existingIdx = active?.tracks?.indexOfFirst { it.id == track.id } ?: -1
            if (active != null && existingIdx >= 0) {
                repository.saveQueuePlaybackState(active.queue.id, existingIdx, seekMs)
                if (playbackController.snapshot.value.currentMediaId == null) {
                    playbackController.setQueueItems(active.tracks, existingIdx, seekMs, autoPlay = true)
                } else {
                    playbackController.playAtIndex(existingIdx, seekMs)
                }
            } else {
                val targetList = listOf(track)
                val activeId = state.activeQueueId
                if (activeId > 0L) {
                    repository.addTracksToQueue(activeId, listOf(track.id), insertNext = false)
                    val refreshed = repository.queuesWithTracks.first().firstOrNull { it.queue.id == activeId }
                    if (refreshed != null) {
                        val idx = refreshed.tracks.indexOfLast { it.id == track.id }.coerceAtLeast(0)
                        repository.saveQueuePlaybackState(activeId, idx, seekMs)
                        playbackController.setQueueItems(refreshed.tracks, idx, seekMs, autoPlay = true)
                    } else {
                        playbackController.setQueueItems(targetList, 0, seekMs, autoPlay = true)
                    }
                }
            }
            _selectedTab.value = BeatzTab.NOW_PLAYING
        }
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
