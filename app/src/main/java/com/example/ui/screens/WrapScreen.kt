package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.analytics.WrapAnalytics
import com.example.data.analytics.WrapPeriodType
import com.example.data.local.PlayHistoryEntity
import com.example.data.local.TrackEntity
import com.example.ui.components.ArtworkImage
import com.example.ui.theme.GlassAmbientBackdrop
import com.example.ui.theme.glassBarColor
import com.example.ui.theme.glassDividerColor
import com.example.ui.theme.glassPanel
import com.example.ui.theme.rememberArtworkAccentColor
import com.example.ui.util.WrapCardSharer
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WrapScreen(
    tracks: List<TrackEntity>,
    playHistory: List<PlayHistoryEntity>,
    onPlayTracksNow: (List<TrackEntity>, Int) -> Unit,
    onBrowseSongs: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val nowRef = remember { WrapAnalytics.currentPeriod() }

    var periodType by remember { mutableStateOf(WrapPeriodType.MONTHLY) }
    var selectedYear by remember { mutableIntStateOf(nowRef.year) }
    var selectedMonth by remember { mutableIntStateOf(nowRef.month) }
    var showShareDialog by remember { mutableStateOf(false) }

    val summary = remember(tracks, playHistory, periodType, selectedYear, selectedMonth) {
        WrapAnalytics.computeWrapSummary(
            tracks = tracks,
            allHistory = playHistory,
            periodType = periodType,
            year = selectedYear,
            month = selectedMonth
        )
    }

    val latestActiveForType = remember(playHistory, periodType) {
        WrapAnalytics.latestActivePeriod(playHistory, periodType)
    }

    val canNext = WrapAnalytics.canStepNext(periodType, selectedYear, selectedMonth)
    val accentTint = rememberArtworkAccentColor(
        artworkUri = summary.topTracks.firstOrNull()?.track?.artworkUri,
        fallback = MaterialTheme.colorScheme.primary
    )
    val shareBg = MaterialTheme.colorScheme.background
    val shareInk = MaterialTheme.colorScheme.onSurface

    val pagerState = rememberPagerState(pageCount = { 5 })
    LaunchedEffect(periodType, selectedYear, selectedMonth) {
        if (pagerState.currentPage != 0) {
            pagerState.scrollToPage(0)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            GlassAmbientBackdrop()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Header
                Surface(color = glassBarColor(MaterialTheme.colorScheme.surface)) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.testTag("wrap_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Close Wrap",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Your Wrap",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = { showShareDialog = true },
                                enabled = summary.totalPlays > 0,
                                modifier = Modifier.testTag("wrap_share_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Share Wrap card",
                                    tint = if (summary.totalPlays > 0) accentTint else MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                        HorizontalDivider(color = glassDividerColor())
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 680.dp)
                            .align(Alignment.TopCenter),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Period type switcher + stepper
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .glassPanel(
                                            shape = RoundedCornerShape(12.dp),
                                            strong = true,
                                            fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
                                        )
                                        .padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    WrapPeriodType.entries.forEach { type ->
                                        val selected = periodType == type
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                                .clickable {
                                                    periodType = type
                                                    selectedYear = nowRef.year
                                                    selectedMonth = nowRef.month
                                                }
                                                .padding(vertical = 10.dp)
                                                .testTag("wrap_mode_${type.name.lowercase()}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = type.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .glassPanel(
                                            shape = RoundedCornerShape(12.dp),
                                            fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                                            fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
                                        )
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            val prev = WrapAnalytics.stepPeriod(periodType, selectedYear, selectedMonth, -1)
                                            selectedYear = prev.year
                                            selectedMonth = prev.month
                                        },
                                        modifier = Modifier.testTag("wrap_prev_period_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                            contentDescription = "Previous period",
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = summary.periodTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    IconButton(
                                        onClick = {
                                            val next = WrapAnalytics.stepPeriod(periodType, selectedYear, selectedMonth, 1)
                                            selectedYear = next.year
                                            selectedMonth = next.month
                                        },
                                        enabled = canNext,
                                        modifier = Modifier.testTag("wrap_next_period_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = "Next period",
                                            tint = if (canNext) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                        )
                                    }
                                }
                            }
                        }

                        if (summary.totalPlays == 0) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .glassPanel(
                                            shape = RoundedCornerShape(18.dp),
                                            fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                                            fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
                                        )
                                        .padding(horizontal = 24.dp, vertical = 32.dp)
                                        .testTag("wrap_empty_state"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = accentTint,
                                            modifier = Modifier.size(44.dp)
                                        )
                                        Text(
                                            text = "No Plays in ${summary.periodTitle}",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = "Every song you play is logged locally on this device to build your Monthly and Yearly Wrap.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        if (latestActiveForType != null &&
                                            (latestActiveForType.year != selectedYear ||
                                                (periodType == WrapPeriodType.MONTHLY && latestActiveForType.month != selectedMonth))
                                        ) {
                                            Button(
                                                onClick = {
                                                    selectedYear = latestActiveForType.year
                                                    selectedMonth = latestActiveForType.month
                                                },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                                )
                                            ) {
                                                Text(
                                                    "Jump to ${
                                                        WrapAnalytics.formatPeriodTitle(
                                                            periodType,
                                                            latestActiveForType.year,
                                                            latestActiveForType.month
                                                        )
                                                    }"
                                                )
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                onDismiss()
                                                onBrowseSongs()
                                            }
                                        ) {
                                            Icon(Icons.Default.LibraryMusic, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Browse Songs")
                                        }
                                    }
                                }
                            }
                        } else {
                            // Swipeable Story Highlights Carousel
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HorizontalPager(
                                        state = pagerState,
                                        pageSpacing = 12.dp,
                                        contentPadding = PaddingValues(horizontal = 4.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("wrap_story_pager")
                                    ) { page ->
                                        val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                                        val scale = (1f - abs(pageOffset) * 0.05f).coerceIn(0.92f, 1f)
                                        val alpha = (1f - abs(pageOffset) * 0.25f).coerceIn(0.7f, 1f)
                                        WrapStorySlideCard(
                                            slideIndex = page,
                                            summary = summary,
                                            accentColor = accentTint,
                                            onPlayTrack = { t -> onPlayTracksNow(listOf(t), 0) },
                                            modifier = Modifier.graphicsLayer {
                                                scaleX = scale
                                                scaleY = scale
                                                this.alpha = alpha
                                            }
                                        )
                                    }

                                    // Page indicator dots
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        repeat(5) { idx ->
                                            val active = pagerState.currentPage == idx
                                            Box(
                                                modifier = Modifier
                                                    .padding(horizontal = 3.dp)
                                                    .height(6.dp)
                                                    .width(if (active) 20.dp else 6.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (active) accentTint
                                                        else MaterialTheme.colorScheme.outlineVariant
                                                    )
                                            )
                                        }
                                    }
                                }
                            }

                            // KPI Summary Trio
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    WrapKpiCard(
                                        icon = Icons.Default.Schedule,
                                        label = "Minutes",
                                        value = summary.totalMinutes.toString(),
                                        accentColor = accentTint,
                                        modifier = Modifier.weight(1f)
                                    )
                                    WrapKpiCard(
                                        icon = Icons.Default.PlayArrow,
                                        label = "Plays",
                                        value = summary.totalPlays.toString(),
                                        accentColor = accentTint,
                                        modifier = Modifier.weight(1f)
                                    )
                                    WrapKpiCard(
                                        icon = Icons.Default.LocalFireDepartment,
                                        label = "Best Streak",
                                        value = "${summary.longestStreakDays}d",
                                        accentColor = accentTint,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            // Rhythm Bar Chart
                            item {
                                RhythmBarChartCard(
                                    title = if (periodType == WrapPeriodType.YEARLY) "Monthly Activity" else "Daily Activity",
                                    unitLabel = summary.rhythmUnitLabel,
                                    bars = summary.rhythmBars,
                                    accentColor = accentTint
                                )
                            }

                            // Peak Time of Day Card
                            item {
                                PeakTimeOfDayCard(
                                    buckets = summary.timeBuckets,
                                    peakBucket = summary.peakTimeBucket,
                                    accentColor = accentTint
                                )
                            }

                            // Discovery vs Returning Favorites Card
                            item {
                                DiscoveryBreakdownCard(
                                    newCount = summary.newDiscoveriesCount,
                                    returningCount = summary.returningFavoritesCount,
                                    accentColor = accentTint
                                )
                            }

                            // Top Tracks List
                            if (summary.topTracks.isNotEmpty()) {
                                item {
                                    val allTopTracks = summary.topTracks.map { it.track }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .glassPanel(
                                                shape = RoundedCornerShape(16.dp),
                                                fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                                                fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
                                            )
                                            .padding(vertical = 14.dp)
                                    ) {
                                        Column {
                                            Text(
                                                text = "Top Tracks",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            summary.topTracks.forEachIndexed { idx, stat ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable { onPlayTracksNow(allTopTracks, idx) }
                                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                                        .testTag("wrap_top_track_$idx"),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "0${idx + 1}",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (idx == 0) accentTint else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.width(30.dp)
                                                    )
                                                    ArtworkImage(
                                                        artworkUri = stat.track.artworkUri,
                                                        initials = stat.track.initials,
                                                        contentDescription = "${stat.track.displayTitle} artwork",
                                                        size = 44.dp,
                                                        cornerRadius = 8.dp
                                                    )
                                                    Spacer(modifier = Modifier.width(12.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = stat.track.displayTitle,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = stat.track.displayArtist,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    Surface(
                                                        color = accentTint.copy(alpha = 0.16f),
                                                        shape = RoundedCornerShape(8.dp)
                                                    ) {
                                                        Text(
                                                            text = "${stat.playCount}x",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = accentTint,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                }
                                                if (idx < summary.topTracks.lastIndex) {
                                                    HorizontalDivider(
                                                        color = glassDividerColor(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                                                        modifier = Modifier.padding(start = 102.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Top Artists List
                            if (summary.topArtists.isNotEmpty()) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .glassPanel(
                                                shape = RoundedCornerShape(16.dp),
                                                fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                                                fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
                                            )
                                            .padding(vertical = 14.dp)
                                    ) {
                                        Column {
                                            Text(
                                                text = "Top Artists",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            summary.topArtists.forEachIndexed { idx, stat ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            if (stat.tracks.isNotEmpty()) onPlayTracksNow(stat.tracks, 0)
                                                        }
                                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "0${idx + 1}",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (idx == 0) accentTint else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.width(30.dp)
                                                    )
                                                    ArtworkImage(
                                                        artworkUri = stat.artworkUri,
                                                        initials = stat.initials,
                                                        contentDescription = "${stat.artist} avatar",
                                                        size = 44.dp,
                                                        cornerRadius = 22.dp,
                                                        modifier = Modifier.clip(CircleShape)
                                                    )
                                                    Spacer(modifier = Modifier.width(12.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = stat.artist,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "${stat.minutes} min listened",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    Text(
                                                        text = "${stat.playCount} plays",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                if (idx < summary.topArtists.lastIndex) {
                                                    HorizontalDivider(
                                                        color = glassDividerColor(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                                                        modifier = Modifier.padding(start = 102.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Top Albums List
                            if (summary.topAlbums.isNotEmpty()) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .glassPanel(
                                                shape = RoundedCornerShape(16.dp),
                                                fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                                                fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
                                            )
                                            .padding(vertical = 14.dp)
                                    ) {
                                        Column {
                                            Text(
                                                text = "Top Albums",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            summary.topAlbums.forEachIndexed { idx, stat ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            if (stat.tracks.isNotEmpty()) onPlayTracksNow(stat.tracks, 0)
                                                        }
                                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "0${idx + 1}",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (idx == 0) accentTint else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.width(30.dp)
                                                    )
                                                    ArtworkImage(
                                                        artworkUri = stat.artworkUri,
                                                        initials = stat.initials,
                                                        contentDescription = "${stat.album} artwork",
                                                        size = 44.dp,
                                                        cornerRadius = 8.dp
                                                    )
                                                    Spacer(modifier = Modifier.width(12.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = stat.album,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = stat.artist,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    Text(
                                                        text = "${stat.playCount} plays",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                if (idx < summary.topAlbums.lastIndex) {
                                                    HorizontalDivider(
                                                        color = glassDividerColor(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                                                        modifier = Modifier.padding(start = 102.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Bottom Share CTA
                            item {
                                Button(
                                    onClick = { showShareDialog = true },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("wrap_share_cta_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Share ${summary.periodTitle} Wrap Card")
                                }
                            }

                            item { Spacer(modifier = Modifier.height(12.dp)) }
                        }
                    }
                }
            }
        }
    }

    if (showShareDialog) {
        ShareWrapDialog(
            summary = summary,
            accentColor = accentTint,
            onShare = { includeVibe ->
                scope.launch {
                    WrapCardSharer.shareWrapCard(
                        context = context,
                        summary = summary,
                        includeVibe = includeVibe,
                        accentColor = accentTint,
                        backgroundColor = shareBg,
                        textColor = shareInk
                    )
                }
            },
            onDismiss = { showShareDialog = false }
        )
    }
}

@Composable
private fun WrapKpiCard(
    icon: ImageVector,
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.glassPanel(
            shape = RoundedCornerShape(14.dp),
            fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
            fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
