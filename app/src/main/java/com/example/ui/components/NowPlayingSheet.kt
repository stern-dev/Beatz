package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Forward30
import androidx.compose.material.icons.filled.Forward5
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Replay30
import androidx.compose.material.icons.filled.Replay5
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AudioDeviceCategory
import com.example.data.local.CrossfeedMode
import com.example.data.local.PlayerQuickAction
import com.example.data.local.RepeatModeOption
import com.example.data.local.ReplayGainMode
import com.example.data.local.TrackBookmarkEntity
import com.example.data.local.TrackEntity
import com.example.data.lyrics.LrcParser
import com.example.data.lyrics.LyricLine
import com.example.data.power.AudioInfoInspector
import com.example.data.power.AudioTechnicalInfo
import com.example.data.power.ReplayGainScanner
import com.example.playback.LiveAudioSpectrum
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.ui.theme.LocalGlassStyle
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.ui.theme.VisualizerColorTheme
import com.example.ui.theme.VisualizerGradient
import com.example.ui.theme.glassBorderOnly
import com.example.ui.theme.glassContainerColor
import com.example.ui.theme.glassDialogColor
import com.example.ui.theme.glassDividerColor
import com.example.ui.theme.glassPanel
import com.example.ui.theme.rememberArtworkAccentColor
import com.example.ui.theme.rememberVisualizerGradient
import com.example.ui.util.LyricQuoteSharer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingTabContent(
    track: TrackEntity,
    queueName: String,
    queueTracks: List<TrackEntity>,
    currentQueueIndex: Int,
    vinylArtworkStyle: Boolean,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatMode: RepeatModeOption,
    playbackSpeed: Float,
    loopStartMs: Long?,
    loopEndMs: Long?,
    lyrics: List<LyricLine>,
    activeLyricIndex: Int,
    lyricOffsetMs: Long,
    lyricFontSize: String,
    bookmarks: List<TrackBookmarkEntity>,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onSeekBack10: () -> Unit,
    onSeekForward10: () -> Unit,
    onCycleAbLoop: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onNudgeLyricOffset: (Long) -> Unit,
    onResetLyricOffset: () -> Unit,
    onCycleLyricFontSize: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenEditInfo: () -> Unit,
    onOpenEditLyrics: () -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onRemoveQueueTrack: (Int) -> Unit,
    quickActions: List<PlayerQuickAction> = PlayerQuickAction.DEFAULT_ORDER,
    onNudgeLoopStart: (Long) -> Unit = {},
    onNudgeLoopEnd: (Long) -> Unit = {},
    onCycleSpeed: () -> Unit = {},
    skipIntervalSeconds: Int = 10,
    repeatOneTargetCount: Int = 0,
    onJumpToAlbum: (String) -> Unit = {},
    onJumpToArtist: (String) -> Unit = {},
    onJumpToFolder: (String) -> Unit = {},
    onOpenFileInfo: () -> Unit = {},
    onSetRepeatOneCount: (Int) -> Unit = {},
    onRateTrack: (Int) -> Unit = {},
    activeAudioProfileLabel: String? = null,
    activeAudioProfileCategory: AudioDeviceCategory = AudioDeviceCategory.SPEAKER,
    activeAudioProfilePreset: String? = null,
    onOpenEqualizer: () -> Unit = {},
    visualizerTheme: VisualizerColorTheme = VisualizerColorTheme.ARTWORK_VIVID,
    onCycleVisualizerTheme: () -> Unit = {},
    topContentPadding: Dp = 0.dp,
    replayGainMode: ReplayGainMode = ReplayGainMode.OFF,
    replayGainPreampDb: Float = 0f,
    replayGainPreventClipping: Boolean = true,
    crossfeedMode: CrossfeedMode = CrossfeedMode.OFF,
    eqEnabled: Boolean = false
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Player, 1 = Lyrics
    var showUpNextSheet by remember { mutableStateOf(false) }
    var headerMenuExpanded by remember { mutableStateOf(false) }
    var shareQuoteText by remember { mutableStateOf<String?>(null) }
    var showRemainingTime by remember { mutableStateOf(false) }
    val audioInfoCache = remember { mutableMapOf<Long, AudioTechnicalInfo>() }
    var activeAudioInfo by remember(track.id) { mutableStateOf(audioInfoCache[track.id]) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(track.id) {
        val cached = audioInfoCache[track.id]
        if (cached != null) {
            activeAudioInfo = cached
        } else {
            val info = runCatching {
                AudioInfoInspector.inspect(
                    context = context.applicationContext,
                    track = track,
                    includeEmbeddedCover = false
                )
            }.getOrNull()
            if (info != null) {
                audioInfoCache[track.id] = info
                activeAudioInfo = info
            }
        }
    }

    val hostView = LocalView.current
    DisposableEffect(selectedTab) {
        val shouldKeepAwake = selectedTab == 1
        hostView.keepScreenOn = shouldKeepAwake
        onDispose {
            hostView.keepScreenOn = false
        }
    }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(0f) }

    val sliderValue = if (isScrubbing) {
        scrubValue
    } else if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val displayedPosition = if (isScrubbing) {
        (scrubValue * durationMs).toLong()
    } else positionMs

    val glass = LocalGlassStyle.current
    val accentTint = rememberArtworkAccentColor(
        artworkUri = track.artworkUri,
        fallback = MaterialTheme.colorScheme.primary
    )
    val shareBg = MaterialTheme.colorScheme.background
    val shareInk = MaterialTheme.colorScheme.onSurface

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (glass.enabled) {
                    Modifier.background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to accentTint.copy(alpha = 0.28f),
                                0.36f to accentTint.copy(alpha = 0.12f),
                                0.72f to Color.Transparent,
                                1.0f to Color.Transparent
                            )
                        )
                    )
                } else {
                    Modifier.background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to accentTint.copy(alpha = 0.30f),
                                0.34f to accentTint.copy(alpha = 0.11f),
                                0.64f to MaterialTheme.colorScheme.background,
                                1.0f to MaterialTheme.colorScheme.background
                            )
                        )
                    )
                }
            )
            .testTag("now_playing_tab_content")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(top = topContentPadding, start = 20.dp, end = 20.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Clean header: queue context on left, Favorite + Edit Info on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PLAYING FROM QUEUE",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = queueName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!activeAudioProfileLabel.isNullOrBlank()) {
                        val outputIcon = when (activeAudioProfileCategory) {
                            AudioDeviceCategory.BLUETOOTH -> Icons.Default.BluetoothAudio
                            AudioDeviceCategory.WIRED -> Icons.Default.Headphones
                            AudioDeviceCategory.SPEAKER -> Icons.Default.VolumeUp
                        }
                        val profileText = if (!activeAudioProfilePreset.isNullOrBlank() && activeAudioProfilePreset != "Off") {
                            "$activeAudioProfileLabel · $activeAudioProfilePreset"
                        } else {
                            activeAudioProfileLabel
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            onClick = onOpenEqualizer,
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("now_playing_audio_profile_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = outputIcon,
                                    contentDescription = "Active audio output profile",
                                    tint = if (!activeAudioProfilePreset.isNullOrBlank() && activeAudioProfilePreset != "Off") {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = profileText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (selectedTab == 1) {
                    TrackActionsCluster(
                        track = track,
                        menuExpanded = headerMenuExpanded,
                        repeatOneTargetCount = repeatOneTargetCount,
                        onMenuExpandedChange = { headerMenuExpanded = it },
                        onToggleFavorite = onToggleFavorite,
                        onOpenEditInfo = onOpenEditInfo,
                        onJumpToAlbum = onJumpToAlbum,
                        onJumpToArtist = onJumpToArtist,
                        onJumpToFolder = onJumpToFolder,
                        onOpenFileInfo = onOpenFileInfo,
                        onRateTrack = onRateTrack,
                        onSetRepeatOneCount = onSetRepeatOneCount,
                        onOpenEqualizer = onOpenEqualizer
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Borderless Player / Synced Lyrics switcher blending naturally with the ambient glow
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (glass.enabled) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                    )
                    .padding(3.dp)
            ) {
                SegmentTabButton(
                    label = "Player",
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.testTag("now_playing_tab_player")
                )
                SegmentTabButton(
                    label = "Lyrics",
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.testTag("now_playing_tab_lyrics")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Body content
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Crossfade(targetState = selectedTab, label = "np_tab") { tab ->
                    if (tab == 0) {
                        BoxWithConstraints(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            val artworkSize = (maxHeight - 122.dp).coerceIn(148.dp, 280.dp)
                            val tightLayout = maxHeight < 300.dp
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                SwipeableAlbumArtwork(
                                    track = track,
                                    artworkSize = artworkSize,
                                    vinylStyle = vinylArtworkStyle,
                                    isPlaying = isPlaying,
                                    skipIntervalSeconds = skipIntervalSeconds,
                                    onSwipeNext = onNext,
                                    onSwipePrevious = onPrevious,
                                    onDoubleTapSeekBack = onSeekBack10,
                                    onDoubleTapSeekForward = onSeekForward10,
                                    onSwipeUpQueue = { showUpNextSheet = true }
                                )

                                Spacer(modifier = Modifier.height(if (tightLayout) 6.dp else 10.dp))

                                // Live waveform visualizer — tap to cycle dynamic artwork gradient preset
                                val visualizerGradient = rememberVisualizerGradient(
                                    theme = visualizerTheme,
                                    artworkUri = track.artworkUri,
                                    fallbackPrimary = MaterialTheme.colorScheme.primary,
                                    fallbackSecondary = MaterialTheme.colorScheme.tertiary
                                )
                                val haptic = LocalHapticFeedback.current
                                var vizBadgeTrigger by remember { mutableIntStateOf(0) }
                                var showVizBadge by remember { mutableStateOf(false) }
                                LaunchedEffect(vizBadgeTrigger) {
                                    if (vizBadgeTrigger > 0) {
                                        showVizBadge = true
                                        delay(1800L)
                                        showVizBadge = false
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.90f)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onCycleVisualizerTheme()
                                            vizBadgeTrigger++
                                        }
                                        .semantics {
                                            contentDescription = "Visualizer gradient: ${visualizerTheme.displayName}. Tap to switch preset."
                                        }
                                        .padding(horizontal = 6.dp, vertical = if (tightLayout) 4.dp else 8.dp)
                                        .testTag("now_playing_visualizer_tap"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    LiveWaveformVisualizer(
                                        isPlaying = isPlaying,
                                        playbackSpeed = playbackSpeed,
                                        gradient = visualizerGradient,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(if (tightLayout) 24.dp else 32.dp)
                                            .testTag("now_playing_visualizer")
                                    )
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = showVizBadge,
                                        enter = fadeIn(animationSpec = tween(160)),
                                        exit = fadeOut(animationSpec = tween(320)),
                                        modifier = Modifier.align(Alignment.Center)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f),
                                            modifier = Modifier.testTag("now_playing_visualizer_badge")
                                        ) {
                                            Text(
                                                text = visualizerTheme.displayName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(if (tightLayout) 6.dp else 10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AnimatedContent(
                                        targetState = track,
                                        transitionSpec = {
                                            (fadeIn(tween(220)) + scaleIn(initialScale = 0.98f, animationSpec = tween(220)))
                                                .togetherWith(fadeOut(tween(150)))
                                        },
                                        contentKey = { it.id },
                                        label = "np_title_crossfade",
                                        modifier = Modifier.weight(1f)
                                    ) { animatedTrack ->
                                        Column {
                                            Text(
                                                text = animatedTrack.displayTitle,
                                                style = if (tightLayout) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = if (tightLayout) 1 else 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "${animatedTrack.displayArtist} • ${animatedTrack.displayAlbum}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (animatedTrack.isCueSplit) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.90f),
                                                        modifier = Modifier.testTag("now_playing_cue_badge")
                                                    ) {
                                                        Text(
                                                            text = "CUE",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            // Compact audio format & active DSP status badge
                                            val formatSummary = remember(animatedTrack.id, activeAudioInfo, replayGainMode, replayGainPreampDb, replayGainPreventClipping, crossfeedMode, eqEnabled) {
                                                val parts = mutableListOf<String>()
                                                val extFallback = animatedTrack.fileName.substringAfterLast('.', "").uppercase(Locale.US).takeIf { it.isNotBlank() }
                                                val fmtLabel = activeAudioInfo?.formatLabel?.takeIf { it.isNotBlank() && it != "Unknown" } ?: extFallback
                                                if (fmtLabel != null) parts += fmtLabel
                                                val srOrBr = activeAudioInfo?.let { info ->
                                                    when {
                                                        fmtLabel in setOf("FLAC", "WAV", "ALAC", "OGG", "OPUS") && info.sampleRateLabel.isNotBlank() && info.sampleRateLabel != "Unknown" -> info.sampleRateLabel
                                                        info.bitrateLabel.isNotBlank() && info.bitrateLabel != "Unknown" -> info.bitrateLabel
                                                        else -> null
                                                    }
                                                }
                                                if (srOrBr != null) parts += srOrBr
                                                if (replayGainMode != ReplayGainMode.OFF && (animatedTrack.replayGainTrackDb != null || animatedTrack.replayGainAlbumDb != null)) {
                                                    val g = ReplayGainScanner.resolveGainDb(animatedTrack, replayGainMode, replayGainPreampDb, replayGainPreventClipping)
                                                    parts += String.format(Locale.US, "RG %+.1fdB", g)
                                                }
                                                if (crossfeedMode != CrossfeedMode.OFF) parts += "BS2B"
                                                if (eqEnabled) parts += "EQ"
                                                parts.joinToString(" · ")
                                            }
                                            if (formatSummary.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Surface(
                                                    onClick = onOpenFileInfo,
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("now_playing_format_dsp_badge")
                                                ) {
                                                    Text(
                                                        text = formatSummary,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    TrackActionsCluster(
                                        track = track,
                                        menuExpanded = headerMenuExpanded,
                                        repeatOneTargetCount = repeatOneTargetCount,
                                        onMenuExpandedChange = { headerMenuExpanded = it },
                                        onToggleFavorite = onToggleFavorite,
                                        onOpenEditInfo = onOpenEditInfo,
                                        onJumpToAlbum = onJumpToAlbum,
                                        onJumpToArtist = onJumpToArtist,
                                        onJumpToFolder = onJumpToFolder,
                                        onOpenFileInfo = onOpenFileInfo,
                                        onRateTrack = onRateTrack,
                                        onSetRepeatOneCount = onSetRepeatOneCount,
                                        onOpenEqualizer = onOpenEqualizer
                                    )
                                }
                            }
                        }
                    } else {
                        SyncedLyricsPanel(
                            lyrics = lyrics,
                            activeLineIndex = activeLyricIndex,
                            lyricOffsetMs = lyricOffsetMs,
                            lyricFontSize = lyricFontSize,
                            onNudgeOffset = onNudgeLyricOffset,
                            onResetOffset = onResetLyricOffset,
                            onCycleFontSize = onCycleLyricFontSize,
                            onSeekLine = { ms -> if (ms >= 0L) onSeek(ms) },
                            onOpenEditor = onOpenEditLyrics,
                            onShareQuote = { lineText -> shareQuoteText = lineText }
                        )
                    }
                }
            }

                // Scrubber + A-B loop & bookmark markers
                if ((loopStartMs != null || bookmarks.isNotEmpty()) && durationMs > 0L) {
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val bookmarkColor = MaterialTheme.colorScheme.tertiary
                    val startFrac = loopStartMs?.let { (it.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) }
                    val endFrac = loopEndMs?.let { (it.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) }
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp)
                            .height(10.dp)
                    ) {
                        bookmarks.forEach { mark ->
                            val bx = (mark.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) * size.width
                            drawCircle(bookmarkColor, radius = 3.dp.toPx(), center = Offset(bx, size.height / 2f))
                        }
                        if (startFrac != null) {
                            val ax = startFrac * size.width
                            drawCircle(primaryColor, radius = 4.dp.toPx(), center = Offset(ax, size.height / 2f))
                            if (endFrac != null) {
                                val bx = endFrac * size.width
                                drawLine(
                                    color = primaryColor,
                                    start = Offset(ax, size.height / 2f),
                                    end = Offset(bx, size.height / 2f),
                                    strokeWidth = 2.5.dp.toPx()
                                )
                                drawCircle(primaryColor, radius = 4.dp.toPx(), center = Offset(bx, size.height / 2f))
                            }
                        }
                    }
                }

                // Floating scrubber preview tooltip + seek slider
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val hasSyncedLyrics = remember(lyrics) {
                        lyrics.isNotEmpty() && lyrics.first().timestampMs >= 0L
                    }
                    val previewLyric = remember(isScrubbing, displayedPosition, lyrics, hasSyncedLyrics, lyricOffsetMs) {
                        if (!isScrubbing || !hasSyncedLyrics) null
                        else {
                            val idx = LrcParser.activeLineIndex(lyrics, displayedPosition + lyricOffsetMs)
                            lyrics.getOrNull(idx)?.text
                        }
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        AnimatedVisibility(
                            visible = isScrubbing,
                            enter = fadeIn(tween(110)) + scaleIn(initialScale = 0.92f, animationSpec = tween(110)),
                            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.92f, animationSpec = tween(140)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 2.dp)
                        ) {
                            val alignBias = (sliderValue * 2f - 1f).coerceIn(-0.85f, 0.85f)
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = BiasAlignment(alignBias, 0f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.inverseSurface,
                                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                                    shadowElevation = 6.dp,
                                    modifier = Modifier.testTag("now_playing_scrub_preview")
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .widthIn(max = 220.dp)
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = LrcParser.formatDuration(displayedPosition),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (!previewLyric.isNullOrBlank()) {
                                            Text(
                                                text = previewLyric,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.82f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Slider(
                            value = sliderValue,
                            onValueChange = {
                                isScrubbing = true
                                scrubValue = it
                            },
                            onValueChangeFinished = {
                                onSeek((scrubValue * durationMs).toLong())
                                isScrubbing = false
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("now_playing_seek_slider")
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = LrcParser.formatDuration(displayedPosition),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (loopStartMs != null) {
                        val abLabel = if (loopEndMs != null) {
                            "A ${LrcParser.formatDuration(loopStartMs)} – B ${LrcParser.formatDuration(loopEndMs)}"
                        } else {
                            "A ${LrcParser.formatDuration(loopStartMs)} – Set B"
                        }
                        Text(
                            text = abLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onSeekBack10,
                                modifier = Modifier.testTag("np_replay10_button")
                            ) {
                                if (skipIntervalSeconds == 5 || skipIntervalSeconds == 10 || skipIntervalSeconds == 30) {
                                    Icon(
                                        imageVector = when (skipIntervalSeconds) {
                                            5 -> Icons.Default.Replay5
                                            30 -> Icons.Default.Replay30
                                            else -> Icons.Default.Replay10
                                        },
                                        contentDescription = "Back $skipIntervalSeconds seconds",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Text(
                                        text = "-${skipIntervalSeconds}s",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = onSeekForward10,
                                modifier = Modifier.testTag("np_forward10_button")
                            ) {
                                if (skipIntervalSeconds == 5 || skipIntervalSeconds == 10 || skipIntervalSeconds == 30) {
                                    Icon(
                                        imageVector = when (skipIntervalSeconds) {
                                            5 -> Icons.Default.Forward5
                                            30 -> Icons.Default.Forward30
                                            else -> Icons.Default.Forward10
                                        },
                                        contentDescription = "Forward $skipIntervalSeconds seconds",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Text(
                                        text = "+${skipIntervalSeconds}s",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    val remainingMs = (durationMs - displayedPosition).coerceAtLeast(0L)
                    Box(
                        contentAlignment = Alignment.CenterEnd,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showRemainingTime = !showRemainingTime }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("now_playing_duration_toggle")
                    ) {
                        Text(
                            text = if (showRemainingTime && durationMs > 0L) {
                                "-${LrcParser.formatDuration(remainingMs)}"
                            } else {
                                LrcParser.formatDuration(durationMs)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (showRemainingTime) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (loopStartMs != null && loopEndMs != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LoopNudgePill("A -1s") { onNudgeLoopStart(-1_000L) }
                        LoopNudgePill("A +1s") { onNudgeLoopStart(1_000L) }
                        Spacer(modifier = Modifier.width(4.dp))
                        LoopNudgePill("B -1s") { onNudgeLoopEnd(-1_000L) }
                        LoopNudgePill("B +1s") { onNudgeLoopEnd(1_000L) }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Clean 5-button transport row with wide rounded Play/Pause pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    IconButton(
                        onClick = onToggleShuffle,
                        modifier = Modifier.testTag("np_shuffle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shuffle,
                            contentDescription = if (shuffleEnabled) "Shuffle on" else "Shuffle off",
                            tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = onPrevious,
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("np_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipPrevious,
                            contentDescription = "Previous track",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    val playPillCorner by animateDpAsState(
                        targetValue = if (isPlaying) 18.dp else 28.dp,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "np_play_pill_corner"
                    )
                    Surface(
                        onClick = onTogglePlay,
                        shape = RoundedCornerShape(playPillCorner),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .width(88.dp)
                            .height(60.dp)
                            .testTag("np_play_pause_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Crossfade(
                                targetState = isPlaying,
                                animationSpec = tween(160),
                                label = "np_play_pause_icon"
                            ) { playing ->
                                Icon(
                                    imageVector = if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (playing) "Pause" else "Play",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onNext,
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("np_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = "Next track",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Box(contentAlignment = Alignment.TopEnd) {
                        IconButton(
                            onClick = onCycleRepeat,
                            modifier = Modifier.testTag("np_repeat_button")
                        ) {
                            Icon(
                                imageVector = if (repeatMode == RepeatModeOption.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                                contentDescription = "Repeat: ${repeatMode.label}",
                                tint = if (repeatMode != RepeatModeOption.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        if (repeatMode == RepeatModeOption.ONE && repeatOneTargetCount > 0) {
                            Text(
                                text = "${repeatOneTargetCount}×",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 6.dp, end = 4.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Sleek borderless quick action row with only Up Next highlighted
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    quickActions.take(4).forEach { action ->
                        when (action) {
                            PlayerQuickAction.BOOKMARKS -> MinimalActionIconButton(
                                icon = if (bookmarks.isNotEmpty()) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = if (bookmarks.isNotEmpty()) "Bookmarks (${bookmarks.size})" else "Bookmarks",
                                active = bookmarks.isNotEmpty(),
                                badgeText = if (bookmarks.isNotEmpty()) bookmarks.size.toString() else null,
                                onClick = onOpenBookmarks,
                                modifier = Modifier.testTag("np_bookmarks_button")
                            )
                            PlayerQuickAction.AB_LOOP -> MinimalActionIconButton(
                                icon = Icons.Default.Repeat,
                                contentDescription = when {
                                    loopStartMs == null -> "A-B loop"
                                    loopEndMs == null -> "Set loop B"
                                    else -> "A-B loop active"
                                },
                                active = loopStartMs != null,
                                badgeText = when {
                                    loopStartMs == null -> "A-B"
                                    loopEndMs == null -> "B?"
                                    else -> "A-B"
                                },
                                onClick = onCycleAbLoop,
                                modifier = Modifier.testTag("np_ab_loop_button")
                            )
                            PlayerQuickAction.UP_NEXT -> HighlightedUpNextPill(
                                onClick = { showUpNextSheet = true },
                                modifier = Modifier.testTag("np_up_next_button")
                            )
                            PlayerQuickAction.SPEED -> MinimalActionIconButton(
                                icon = Icons.Default.GraphicEq,
                                contentDescription = "Playback speed ${playbackSpeed}x",
                                active = playbackSpeed != 1.0f,
                                badgeText = "${playbackSpeed}×",
                                onClick = onCycleSpeed,
                                modifier = Modifier.testTag("np_speed_button")
                            )
                            PlayerQuickAction.FAVORITE -> MinimalActionIconButton(
                                icon = if (track.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = if (track.isFavorite) "Remove favorite" else "Add to favorites",
                                active = track.isFavorite,
                                onClick = onToggleFavorite,
                                modifier = Modifier.testTag("np_quick_fav_button")
                            )
                            PlayerQuickAction.SHARE_LYRICS -> MinimalActionIconButton(
                                icon = Icons.Default.Share,
                                contentDescription = "Share lyric quote",
                                active = false,
                                onClick = {
                                    val quote = lyrics.getOrNull(activeLyricIndex)?.text
                                        ?: lyrics.firstOrNull()?.text
                                        ?: track.displayTitle
                                    shareQuoteText = quote
                                },
                                modifier = Modifier.testTag("np_quick_share_button")
                            )
                        }
                    }
                }
        }
    }

    if (showUpNextSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showUpNextSheet = false },
            sheetState = sheetState,
            containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier.testTag("up_next_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Up Next",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$queueName • ${queueTracks.size} track(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { showUpNextSheet = false }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close queue sheet",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                if (queueTracks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Queue is empty",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val upNextListState = rememberLazyListState()
                    val upNextScope = androidx.compose.runtime.rememberCoroutineScope()
                    AutoScrollToActiveEffect(
                        listState = upNextListState,
                        scopeKey = "$showUpNextSheet|$queueName",
                        activeIndex = currentQueueIndex,
                        itemCount = queueTracks.size,
                        enabled = showUpNextSheet,
                        previousContextCount = 2
                    )
                    val upNextDirection = rememberActiveTrackDirection(
                        listState = upNextListState,
                        activeIndex = currentQueueIndex,
                        itemCount = queueTracks.size
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                    ) {
                        LazyColumn(
                            state = upNextListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 64.dp)
                        ) {
                            itemsIndexed(queueTracks, key = { idx, t -> "${t.id}_$idx" }) { idx, qTrack ->
                            val isCurrent = idx == currentQueueIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 2.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f)
                                        else Color.Transparent
                                    )
                                    .clickable {
                                        onJumpToQueueIndex(idx)
                                        showUpNextSheet = false
                                    }
                                    .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                                    .testTag("up_next_row_$idx"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ArtworkImage(
                                    artworkUri = qTrack.artworkUri,
                                    initials = qTrack.initials,
                                    contentDescription = "${qTrack.displayTitle} artwork",
                                    size = 42.dp,
                                    cornerRadius = 8.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (isCurrent) {
                                            Icon(
                                                imageVector = Icons.Default.GraphicEq,
                                                contentDescription = "Now playing",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        Text(
                                            text = qTrack.displayTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = qTrack.displayArtist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveQueueTrack(idx) },
                                    modifier = Modifier.testTag("up_next_remove_$idx")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove from queue",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        }
                        JumpToPlayingPill(
                            visible = queueTracks.size > 5,
                            activeIndex = currentQueueIndex,
                            direction = upNextDirection,
                            onClick = {
                                upNextScope.launch {
                                    val target = (currentQueueIndex - 2).coerceIn(0, queueTracks.lastIndex)
                                    upNextListState.animateScrollToItem(target)
                                }
                            },
                            testTag = "up_next_jump_to_playing_pill",
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 16.dp, bottom = 10.dp)
                        )
                    }
                }
            }
        }
    }

    shareQuoteText?.let { quote ->
        ShareLyricQuoteDialog(
            initialQuote = quote,
            trackTitle = track.displayTitle,
            artist = track.displayArtist,
            accentColor = accentTint,
            onShare = { finalQuote ->
                scope.launch {
                    LyricQuoteSharer.shareLyricQuote(
                        context = context,
                        quote = finalQuote,
                        trackTitle = track.displayTitle,
                        artist = track.displayArtist,
                        accentColor = accentTint,
                        backgroundColor = shareBg,
                        textColor = shareInk
                    )
                }
            },
            onDismiss = { shareQuoteText = null }
        )
    }
}

@Composable
fun NowPlayingEmptyState(
    onGoToSongs: () -> Unit,
    onLoadDemoTracks: () -> Unit
) {
    val glass = LocalGlassStyle.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (glass.enabled) {
                    Modifier
                } else {
                    Modifier.background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                                0.42f to MaterialTheme.colorScheme.surface,
                                1.0f to MaterialTheme.colorScheme.background
                            )
                        )
                    )
                }
            )
            .padding(horizontal = 32.dp)
            .testTag("now_playing_empty_state"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 380.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .glassPanel(
                        shape = CircleShape,
                        strong = true,
                        fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_beatz_foreground),
                    contentDescription = "Beatz logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(106.dp)
                        .clip(CircleShape)
                        .graphicsLayer {
                            scaleX = 1.08f
                            scaleY = 1.08f
                        }
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Nothing Playing Yet",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Pick a song from your library or load demo tracks to start listening here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onGoToSongs,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("np_empty_browse_songs_button")
            ) {
                Icon(
                    imageVector = Icons.Default.LibraryMusic,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Browse Songs")
            }
            OutlinedButton(
                onClick = onLoadDemoTracks,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("np_empty_demo_tracks_button")
            ) {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Load Demo Tracks")
            }
        }
    }
}

@Composable
private fun SwipeableAlbumArtwork(
    track: TrackEntity,
    artworkSize: Dp = 232.dp,
    vinylStyle: Boolean = false,
    isPlaying: Boolean = false,
    skipIntervalSeconds: Int = 10,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit,
    onSwipeUpQueue: () -> Unit = {},
    onDoubleTapSeekBack: () -> Unit = {},
    onDoubleTapSeekForward: () -> Unit = {}
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val offsetY = remember { Animatable(0f) }
    val thresholdPx = with(density) { 72.dp.toPx() }
    val exitShiftPx = with(density) { 260.dp.toPx() }
    var discAngle by remember { mutableFloatStateOf(0f) }

    // Smooth Apple Music-style lift when playback is active vs resting when paused.
    val playLiftScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.92f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "np_artwork_lift_scale"
    )
    val playLiftElevation by animateDpAsState(
        targetValue = if (isPlaying) 18.dp else 4.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "np_artwork_lift_elevation"
    )

    // Double-tap left/right seek feedback state (-1 = back, 1 = forward, 0 = hidden).
    var doubleTapSide by remember { mutableIntStateOf(0) }
    var lastDoubleTapSide by remember { mutableIntStateOf(1) }
    var doubleTapSeq by remember { mutableIntStateOf(0) }
    LaunchedEffect(doubleTapSeq) {
        if (doubleTapSeq == 0) return@LaunchedEffect
        delay(560L)
        doubleTapSide = 0
    }

    LaunchedEffect(vinylStyle, isPlaying) {
        if (!vinylStyle || !isPlaying) return@LaunchedEffect
        var lastTime = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            val dt = ((now - lastTime).coerceIn(0L, 64L)) / 1000f
            lastTime = now
            // ~12 RPM smooth studio spin
            discAngle = (discAngle + dt * 42f) % 360f
        }
    }

    val dragProgress = (abs(offsetY.value) / (exitShiftPx * 1.1f)).coerceIn(0f, 1f)
    val swipeScale = (1f - dragProgress * 0.08f).coerceIn(0.92f, 1f)
    val swipeAlpha = (1f - dragProgress * 0.65f).coerceIn(0.35f, 1f)
    val combinedScale = swipeScale * playLiftScale

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .pointerInput(track.id) {
                var crossed = false
                detectVerticalDragGestures(
                    onDragStart = { crossed = false },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        val next = (offsetY.value + dragAmount).coerceIn(-160.dp.toPx(), 160.dp.toPx())
                        scope.launch { offsetY.snapTo(next) }
                        val nowCrossed = abs(next) >= thresholdPx
                        if (nowCrossed && !crossed) {
                            crossed = true
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        } else if (!nowCrossed && crossed) {
                            crossed = false
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            offsetY.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                        }
                    },
                    onDragEnd = {
                        val finalY = offsetY.value
                        if (finalY <= -thresholdPx) {
                            // Swipe UP -> Next track
                            scope.launch {
                                offsetY.animateTo(-exitShiftPx, tween(110))
                                onSwipeNext()
                                offsetY.snapTo(exitShiftPx * 0.25f)
                                offsetY.animateTo(0f, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMedium))
                            }
                        } else if (finalY >= thresholdPx) {
                            // Swipe DOWN -> Previous track
                            scope.launch {
                                offsetY.animateTo(exitShiftPx, tween(110))
                                onSwipePrevious()
                                offsetY.snapTo(-exitShiftPx * 0.25f)
                                offsetY.animateTo(0f, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMedium))
                            }
                        } else {
                            scope.launch {
                                offsetY.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                            }
                        }
                    }
                )
            }
            .pointerInput(track.id, skipIntervalSeconds) {
                detectTapGestures(
                    onDoubleTap = { offset ->
                        val side = if (offset.x < size.width / 2f) {
                            onDoubleTapSeekBack()
                            -1
                        } else {
                            onDoubleTapSeekForward()
                            1
                        }
                        lastDoubleTapSide = side
                        doubleTapSide = side
                        doubleTapSeq++
                    }
                )
            }
            .testTag("np_swipeable_artwork")
    ) {
        if (vinylStyle) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(artworkSize)
                    .graphicsLayer {
                        translationY = offsetY.value
                        scaleX = combinedScale
                        scaleY = combinedScale
                        rotationZ = discAngle
                        alpha = swipeAlpha
                    }
                    .shadow(
                        elevation = playLiftElevation,
                        shape = CircleShape,
                        clip = false
                    )
                    .testTag("np_vinyl_disc")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    // Outer dark vinyl disc
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF1F2226), Color(0xFF111316), Color(0xFF0A0B0D)),
                            center = center,
                            radius = r
                        ),
                        radius = r,
                        center = center
                    )
                    // Diagonal specular sheen
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.09f),
                                Color.Transparent,
                                Color.Transparent,
                                Color.White.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            center = center
                        ),
                        radius = r * 0.96f,
                        center = center
                    )
                    // Subtle concentric grooves
                    var grooveR = r * 0.56f
                    while (grooveR < r * 0.95f) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.06f),
                            radius = grooveR,
                            center = center,
                            style = Stroke(width = 1.dp.toPx())
                        )
                        grooveR += 6.dp.toPx()
                    }
                    // Outer rim
                    drawCircle(
                        color = Color.White.copy(alpha = 0.14f),
                        radius = r - 1.dp.toPx(),
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
                // Crossfade center circular album label on track change
                Crossfade(
                    targetState = track,
                    animationSpec = tween(220),
                    label = "np_vinyl_artwork_crossfade"
                ) { displayTrack ->
                    ArtworkImage(
                        artworkUri = displayTrack.artworkUri,
                        initials = displayTrack.initials,
                        contentDescription = "${displayTrack.displayTitle} vinyl cover art",
                        size = artworkSize * 0.52f,
                        cornerRadius = artworkSize * 0.26f,
                        modifier = Modifier.border(
                            width = 2.dp,
                            color = Color(0xFF2B2F36),
                            shape = CircleShape
                        )
                    )
                }
                // Tiny center spindle hole
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.background)
                        .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(artworkSize)
                    .graphicsLayer {
                        translationY = offsetY.value
                        scaleX = combinedScale
                        scaleY = combinedScale
                        alpha = swipeAlpha
                    }
                    .shadow(
                        elevation = playLiftElevation,
                        shape = RoundedCornerShape(18.dp),
                        clip = false
                    )
            ) {
                Crossfade(
                    targetState = track,
                    animationSpec = tween(220),
                    label = "np_artwork_crossfade"
                ) { displayTrack ->
                    ArtworkImage(
                        artworkUri = displayTrack.artworkUri,
                        initials = displayTrack.initials,
                        contentDescription = "${displayTrack.displayTitle} large cover art (swipe up for next, swipe down for previous, double-tap left or right to seek)",
                        size = artworkSize,
                        cornerRadius = 18.dp
                    )
                }
            }
        }

        // Translucent fading pill overlay confirming double-tap seek direction and amount.
        AnimatedVisibility(
            visible = doubleTapSide != 0,
            enter = fadeIn(tween(110)) + scaleIn(tween(110), initialScale = 0.88f),
            exit = fadeOut(tween(220)) + scaleOut(tween(220), targetScale = 0.94f),
            modifier = Modifier
                .align(if (lastDoubleTapSide < 0) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(horizontal = 18.dp)
        ) {
            val label = if (lastDoubleTapSide < 0) {
                "« -${skipIntervalSeconds}s"
            } else {
                "+${skipIntervalSeconds}s »"
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.72f),
                contentColor = Color.White,
                modifier = Modifier.testTag("np_double_tap_seek_hint")
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun LiveWaveformVisualizer(
    isPlaying: Boolean,
    playbackSpeed: Float,
    gradient: VisualizerGradient,
    modifier: Modifier = Modifier
) {
    val barCount = LiveAudioSpectrum.BAND_COUNT
    val targetBars = remember { FloatArray(barCount) }
    val displayBars = remember { FloatArray(barCount) }
    val peakBars = remember { FloatArray(barCount) }
    val peakHoldTimers = remember { FloatArray(barCount) }
    var frameTick by remember { mutableIntStateOf(0) }
    var fallbackPhase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, playbackSpeed) {
        var lastTime = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            val dt = ((now - lastTime).coerceIn(0L, 64L)) / 1000f
            lastTime = now

            if (isPlaying) {
                val hasLivePcm = LiveAudioSpectrum.readLatest(targetBars, maxAgeMs = 600L)
                if (hasLivePcm) {
                    val attack = (dt * 24f).coerceIn(0.25f, 0.90f)
                    val release = (dt * 9.5f).coerceIn(0.10f, 0.45f)
                    for (i in 0 until barCount) {
                        val t = targetBars[i]
                        val cur = displayBars[i]
                        displayBars[i] = cur + (t - cur) * if (t > cur) attack else release
                    }
                } else {
                    // Subtle breathing fallback only if OEM audio offload bypasses AudioProcessor
                    fallbackPhase += dt * 3.2f * playbackSpeed
                    for (i in 0 until barCount) {
                        val norm = i.toFloat() / (barCount - 1).coerceAtLeast(1)
                        val env = sin(norm * PI).toFloat().coerceAtLeast(0.20f)
                        val wave = (0.18f + 0.40f * abs(sin(fallbackPhase + i * 0.46f).toFloat())) * env
                        val cur = displayBars[i]
                        displayBars[i] = cur + (wave - cur) * 0.22f
                    }
                }
                for (i in 0 until barCount) {
                    val level = displayBars[i]
                    if (level >= peakBars[i]) {
                        peakBars[i] = level
                        peakHoldTimers[i] = 0.18f
                    } else if (peakHoldTimers[i] > 0f) {
                        peakHoldTimers[i] = (peakHoldTimers[i] - dt).coerceAtLeast(0f)
                    } else {
                        val gap = (peakBars[i] - level).coerceAtLeast(0f)
                        val dropSpeed = 0.38f + gap * 1.15f
                        peakBars[i] = (peakBars[i] - dt * dropSpeed).coerceAtLeast(level)
                    }
                }
                frameTick++
            } else {
                var stillMoving = false
                val decay = (1f - dt * 7.5f).coerceIn(0.75f, 0.94f)
                for (i in 0 until barCount) {
                    val next = displayBars[i] * decay
                    if (next > 0.01f) {
                        displayBars[i] = next
                        stillMoving = true
                    } else {
                        displayBars[i] = 0f
                    }

                    if (peakHoldTimers[i] > 0f) {
                        peakHoldTimers[i] = (peakHoldTimers[i] - dt).coerceAtLeast(0f)
                        if (peakBars[i] > 0.01f) stillMoving = true
                    } else if (peakBars[i] > 0.01f) {
                        val gap = (peakBars[i] - displayBars[i]).coerceAtLeast(0f)
                        val dropSpeed = 0.42f + gap * 1.10f
                        val nextPeak = (peakBars[i] - dt * dropSpeed).coerceAtLeast(displayBars[i])
                        peakBars[i] = if (nextPeak > 0.01f) nextPeak else 0f
                        if (peakBars[i] > 0.01f) stillMoving = true
                    } else {
                        peakBars[i] = 0f
                    }
                }
                frameTick++
                if (!stillMoving) break
            }
        }
    }

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.tertiary
    val muted = MaterialTheme.colorScheme.outlineVariant

    Canvas(modifier = modifier) {
        // Read frameTick so Compose invalidates the draw layer cleanly every frame
        @Suppress("UNUSED_EXPRESSION")
        frameTick

        val gap = 3.5.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2.dp.toPx())
        val minBarHeight = 3.5.dp.toPx()
        val capHeight = 2.5.dp.toPx()
        val capGap = 2.dp.toPx()
        val bottomY = size.height
        val barBrush = Brush.verticalGradient(
            colors = listOf(gradient.top, gradient.mid, gradient.bottom),
            startY = 0f,
            endY = size.height
        )

        for (i in 0 until barCount) {
            val energy = displayBars[i].coerceIn(0f, 1f)
            val restShape = 0.09f + 0.06f * abs(sin(i * 0.55f).toFloat())
            val effective = if (isPlaying || energy > 0.01f) {
                energy.coerceAtLeast(restShape)
            } else {
                restShape
            }

            val barHeight = (effective * size.height).coerceAtLeast(minBarHeight)
            val barTop = bottomY - barHeight
            val x = i * (barWidth + gap)

            if (isPlaying || energy > 0.04f) {
                val barAlpha = if (energy > 0.04f) {
                    (0.58f + 0.42f * energy).coerceIn(0.58f, 1f)
                } else {
                    0.42f
                }
                drawRoundRect(
                    brush = barBrush,
                    alpha = barAlpha,
                    topLeft = Offset(x, barTop),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            } else {
                drawRoundRect(
                    color = gradient.mutedRest,
                    topLeft = Offset(x, barTop),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }

            val peak = peakBars[i].coerceIn(0f, 1f)
            if (peak > 0.04f) {
                val peakHeight = (peak.coerceAtLeast(restShape) * size.height).coerceAtLeast(minBarHeight)
                val capTop = (bottomY - peakHeight - capGap - capHeight).coerceIn(0f, (barTop - capGap - capHeight).coerceAtLeast(0f))
                val capAlpha = if (isPlaying) {
                    (0.50f + 0.50f * peak).coerceIn(0.50f, 1f)
                } else {
                    (peak * 0.9f).coerceIn(0f, 0.9f)
                }
                drawRoundRect(
                    color = gradient.peakCap.copy(alpha = capAlpha),
                    topLeft = Offset(x, capTop),
                    size = Size(barWidth, capHeight),
                    cornerRadius = CornerRadius(capHeight / 2f, capHeight / 2f)
                )
            }
        }
    }
}

@Composable
private fun SyncedLyricsPanel(
    lyrics: List<LyricLine>,
    activeLineIndex: Int,
    lyricOffsetMs: Long,
    lyricFontSize: String,
    onNudgeOffset: (Long) -> Unit,
    onResetOffset: () -> Unit,
    onCycleFontSize: () -> Unit,
    onSeekLine: (Long) -> Unit,
    onOpenEditor: () -> Unit,
    onShareQuote: (String) -> Unit
) {
    val listState = rememberLazyListState()

    val baseFontSp = when (lyricFontSize) {
        "S" -> 13.sp
        "L" -> 19.sp
        else -> 15.sp
    }
    val activeFontSp = when (lyricFontSize) {
        "S" -> 15.sp
        "L" -> 22.sp
        else -> 18.sp
    }

    LaunchedEffect(activeLineIndex) {
        if (activeLineIndex >= 0 && activeLineIndex < lyrics.size) {
            listState.animateScrollToItem((activeLineIndex - 2).coerceAtLeast(0))
        }
    }

    if (lyrics.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Lyrics,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "No synced lyrics yet",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Place a matching .lrc file in the song's folder or paste lyrics manually.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onOpenEditor,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("lyrics_empty_add_button")
            ) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Add / Edit Lyrics")
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sync offset nudge bar + font size toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        onClick = { onNudgeOffset(-500L) },
                        shape = RoundedCornerShape(8.dp),
                        color = glassContainerColor(MaterialTheme.colorScheme.surfaceContainerHigh, strong = true),
                        modifier = Modifier
                            .height(48.dp)
                            .glassBorderOnly(RoundedCornerShape(8.dp))
                            .testTag("lyrics_offset_minus_button")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("-0.5s", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Surface(
                        onClick = onResetOffset,
                        shape = RoundedCornerShape(8.dp),
                        color = if (lyricOffsetMs != 0L) MaterialTheme.colorScheme.primaryContainer else glassContainerColor(MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier
                            .height(48.dp)
                            .glassBorderOnly(RoundedCornerShape(8.dp))
                            .testTag("lyrics_offset_reset_button")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val sec = lyricOffsetMs / 1000.0
                            Text(
                                text = String.format(Locale.US, "Sync %+.1fs", sec),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (lyricOffsetMs != 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        onClick = { onNudgeOffset(500L) },
                        shape = RoundedCornerShape(8.dp),
                        color = glassContainerColor(MaterialTheme.colorScheme.surfaceContainerHigh, strong = true),
                        modifier = Modifier
                            .height(48.dp)
                            .glassBorderOnly(RoundedCornerShape(8.dp))
                            .testTag("lyrics_offset_plus_button")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+0.5s", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                Surface(
                    onClick = onCycleFontSize,
                    shape = RoundedCornerShape(8.dp),
                    color = glassContainerColor(MaterialTheme.colorScheme.surfaceContainerHigh, strong = true),
                    modifier = Modifier
                        .height(48.dp)
                        .glassBorderOnly(RoundedCornerShape(8.dp))
                        .testTag("lyrics_font_size_button")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Aa • $lyricFontSize",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(lyrics) { index, line ->
                    val isActive = index == activeLineIndex
                    val hasTimestamp = line.timestampMs >= 0L
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                else Color.Transparent
                            )
                            .clickable(enabled = hasTimestamp) { onSeekLine(line.timestampMs) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (hasTimestamp) {
                            Text(
                                text = LrcParser.formatDuration(line.timestampMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.width(40.dp)
                            )
                        }
                        Text(
                            text = line.text,
                            fontSize = if (isActive) activeFontSp else baseFontSp,
                            lineHeight = if (isActive) activeFontSp * 1.32f else baseFontSp * 1.32f,
                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onOpenEditor,
                    modifier = Modifier.testTag("lyrics_edit_button")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Edit .lrc")
                }
                OutlinedButton(
                    onClick = {
                        val candidate = lyrics.getOrNull(activeLineIndex)?.text?.takeIf { it.isNotBlank() }
                            ?: lyrics.firstOrNull { it.text.isNotBlank() }?.text
                            ?: ""
                        onShareQuote(candidate)
                    },
                    modifier = Modifier.testTag("lyrics_share_quote_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share Quote")
                }
            }
        }
    }
}

@Composable
private fun SegmentTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MinimalActionIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeText: String? = null
) {
    val tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    IconButton(
        onClick = onClick,
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (badgeText != null) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = tint,
                    maxLines = 1
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(21.dp)
                )
            }
            if (active) {
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

@Composable
private fun HighlightedUpNextPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
        modifier = modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                contentDescription = "Up Next",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Up Next",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LoopNudgePill(
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun TrackActionsCluster(
    track: TrackEntity,
    menuExpanded: Boolean,
    repeatOneTargetCount: Int,
    onMenuExpandedChange: (Boolean) -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenEditInfo: () -> Unit,
    onJumpToAlbum: (String) -> Unit,
    onJumpToArtist: (String) -> Unit,
    onJumpToFolder: (String) -> Unit,
    onOpenFileInfo: () -> Unit,
    onRateTrack: (Int) -> Unit,
    onSetRepeatOneCount: (Int) -> Unit,
    onOpenEqualizer: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.testTag("now_playing_favorite_button")
        ) {
            Icon(
                imageVector = if (track.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = if (track.isFavorite) "Remove favorite" else "Add to favorites",
                tint = if (track.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
        Box {
            IconButton(
                onClick = { onMenuExpandedChange(true) },
                modifier = Modifier.testTag("now_playing_more_button")
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "More track actions",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { onMenuExpandedChange(false) },
                containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainerHigh),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = "TRACK",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, top = 6.dp, bottom = 2.dp)
                )
                DropdownMenuItem(
                    text = { Text("Edit Track Info") },
                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                    onClick = {
                        onMenuExpandedChange(false)
                        onOpenEditInfo()
                    },
                    modifier = Modifier.testTag("now_playing_edit_info_button")
                )
                DropdownMenuItem(
                    text = { Text("File Info") },
                    leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                    onClick = {
                        onMenuExpandedChange(false)
                        onOpenFileInfo()
                    }
                )
                HorizontalDivider(color = glassDividerColor())
                Text(
                    text = "GO TO",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 2.dp)
                )
                DropdownMenuItem(
                    text = { Text("Album") },
                    leadingIcon = { Icon(Icons.Default.Album, contentDescription = null) },
                    onClick = {
                        onMenuExpandedChange(false)
                        onJumpToAlbum(track.displayAlbum)
                    }
                )
                DropdownMenuItem(
                    text = { Text("Artist") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    onClick = {
                        onMenuExpandedChange(false)
                        onJumpToArtist(track.displayArtist)
                    }
                )
                DropdownMenuItem(
                    text = { Text("Folder") },
                    leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null) },
                    onClick = {
                        onMenuExpandedChange(false)
                        onJumpToFolder(track.folderPath)
                    }
                )
                HorizontalDivider(color = glassDividerColor())
                Text(
                    text = if (track.rating > 0) "RATE (${track.rating}★)" else "RATE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 2.dp)
                )
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    (1..5).forEach { star ->
                        IconButton(
                            onClick = {
                                val next = if (track.rating == star) 0 else star
                                onRateTrack(next)
                                onMenuExpandedChange(false)
                            },
                            modifier = Modifier.testTag("now_playing_rate_star_$star")
                        ) {
                            Text(
                                text = if (star <= track.rating) "★" else "☆",
                                style = MaterialTheme.typography.titleLarge,
                                color = if (star <= track.rating) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
                HorizontalDivider(color = glassDividerColor())
                Text(
                    text = "REPEAT ONE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 2.dp)
                )
                listOf(0 to "Continuous", 2 to "2×", 3 to "3×", 5 to "5×").forEach { (count, label) ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (repeatOneTargetCount == count) "✓ $label" else label,
                                color = if (repeatOneTargetCount == count) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        },
                        onClick = {
                            onMenuExpandedChange(false)
                            onSetRepeatOneCount(count)
                        }
                    )
                }
                HorizontalDivider(color = glassDividerColor())
                Text(
                    text = "AUDIO",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 2.dp)
                )
                DropdownMenuItem(
                    text = { Text("Equalizer & DSP") },
                    leadingIcon = { Icon(Icons.Default.GraphicEq, contentDescription = null) },
                    onClick = {
                        onMenuExpandedChange(false)
                        onOpenEqualizer()
                    }
                )
            }
        }
    }
}


