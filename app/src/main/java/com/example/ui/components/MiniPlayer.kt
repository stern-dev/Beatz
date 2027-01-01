package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.lerp
import com.example.data.local.TrackEntity
import com.example.ui.theme.LocalGlassStyle
import com.example.ui.theme.glassContainerColor
import com.example.ui.theme.rememberArtworkAccentColor
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class MiniSwipeAxis {
    NONE,
    HORIZONTAL,
    VERTICAL_DOWN
}

@Composable
fun MiniPlayerBar(
    track: TrackEntity?,
    queueName: String,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    onExpand: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onDismiss: () -> Unit,
    onQueueClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (track == null) return

    val progress = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }

    val horizontalThresholdPx = with(density) { 76.dp.toPx() }
    val verticalThresholdPx = with(density) { 42.dp.toPx() }
    val maxHorizontalDragPx = with(density) { 148.dp.toPx() }
    val maxVerticalDragPx = with(density) { 88.dp.toPx() }
    val exitShiftPx = with(density) { 260.dp.toPx() }

    // Ensure offset resets cleanly when reappearing or switching tracks externally
    LaunchedEffect(track.id) {
        if (offsetY.value > 0f) offsetY.snapTo(0f)
    }

    val currentX = offsetX.value
    val currentY = offsetY.value
    val horizontalProgress = (abs(currentX) / horizontalThresholdPx).coerceIn(0f, 1f)
    val verticalProgress = (currentY / verticalThresholdPx).coerceIn(0f, 1f)
    val isDraggingDown = currentY > 2f && abs(currentX) < 4f
    val isDraggingLeft = currentX < -2f
    val isDraggingRight = currentX > 2f

    val glass = LocalGlassStyle.current
    val artAccent = rememberArtworkAccentColor(
        artworkUri = track.artworkUri,
        fallback = MaterialTheme.colorScheme.primary
    )
    val baseMiniColor = if (currentX != 0f || currentY != 0f) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val tintedMiniColor = lerp(baseMiniColor, artAccent, if (glass.enabled) 0.14f else 0.08f)
    val underlayColor = when {
        isDraggingDown -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f + 0.55f * verticalProgress)
        isDraggingLeft || isDraggingRight -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f + 0.55f * horizontalProgress)
        glass.enabled -> Color.Transparent
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds()
            .background(underlayColor)
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction("Next track") {
                        onNext()
                        true
                    },
                    CustomAccessibilityAction("Previous track") {
                        onPrevious()
                        true
                    },
                    CustomAccessibilityAction("Dismiss player") {
                        onDismiss()
                        true
                    }
                )
            }
            .pointerInput(track.id, horizontalThresholdPx, verticalThresholdPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val touchSlop = viewConfiguration.touchSlop
                    var axis = MiniSwipeAxis.NONE
                    var totalDx = 0f
                    var totalDy = 0f
                    var crossedThreshold = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            break
                        }

                        val delta = change.positionChange()
                        totalDx += delta.x
                        totalDy += delta.y

                        if (axis == MiniSwipeAxis.NONE) {
                            if (abs(totalDx) > touchSlop && abs(totalDx) > abs(totalDy) * 1.15f) {
                                axis = MiniSwipeAxis.HORIZONTAL
                            } else if (totalDy > touchSlop && totalDy > abs(totalDx) * 1.15f) {
                                axis = MiniSwipeAxis.VERTICAL_DOWN
                            }
                        }

                        if (axis != MiniSwipeAxis.NONE) {
                            change.consume()
                            when (axis) {
                                MiniSwipeAxis.HORIZONTAL -> {
                                    val clamped = totalDx.coerceIn(-maxHorizontalDragPx, maxHorizontalDragPx)
                                    // Soft resistance after threshold
                                    val displayX = if (abs(clamped) > horizontalThresholdPx) {
                                        val excess = abs(clamped) - horizontalThresholdPx
                                        val sign = if (clamped < 0f) -1f else 1f
                                        sign * (horizontalThresholdPx + excess * 0.45f)
                                    } else clamped

                                    scope.launch {
                                        offsetY.snapTo(0f)
                                        offsetX.snapTo(displayX)
                                    }
                                    val nowCrossed = abs(displayX) >= horizontalThresholdPx
                                    if (nowCrossed && !crossedThreshold) {
                                        crossedThreshold = true
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    } else if (!nowCrossed && crossedThreshold) {
                                        crossedThreshold = false
                                    }
                                }

                                MiniSwipeAxis.VERTICAL_DOWN -> {
                                    val clampedY = totalDy.coerceIn(0f, maxVerticalDragPx)
                                    scope.launch {
                                        offsetX.snapTo(0f)
                                        offsetY.snapTo(clampedY)
                                    }
                                    val nowCrossed = clampedY >= verticalThresholdPx
                                    if (nowCrossed && !crossedThreshold) {
                                        crossedThreshold = true
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    } else if (!nowCrossed && crossedThreshold) {
                                        crossedThreshold = false
                                    }
                                }

                                MiniSwipeAxis.NONE -> Unit
                            }
                        }
                    }

                    // Release handling
                    when (axis) {
                        MiniSwipeAxis.HORIZONTAL -> {
                            val finalX = offsetX.value
                            if (finalX <= -horizontalThresholdPx) {
                                scope.launch {
                                    offsetX.animateTo(-exitShiftPx, animationSpec = tween(110))
                                    onNext()
                                    offsetX.snapTo(exitShiftPx * 0.25f)
                                    offsetX.animateTo(
                                        0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    )
                                }
                            } else if (finalX >= horizontalThresholdPx) {
                                scope.launch {
                                    offsetX.animateTo(exitShiftPx, animationSpec = tween(110))
                                    onPrevious()
                                    offsetX.snapTo(-exitShiftPx * 0.25f)
                                    offsetX.animateTo(
                                        0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    )
                                }
                            } else {
                                scope.launch {
                                    offsetX.animateTo(
                                        0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    )
                                }
                            }
                        }

                        MiniSwipeAxis.VERTICAL_DOWN -> {
                            if (offsetY.value >= verticalThresholdPx) {
                                scope.launch {
                                    offsetY.animateTo(maxVerticalDragPx, animationSpec = tween(90))
                                    onDismiss()
                                    offsetY.snapTo(0f)
                                }
                            } else {
                                scope.launch {
                                    offsetY.animateTo(
                                        0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    )
                                }
                            }
                        }

                        MiniSwipeAxis.NONE -> Unit
                    }
                }
            }
            .testTag("mini_player_bar")
    ) {
        // Directional hint underlay revealed behind sliding mini-player
        if (isDraggingLeft) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .padding(end = 20.dp)
                    .alpha(0.35f + 0.65f * horizontalProgress),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = "NEXT",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.SkipNext,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(26.dp)
                        .scale(0.85f + 0.25f * horizontalProgress)
                )
            }
        } else if (isDraggingRight) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .padding(start = 20.dp)
                    .alpha(0.35f + 0.65f * horizontalProgress),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                Icon(
                    imageVector = Icons.Default.SkipPrevious,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(26.dp)
                        .scale(0.85f + 0.25f * horizontalProgress)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "PREV",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        } else if (isDraggingDown) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .alpha(0.35f + 0.65f * verticalProgress),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .size(24.dp)
                        .scale(0.85f + 0.25f * verticalProgress)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "PAUSE & DISMISS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        // Foreground sliding mini-player bar
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationX = currentX
                    translationY = currentY
                    alpha = (1f - (verticalProgress * 0.48f)).coerceIn(0.45f, 1f)
                }
                .clickable(onClick = onExpand),
            color = glassContainerColor(
                fallback = tintedMiniColor,
                strong = currentX != 0f || currentY != 0f
            ),
            tonalElevation = if (glass.enabled) 0.dp else 2.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.14f),
                    gapSize = 0.dp,
                    drawStopIndicator = {}
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArtworkImage(
                        artworkUri = track.artworkUri,
                        initials = track.initials,
                        contentDescription = "${track.displayTitle} artwork",
                        size = 46.dp,
                        cornerRadius = 10.dp
                    )

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.displayTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee()
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                onClick = onQueueClick,
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("mini_player_queue_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = queueName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Switch queue",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = track.displayArtist,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onTogglePlay,
                        modifier = Modifier.testTag("mini_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    IconButton(
                        onClick = onNext,
                        modifier = Modifier.testTag("mini_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = "Next track",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                )
            }
        }
    }
}
