package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.example.ui.components.horizontalTabSwipe
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.analytics.WrapAnalytics
import com.example.data.analytics.WrapPeriodType
import com.example.data.local.PlayerQuickAction
import com.example.data.local.PlaylistWithTracks
import com.example.data.local.QueueWithTracks
import com.example.data.local.SmartPlaylistEntity
import com.example.data.local.TrackEntity
import com.example.data.local.TrackSortOption
import com.example.data.lyrics.LrcParser
import com.example.data.power.BeatzBackupPayload
import com.example.data.power.DuplicateFinder
import com.example.data.power.DuplicateGroup
import com.example.data.repository.BeatzRepository
import com.example.ui.components.AudioDetailsDialog
import com.example.ui.components.BatchEditTagsDialog
import com.example.ui.components.BookmarksDialog
import com.example.ui.components.ConfirmDeleteTracksDialog
import com.example.ui.components.DuplicatesFinderDialog
import com.example.ui.components.EditInfoDialog
import com.example.ui.components.EditLyricsDialog
import com.example.ui.components.EqualizerDialog
import com.example.ui.components.MergeQueueDialog
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.NowPlayingEmptyState
import com.example.ui.components.NowPlayingTabContent
import com.example.ui.components.PlaylistPickerDialog
import com.example.ui.components.QueueHistoryDialog
import com.example.ui.components.QueuePickerDialog
import com.example.ui.components.RestoreBackupDialog
import com.example.ui.components.SleepTimerDialog
import com.example.ui.components.SmartPlaylistBuilderDialog
import com.example.ui.components.TextPromptDialog
import com.example.ui.screens.AllSongsScreen
import com.example.ui.screens.BeatzStatsSummary
import com.example.ui.screens.FoldersScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.QueuesScreen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import com.example.ui.components.QuickQueueSwitcherSheet
import com.example.ui.components.UnifiedSearchOverlay
import com.example.data.local.CrossfeedMode
import com.example.data.local.ReplayGainMode
import com.example.ui.screens.EqualizerProfilesScreen
import com.example.ui.screens.LyricsSyncStudioScreen
import com.example.ui.screens.SettingsPowerSections
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WrapScreen
import com.example.ui.theme.AppTheme
import com.example.ui.theme.GlassAmbientBackdrop
import com.example.ui.theme.LocalGlassStyle
import com.example.ui.theme.glassBarColor
import com.example.ui.theme.glassBorderOnly
import com.example.ui.theme.glassDialogColor
import com.example.ui.theme.glassDividerColor
import kotlinx.coroutines.launch

