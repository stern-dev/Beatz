package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.PlaylistWithTracks
import com.example.data.local.QueueWithTracks
import com.example.data.local.TrackEntity
import com.example.data.local.TrackSortOption
import com.example.data.lyrics.LrcParser
import com.example.data.repository.BeatzRepository
import com.example.ui.components.BatchEditTagsDialog
import com.example.ui.components.BookmarksDialog
import com.example.ui.components.ConfirmDeleteTracksDialog
import com.example.ui.components.EditInfoDialog
import com.example.ui.components.EditLyricsDialog
import com.example.ui.components.EqualizerDialog
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.NowPlayingEmptyState
import com.example.ui.components.NowPlayingTabContent
import com.example.ui.components.PlaylistPickerDialog
import com.example.ui.components.QueuePickerDialog
import com.example.ui.components.SleepTimerDialog
import com.example.ui.components.TextPromptDialog
import com.example.ui.screens.AllSongsScreen
import com.example.ui.screens.BeatzStatsSummary
import com.example.ui.screens.FoldersScreen
import com.example.data.analytics.WrapAnalytics
import com.example.data.analytics.WrapPeriodType
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.QueuesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WrapScreen
import com.example.ui.theme.AppTheme
import com.example.ui.theme.GlassAmbientBackdrop
import com.example.ui.theme.LocalGlassStyle
import com.example.ui.theme.glassBarColor
import com.example.ui.theme.glassBorderOnly
import com.example.ui.theme.glassDialogColor
import com.example.ui.theme.glassDividerColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BeatzApp(viewModel: BeatzViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val playHistory by viewModel.playHistory.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    // Modal states
    var showEqDialog by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showEditLyrics by remember { mutableStateOf(false) }
    var showBookmarksDialog by remember { mutableStateOf(false) }
    var showImportMenu by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showWrap by remember { mutableStateOf(false) }
    var editingTrack by remember { mutableStateOf<TrackEntity?>(null) }
    var queuePickerTrack by remember { mutableStateOf<TrackEntity?>(null) }
    var playlistPickerTrack by remember { mutableStateOf<TrackEntity?>(null) }
    var bulkQueuePickerTracks by remember { mutableStateOf<List<TrackEntity>?>(null) }
    var bulkPlaylistPickerTracks by remember { mutableStateOf<List<TrackEntity>?>(null) }
    var batchEditTracks by remember { mutableStateOf<List<TrackEntity>?>(null) }
    var deleteConfirmTracks by remember { mutableStateOf<List<TrackEntity>?>(null) }
    var showCreateQueueDialog by remember { mutableStateOf(false) }
    var renamingQueue by remember { mutableStateOf<QueueWithTracks?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var renamingPlaylist by remember { mutableStateOf<PlaylistWithTracks?>(null) }

    // SAF Pickers (Zero broad storage permissions required!)
    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) viewModel.importFolder(uri)
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importFiles(uris)
    }

    // Android 13+ notification permission for media playback controls
    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Gracefully continue playback whether granted or denied */ }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.dismissedNotice.collect {
            val result = snackbarHostState.showSnackbar(
                message = "Playback paused • Queue saved",
                actionLabel = "Resume",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.resumeMiniPlayer()
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.requestNotificationPermission.collect {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }

    val launchFilePicker = {
        filePickerLauncher.launch(
            arrayOf("audio/*", "application/ogg", "application/x-flac")
        )
    }
    val launchFolderPicker = {
        folderPickerLauncher.launch(null)
    }

    val activeQueueName = state.activeQueue?.queue?.name ?: "Main"
    val lyricsTrackIds = remember(state.lyricsByTrackId) {
        state.lyricsByTrackId.filterValues { it.isNotBlank() }.keys
    }

    val glass = LocalGlassStyle.current

    Box(modifier = Modifier.fillMaxSize()) {
        GlassAmbientBackdrop()
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 600.dp

            val mainContent: @Composable (Modifier) -> Unit = { contentMod ->
                Box(
                    modifier = contentMod
                        .fillMaxSize()
                        .background(if (glass.enabled) Color.Transparent else MaterialTheme.colorScheme.background)
                ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (state.activeTab == BeatzTab.NOW_PLAYING) Modifier
                                else Modifier.widthIn(max = if (isWide) 840.dp else 640.dp)
                            )
                            .align(Alignment.TopCenter)
                    ) {
                        if (state.isImporting) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        }
                        when (state.activeTab) {
                            BeatzTab.NOW_PLAYING -> {
                                val current = state.currentTrack
                                val activeTracks = state.activeQueue?.tracks.orEmpty()
                                val currentQueueIdx = activeTracks.indexOfFirst { it.id == current?.id }.coerceAtLeast(0)
                                if (current != null) {
                                    NowPlayingTabContent(
                                        track = current,
                                        queueName = activeQueueName,
                                        queueTracks = activeTracks,
                                        currentQueueIndex = currentQueueIdx,
                                        vinylArtworkStyle = state.preferences.vinylArtworkStyle,
                                        isPlaying = state.playback.isPlaying,
                                        positionMs = state.effectivePositionMs,
                                        durationMs = state.effectiveDurationMs,
                                        shuffleEnabled = state.preferences.shuffleEnabled,
                                        repeatMode = state.preferences.repeatMode,
                                        playbackSpeed = state.preferences.playbackSpeed,
                                        loopStartMs = state.playback.loopStartMs,
                                        loopEndMs = state.playback.loopEndMs,
                                        lyrics = state.currentTrackLyrics,
                                        activeLyricIndex = state.activeLyricIndex,
                                        lyricOffsetMs = state.preferences.lyricOffsetMs,
                                        lyricFontSize = state.preferences.lyricFontSize,
                                        bookmarks = state.currentTrackBookmarks,
                                        onTogglePlay = viewModel::togglePlayPause,
                                        onNext = viewModel::skipNext,
                                        onPrevious = viewModel::skipPrevious,
                                        onSeek = viewModel::seekTo,
                                        onSeekBack10 = viewModel::seekBackward10s,
                                        onSeekForward10 = viewModel::seekForward10s,
                                        onCycleAbLoop = viewModel::cycleAbLoop,
                                        onToggleShuffle = viewModel::toggleShuffle,
                                        onCycleRepeat = viewModel::cycleRepeatMode,
                                        onToggleFavorite = { viewModel.toggleFavorite(current) },
                                        onNudgeLyricOffset = viewModel::nudgeLyricOffset,
                                        onResetLyricOffset = viewModel::resetLyricOffset,
                                        onCycleLyricFontSize = viewModel::cycleLyricFontSize,
                                        onOpenBookmarks = { showBookmarksDialog = true },
                                        onOpenEditInfo = { editingTrack = current },
                                        onOpenEditLyrics = { showEditLyrics = true },
                                        onJumpToQueueIndex = viewModel::playQueueItemAt,
                                        onRemoveQueueTrack = viewModel::removeTrackFromQueue
                                    )
                                } else {
                                    NowPlayingEmptyState(
                                        onGoToSongs = { viewModel.selectTab(BeatzTab.SONGS) },
                                        onLoadDemoTracks = viewModel::loadDemoTracks
                                    )
                                }
                            }

                            BeatzTab.QUEUES -> QueuesScreen(
                                queues = state.queues,
                                activeQueueId = state.activeQueueId,
                                currentTrackId = state.currentTrack?.id,
                                isPlaying = state.playback.isPlaying,
                                allTracksCount = state.allTracks.size,
                                lyricsTrackIds = lyricsTrackIds,
                                onSwitchQueue = viewModel::switchQueue,
                                onCreateQueueClick = { showCreateQueueDialog = true },
                                onRenameQueueClick = { renamingQueue = it },
                                onClearQueue = viewModel::clearQueue,
                                onDeleteQueue = viewModel::deleteQueue,
                                onPlayQueueItemAt = viewModel::playQueueItemAt,
                                onMoveTrack = viewModel::moveTrackInQueue,
                                onRemoveTrack = viewModel::removeTrackFromQueue,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onEditInfo = { editingTrack = it },
                                onAddToPlaylist = { playlistPickerTrack = it },
                                onImportFolder = launchFolderPicker,
                                onImportFiles = launchFilePicker,
                                onLoadDemoTracks = viewModel::loadDemoTracks
                            )

                            BeatzTab.FOLDERS -> FoldersScreen(
                                folders = state.folders,
                                selectedFolderPath = state.selectedFolderPath,
                                currentTrackId = state.currentTrack?.id,
                                isPlaying = state.playback.isPlaying,
                                lyricsTrackIds = lyricsTrackIds,
                                hasSavedFolders = state.preferences.savedFolderUris.isNotEmpty(),
                                onOpenFolder = viewModel::openFolder,
                                onImportFolder = launchFolderPicker,
                                onRescanFolders = viewModel::rescanSavedFolders,
                                onPlayTracksNow = viewModel::playTracksNow,
                                onQueueFolder = { folder ->
                                    viewModel.addTracksToActiveQueue(folder.tracks, folder.folderName)
                                },
                                onPlayNext = { track ->
                                    viewModel.addTrackToQueue(state.activeQueueId, track, playNext = true)
                                },
                                onAddToQueue = { queuePickerTrack = it },
                                onAddToPlaylist = { playlistPickerTrack = it },
                                onBulkAddToQueue = { bulkQueuePickerTracks = it },
                                onBulkAddToPlaylist = { bulkPlaylistPickerTracks = it },
                                onBulkEditTags = { batchEditTracks = it },
                                onBulkDeleteTracks = { deleteConfirmTracks = it },
                                onToggleFavorite = viewModel::toggleFavorite,
                                onEditInfo = { editingTrack = it },
                                onDeleteTrack = { deleteConfirmTracks = listOf(it) }
                            )

                            BeatzTab.SONGS -> AllSongsScreen(
                                allTracksCount = state.allTracks.size,
                                filteredTracks = state.filteredTracks,
                                searchQuery = state.searchQuery,
                                sortOption = TrackSortOption.fromName(state.preferences.sortOption),
                                sortAscending = state.preferences.sortAscending,
                                availableArtists = state.availableArtists,
                                availableAlbums = state.availableAlbums,
                                selectedArtistFilter = state.selectedArtistFilter,
                                selectedAlbumFilter = state.selectedAlbumFilter,
                                currentTrackId = state.currentTrack?.id,
                                isPlaying = state.playback.isPlaying,
                                lyricsTrackIds = lyricsTrackIds,
                                onSearchChange = viewModel::updateSearchQuery,
                                onSelectSort = viewModel::setSortOption,
                                onSelectArtistFilter = viewModel::setArtistFilter,
                                onSelectAlbumFilter = viewModel::setAlbumFilter,
                                onClearFilters = viewModel::clearLibraryFilters,
                                onPlayTracksNow = viewModel::playTracksNow,
                                onPlayNext = { track ->
                                    viewModel.addTrackToQueue(state.activeQueueId, track, playNext = true)
                                },
                                onAddToQueue = { queuePickerTrack = it },
                                onAddToPlaylist = { playlistPickerTrack = it },
                                onBulkAddToQueue = { bulkQueuePickerTracks = it },
                                onBulkAddToPlaylist = { bulkPlaylistPickerTracks = it },
                                onBulkEditTags = { batchEditTracks = it },
                                onBulkDeleteTracks = { deleteConfirmTracks = it },
                                onToggleFavorite = viewModel::toggleFavorite,
                                onEditInfo = { editingTrack = it },
                                onDeleteTrack = { deleteConfirmTracks = listOf(it) },
                                onImportFiles = launchFilePicker,
                                onLoadDemoTracks = viewModel::loadDemoTracks
                            )

                            BeatzTab.PLAYLISTS -> {
                                val currentPeriod = remember { WrapAnalytics.currentPeriod() }
                                val wrapSummaryPreview = remember(state.allTracks, playHistory, currentPeriod) {
                                    WrapAnalytics.computeWrapSummary(
                                        tracks = state.allTracks,
                                        allHistory = playHistory,
                                        periodType = WrapPeriodType.MONTHLY,
                                        year = currentPeriod.year,
                                        month = currentPeriod.month
                                    )
                                }
                                val wrapSubtitle = if (wrapSummaryPreview.totalPlays > 0) {
                                    "${wrapSummaryPreview.periodTitle}: ${wrapSummaryPreview.totalMinutes} min • ${wrapSummaryPreview.totalPlays} plays"
                                } else {
                                    "Recaps, streaks & shareable cards"
                                }
                                PlaylistsScreen(
                                    playlists = state.playlists,
                                    selectedPlaylistId = state.selectedPlaylistId,
                                    selectedSmartPlaylist = state.selectedSmartPlaylist,
                                    favoriteTracks = state.favoriteTracks,
                                    recentlyPlayedTracks = state.recentlyPlayedTracks,
                                    mostPlayedTracks = state.mostPlayedTracks,
                                    currentTrackId = state.currentTrack?.id,
                                    isPlaying = state.playback.isPlaying,
                                    lyricsTrackIds = lyricsTrackIds,
                                    onOpenPlaylist = viewModel::openPlaylist,
                                    onOpenSmartPlaylist = viewModel::openSmartPlaylist,
                                    onCreatePlaylistClick = { showCreatePlaylistDialog = true },
                                    onRenamePlaylistClick = { renamingPlaylist = it },
                                    onDeletePlaylist = viewModel::deletePlaylist,
                                    onPlayTracksNow = viewModel::playTracksNow,
                                    onQueuePlaylist = { p ->
                                        viewModel.addTracksToActiveQueue(p.tracks, p.playlist.name)
                                    },
                                    onQueueTracks = viewModel::addTracksToActiveQueue,
                                    onRemoveFromPlaylist = viewModel::removeTrackFromPlaylist,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onEditInfo = { editingTrack = it },
                                    wrapSubtitle = wrapSubtitle,
                                    onOpenWrap = { showWrap = true }
                                )
                            }
                        }
                    }
                }
            }
        }

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = if (glass.enabled) Color.Transparent else MaterialTheme.colorScheme.background,
            topBar = {
                Column {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = glassBarColor(MaterialTheme.colorScheme.surface),
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.GraphicEq,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "Beatz",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    actions = {
                        if (state.sleepTimer.isActive) {
                            Surface(
                                onClick = { showSleepDialog = true },
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.padding(end = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Timer,
                                        contentDescription = "Sleep timer active",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (state.sleepTimer.stopAfterCurrentTrack) "End"
                                        else LrcParser.formatDuration(state.sleepTimer.remainingSeconds * 1000L),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { showEqDialog = true },
                            modifier = Modifier.testTag("topbar_eq_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = "Open equalizer",
                                tint = if (state.preferences.eqEnabled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = { showSleepDialog = true },
                            modifier = Modifier.testTag("topbar_sleep_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = "Sleep timer",
                                tint = if (state.sleepTimer.isActive) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showImportMenu = true },
                                modifier = Modifier.testTag("topbar_import_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Import music",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            DropdownMenu(
                                expanded = showImportMenu,
                                onDismissRequest = { showImportMenu = false },
                                containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainerHigh),
                                modifier = Modifier.glassBorderOnly(RoundedCornerShape(4.dp))
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Import Folder (+ .lrc)") },
                                    leadingIcon = { Icon(Icons.Default.CreateNewFolder, contentDescription = null) },
                                    onClick = {
                                        showImportMenu = false
                                        launchFolderPicker()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Add Audio Files") },
                                    leadingIcon = { Icon(Icons.Default.AudioFile, contentDescription = null) },
                                    onClick = {
                                        showImportMenu = false
                                        launchFilePicker()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Load Demo Tracks") },
                                    leadingIcon = { Icon(Icons.Default.MusicNote, contentDescription = null) },
                                    onClick = {
                                        showImportMenu = false
                                        viewModel.loadDemoTracks()
                                    }
                                )
                            }
                        }

                        IconButton(
                            onClick = { showSettings = true },
                            modifier = Modifier.testTag("topbar_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
                    if (glass.enabled) {
                        HorizontalDivider(color = glassDividerColor())
                    }
                }
            },
            bottomBar = {
                if (!isWide) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (glass.enabled) Color.Transparent else MaterialTheme.colorScheme.surface)
                    ) {
                        AnimatedVisibility(
                            visible = state.currentTrack != null &&
                                !state.isMiniPlayerDismissed &&
                                state.activeTab != BeatzTab.NOW_PLAYING,
                            enter = expandVertically(tween(180)) + fadeIn(tween(180)),
                            exit = shrinkVertically(tween(180)) + fadeOut(tween(160))
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                HorizontalDivider(color = glassDividerColor())
                                MiniPlayerBar(
                                    track = state.currentTrack,
                                    queueName = activeQueueName,
                                    isPlaying = state.playback.isPlaying,
                                    positionMs = state.effectivePositionMs,
                                    durationMs = state.effectiveDurationMs,
                                    onExpand = { viewModel.selectTab(BeatzTab.NOW_PLAYING) },
                                    onTogglePlay = viewModel::togglePlayPause,
                                    onNext = viewModel::skipNext,
                                    onPrevious = viewModel::skipPrevious,
                                    onDismiss = viewModel::dismissMiniPlayer
                                )
                            }
                        }
                        if (glass.enabled) {
                            HorizontalDivider(color = glassDividerColor())
                        }
                        NavigationBar(
                            containerColor = glassBarColor(MaterialTheme.colorScheme.surface),
                            tonalElevation = 0.dp
                        ) {
                            BeatzTab.entries.forEach { tab ->
                                val selected = state.activeTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = tabIcon(tab, selected),
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        containerColor = glassBarColor(MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxHeight()
                            .navigationBarsPadding()
                    ) {
                        Spacer(modifier = Modifier.size(12.dp))
                        BeatzTab.entries.forEach { tab ->
                            val selected = state.activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        mainContent(Modifier.weight(1f))
                        AnimatedVisibility(
                            visible = state.currentTrack != null &&
                                !state.isMiniPlayerDismissed &&
                                state.activeTab != BeatzTab.NOW_PLAYING,
                            enter = expandVertically(tween(180)) + fadeIn(tween(180)),
                            exit = shrinkVertically(tween(180)) + fadeOut(tween(160))
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                HorizontalDivider(color = glassDividerColor())
                                MiniPlayerBar(
                                    track = state.currentTrack,
                                    queueName = activeQueueName,
                                    isPlaying = state.playback.isPlaying,
                                    positionMs = state.effectivePositionMs,
                                    durationMs = state.effectiveDurationMs,
                                    onExpand = { viewModel.selectTab(BeatzTab.NOW_PLAYING) },
                                    onTogglePlay = viewModel::togglePlayPause,
                                    onNext = viewModel::skipNext,
                                    onPrevious = viewModel::skipPrevious,
                                    onDismiss = viewModel::dismissMiniPlayer,
                                    modifier = Modifier.navigationBarsPadding()
                                )
                            }
                        }
                    }
                }
            } else {
                mainContent(Modifier.padding(innerPadding))
            }
        }
    }
    }

    // --- Modals ---
    if (showSettings) {
        val statsSummary = remember(
            state.allTracks,
            state.favoriteTracks,
            state.queues,
            state.lyricsByTrackId,
            state.bookmarksByTrackId,
            state.preferences.savedFolderUris
        ) {
            BeatzStatsSummary(
                totalTracks = state.allTracks.size,
                favoritesCount = state.favoriteTracks.size,
                totalPlays = state.allTracks.sumOf { it.playCount },
                queuesCount = state.queues.size,
                maxQueues = BeatzRepository.MAX_QUEUES,
                syncedLyricsCount = state.lyricsByTrackId.count { it.value.isNotBlank() },
                bookmarksCount = state.bookmarksByTrackId.values.sumOf { it.size },
                savedFoldersCount = state.preferences.savedFolderUris.size
            )
        }
        SettingsScreen(
            selectedTheme = AppTheme.fromName(state.preferences.appTheme),
            amoledBlackEnabled = state.preferences.amoledBlackEnabled,
            glassmorphismEnabled = state.preferences.glassmorphismEnabled,
            vinylArtworkStyle = state.preferences.vinylArtworkStyle,
            volumeNormalizationEnabled = state.preferences.volumeNormalizationEnabled,
            pauseOnDisconnect = state.preferences.pauseOnDisconnect,
            resumeOnConnect = state.preferences.resumeOnConnect,
            autoRescanOnLaunch = state.preferences.autoRescanOnLaunch,
            crossfadeSeconds = state.preferences.crossfadeSeconds,
            skipSilenceEnabled = state.preferences.skipSilenceEnabled,
            playbackSpeed = state.preferences.playbackSpeed,
            playbackPitch = state.preferences.playbackPitch,
            eqEnabled = state.preferences.eqEnabled,
            stats = statsSummary,
            onSelectTheme = { theme -> viewModel.setAppTheme(theme.name, theme.displayName) },
            onToggleAmoledBlack = viewModel::toggleAmoledBlack,
            onToggleGlassmorphism = viewModel::toggleGlassmorphism,
            onToggleVinylArtwork = viewModel::toggleVinylArtworkStyle,
            onToggleVolumeNormalization = viewModel::toggleVolumeNormalization,
            onTogglePauseOnDisconnect = viewModel::togglePauseOnDisconnect,
            onToggleResumeOnConnect = viewModel::toggleResumeOnConnect,
            onToggleAutoRescanOnLaunch = viewModel::toggleAutoRescanOnLaunch,
            onRemoveMissingFiles = { viewModel.removeMissingTracks(context) },
            onSelectCrossfade = viewModel::setCrossfadeSeconds,
            onToggleSkipSilence = viewModel::toggleSkipSilence,
            onSelectSpeed = viewModel::setPlaybackSpeed,
            onSelectPitch = viewModel::setPlaybackPitch,
            onOpenEqualizer = { showEqDialog = true },
            onRescanFolders = viewModel::rescanSavedFolders,
            onImportFolder = launchFolderPicker,
            onImportFiles = launchFilePicker,
            onLoadDemoTracks = viewModel::loadDemoTracks,
            onOpenWrap = { showWrap = true },
            onDismiss = { showSettings = false }
        )
    }

    if (showWrap) {
        WrapScreen(
            tracks = state.allTracks,
            playHistory = playHistory,
            onPlayTracksNow = viewModel::playTracksNow,
            onBrowseSongs = { viewModel.selectTab(BeatzTab.SONGS) },
            onDismiss = { showWrap = false }
        )
    }

    if (showEqDialog) {
        EqualizerDialog(
            enabled = state.preferences.eqEnabled,
            activePreset = state.preferences.eqPreset,
            bandGainsDb = state.preferences.eqBandLevelsDb,
            bassBoostStrength = state.preferences.bassBoostStrength,
            virtualizerStrength = state.preferences.virtualizerStrength,
            loudnessGainMb = state.preferences.loudnessGainMb,
            onToggleEnabled = viewModel::setEqEnabled,
            onSelectPreset = viewModel::selectEqPreset,
            onBandChange = viewModel::setEqBandGain,
            onBassBoostChange = viewModel::setBassBoostStrength,
            onVirtualizerChange = viewModel::setVirtualizerStrength,
            onLoudnessChange = viewModel::setLoudnessGainMb,
            onDismiss = { showEqDialog = false }
        )
    }

    if (showBookmarksDialog && state.currentTrack != null) {
        val current = state.currentTrack!!
        BookmarksDialog(
            trackTitle = current.displayTitle,
            currentPositionMs = state.effectivePositionMs,
            bookmarks = state.currentTrackBookmarks,
            onAddBookmark = { posMs, note -> viewModel.addBookmark(current.id, posMs, note) },
            onJumpTo = { posMs -> viewModel.seekTo(posMs) },
            onDeleteBookmark = viewModel::deleteBookmark,
            onDismiss = { showBookmarksDialog = false }
        )
    }

    if (showSleepDialog) {
        SleepTimerDialog(
            state = state.sleepTimer,
            onSelectMinutes = viewModel::setSleepTimerMinutes,
            onSelectEndOfTrack = viewModel::setSleepAfterCurrentTrack,
            onCancel = viewModel::cancelSleepTimer,
            onDismiss = { showSleepDialog = false }
        )
    }

    editingTrack?.let { track ->
        val latestTrack = state.allTracks.firstOrNull { it.id == track.id } ?: track
        EditInfoDialog(
            track = latestTrack,
            onSave = { t, a, al -> viewModel.saveTrackInfo(latestTrack.id, t, a, al) },
            onPickCoverArt = { uri -> viewModel.updateTrackCoverArt(latestTrack.id, uri) },
            onDismiss = { editingTrack = null }
        )
    }

    if (showEditLyrics && state.currentTrack != null) {
        val track = state.currentTrack!!
        EditLyricsDialog(
            trackTitle = track.displayTitle,
            initialRawLrc = state.currentTrackRawLrc,
            currentPositionMs = state.effectivePositionMs,
            onSave = { raw -> viewModel.saveLyrics(track.id, raw) },
            onDismiss = { showEditLyrics = false }
        )
    }

    queuePickerTrack?.let { track ->
        QueuePickerDialog(
            queues = state.queues,
            onSelectQueue = { qId -> viewModel.addTrackToQueue(qId, track, playNext = false) },
            onDismiss = { queuePickerTrack = null }
        )
    }

    bulkQueuePickerTracks?.let { tracks ->
        QueuePickerDialog(
            queues = state.queues,
            title = "Add ${tracks.size} Tracks to Queue",
            onSelectQueue = { qId -> viewModel.addTracksToQueue(qId, tracks) },
            onDismiss = { bulkQueuePickerTracks = null }
        )
    }

    playlistPickerTrack?.let { track ->
        PlaylistPickerDialog(
            playlists = state.playlists,
            onSelectPlaylist = { pId -> viewModel.addTrackToPlaylist(pId, track.id) },
            onCreateNew = { showCreatePlaylistDialog = true },
            onDismiss = { playlistPickerTrack = null }
        )
    }

    bulkPlaylistPickerTracks?.let { tracks ->
        PlaylistPickerDialog(
            playlists = state.playlists,
            title = "Add ${tracks.size} Tracks to Playlist",
            onSelectPlaylist = { pId -> viewModel.addTracksToPlaylist(pId, tracks) },
            onCreateNew = { showCreatePlaylistDialog = true },
            onDismiss = { bulkPlaylistPickerTracks = null }
        )
    }

    batchEditTracks?.let { tracks ->
        BatchEditTagsDialog(
            trackCount = tracks.size,
            onSave = { artist, album ->
                viewModel.batchUpdateTrackTags(tracks.map { it.id }, artist, album)
            },
            onDismiss = { batchEditTracks = null }
        )
    }

    deleteConfirmTracks?.let { tracks ->
        ConfirmDeleteTracksDialog(
            trackCount = tracks.size,
            singleTrackTitle = tracks.singleOrNull()?.displayTitle,
            onConfirm = { viewModel.deleteTracks(tracks) },
            onDismiss = { deleteConfirmTracks = null }
        )
    }

    if (showCreateQueueDialog) {
        TextPromptDialog(
            title = "New Queue",
            label = "Queue name (e.g., Commute, Chill)",
            confirmLabel = "Create",
            onConfirm = viewModel::createQueue,
            onDismiss = { showCreateQueueDialog = false }
        )
    }

    renamingQueue?.let { target ->
        TextPromptDialog(
            title = "Rename Queue",
            label = "Queue name",
            initialValue = target.queue.name,
            confirmLabel = "Rename",
            onConfirm = { newName -> viewModel.renameQueue(target.queue.id, newName) },
            onDismiss = { renamingQueue = null }
        )
    }

    if (showCreatePlaylistDialog) {
        TextPromptDialog(
            title = "New Playlist",
            label = "Playlist name",
            confirmLabel = "Create",
            onConfirm = viewModel::createPlaylist,
            onDismiss = { showCreatePlaylistDialog = false }
        )
    }

    renamingPlaylist?.let { target ->
        TextPromptDialog(
            title = "Rename Playlist",
            label = "Playlist name",
            initialValue = target.playlist.name,
            confirmLabel = "Rename",
            onConfirm = { newName -> viewModel.renamePlaylist(target.playlist.id, newName) },
            onDismiss = { renamingPlaylist = null }
        )
    }
}

private fun tabIcon(tab: BeatzTab, selected: Boolean): ImageVector = when (tab) {
    BeatzTab.NOW_PLAYING -> if (selected) Icons.Filled.MusicNote else Icons.Outlined.MusicNote
    BeatzTab.QUEUES -> Icons.AutoMirrored.Filled.QueueMusic
    BeatzTab.FOLDERS -> if (selected) Icons.Filled.Folder else Icons.Outlined.Folder
    BeatzTab.SONGS -> if (selected) Icons.Filled.LibraryMusic else Icons.Outlined.LibraryMusic
    BeatzTab.PLAYLISTS -> Icons.AutoMirrored.Filled.PlaylistPlay
}
