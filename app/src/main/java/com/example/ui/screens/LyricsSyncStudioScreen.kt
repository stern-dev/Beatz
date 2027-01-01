package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.TrackEntity
import com.example.data.lyrics.LrcParser
import com.example.data.lyrics.LrcSyncLine
import com.example.ui.theme.glassDividerColor

private val STUDIO_SPEEDS = listOf(0.75f, 1.0f, 1.25f)

@Composable
fun LyricsSyncStudioScreen(
    track: TrackEntity,
    initialRawLrc: String,
    currentPositionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    playbackSpeed: Float,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSaveLrc: (String) -> Unit,
    onExportLrc: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val initialDrafts = remember(track.id, initialRawLrc) {
        LrcParser.toSyncDrafts(initialRawLrc)
    }

    var drafts by remember(track.id, initialRawLrc) { mutableStateOf(initialDrafts) }
    var isDirty by remember(track.id, initialRawLrc) { mutableStateOf(false) }
    var activeIndex by remember(track.id, initialRawLrc) {
        mutableIntStateOf(initialDrafts.indexOfFirst { it.timestampMs == null }.let { if (it >= 0) it else 0 })
    }

    val undoStack = remember(track.id, initialRawLrc) { mutableStateListOf<List<LrcSyncLine>>() }
    val redoStack = remember(track.id, initialRawLrc) { mutableStateListOf<List<LrcSyncLine>>() }

    var showGlobalOffsetBar by remember { mutableStateOf(false) }
    var customOffsetInput by remember { mutableStateOf("") }
    var showPasteDialog by remember { mutableStateOf(initialDrafts.isEmpty()) }
    var pasteText by remember { mutableStateOf("") }
    var editingLineIndex by remember { mutableStateOf<Int?>(null) }
    var editingLineText by remember { mutableStateOf("") }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val safeDuration = durationMs.coerceAtLeast(1_000L)
    val stampedCount = remember(drafts) { drafts.count { it.timestampMs != null } }

    fun pushChange(next: List<LrcSyncLine>) {
        if (next == drafts) return
        if (undoStack.size >= 40) undoStack.removeAt(0)
        undoStack.add(drafts)
        redoStack.clear()
        drafts = next
        isDirty = true
    }

    fun performUndo() {
        if (undoStack.isEmpty()) return
        redoStack.add(drafts)
        drafts = undoStack.removeAt(undoStack.lastIndex)
        activeIndex = activeIndex.coerceIn(0, (drafts.size - 1).coerceAtLeast(0))
        isDirty = true
    }

    fun performRedo() {
        if (redoStack.isEmpty()) return
        undoStack.add(drafts)
        drafts = redoStack.removeAt(redoStack.lastIndex)
        activeIndex = activeIndex.coerceIn(0, (drafts.size - 1).coerceAtLeast(0))
        isDirty = true
    }

    fun requestClose() {
        if (isDirty) showDiscardConfirm = true else onDismiss()
    }

    LaunchedEffect(activeIndex, drafts.size) {
        if (drafts.isNotEmpty() && activeIndex in drafts.indices) {
            listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
        }
    }

    Dialog(
        onDismissRequest = ::requestClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler { requestClose() }

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top Studio Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = ::requestClose,
                        modifier = Modifier.testTag("lrc_studio_close_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close LRC Studio")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "LRC Sync Studio",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${track.displayTitle} • ${track.displayArtist}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = ::performUndo,
                        enabled = undoStack.isNotEmpty(),
                        modifier = Modifier.testTag("lrc_studio_undo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                    }
                    IconButton(
                        onClick = ::performRedo,
                        enabled = redoStack.isNotEmpty(),
                        modifier = Modifier.testTag("lrc_studio_redo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                    }
                    IconButton(
                        onClick = {
                            val doc = LrcParser.formatLrcDocument(
                                drafts = drafts,
                                title = track.displayTitle,
                                artist = track.displayArtist,
                                album = track.displayAlbum
                            )
                            onExportLrc(doc)
                        },
                        enabled = drafts.isNotEmpty(),
                        modifier = Modifier.testTag("lrc_studio_export_button")
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = "Export .lrc file")
                    }
                    TextButton(
                        onClick = {
                            onSaveLrc(LrcParser.serializeSyncDrafts(drafts))
                            isDirty = false
                        },
                        enabled = drafts.isNotEmpty(),
                        modifier = Modifier.testTag("lrc_studio_save_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Save", fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider(color = glassDividerColor())

                // Timeline Scrubber with Lyric Timestamp Markers
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val activeMarkerColor = MaterialTheme.colorScheme.tertiary
                    val railColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f)
                    val safeActive = if (drafts.isNotEmpty()) activeIndex.coerceIn(0, drafts.lastIndex) else -1

                    // Visual timestamp density strip
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(22.dp)
                    ) {
                        val cy = size.height / 2f
                        drawLine(
                            color = railColor,
                            start = Offset(0f, cy),
                            end = Offset(size.width, cy),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drafts.forEachIndexed { idx, line ->
                            val ts = line.timestampMs ?: return@forEachIndexed
                            val frac = (ts.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                            val x = frac * size.width
                            val isSel = idx == safeActive
                            drawLine(
                                color = if (isSel) activeMarkerColor else primaryColor.copy(alpha = 0.8f),
                                start = Offset(x, if (isSel) 1f else 4.dp.toPx()),
                                end = Offset(x, if (isSel) size.height - 1f else size.height - 4.dp.toPx()),
                                strokeWidth = if (isSel) 3.dp.toPx() else 2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                        val playX = (currentPositionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f) * size.width
                        drawCircle(
                            color = primaryColor,
                            radius = 5.dp.toPx(),
                            center = Offset(playX, cy)
                        )
                    }

                    Slider(
                        value = currentPositionMs.coerceIn(0L, safeDuration).toFloat(),
                        onValueChange = { onSeek(it.toLong()) },
                        valueRange = 0f..safeDuration.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .testTag("lrc_studio_seek_slider")
                    )

                    // Transport Controls + Speed + Live Clock
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onSeek((currentPositionMs - 3_000L).coerceAtLeast(0L)) },
                                modifier = Modifier.testTag("lrc_studio_rewind_button")
                            ) {
                                Icon(Icons.Default.FastRewind, contentDescription = "Rewind 3 seconds")
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onTogglePlay)
                                    .testTag("lrc_studio_play_pause_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause" else "Play"
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onSeek((currentPositionMs + 3_000L).coerceAtMost(safeDuration)) },
                                modifier = Modifier.testTag("lrc_studio_forward_button")
                            ) {
                                Icon(Icons.Default.FastForward, contentDescription = "Forward 3 seconds")
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = playbackSpeed != 1.0f,
                                onClick = {
                                    val idx = STUDIO_SPEEDS.indexOfFirst { kotlin.math.abs(it - playbackSpeed) < 0.05f }
                                    val next = STUDIO_SPEEDS[(idx + 1) % STUDIO_SPEEDS.size]
                                    onSetSpeed(next)
                                },
                                label = {
                                    Text(
                                        text = "${if (playbackSpeed == 1.0f) "1.0" else playbackSpeed.toString()}×",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag("lrc_studio_speed_chip")
                            )
                            Text(
                                text = LrcParser.formatTag(currentPositionMs),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Utility Action Bar: Paste Lyrics, Global Offset toggle, Stamped Progress
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = {
                                pasteText = drafts.joinToString("\n") { line ->
                                    val ts = line.timestampMs?.let { "${LrcParser.formatTag(it)} " }.orEmpty()
                                    "$ts${line.text}"
                                }
                                showPasteDialog = true
                            },
                            modifier = Modifier.testTag("lrc_studio_paste_button")
                        ) {
                            Icon(Icons.Default.TextSnippet, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Paste / Edit All", style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(
                            onClick = { showGlobalOffsetBar = !showGlobalOffsetBar },
                            modifier = Modifier.testTag("lrc_studio_offset_toggle")
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Global Offset", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Text(
                        text = "$stampedCount/${drafts.size} synced",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                }

                // Collapsible Global Offset Shift Bar
                AnimatedVisibility(visible = showGlobalOffsetBar) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Shift all synced lines together",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(-500L to "−0.5s", -100L to "−0.1s", 100L to "+0.1s", 500L to "+0.5s").forEach { (delta, label) ->
                                    OutlinedButton(
                                        onClick = {
                                            pushChange(LrcParser.shiftTimestamps(drafts, delta))
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        },
                                        enabled = stampedCount > 0,
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("lrc_studio_global_shift_${delta}")
                                    ) {
                                        Text(label, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = customOffsetInput,
                                    onValueChange = { customOffsetInput = it.filter { ch -> ch.isDigit() || ch == '-' || ch == '+' } },
                                    label = { Text("Custom ms (e.g. -250)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("lrc_studio_custom_offset_input")
                                )
                                Button(
                                    onClick = {
                                        val delta = customOffsetInput.toLongOrNull() ?: return@Button
                                        pushChange(LrcParser.shiftTimestamps(drafts, delta))
                                        customOffsetInput = ""
                                    },
                                    enabled = stampedCount > 0 && customOffsetInput.toLongOrNull() != null,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("lrc_studio_apply_custom_offset")
                                ) {
                                    Text("Apply")
                                }
                            }
                        }
                    }
                }

                // Lyric Lines List
                if (drafts.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Paste raw lyrics to begin tap-syncing.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { showPasteDialog = true },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("lrc_studio_empty_paste_button")
                            ) {
                                Text("Paste Lyrics")
                            }
                        }
                    }
                } else {
                    val safeActive = activeIndex.coerceIn(0, drafts.lastIndex)
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        itemsIndexed(drafts) { index, line ->
                            val isCurrent = index == safeActive
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = when {
                                    isCurrent -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                    line.timestampMs != null -> MaterialTheme.colorScheme.surfaceContainerHigh
                                    else -> MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        activeIndex = index
                                        line.timestampMs?.let { onSeek(it) }
                                    }
                                    .testTag("lrc_studio_line_$index")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = line.timestampMs?.let { LrcParser.formatTag(it) } ?: "[--:--.--]",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (line.timestampMs != null) FontWeight.Bold else FontWeight.Normal,
                                        color = if (line.timestampMs != null) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                        }
                                    )
                                    Text(
                                        text = line.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isCurrent) {
                                        IconButton(
                                            onClick = {
                                                editingLineIndex = index
                                                editingLineText = line.text
                                            },
                                            modifier = Modifier.testTag("lrc_studio_edit_line_button")
                                        ) {
                                            Icon(
                                                Icons.Default.Edit,
                                                contentDescription = "Edit line text",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                val updated = drafts.toMutableList()
                                                updated.add(index + 1, LrcSyncLine(text = "New line", timestampMs = null))
                                                pushChange(updated)
                                                activeIndex = index + 1
                                                editingLineIndex = index + 1
                                                editingLineText = ""
                                            },
                                            modifier = Modifier.testTag("lrc_studio_insert_line_button")
                                        ) {
                                            Icon(
                                                Icons.Default.Add,
                                                contentDescription = "Insert line below",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                val updated = drafts.toMutableList().also { it.removeAt(index) }
                                                pushChange(updated)
                                                activeIndex = index.coerceAtMost((updated.size - 1).coerceAtLeast(0))
                                            },
                                            modifier = Modifier.testTag("lrc_studio_delete_line_button")
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = "Delete line",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Precision Nudge + Stamp Dock
                    HorizontalDivider(color = glassDividerColor())
                    val currentLine = drafts[safeActive]
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(-500L to "−500ms", -100L to "−100ms", 100L to "+100ms", 500L to "+500ms").forEach { (delta, label) ->
                                OutlinedButton(
                                    enabled = currentLine.timestampMs != null,
                                    onClick = {
                                        val oldTs = currentLine.timestampMs ?: return@OutlinedButton
                                        val updated = drafts.toMutableList()
                                        updated[safeActive] = currentLine.copy(timestampMs = (oldTs + delta).coerceAtLeast(0L))
                                        pushChange(updated)
                                        onSeek((oldTs + delta).coerceAtLeast(0L))
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    },
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("lrc_studio_nudge_$delta")
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                            }
                            IconButton(
                                enabled = currentLine.timestampMs != null,
                                onClick = {
                                    val updated = drafts.toMutableList()
                                    updated[safeActive] = currentLine.copy(timestampMs = null)
                                    pushChange(updated)
                                },
                                modifier = Modifier.testTag("lrc_studio_clear_ts_button")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Clear line timestamp")
                            }
                        }

                        Button(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val updated = drafts.toMutableList()
                                updated[safeActive] = updated[safeActive].copy(
                                    timestampMs = currentPositionMs.coerceAtLeast(0L)
                                )
                                pushChange(updated)
                                if (safeActive < drafts.lastIndex) {
                                    activeIndex = safeActive + 1
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("lrc_studio_stamp_button")
                        ) {
                            Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            val btnLabel = if (safeActive < drafts.lastIndex) {
                                "Stamp & Next  •  ${safeActive + 1}/${drafts.size}"
                            } else {
                                "Re-stamp Last Line  •  ${drafts.size}/${drafts.size}"
                            }
                            Text(btnLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showPasteDialog) {
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            title = { Text("Paste or Edit Lyrics") },
            text = {
                OutlinedTextField(
                    value = pasteText,
                    onValueChange = { pasteText = it },
                    placeholder = { Text("Paste plain lyrics or [mm:ss.xx] LRC lines...") },
                    minLines = 7,
                    maxLines = 12,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lrc_studio_paste_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = LrcParser.toSyncDrafts(pasteText)
                        pushChange(parsed)
                        activeIndex = parsed.indexOfFirst { it.timestampMs == null }.let { if (it >= 0) it else 0 }
                        showPasteDialog = false
                    },
                    modifier = Modifier.testTag("lrc_studio_paste_apply_button")
                ) {
                    Text("Load Lines")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasteDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (editingLineIndex != null) {
        val idx = editingLineIndex!!
        AlertDialog(
            onDismissRequest = { editingLineIndex = null },
            title = { Text("Edit Lyric Line ${idx + 1}") },
            text = {
                OutlinedTextField(
                    value = editingLineText,
                    onValueChange = { editingLineText = it },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lrc_studio_edit_line_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = editingLineText.trim()
                        if (cleaned.isNotEmpty() && idx in drafts.indices) {
                            val updated = drafts.toMutableList()
                            updated[idx] = updated[idx].copy(text = cleaned)
                            pushChange(updated)
                        }
                        editingLineIndex = null
                    },
                    modifier = Modifier.testTag("lrc_studio_edit_line_confirm")
                ) {
                    Text("Update")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingLineIndex = null }) { Text("Cancel") }
            }
        )
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text("Discard unsaved timing?") },
            text = { Text("You have unsaved lyric timing changes for \"${track.displayTitle}\".") },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardConfirm = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Discard")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) { Text("Keep Editing") }
            }
        )
    }
}