private data class DuplicatesDialogState(
    val title: String,
    val groups: List<DuplicateGroup>,
    val isQueue: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BeatzApp(viewModel: BeatzViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val playHistory by viewModel.playHistory.collectAsStateWithLifecycle()
    val smartPlaylists by viewModel.smartPlaylists.collectAsStateWithLifecycle()
    val queueSnapshots by viewModel.queueSnapshots.collectAsStateWithLifecycle()
    val replayGainScanState by viewModel.replayGainScanState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Modal states
    var showEqDialog by remember { mutableStateOf(false) }
    var eqDialogInitialDeviceKey by remember { mutableStateOf<String?>(null) }
    var showEqProfiles by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showEditLyrics by remember { mutableStateOf(false) }
    var showLyricsSyncStudio by remember { mutableStateOf(false) }
    var studioSeedRawLrc by remember { mutableStateOf<String?>(null) }
    var pendingLrcExportContent by remember { mutableStateOf<String?>(null) }
    var showBookmarksDialog by remember { mutableStateOf(false) }
    var showImportMenu by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showWrap by remember { mutableStateOf(false) }
    var showUnifiedSearch by remember { mutableStateOf(false) }
    var showQuickQueueSwitcher by remember { mutableStateOf(false) }
    var showTopMoreMenu by remember { mutableStateOf(false) }
    var editingTrack by remember { mutableStateOf<TrackEntity?>(null) }
    var fileInfoTrack by remember { mutableStateOf<TrackEntity?>(null) }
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
    var showSmartBuilder by remember { mutableStateOf(false) }
    var editingSmartPlaylist by remember { mutableStateOf<SmartPlaylistEntity?>(null) }
    var showQueueHistory by remember { mutableStateOf(false) }
    var mergingQueue by remember { mutableStateOf<QueueWithTracks?>(null) }
    var duplicatesDialogState by remember { mutableStateOf<DuplicatesDialogState?>(null) }
    var pendingRestorePayload by remember { mutableStateOf<BeatzBackupPayload?>(null) }
    var pendingM3uPlaylist by remember { mutableStateOf<PlaylistWithTracks?>(null) }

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

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportFullBackup(context, uri)
    }

    val backupRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val parsed = viewModel.parseBackupFromUri(context, uri)
                parsed.onSuccess { payload ->
                    pendingRestorePayload = payload
                }.onFailure { err ->
                    snackbarHostState.showSnackbar(err.message ?: "Invalid backup file")
                }
            }
        }
    }

    val m3uExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/x-mpegurl")
    ) { uri ->
        val playlist = pendingM3uPlaylist
        pendingM3uPlaylist = null
        if (uri != null && playlist != null) {
            viewModel.exportPlaylistAsM3u(context, playlist, uri)
        }
    }

    val m3uImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importM3uPlaylist(context, uri)
    }

    val eqProfilesExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportDeviceProfilesBackup(context, uri)
    }

    val eqProfilesImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importDeviceProfilesBackup(context, uri)
    }

    val lrcExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val content = pendingLrcExportContent
        pendingLrcExportContent = null
        if (uri != null && content != null) {
            scope.launch {
                val ok = runCatching {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                        it.write(content)
                    } ?: error("Cannot write .lrc file")
                }.isSuccess
                snackbarHostState.showSnackbar(
                    if (ok) "Exported .lrc sidecar file" else "Could not export .lrc file"
                )
            }
        }
    }

    var showAudioPermRationale by remember { mutableStateOf(false) }
    var audioPermissionGranted by remember { mutableStateOf(viewModel.hasAudioReadPermission()) }

    // Android 13+ notification permission for media playback controls
    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Gracefully continue playback whether granted or denied */ }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        audioPermissionGranted = granted
        if (granted) {
            viewModel.scanDeviceMusic()
        } else {
            val activity = context as? Activity
            val perm = viewModel.requiredAudioPermission()
            val permanentlyDenied = activity != null && !activity.shouldShowRequestPermissionRationale(perm)
            scope.launch {
                val res = snackbarHostState.showSnackbar(
                    message = if (permanentlyDenied) {
                        "Audio permission disabled. Enable it in Settings or use Add Audio Files."
                    } else {
                        "Audio permission denied. You can still use Add Audio Files."
                    },
                    actionLabel = if (permanentlyDenied) "Settings" else "Add Files",
                    duration = SnackbarDuration.Long
                )
                if (res == SnackbarResult.ActionPerformed) {
                    if (permanentlyDenied) {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null)
                                )
                            )
                        }
                    } else {
                        filePickerLauncher.launch(arrayOf("audio/*", "application/ogg", "application/x-flac"))
                    }
                }
            }
        }
    }

    val startScanDeviceMusic: () -> Unit = {
        if (viewModel.hasAudioReadPermission()) {
            audioPermissionGranted = true
            viewModel.scanDeviceMusic()
        } else {
            showAudioPermRationale = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.undoNotice.collect { notice ->
            val result = snackbarHostState.showSnackbar(
                message = notice,
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.undoLastQueueChange()
            }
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
    val visibleTabs = remember(state.preferences.bottomTabOrder, state.preferences.hiddenBottomTabs) {
        val ordered = state.preferences.bottomTabOrder.split(",").mapNotNull { token ->
            BeatzTab.entries.firstOrNull { it.name == token.trim() }
        }.distinct()
        val fullOrder = ordered + BeatzTab.entries.filterNot { it in ordered }
        val filtered = fullOrder.filterNot { it.name in state.preferences.hiddenBottomTabs }
        if (filtered.size >= 2) filtered else fullOrder.take(2)
    }
    LaunchedEffect(visibleTabs, state.activeTab) {
        if (state.activeTab !in visibleTabs && visibleTabs.isNotEmpty()) {
            viewModel.selectTab(visibleTabs.first())
        }
    }
    val playerQuickActions = remember(state.preferences.playerActionOrder) {
        PlayerQuickAction.parseList(state.preferences.playerActionOrder)
    }

    val glass = LocalGlassStyle.current

    Box(modifier = Modifier.fillMaxSize()) {
        GlassAmbientBackdrop()
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 600.dp

            val haptics = LocalHapticFeedback.current
            val mainContent: @Composable (Modifier, androidx.compose.ui.unit.Dp) -> Unit = { contentMod, nowPlayingTopPad ->
                Box(
                    modifier = contentMod
                        .fillMaxSize()
                        .background(if (glass.enabled) Color.Transparent else MaterialTheme.colorScheme.background)
                        .horizontalTabSwipe(
                            enabled = !state.isLoading && visibleTabs.size > 1,
                            onSwipeLeft = {
                                val idx = visibleTabs.indexOf(state.activeTab)
                                if (idx in 0 until visibleTabs.lastIndex) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.selectTab(visibleTabs[idx + 1])
                                }
                            },
                            onSwipeRight = {
                                val idx = visibleTabs.indexOf(state.activeTab)
                                if (idx > 0) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.selectTab(visibleTabs[idx - 1])
                                }
                            }
                        )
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
                        AnimatedContent(
                            targetState = state.activeTab,
                            transitionSpec = {
                                val fromIdx = visibleTabs.indexOf(initialState)
                                val toIdx = visibleTabs.indexOf(targetState)
                                val forward = toIdx >= fromIdx
                                val offsetFactor = 0.16f
                                (slideInHorizontally(tween(190)) { width ->
                                    val shift = (width * offsetFactor).toInt()
                                    if (forward) shift else -shift
                                } + fadeIn(tween(180))) togetherWith
                                    (slideOutHorizontally(tween(170)) { width ->
                                        val shift = (width * offsetFactor).toInt()
                                        if (forward) -shift else shift
                                    } + fadeOut(tween(140)))
                            },
                            label = "main_tab_slide"
                        ) { targetTab ->
                        when (targetTab) {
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
                                        onRemoveQueueTrack = viewModel::removeTrackFromQueue,
                                        quickActions = playerQuickActions,
                                        onNudgeLoopStart = viewModel::nudgeLoopStart,
                                        onNudgeLoopEnd = viewModel::nudgeLoopEnd,
                                        onCycleSpeed = {
                                            val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                                            val curIdx = speeds.indexOfFirst { kotlin.math.abs(it - state.preferences.playbackSpeed) < 0.05f }
                                            val next = speeds[(curIdx + 1) % speeds.size]
                                            viewModel.setPlaybackSpeed(next)
                                        },
                                        skipIntervalSeconds = state.preferences.skipIntervalSeconds,
                                        repeatOneTargetCount = state.preferences.repeatOneTargetCount,
                                        onJumpToAlbum = viewModel::jumpToAlbum,
                                        onJumpToArtist = viewModel::jumpToArtist,
                                        onJumpToFolder = viewModel::jumpToFolder,
                                        onOpenFileInfo = { fileInfoTrack = current },
                                        onSetRepeatOneCount = viewModel::setRepeatOneTargetCount,
                                        onRateTrack = { r -> viewModel.setTrackRating(current.id, r) },
                                        activeAudioProfileLabel = if (state.preferences.autoSwitchEqByDevice) {
                                            state.preferences.activeAudioDeviceName
                                        } else {
                                            "Manual EQ"
                                        },
                                        activeAudioProfileCategory = when (state.preferences.activeAudioDeviceKey) {
                                            com.example.data.local.AudioDeviceProfileCodec.KEY_WIRED -> com.example.data.local.AudioDeviceCategory.WIRED
                                            com.example.data.local.AudioDeviceProfileCodec.KEY_SPEAKER -> com.example.data.local.AudioDeviceCategory.SPEAKER
                                            else -> com.example.data.local.AudioDeviceCategory.BLUETOOTH
                                        },
                                        activeAudioProfilePreset = if (state.preferences.eqEnabled) {
                                            state.preferences.eqPreset.displayName
                                        } else {
                                            "Off"
                                        },
                                        onOpenEqualizer = {
                                            eqDialogInitialDeviceKey = state.preferences.activeAudioDeviceKey
                                            showEqDialog = true
                                        },
                                        visualizerTheme = com.example.ui.theme.VisualizerColorTheme.fromName(
                                            state.preferences.visualizerTheme
                                        ),
                                        onCycleVisualizerTheme = viewModel::cycleVisualizerTheme,
                                        topContentPadding = nowPlayingTopPad,
                                        replayGainMode = ReplayGainMode.fromName(state.preferences.replayGainMode),
                                        replayGainPreampDb = state.preferences.replayGainPreampDb,
                                        replayGainPreventClipping = state.preferences.replayGainPreventClipping,
                                        crossfeedMode = CrossfeedMode.fromName(state.preferences.crossfeedMode),
                                        eqEnabled = state.preferences.eqEnabled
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
                                onLoadDemoTracks = viewModel::loadDemoTracks,
                                onSaveAsPlaylist = { q -> viewModel.saveQueueAsPlaylist(q.queue.id) },
                                onCloneQueue = { q -> viewModel.cloneQueue(q.queue.id) },
                                onMergeQueueClick = { q -> mergingQueue = q },
                                onFindDuplicatesClick = { q ->
                                    val groups = DuplicateFinder.findDuplicates(q.tracks)
                                    duplicatesDialogState = DuplicatesDialogState(
                                        title = "Duplicates in ${q.queue.name}",
                                        groups = groups,
                                        isQueue = true
                                    )
                                },
                                onOpenHistoryClick = { showQueueHistory = true },
                                onSortQueue = { q, opt -> viewModel.sortQueuePermanently(q.queue.id, opt) },
                                compactListMode = state.preferences.compactListMode,
                                onJumpToAlbum = viewModel::jumpToAlbum,
                                onJumpToArtist = viewModel::jumpToArtist,
                                onJumpToFolder = viewModel::jumpToFolder,
                                onOpenFileInfo = { fileInfoTrack = it },
                                onBulkRemoveSelected = viewModel::removeSelectedTracksFromQueue,
                                onBulkMoveToTop = { idxs -> viewModel.moveSelectedTracksInQueueToEdge(idxs, toTop = true) },
                                onBulkMoveToBottom = { idxs -> viewModel.moveSelectedTracksInQueueToEdge(idxs, toTop = false) },
                                onBulkAddToQueue = { list -> bulkQueuePickerTracks = list },
                                onBulkAddToPlaylist = { list -> bulkPlaylistPickerTracks = list },
                                onBulkRateTracks = viewModel::setRatingForTracks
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
                                onDeleteTrack = { deleteConfirmTracks = listOf(it) },
                                onExcludeFolder = { folder ->
                                    viewModel.excludeFolder(folder.folderPath, folder.folderName)
                                },
                                hasAudioPermission = audioPermissionGranted,
                                onScanDeviceMusic = startScanDeviceMusic,
                                compactListMode = state.preferences.compactListMode,
                                onJumpToAlbum = viewModel::jumpToAlbum,
                                onJumpToArtist = viewModel::jumpToArtist,
                                onOpenFileInfo = { fileInfoTrack = it }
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
                                onLoadDemoTracks = viewModel::loadDemoTracks,
                                compactListMode = state.preferences.compactListMode,
                                onToggleCompactList = viewModel::toggleCompactListMode,
                                onJumpToAlbum = viewModel::jumpToAlbum,
                                onJumpToArtist = viewModel::jumpToArtist,
                                onJumpToFolder = viewModel::jumpToFolder,
                                onOpenFileInfo = { fileInfoTrack = it }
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
                                    onOpenWrap = { showWrap = true },
                                    smartPlaylists = smartPlaylists,
                                    allLibraryTracks = state.allTracks,
                                    onMoveTrackInPlaylist = viewModel::moveTrackInPlaylist,
                                    onExportPlaylistM3u = { playlist ->
                                        pendingM3uPlaylist = playlist
                                        val safeName = playlist.playlist.name
                                            .replace(Regex("[^a-zA-Z0-9._ -]"), "_")
                                            .trim()
                                            .ifEmpty { "playlist" }
                                        m3uExportLauncher.launch("$safeName.m3u8")
                                    },
                                    onCreateSmartPlaylistClick = {
                                        editingSmartPlaylist = null
                                        showSmartBuilder = true
                                    },
                                    onEditSmartPlaylistClick = { sp ->
                                        editingSmartPlaylist = sp
                                        showSmartBuilder = true
                                    },
                                    onDeleteSmartPlaylist = viewModel::deleteSmartPlaylist,
                                    onSortPlaylist = { p, opt -> viewModel.sortPlaylistPermanently(p.playlist.id, opt) },
                                    compactListMode = state.preferences.compactListMode,
                                    onJumpToAlbum = viewModel::jumpToAlbum,
                                    onJumpToArtist = viewModel::jumpToArtist,
                                    onJumpToFolder = viewModel::jumpToFolder,
                                    onOpenFileInfo = { fileInfoTrack = it }
                                )
                            }
                        }
                        }
                    }
                }
            }
        }

        val isNowPlayingTab = state.activeTab == BeatzTab.NOW_PLAYING && state.currentTrack != null
        val topFadeBase = if (glass.enabled) glass.barFill else MaterialTheme.colorScheme.background

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = if (glass.enabled) Color.Transparent else MaterialTheme.colorScheme.background,
            topBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isNowPlayingTab) Modifier
                            else Modifier.background(
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    colors = listOf(
                                        topFadeBase,
                                        topFadeBase.copy(alpha = 0.88f),
                                        Color.Transparent
                                    )
                                )
                            )
                        )
                ) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            scrolledContainerColor = Color.Transparent,
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_beatz_foreground),
                                contentDescription = "Beatz logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .graphicsLayer {
                                        scaleX = 1.10f
                                        scaleY = 1.10f
                                    }
                            )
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
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .padding(end = 2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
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
                                        text = when {
                                            state.sleepTimer.stopAfterCurrentTrack -> "End"
                                            state.sleepTimer.remainingTracks > 0 -> "${state.sleepTimer.remainingTracks}T"
                                            else -> LrcParser.formatDuration(state.sleepTimer.remainingSeconds * 1000L)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { showUnifiedSearch = true },
                            modifier = Modifier.testTag("topbar_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search library",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        val isOnNowPlayingTab = state.activeTab == BeatzTab.NOW_PLAYING
                        if (!isOnNowPlayingTab) {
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
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Scan Device Music") },
                                        leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null) },
                                        onClick = {
                                            showImportMenu = false
                                            startScanDeviceMusic()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Pick Subfolder (+ .lrc)") },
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
                        } else {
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

                        Box {
                            IconButton(
                                onClick = { showTopMoreMenu = true },
                                modifier = Modifier.testTag("topbar_more_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Audio and app options",
                                    tint = if (state.preferences.eqEnabled || state.sleepTimer.isActive) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            DropdownMenu(
                                expanded = showTopMoreMenu,
                                onDismissRequest = { showTopMoreMenu = false },
                                containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainerHigh),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Text(
                                    text = "AUDIO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 16.dp, top = 6.dp, bottom = 2.dp)
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(if (state.preferences.eqEnabled) "Equalizer & DSP (On)" else "Equalizer & DSP")
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.GraphicEq,
                                            contentDescription = null,
                                            tint = if (state.preferences.eqEnabled) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    onClick = {
                                        showTopMoreMenu = false
                                        showEqDialog = true
                                    },
                                    modifier = Modifier.testTag("topbar_eq_button")
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(if (state.sleepTimer.isActive) "Sleep Timer (Active)" else "Sleep Timer")
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Timer,
                                            contentDescription = null,
                                            tint = if (state.sleepTimer.isActive) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    onClick = {
                                        showTopMoreMenu = false
                                        showSleepDialog = true
                                    },
                                    modifier = Modifier.testTag("topbar_sleep_button")
                                )
                                if (isOnNowPlayingTab) {
                                    HorizontalDivider(color = glassDividerColor())
                                    Text(
                                        text = "LIBRARY",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 2.dp)
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Scan Device Music") },
                                        leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null) },
                                        onClick = {
                                            showTopMoreMenu = false
                                            startScanDeviceMusic()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Pick Subfolder (+ .lrc)") },
                                        leadingIcon = { Icon(Icons.Default.CreateNewFolder, contentDescription = null) },
                                        onClick = {
                                            showTopMoreMenu = false
                                            launchFolderPicker()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Add Audio Files") },
                                        leadingIcon = { Icon(Icons.Default.AudioFile, contentDescription = null) },
                                        onClick = {
                                            showTopMoreMenu = false
                                            launchFilePicker()
                                        }
                                    )
                                } else {
                                    HorizontalDivider(color = glassDividerColor())
                                    DropdownMenuItem(
                                        text = { Text("Settings") },
                                        leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                        onClick = {
                                            showTopMoreMenu = false
                                            showSettings = true
                                        },
                                        modifier = Modifier.testTag("topbar_settings_button")
                                    )
                                }
                            }
                        }
                    }
                )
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
                                    onQueueClick = { showQuickQueueSwitcher = true }
                                )
                            }
                        }
                        NavigationBar(
                            containerColor = if (glass.enabled) glass.barFill.copy(alpha = 0.62f) else MaterialTheme.colorScheme.background,
                            tonalElevation = 0.dp
                        ) {
                            visibleTabs.forEach { tab ->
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
                        .padding(
                            start = innerPadding.calculateLeftPadding(androidx.compose.ui.platform.LocalLayoutDirection.current),
                            end = innerPadding.calculateRightPadding(androidx.compose.ui.platform.LocalLayoutDirection.current),
                            top = if (isNowPlayingTab) 0.dp else innerPadding.calculateTopPadding(),
                            bottom = innerPadding.calculateBottomPadding()
                        )
                ) {
                    NavigationRail(
                        containerColor = if (glass.enabled) glass.barFill.copy(alpha = 0.55f) else Color.Transparent,
                        modifier = Modifier
                            .fillMaxHeight()
                            .navigationBarsPadding()
                    ) {
                        Spacer(modifier = Modifier.size(12.dp))
                        visibleTabs.forEach { tab ->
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
                        mainContent(Modifier.weight(1f), if (isNowPlayingTab) innerPadding.calculateTopPadding() else 0.dp)
                        AnimatedVisibility(
                            visible = state.currentTrack != null &&
                                !state.isMiniPlayerDismissed &&
                                state.activeTab != BeatzTab.NOW_PLAYING,
                            enter = expandVertically(tween(180)) + fadeIn(tween(180)),
                            exit = shrinkVertically(tween(180)) + fadeOut(tween(160))
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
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
                                    onQueueClick = { showQuickQueueSwitcher = true },
                                    modifier = Modifier.navigationBarsPadding()
                                )
                            }
                        }
                    }
                }
            } else {
                val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
                val appliedMod = if (isNowPlayingTab) {
                    Modifier.padding(
                        start = innerPadding.calculateLeftPadding(layoutDirection),
                        end = innerPadding.calculateRightPadding(layoutDirection),
                        bottom = innerPadding.calculateBottomPadding()
                    )
                } else {
                    Modifier.padding(innerPadding)
                }
                mainContent(appliedMod, if (isNowPlayingTab) innerPadding.calculateTopPadding() else 0.dp)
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
            onOpenEqualizer = {
                eqDialogInitialDeviceKey = state.preferences.activeAudioDeviceKey
                showEqDialog = true
            },
            onRescanFolders = viewModel::rescanSavedFolders,
            onImportFolder = launchFolderPicker,
            onImportFiles = launchFilePicker,
            onLoadDemoTracks = viewModel::loadDemoTracks,
            onOpenWrap = { showWrap = true },
            hasAudioPermission = audioPermissionGranted,
            onScanDeviceMusic = startScanDeviceMusic,
            eqProfilesSummary = run {
                val count = com.example.data.local.AudioDeviceProfileCodec.parseMap(
                    state.preferences.deviceAudioProfilesJson
                ).size
                val status = if (state.preferences.autoSwitchEqByDevice) "Auto-switch on" else "Manual"
                "$count device profile(s) • $status"
            },
            onOpenEqProfiles = { showEqProfiles = true },
            visualizerTheme = com.example.ui.theme.VisualizerColorTheme.fromName(
                state.preferences.visualizerTheme
            ),
            currentArtworkUri = state.currentTrack?.artworkUri,
            onSelectVisualizerTheme = viewModel::setVisualizerTheme,
            onDismiss = { showSettings = false },
            powerSectionsContent = {
                SettingsPowerSections(
                    prefs = state.preferences,
                    onSetRememberPositionMode = viewModel::setRememberPositionMode,
                    onSetFadeDurationMs = viewModel::setFadeDurationMs,
                    onSetHeadsetActions = viewModel::setHeadsetActions,
                    onSetMinTrackDurationSec = viewModel::setMinTrackDurationSec,
                    onRestoreExcludedFolder = viewModel::restoreExcludedFolder,
                    onFindLibraryDuplicates = {
                        val groups = DuplicateFinder.findDuplicates(state.allTracks)
                        duplicatesDialogState = DuplicatesDialogState(
                            title = "Library Duplicates",
                            groups = groups,
                            isQueue = false
                        )
                    },
                    onExportBackup = { backupExportLauncher.launch("beatz_backup.json") },
                    onRestoreBackup = {
                        backupRestoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    onImportM3u = {
                        m3uImportLauncher.launch(
                            arrayOf("audio/x-mpegurl", "audio/mpegurl", "application/vnd.apple.mpegurl", "text/plain", "*/*")
                        )
                    },
                    onSetPlayerActionOrder = viewModel::setPlayerActionOrder,
                    onSetBottomTabConfig = viewModel::setBottomTabConfig,
                    onSetNotificationCustomActions = viewModel::setNotificationCustomActions,
                    onSetWidgetConfig = viewModel::setWidgetConfig,
                    onSetSkipIntervalSec = viewModel::setSkipIntervalSeconds,
                    onToggleCompactListMode = viewModel::toggleCompactListMode,
                    onSetSmartResumeRewindSec = viewModel::setSmartResumeRewindSec,
                    onSetSmartResumeMinPauseSec = viewModel::setSmartResumeMinPauseSec,
                    onSetAutoResumeOnLaunch = viewModel::setAutoResumeOnLaunch,
                    onSetKeepPlayingOnQueueSwitch = viewModel::setKeepPlayingOnQueueSwitch,
                    replayGainScanState = replayGainScanState,
                    scannedReplayGainCount = state.allTracks.count { it.replayGainTrackDb != null },
                    totalLibraryTrackCount = state.allTracks.size,
                    onSetReplayGainMode = { mode ->
                        viewModel.setReplayGainSettings(
                            mode = mode,
                            preampDb = state.preferences.replayGainPreampDb,
                            preventClipping = state.preferences.replayGainPreventClipping
                        )
                    },
                    onSetCrossfeedMode = viewModel::setCrossfeedMode,
                    onStartReplayGainScan = { onlyMissing -> viewModel.startReplayGainScan(context, onlyMissing) },
                    onCancelReplayGainScan = viewModel::cancelReplayGainScan,
                    onClearReplayGainData = viewModel::clearReplayGainData
                )
            }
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

    if (showEqProfiles) {
        val deviceProfiles = remember(
            state.preferences.deviceAudioProfilesJson,
            state.preferences.activeAudioDeviceKey
        ) {
            val map = com.example.data.local.AudioDeviceProfileCodec.parseMap(
                state.preferences.deviceAudioProfilesJson
            )
            com.example.data.local.AudioDeviceProfileCodec.orderedList(
                map,
                state.preferences.activeAudioDeviceKey
            )
        }
        EqualizerProfilesScreen(
            profiles = deviceProfiles,
            activeDeviceKey = state.preferences.activeAudioDeviceKey,
            activeDeviceName = state.preferences.activeAudioDeviceName,
            autoSwitchByDevice = state.preferences.autoSwitchEqByDevice,
            onToggleAutoSwitch = viewModel::setAutoSwitchEqByDevice,
            onTuneProfile = { key ->
                eqDialogInitialDeviceKey = key
                showEqDialog = true
            },
            onRenameProfile = viewModel::renameDeviceAudioProfile,
            onResetProfile = viewModel::resetDeviceAudioProfile,
            onDeleteProfile = viewModel::deleteDeviceAudioProfile,
            onExportBackup = { eqProfilesExportLauncher.launch("beatz_eq_profiles.json") },
            onImportBackup = {
                eqProfilesImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onDismiss = { showEqProfiles = false }
        )
    }

    if (showEqDialog) {
        val deviceProfiles = remember(
            state.preferences.deviceAudioProfilesJson,
            state.preferences.activeAudioDeviceKey
        ) {
            val map = com.example.data.local.AudioDeviceProfileCodec.parseMap(
                state.preferences.deviceAudioProfilesJson
            )
            com.example.data.local.AudioDeviceProfileCodec.orderedList(
                map,
                state.preferences.activeAudioDeviceKey
            )
        }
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
            onDismiss = {
                showEqDialog = false
                eqDialogInitialDeviceKey = null
            },
            preampDb = state.preferences.preampDb,
            audioBalance = state.preferences.audioBalance,
            monoAudioEnabled = state.preferences.monoAudioEnabled,
            onAudioPrecisionChange = viewModel::setAudioPrecision,
            autoSwitchByDevice = state.preferences.autoSwitchEqByDevice,
            activeDeviceKey = state.preferences.activeAudioDeviceKey,
            activeDeviceName = state.preferences.activeAudioDeviceName,
            deviceProfiles = deviceProfiles,
            onToggleAutoSwitchByDevice = viewModel::setAutoSwitchEqByDevice,
            onUpdateDeviceProfile = viewModel::updateDeviceAudioProfile,
            onResetDeviceProfile = viewModel::resetDeviceAudioProfile,
            onDeleteDeviceProfile = viewModel::deleteDeviceAudioProfile,
            initialDeviceKey = eqDialogInitialDeviceKey,
            currentTrack = state.currentTrack,
            replayGainMode = ReplayGainMode.fromName(state.preferences.replayGainMode),
            replayGainPreampDb = state.preferences.replayGainPreampDb,
            replayGainPreventClipping = state.preferences.replayGainPreventClipping,
            crossfeedMode = CrossfeedMode.fromName(state.preferences.crossfeedMode),
            onReplayGainChange = viewModel::setReplayGainSettings,
            onCrossfeedChange = viewModel::setCrossfeedMode,
            onScanCurrentTrackLoudness = { track -> viewModel.scanSingleTrackLoudness(context, track) }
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
            onDismiss = { showSleepDialog = false },
            onSelectTracks = viewModel::setSleepAfterTracks,
            onToggleFadeOut = viewModel::toggleSleepFadeOut
        )
    }

    fileInfoTrack?.let { track ->
        val latest = state.allTracks.firstOrNull { it.id == track.id } ?: track
        AudioDetailsDialog(
            track = latest,
            rawLyrics = state.lyricsByTrackId[latest.id],
            onDismiss = { fileInfoTrack = null }
        )
    }

    editingTrack?.let { track ->
        val latestTrack = state.allTracks.firstOrNull { it.id == track.id } ?: track
        EditInfoDialog(
            track = latestTrack,
            onSave = { t, a, al -> viewModel.saveTrackInfo(latestTrack.id, t, a, al) },
            onSaveExtended = { t, a, al, g, y, tn, aa ->
                viewModel.saveTrackInfo(latestTrack.id, t, a, al, g, y, tn, aa)
            },
            onPickCoverArt = { uri -> viewModel.updateTrackCoverArt(latestTrack.id, uri) },
            onResetCoverArt = { viewModel.resetTrackCoverArt(latestTrack) },
            onSetRating = { r -> viewModel.setTrackRating(latestTrack.id, r) },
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
            onDismiss = { showEditLyrics = false },
            isPlaying = state.playback.isPlaying,
            onTogglePlay = viewModel::togglePlayPause,
            onSeek = viewModel::seekTo,
            onOpenFullStudio = { currentRaw ->
                studioSeedRawLrc = currentRaw
                showEditLyrics = false
                showLyricsSyncStudio = true
            }
        )
    }

    if (showLyricsSyncStudio && state.currentTrack != null) {
        val track = state.currentTrack!!
        LyricsSyncStudioScreen(
            track = track,
            initialRawLrc = studioSeedRawLrc ?: state.currentTrackRawLrc,
            currentPositionMs = state.effectivePositionMs,
            durationMs = state.effectiveDurationMs,
            isPlaying = state.playback.isPlaying,
            playbackSpeed = state.preferences.playbackSpeed,
            onTogglePlay = viewModel::togglePlayPause,
            onSeek = viewModel::seekTo,
            onSetSpeed = viewModel::setPlaybackSpeed,
            onSaveLrc = { raw ->
                viewModel.saveLyrics(track.id, raw)
                showLyricsSyncStudio = false
                studioSeedRawLrc = null
            },
            onExportLrc = { content ->
                pendingLrcExportContent = content
                val safeName = track.displayTitle.replace(Regex("""[\\/:*?"<>|]"""), "_").ifBlank { "lyrics" }
                lrcExportLauncher.launch("$safeName.lrc")
            },
            onDismiss = {
                showLyricsSyncStudio = false
                studioSeedRawLrc = null
            }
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
            onSaveExtended = { artist, album, genre, year, albumArtist ->
                viewModel.batchUpdateTrackTags(tracks.map { it.id }, artist, album, genre, year, albumArtist)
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

    if (showSmartBuilder) {
        val editing = editingSmartPlaylist
        SmartPlaylistBuilderDialog(
            initial = editing,
            libraryTracks = state.allTracks,
            lyricsTrackIds = lyricsTrackIds,
            onSave = { name, rulesJson, matchAll ->
                if (editing == null) {
                    viewModel.createSmartPlaylist(name, rulesJson, matchAll)
                } else {
                    viewModel.updateSmartPlaylist(editing.id, name, rulesJson, matchAll)
                }
                showSmartBuilder = false
                editingSmartPlaylist = null
            },
            onDismiss = {
                showSmartBuilder = false
                editingSmartPlaylist = null
            }
        )
    }

    duplicatesDialogState?.let { dupState ->
        DuplicatesFinderDialog(
            title = dupState.title,
            groups = dupState.groups,
            onRemoveExtrasFromLibrary = { extras ->
                viewModel.deleteTracks(extras)
            },
            onRemoveQueueDuplicates = if (dupState.isQueue) {
                { viewModel.removeDuplicatesFromActiveQueue() }
            } else null,
            onDismiss = { duplicatesDialogState = null }
        )
    }

    if (showQueueHistory) {
        QueueHistoryDialog(
            snapshots = queueSnapshots,
            onRestore = { snap -> viewModel.restoreQueueSnapshot(snap) },
            onDismiss = { showQueueHistory = false }
        )
    }

    mergingQueue?.let { source ->
        val others = state.queues.filter { it.queue.id != source.queue.id }
        MergeQueueDialog(
            sourceQueue = source,
            otherQueues = others,
            onMergeInto = { targetId -> viewModel.mergeQueueInto(source.queue.id, targetId) },
            onDismiss = { mergingQueue = null }
        )
    }

    pendingRestorePayload?.let { payload ->
        RestoreBackupDialog(
            payload = payload,
            onRestore = { replaceExisting ->
                viewModel.restoreBackup(payload, replaceExisting)
                pendingRestorePayload = null
            },
            onDismiss = { pendingRestorePayload = null }
        )
    }

    if (showAudioPermRationale) {
        AlertDialog(
            onDismissRequest = { showAudioPermRationale = false },
            containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier.glassBorderOnly(RoundedCornerShape(24.dp)),
            icon = {
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Allow Music & Audio Access") },
            text = {
                Text(
                    text = "Android blocks the standard folder picker from accessing Downloads and root storage. Granting audio access lets Beatz scan all music folders offline right on your device—nothing is ever uploaded. To auto-match .lrc lyric files, you can still pick an allowed subfolder anytime.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAudioPermRationale = false
                        audioPermLauncher.launch(viewModel.requiredAudioPermission())
                    },
                    modifier = Modifier.testTag("audio_permission_continue_button")
                ) {
                    Text("Allow & Scan")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAudioPermRationale = false },
                    modifier = Modifier.testTag("audio_permission_cancel_button")
                ) {
                    Text("Not Now")
                }
            }
        )
    }

    if (showUnifiedSearch) {
        val recentList = remember(state.preferences.recentSearchesCsv) {
            state.preferences.recentSearchesCsv
                .split("|")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        }
        UnifiedSearchOverlay(
            allTracks = state.allTracks,
            playlists = state.playlists,
            smartPlaylists = smartPlaylists,
            lyricsByTrackId = state.lyricsByTrackId,
            recentSearches = recentList,
            onCommitRecentSearch = viewModel::addRecentSearch,
            onClearRecentSearches = viewModel::clearRecentSearches,
            onPlayTrack = { track -> viewModel.playTracksNow(listOf(track), 0) },
            onPlayTrackAtTimestamp = viewModel::playTrackWithSeek,
            onJumpToAlbum = viewModel::jumpToAlbum,
            onJumpToArtist = viewModel::jumpToArtist,
            onJumpToGenre = { genre ->
                viewModel.selectTab(BeatzTab.SONGS)
                viewModel.updateSearchQuery(genre)
            },
            onJumpToFolder = viewModel::jumpToFolder,
            onOpenPlaylist = { pId ->
                viewModel.selectTab(BeatzTab.PLAYLISTS)
                viewModel.openPlaylist(pId)
            },
            onOpenPlaylistsTab = { viewModel.selectTab(BeatzTab.PLAYLISTS) },
            onDismiss = { showUnifiedSearch = false }
        )
    }

    if (showQuickQueueSwitcher) {
        QuickQueueSwitcherSheet(
            queues = state.queues,
            activeQueueId = state.activeQueueId,
            isPlaying = state.playback.isPlaying,
            onSelectQueue = viewModel::switchQueue,
            onCreateQueue = { showCreateQueueDialog = true },
            onManageQueues = { viewModel.selectTab(BeatzTab.QUEUES) },
            onDismiss = { showQuickQueueSwitcher = false }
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
