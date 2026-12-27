package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.analytics.RhythmBar
import com.example.data.analytics.TimeBucketStat
import com.example.data.analytics.TimeOfDayBucket
import com.example.data.analytics.WrapSummary
import com.example.data.local.TrackEntity
import com.example.ui.components.ArtworkImage
import com.example.ui.theme.glassDialogColor
import com.example.ui.theme.glassPanel

@Composable
internal fun WrapStorySlideCard(
    slideIndex: Int,
    summary: WrapSummary,
    accentColor: Color,
    onPlayTrack: (TrackEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val bgBase = MaterialTheme.colorScheme.surfaceContainerLowest
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(232.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        accentColor.copy(alpha = 0.28f),
                        bgBase.copy(alpha = 0.92f),
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f)
                    )
                )
            )
            .border(
                width = 1.dp,
                color = ink.copy(alpha = 0.14f),
                shape = RoundedCornerShape(22.dp)
            )
            .padding(20.dp)
            .testTag("wrap_story_slide_$slideIndex")
    ) {
        when (slideIndex) {
            // 0: Hero Recap
            0 -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${summary.periodType.label.uppercase()} RECAP",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                        Surface(
                            color = accentColor.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(99.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = summary.listenerVibeTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ink
                                )
                            }
                        }
                    }

                    Column {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = summary.totalMinutes.toString(),
                                fontSize = 56.sp,
                                lineHeight = 56.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ink
                            )
                            Text(
                                text = "min",
                                style = MaterialTheme.typography.titleLarge,
                                color = accentColor,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${summary.totalPlays} plays across ${summary.activeDays} active day(s) in ${summary.periodTitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = muted,
                            maxLines = 2
                        )
                    }

                    Text(
                        text = summary.listenerVibeSubtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = ink.copy(alpha = 0.85f)
                    )
                }
            }

            // 1: Top Track
            1 -> {
                val top = summary.topTracks.firstOrNull()
                if (top == null) {
                    StoryFallbackText("No top track yet")
                } else {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        ArtworkImage(
                            artworkUri = top.track.artworkUri,
                            initials = top.track.initials,
                            contentDescription = "${top.track.displayTitle} artwork",
                            size = 112.dp,
                            cornerRadius = 16.dp
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "#1 TOP TRACK",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            )
                            Text(
                                text = top.track.displayTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = ink,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${top.track.displayArtist} • ${top.playCount} plays",
                                style = MaterialTheme.typography.bodySmall,
                                color = muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = { onPlayTrack(top.track) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("wrap_story_play_top_track")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Play")
                            }
                        }
                    }
                }
            }

            // 2: Top Artist
            2 -> {
                val artist = summary.topArtists.firstOrNull()
                if (artist == null) {
                    StoryFallbackText("No top artist yet")
                } else {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        ArtworkImage(
                            artworkUri = artist.artworkUri,
                            initials = artist.initials,
                            contentDescription = "${artist.artist} avatar",
                            size = 104.dp,
                            cornerRadius = 52.dp,
                            modifier = Modifier.clip(CircleShape)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "#1 TOP ARTIST",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            )
                            Text(
                                text = artist.artist,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = ink,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${summary.topArtistSharePercent}% of your listening • ${artist.playCount} plays",
                                style = MaterialTheme.typography.bodySmall,
                                color = muted
                            )
                            artist.topTrack?.let { favorite ->
                                Text(
                                    text = "Most played: ${favorite.displayTitle}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // 3: Listening Rhythm & Streak
            3 -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "LISTENING RHYTHM",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(24.dp)
                                )
                                Text(
                                    text = "${summary.longestStreakDays}d",
                                    fontSize = 38.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ink
                                )
                            }
                            Text(
                                text = "Best daily streak",
                                style = MaterialTheme.typography.labelMedium,
                                color = muted
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = summary.peakTimeBucket.label,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = ink,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = "Peak window (${summary.peakTimeBucket.rangeHint}h)",
                                style = MaterialTheme.typography.labelMedium,
                                color = muted
                            )
                        }
                    }
                    Text(
                        text = "You listened on ${summary.activeDays} of ${summary.totalPeriodDays} days in this period.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ink.copy(alpha = 0.85f)
                    )
                }
            }

            // 4: Discovery Mix
            else -> {
                val totalUnique = (summary.newDiscoveriesCount + summary.returningFavoritesCount).coerceAtLeast(1)
                val newFrac = summary.newDiscoveriesCount.toFloat() / totalUnique.toFloat()
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    DiscoveryDonutChart(
                        newFraction = newFrac,
                        newColor = accentColor,
                        returningColor = MaterialTheme.colorScheme.tertiary,
                        trackColor = ink.copy(alpha = 0.12f),
                        centerLabel = "${(newFrac * 100).toInt()}%",
                        centerSubLabel = "New",
                        size = 118.dp
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "DISCOVERY MIX",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                        Text(
                            text = "${summary.newDiscoveriesCount} new song(s)",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = ink
                        )
                        Text(
                            text = "vs. ${summary.returningFavoritesCount} returning favorite(s) from earlier sessions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = muted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryFallbackText(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
internal fun RhythmBarChartCard(
    title: String,
    unitLabel: String,
    bars: List<RhythmBar>,
    accentColor: Color
) {
    val mutedBar = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val zeroBar = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val maxVal = (bars.maxOfOrNull { it.value } ?: 1L).coerceAtLeast(1L)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .glassPanel(
                shape = RoundedCornerShape(16.dp),
                fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = unitLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor
                )
            }

            if (bars.isEmpty()) {
                Text(
                    text = "No activity recorded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = labelColor
                )
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                ) {
                    val count = bars.size
                    val gap = if (count > 16) 2.5.dp.toPx() else 6.dp.toPx()
                    val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(3.dp.toPx())
                    bars.forEachIndexed { i, bar ->
                        val frac = bar.value.toFloat() / maxVal.toFloat()
                        val h = if (bar.value == 0L) 4.dp.toPx() else (frac * size.height).coerceAtLeast(10.dp.toPx())
                        val x = i * (barW + gap)
                        drawRoundRect(
                            color = when {
                                bar.value == 0L -> zeroBar
                                bar.isPeak -> accentColor
                                else -> mutedBar
                            },
                            topLeft = Offset(x, size.height - h),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                        )
                    }
                }

                // Compact axis labels
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    bars.filter { it.label.isNotEmpty() }.let { labeled ->
                        if (bars.size <= 12) {
                            bars.forEach { b ->
                                Text(
                                    text = b.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (b.isPeak) accentColor else labelColor,
                                    fontWeight = if (b.isPeak) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f),
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            labeled.forEach { b ->
                                Text(
                                    text = b.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (b.isPeak) accentColor else labelColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PeakTimeOfDayCard(
    buckets: List<TimeBucketStat>,
    peakBucket: TimeOfDayBucket,
    accentColor: Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .glassPanel(
                shape = RoundedCornerShape(16.dp),
                fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Peak Listening Time",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = peakBucket.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor
                )
            }

            buckets.forEach { item ->
                val isPeak = item.bucket == peakBucket && item.playCount > 0
                val animFraction by animateFloatAsState(
                    targetValue = item.shareFraction.coerceIn(0f, 1f),
                    animationSpec = tween(450),
                    label = "time_bar_${item.bucket.name}"
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${item.bucket.label} (${item.bucket.rangeHint}h)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPeak) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (isPeak) FontWeight.SemiBold else FontWeight.Normal
                        )
                        Text(
                            text = "${item.playCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPeak) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animFraction.coerceAtLeast(if (item.playCount > 0) 0.04f else 0f))
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isPeak) accentColor else accentColor.copy(alpha = 0.45f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun DiscoveryBreakdownCard(
    newCount: Int,
    returningCount: Int,
    accentColor: Color
) {
    val returningColor = MaterialTheme.colorScheme.tertiary
    val total = (newCount + returningCount).coerceAtLeast(1)
    val newFrac = newCount.toFloat() / total.toFloat()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .glassPanel(
                shape = RoundedCornerShape(16.dp),
                fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            DiscoveryDonutChart(
                newFraction = newFrac,
                newColor = accentColor,
                returningColor = returningColor,
                trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
                centerLabel = "${(newFrac * 100).toInt()}%",
                centerSubLabel = "New",
                size = 86.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Discoveries vs. Favorites",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                LegendRow(color = accentColor, label = "First-time plays", value = "$newCount track(s)")
                LegendRow(color = returningColor, label = "Returning favorites", value = "$returningCount track(s)")
            }
        }
    }
}

@Composable
private fun LegendRow(color: Color, label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
internal fun DiscoveryDonutChart(
    newFraction: Float,
    newColor: Color,
    returningColor: Color,
    trackColor: Color,
    centerLabel: String,
    centerSubLabel: String,
    size: Dp
) {
    val animatedFrac by animateFloatAsState(
        targetValue = newFraction.coerceIn(0f, 1f),
        animationSpec = tween(550),
        label = "discovery_donut"
    )
    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 11.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            val newSweep = 360f * animatedFrac
            val retSweep = (360f - newSweep).coerceAtLeast(0f)
            if (retSweep > 0f) {
                drawArc(
                    color = returningColor,
                    startAngle = -90f + newSweep,
                    sweepAngle = retSweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Butt)
                )
            }
            if (newSweep > 0f) {
                drawArc(
                    color = newColor,
                    startAngle = -90f,
                    sweepAngle = newSweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = centerSubLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun ShareWrapDialog(
    summary: WrapSummary,
    accentColor: Color,
    onShare: (includeVibe: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var includeVibe by remember { mutableStateOf(true) }
    val bgColor = MaterialTheme.colorScheme.surfaceContainerLowest
    val inkColor = MaterialTheme.colorScheme.onSurface

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainer),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Share, contentDescription = null, tint = accentColor)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Share Wrap Card", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    accentColor.copy(alpha = 0.28f),
                                    bgColor,
                                    accentColor.copy(alpha = 0.16f)
                                )
                            )
                        )
                        .border(1.dp, inkColor.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${summary.periodType.label.uppercase()} WRAP",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                        Text(
                            text = summary.periodTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = inkColor
                        )
                        Text(
                            text = "${summary.totalMinutes} min • ${summary.totalPlays} plays • ${summary.longestStreakDays}d streak",
                            style = MaterialTheme.typography.bodySmall,
                            color = inkColor.copy(alpha = 0.8f)
                        )
                        if (includeVibe) {
                            Surface(
                                color = accentColor.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(99.dp)
                            ) {
                                Text(
                                    text = "Vibe: ${summary.listenerVibeTitle}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = inkColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        HorizontalDivider(color = accentColor.copy(alpha = 0.45f))
                        summary.topTracks.take(3).forEachIndexed { idx, stat ->
                            Text(
                                text = "0${idx + 1}  ${stat.track.displayTitle} (${stat.playCount})",
                                style = MaterialTheme.typography.labelSmall,
                                color = inkColor.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = summary.topArtists.firstOrNull()?.artist ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = inkColor.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "BEATZ",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { includeVibe = !includeVibe }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Include Listener Vibe badge",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = includeVibe,
                        onCheckedChange = { includeVibe = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("wrap_share_include_vibe_switch")
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = {
                    onShare(includeVibe)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("wrap_share_confirm_button")
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share Image")
            }
        }
    )
}
