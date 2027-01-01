package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TrackEntity
import com.example.data.lyrics.LrcParser
import com.example.ui.theme.glassBorderOnly
import com.example.ui.theme.glassDialogColor
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
    track: TrackEntity,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hasSyncedLyrics: Boolean = false,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    showReorderControls: Boolean = false,
    isDragging: Boolean = false,
    dragHandleModifier: Modifier? = null,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onToggleFavorite: (() -> Unit)? = null,
    onEditInfo: (() -> Unit)? = null,
    onDeleteFromLibrary: (() -> Unit)? = null,
    compact: Boolean = false,
    onJumpToAlbum: (() -> Unit)? = null,
    onJumpToArtist: (() -> Unit)? = null,
    onJumpToFolder: (() -> Unit)? = null,
    onOpenFileInfo: (() -> Unit)? = null
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val artSize = if (compact) 34.dp else 48.dp
    val vertPad = if (compact) 4.dp else 9.dp

    val swipeEnabled = !isSelectionMode && !showReorderControls && (onPlayNext != null || onAddToQueue != null)
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val offsetX = remember(track.id) { Animatable(0f) }
    val triggerThresholdPx = with(density) { 68.dp.toPx() }
    val maxDragPx = with(density) { 104.dp.toPx() }
    val currentX = offsetX.value
    val dragProgress = (abs(currentX) / triggerThresholdPx).coerceIn(0f, 1f)

    val rowBackground = when {
        isDragging -> MaterialTheme.colorScheme.surfaceContainerHigh
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f)
        isActive -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        else -> MaterialTheme.colorScheme.background
    }

    val swipeModifier = if (swipeEnabled) {
        Modifier.pointerInput(track.id, onPlayNext != null, onAddToQueue != null) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val touchSlop = viewConfiguration.touchSlop
                var totalDx = 0f
                var totalDy = 0f
                var lockedHorizontal = false
                var crossed = false

                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    val delta = change.positionChange()
                    totalDx += delta.x
                    totalDy += delta.y

                    if (!lockedHorizontal) {
                        if (abs(totalDy) > touchSlop && abs(totalDy) * 1.2f > abs(totalDx)) {
                            // Vertical scroll wins
                            break
                        }
                        if (abs(totalDx) > touchSlop * 1.5f && abs(totalDx) > abs(totalDy) * 1.4f) {
                            val canGoRight = totalDx > 0f && onPlayNext != null
                            val canGoLeft = totalDx < 0f && onAddToQueue != null
                            if (!canGoRight && !canGoLeft) break
                            lockedHorizontal = true
                        }
                    }

                    if (lockedHorizontal) {
                        change.consume()
                        val minX = if (onAddToQueue != null) -maxDragPx else 0f
                        val maxX = if (onPlayNext != null) maxDragPx else 0f
                        val clamped = totalDx.coerceIn(minX, maxX)
                        scope.launch { offsetX.snapTo(clamped) }
                        val nowCrossed = abs(clamped) >= triggerThresholdPx
                        if (nowCrossed && !crossed) {
                            crossed = true
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        } else if (!nowCrossed && crossed) {
                            crossed = false
                        }
                    }
                }

                if (lockedHorizontal) {
                    val finalX = offsetX.value
                    when {
                        finalX >= triggerThresholdPx && onPlayNext != null -> onPlayNext()
                        finalX <= -triggerThresholdPx && onAddToQueue != null -> onAddToQueue()
                    }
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
        }
    } else Modifier

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                when {
                    currentX > 2f -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f + 0.4f * dragProgress)
                    currentX < -2f -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f + 0.4f * dragProgress)
                    else -> androidx.compose.ui.graphics.Color.Transparent
                }
            )
            .then(swipeModifier)
    ) {
        if (currentX > 4f && onPlayNext != null) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .padding(start = 18.dp)
                    .alpha(0.35f + 0.65f * dragProgress),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Play Next",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        } else if (currentX < -4f && onAddToQueue != null) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .padding(end = 18.dp)
                    .alpha(0.35f + 0.65f * dragProgress),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = "Queue",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = currentX }
                .clip(RoundedCornerShape(14.dp))
                .background(if (currentX != 0f) MaterialTheme.colorScheme.surfaceContainer else if (isDragging || isSelected || isActive) rowBackground else androidx.compose.ui.graphics.Color.Transparent)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
                .padding(start = if (showReorderControls && dragHandleModifier != null) 0.dp else 10.dp, end = 2.dp, top = vertPad, bottom = vertPad)
                .testTag("track_row_${track.id}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
        if (showReorderControls && dragHandleModifier != null) {
            Box(
                modifier = dragHandleModifier
                    .size(48.dp)
                    .testTag("drag_handle_${track.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.DragHandle,
                    contentDescription = "Drag to reorder",
                    tint = if (isDragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        if (isSelectionMode) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onClick() },
                colors = CheckboxDefaults.colors(
                    checkedColor = MaterialTheme.colorScheme.primary,
                    checkmarkColor = MaterialTheme.colorScheme.onPrimary,
                    uncheckedColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.testTag("track_checkbox_${track.id}")
            )
        }

        Box(contentAlignment = Alignment.Center) {
            ArtworkImage(
                artworkUri = track.artworkUri,
                initials = track.initials,
                contentDescription = "${track.displayTitle} cover art",
                size = artSize,
                cornerRadius = if (compact) 6.dp else 10.dp
            )
            if (isActive && !isSelectionMode) {
                Box(
                    modifier = Modifier
                        .size(artSize)
                        .clip(RoundedCornerShape(if (compact) 6.dp else 10.dp))
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.58f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.GraphicEq else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Now playing" else "Selected track",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(if (compact) 18.dp else 22.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(if (compact) 10.dp else 12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = track.displayTitle,
                    style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,
                    color = if (isActive || isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (track.isFavorite) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "Favorite",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(13.dp)
                            .testTag("favorite_badge_${track.id}")
                    )
                }
                if (track.rating in 1..5) {
                    Box(
                        modifier = Modifier
                            .background(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 5.dp, vertical = 1.5.dp)
                            .testTag("rating_badge_${track.id}")
                    ) {
                        Text(
                            text = "★${track.rating}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1
                        )
                    }
                }
                if (track.isCueSplit) {
                    Box(
                        modifier = Modifier
                            .background(
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.88f),
                                shape = RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 5.dp, vertical = 1.5.dp)
                            .testTag("cue_badge_${track.id}")
                    ) {
                        Text(
                            text = "CUE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            maxLines = 1
                        )
                    }
                }
                if (hasSyncedLyrics) {
                    Box(
                        modifier = Modifier
                            .background(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 5.dp, vertical = 1.5.dp)
                            .testTag("lrc_badge_${track.id}")
                    ) {
                        Text(
                            text = "LRC",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = track.displayArtist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (track.durationMs > 0L) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                    Text(
                        text = LrcParser.formatDuration(track.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (!isSelectionMode && showReorderControls) {
            IconButton(
                onClick = { onMoveUp?.invoke() },
                enabled = canMoveUp,
                modifier = Modifier.testTag("move_up_${track.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowUpward,
                    contentDescription = "Move up",
                    modifier = Modifier.size(18.dp),
                    tint = if (canMoveUp) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                )
            }
            IconButton(
                onClick = { onMoveDown?.invoke() },
                enabled = canMoveDown,
                modifier = Modifier.testTag("move_down_${track.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowDownward,
                    contentDescription = "Move down",
                    modifier = Modifier.size(18.dp),
                    tint = if (canMoveDown) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                )
            }
        }

        if (!isSelectionMode) {
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("track_menu_${track.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Track options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainerHigh),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    if (onPlayNext != null) {
                        DropdownMenuItem(
                            text = { Text("Play Next in Queue") },
                            leadingIcon = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onPlayNext()
                            }
                        )
                    }
                    if (onAddToQueue != null) {
                        DropdownMenuItem(
                            text = { Text("Add to Queue...") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onAddToQueue()
                            }
                        )
                    }
                    if (onAddToPlaylist != null) {
                        DropdownMenuItem(
                            text = { Text("Add to Playlist...") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onAddToPlaylist()
                            }
                        )
                    }
                    if (onToggleFavorite != null) {
                        DropdownMenuItem(
                            text = { Text(if (track.isFavorite) "Remove Favorite" else "Add to Favorites") },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (track.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = null,
                                    tint = if (track.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleFavorite()
                            }
                        )
                    }
                    if (onEditInfo != null) {
                        DropdownMenuItem(
                            text = { Text("Edit Info") },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onEditInfo()
                            }
                        )
                    }
                    if (onOpenFileInfo != null) {
                        DropdownMenuItem(
                            text = { Text("File Info") },
                            leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onOpenFileInfo()
                            }
                        )
                    }
                    if (onJumpToAlbum != null) {
                        DropdownMenuItem(
                            text = { Text("Jump to Album") },
                            leadingIcon = { Icon(Icons.Default.Album, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onJumpToAlbum()
                            }
                        )
                    }
                    if (onJumpToArtist != null) {
                        DropdownMenuItem(
                            text = { Text("Jump to Artist") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onJumpToArtist()
                            }
                        )
                    }
                    if (onJumpToFolder != null) {
                        DropdownMenuItem(
                            text = { Text("Jump to Folder") },
                            leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onJumpToFolder()
                            }
                        )
                    }
                    if (onRemove != null) {
                        DropdownMenuItem(
                            text = { Text("Remove", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onRemove()
                            }
                        )
                    }
                    if (onDeleteFromLibrary != null) {
                        DropdownMenuItem(
                            text = { Text("Delete from Library", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDeleteFromLibrary()
                            }
                        )
                    }
                }
            }
        }
    }
    }
}
