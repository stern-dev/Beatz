package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.lyrics.LrcParser
import com.example.data.lyrics.LrcSyncLine

@Composable
fun LyricsLiveSyncBody(
    drafts: List<LrcSyncLine>,
    currentPositionMs: Long,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onDraftsChange: (List<LrcSyncLine>) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var activeIndex by remember(drafts.size) {
        mutableIntStateOf(drafts.indexOfFirst { it.timestampMs == null }.let { if (it >= 0) it else 0 })
    }
    val undoStack = remember { mutableStateListOf<Pair<Int, Long?>>() }
    val listState = rememberLazyListState()

    LaunchedEffect(activeIndex) {
        if (drafts.isNotEmpty() && activeIndex in drafts.indices) {
            listState.animateScrollToItem((activeIndex - 1).coerceAtLeast(0))
        }
    }

    if (drafts.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Paste lyrics in Text mode first,\nthen switch to Live Sync to tap-time them.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
        }
        return
    }

    val safeActive = activeIndex.coerceIn(0, drafts.lastIndex)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Live mini transport bar
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onSeek((currentPositionMs - 2_000L).coerceAtLeast(0L)) },
                        modifier = Modifier.testTag("lrc_sync_rewind_button")
                    ) {
                        Icon(
                            Icons.Default.FastRewind,
                            contentDescription = "Rewind 2 seconds",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onTogglePlay,
                        modifier = Modifier.testTag("lrc_sync_play_pause_button")
                    ) {
                        Icon(
                            if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = { onSeek(currentPositionMs + 2_000L) },
                        modifier = Modifier.testTag("lrc_sync_forward_button")
                    ) {
                        Icon(
                            Icons.Default.FastForward,
                            contentDescription = "Forward 2 seconds",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Text(
                    text = LrcParser.formatTag(currentPositionMs),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 10.dp)
                )
            }
        }

        // Scrollable lyric lines list
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 160.dp, max = 230.dp)
        ) {
            itemsIndexed(drafts) { index, line ->
                val isCurrent = index == safeActive
                val bg = when {
                    isCurrent -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                    line.timestampMs != null -> MaterialTheme.colorScheme.surfaceContainerHigh
                    else -> MaterialTheme.colorScheme.surface
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(bg)
                        .then(
                            if (isCurrent) Modifier.border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                RoundedCornerShape(8.dp)
                            ) else Modifier
                        )
                        .clickable {
                            activeIndex = index
                            line.timestampMs?.let { onSeek(it) }
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("lrc_sync_line_$index"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = line.timestampMs?.let { LrcParser.formatTag(it) } ?: "[--:--.--]",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isCurrent || line.timestampMs != null) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (line.timestampMs != null) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                    Text(
                        text = line.text,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Nudge & Undo row for active line
        val currentLine = drafts[safeActive]
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    enabled = currentLine.timestampMs != null,
                    onClick = {
                        val oldTs = currentLine.timestampMs ?: return@TextButton
                        undoStack.add(safeActive to oldTs)
                        val updated = drafts.toMutableList()
                        updated[safeActive] = currentLine.copy(timestampMs = (oldTs - 500L).coerceAtLeast(0L))
                        onDraftsChange(updated)
                    }
                ) {
                    Text("−0.5s", style = MaterialTheme.typography.labelSmall)
                }
                TextButton(
                    enabled = currentLine.timestampMs != null,
                    onClick = {
                        val oldTs = currentLine.timestampMs ?: return@TextButton
                        undoStack.add(safeActive to oldTs)
                        val updated = drafts.toMutableList()
                        updated[safeActive] = currentLine.copy(timestampMs = oldTs + 500L)
                        onDraftsChange(updated)
                    }
                ) {
                    Text("+0.5s", style = MaterialTheme.typography.labelSmall)
                }
            }
            TextButton(
                enabled = undoStack.isNotEmpty(),
                onClick = {
                    val last = undoStack.removeAt(undoStack.lastIndex)
                    if (last.first in drafts.indices) {
                        val updated = drafts.toMutableList()
                        updated[last.first] = updated[last.first].copy(timestampMs = last.second)
                        onDraftsChange(updated)
                        activeIndex = last.first
                    }
                },
                modifier = Modifier.testTag("lrc_sync_undo_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text("Undo", style = MaterialTheme.typography.labelSmall)
            }
        }

        // Big thumb-friendly Stamp & Next button
        Button(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                undoStack.add(safeActive to drafts[safeActive].timestampMs)
                val updated = drafts.toMutableList()
                updated[safeActive] = updated[safeActive].copy(timestampMs = currentPositionMs.coerceAtLeast(0L))
                onDraftsChange(updated)
                if (safeActive < drafts.lastIndex) {
                    activeIndex = safeActive + 1
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("lrc_sync_stamp_button")
        ) {
            Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            val btnLabel = if (safeActive < drafts.lastIndex) {
                "Stamp & Next  •  ${safeActive + 1}/${drafts.size}"
            } else {
                "Re-stamp Last Line  •  ${drafts.size}/${drafts.size}"
            }
            Text(btnLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}
