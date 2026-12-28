package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Restore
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.QueueSnapshotEntity
import com.example.data.local.QueueWithTracks
import com.example.data.local.SmartPlaylistEntity
import com.example.data.local.TrackEntity
import com.example.data.power.BeatzBackupPayload
import com.example.data.power.DuplicateGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.example.data.power.SmartPlaylistConfig
import com.example.data.power.SmartPlaylistEngine
import com.example.data.power.SmartPlaylistSort
import com.example.data.power.SmartRule
import com.example.data.power.SmartRuleCategory
import com.example.data.power.SmartRuleField
import com.example.ui.theme.glassBorderOnly
import com.example.ui.theme.glassDialogColor
import com.example.ui.theme.glassDividerColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartPlaylistBuilderDialog(
    initial: SmartPlaylistEntity? = null,
    onSave: (name: String, rulesJson: String, matchAll: Boolean) -> Unit,
    onDismiss: () -> Unit,
    libraryTracks: List<TrackEntity> = emptyList(),
    lyricsTrackIds: Set<Long> = emptySet()
) {
    val initialConfig = remember(initial?.id, initial?.rulesJson) {
        initial?.let { SmartPlaylistEngine.decodeConfig(it.rulesJson) } ?: SmartPlaylistConfig()
    }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var matchAll by remember { mutableStateOf(initial?.matchAll ?: true) }
    var sortOrder by remember { mutableStateOf(initialConfig.sortOrder) }
    var trackLimit by remember { mutableStateOf(initialConfig.trackLimit) }
    val rules = remember {
        mutableStateListOf<SmartRule>().apply {
            if (initialConfig.rules.isNotEmpty()) addAll(initialConfig.rules)
            else add(SmartRule(SmartRuleField.NEVER_PLAYED))
        }
    }
    var pendingField by remember { mutableStateOf<SmartRuleField?>(null) }
    var pendingValue by remember { mutableStateOf("") }

    val liveMatchCount = remember(rules.toList(), matchAll, sortOrder, trackLimit, libraryTracks, lyricsTrackIds) {
        if (libraryTracks.isEmpty()) 0
        else SmartPlaylistEngine.evaluateConfig(
            config = SmartPlaylistConfig(
                rules = rules.toList(),
                sortOrder = sortOrder,
                trackLimit = trackLimit
            ),
            matchAll = matchAll,
            tracks = libraryTracks,
            lyricsTrackIds = lyricsTrackIds
        ).size
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.glassBorderOnly(RoundedCornerShape(24.dp)),
        icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (initial == null) "New Smart List" else "Edit Smart List")
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("smart_list_live_count")
                ) {
                    Text(
                        text = "$liveMatchCount match",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Smart List Name") },
                    placeholder = { Text("e.g. Top Rated Fresh Gems") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_list_name_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (matchAll) "Match ALL rules" else "Match ANY rule",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (matchAll) "Stricter (AND logic)" else "Broader (OR logic)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = matchAll,
                        onCheckedChange = { matchAll = it },
                        modifier = Modifier.testTag("smart_list_match_all_switch")
                    )
                }

                Text(
                    text = "ACTIVE RULES (${rules.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                rules.forEachIndexed { idx, rule ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = rule.summary(),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = { rules.removeAt(idx) },
                            enabled = rules.size > 1
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Remove rule",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = glassDividerColor())

                // Categorized rule chips
                SmartRuleCategory.entries.forEach { category ->
                    val fields = remember(category) {
                        SmartRuleField.entries.filter { it.category == category }
                    }
                    Text(
                        text = category.label.uppercase(Locale.US),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        fields.forEach { field ->
                            FilterChip(
                                selected = pendingField == field,
                                onClick = {
                                    if (field.needsValue) {
                                        pendingField = field
                                        pendingValue = if (field.isRatingStars) "4" else ""
                                    } else {
                                        if (rules.none { it.field == field }) {
                                            rules += SmartRule(field)
                                        }
                                        pendingField = null
                                    }
                                },
                                label = { Text(field.label, maxLines = 1) },
                                modifier = Modifier.testTag("smart_rule_chip_${field.name.lowercase()}")
                            )
                        }
                    }
                }

                // Dynamic value editor for the selected rule field
                pendingField?.let { field ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Configure: ${field.label}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (field.isRatingStars) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                (1..5).forEach { stars ->
                                    FilterChip(
                                        selected = pendingValue == stars.toString(),
                                        onClick = {
                                            rules += SmartRule(field, stars.toString())
                                            pendingField = null
                                            pendingValue = ""
                                        },
                                        label = { Text("${stars}★") },
                                        modifier = Modifier.testTag("smart_rating_preset_$stars")
                                    )
                                }
                            }
                        } else {
                            val quickPresets = when (field) {
                                SmartRuleField.ADDED_WITHIN_DAYS,
                                SmartRuleField.ADDED_OLDER_THAN_DAYS -> listOf("7", "14", "30", "90", "365")
                                SmartRuleField.PLAY_COUNT_AT_LEAST,
                                SmartRuleField.PLAY_COUNT_AT_MOST,
                                SmartRuleField.PLAY_COUNT_EXACT -> listOf("1", "3", "5", "10", "25")
                                else -> emptyList()
                            }
                            if (quickPresets.isNotEmpty()) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    quickPresets.forEach { preset ->
                                        FilterChip(
                                            selected = pendingValue == preset,
                                            onClick = {
                                                rules += SmartRule(field, preset)
                                                pendingField = null
                                                pendingValue = ""
                                            },
                                            label = {
                                                Text(
                                                    if (field == SmartRuleField.ADDED_WITHIN_DAYS ||
                                                        field == SmartRuleField.ADDED_OLDER_THAN_DAYS
                                                    ) "${preset}d" else preset
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = pendingValue,
                                    onValueChange = { input ->
                                        pendingValue = if (field.isNumeric) input.filter { it.isDigit() } else input
                                    },
                                    label = { Text(field.label) },
                                    placeholder = { Text(field.placeholder) },
                                    singleLine = true,
                                    keyboardOptions = if (field.isNumeric) {
                                        KeyboardOptions(keyboardType = KeyboardType.Number)
                                    } else {
                                        KeyboardOptions.Default
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("smart_rule_value_input")
                                )
                                IconButton(
                                    onClick = {
                                        if (pendingValue.isNotBlank()) {
                                            rules += SmartRule(field, pendingValue.trim())
                                            pendingField = null
                                            pendingValue = ""
                                        }
                                    },
                                    modifier = Modifier.testTag("smart_rule_add_confirm_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Add rule", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = glassDividerColor())

                // Output Sort Order
                Text(
                    text = "SORT ORDER",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SmartPlaylistSort.entries.forEach { option ->
                        FilterChip(
                            selected = sortOrder == option,
                            onClick = { sortOrder = option },
                            label = { Text(option.label, maxLines = 1) },
                            modifier = Modifier.testTag("smart_sort_${option.name.lowercase()}")
                        )
                    }
                }

                // Track Limit Cap
                Text(
                    text = "TRACK LIMIT",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(null to "All", 10 to "10", 25 to "25", 50 to "50", 100 to "100").forEach { (cap, label) ->
                        FilterChip(
                            selected = trackLimit == cap,
                            onClick = { trackLimit = cap },
                            label = { Text(label) },
                            modifier = Modifier.testTag("smart_limit_${cap ?: "all"}")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val encoded = SmartPlaylistEngine.encodeConfig(
                        SmartPlaylistConfig(
                            rules = rules.toList(),
                            sortOrder = sortOrder,
                            trackLimit = trackLimit
                        )
                    )
                    onSave(name.trim().ifEmpty { "Smart List" }, encoded, matchAll)
                },
                enabled = rules.isNotEmpty(),
                modifier = Modifier.testTag("smart_list_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun DuplicatesFinderDialog(
    title: String,
    groups: List<DuplicateGroup>,
    onRemoveExtrasFromLibrary: (List<TrackEntity>) -> Unit,
    onRemoveQueueDuplicates: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val totalExtras = groups.sumOf { it.extraTracks.size }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.glassBorderOnly(RoundedCornerShape(24.dp)),
        icon = { Icon(Icons.Default.ContentCopy, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(title) },
        text = {
            if (groups.isEmpty()) {
                Text(
                    text = "Clean library — no duplicate tracks detected.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(
                            text = "Found ${groups.size} group(s) with $totalExtras extra copy(ies). Beatz keeps your favorited, most-played, or longest copy.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(groups, key = { it.key }) { group ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = group.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${group.tracks.size} copies • ${group.reason}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                group.tracks.forEach { t ->
                                    val isKeep = t.id == group.preferredTrack.id
                                    Text(
                                        text = "${if (isKeep) "Keep" else "Extra"}: ${t.folderName} • ${t.fileName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isKeep) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (groups.isNotEmpty()) {
                if (onRemoveQueueDuplicates != null) {
                    Button(onClick = {
                        onRemoveQueueDuplicates()
                        onDismiss()
                    }) { Text("Clean Queue") }
                } else {
                    Button(
                        onClick = {
                            onRemoveExtrasFromLibrary(groups.flatMap { it.extraTracks })
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Remove $totalExtras Extra")
                    }
                }
            } else {
                Button(onClick = onDismiss) { Text("Done") }
            }
        },
        dismissButton = {
            if (groups.isNotEmpty()) {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}

@Composable
fun QueueHistoryDialog(
    snapshots: List<QueueSnapshotEntity>,
    onRestore: (QueueSnapshotEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val formatter = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.glassBorderOnly(RoundedCornerShape(24.dp)),
        icon = { Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Queue Undo History") },
        text = {
            if (snapshots.isEmpty()) {
                Text(
                    text = "Snapshots are captured automatically whenever you clear, remove, dedupe, or replace a queue.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(snapshots, key = { it.id }) { snap ->
                        val count = snap.trackIdsCsv.split(",").count { it.isNotBlank() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .clickable {
                                    onRestore(snap)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${snap.queueName} • ${snap.reason}",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$count track(s) • ${formatter.format(Date(snap.createdAt))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                Icons.Default.Restore,
                                contentDescription = "Restore snapshot",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun MergeQueueDialog(
    sourceQueue: QueueWithTracks,
    otherQueues: List<QueueWithTracks>,
    onMergeInto: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.glassBorderOnly(RoundedCornerShape(24.dp)),
        icon = { Icon(Icons.Default.MergeType, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Merge \"${sourceQueue.queue.name}\"") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Choose a destination queue to append unique tracks into:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                otherQueues.forEach { target ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .clickable {
                                onMergeInto(target.queue.id)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(target.queue.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${target.tracks.size} track(s)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Default.Add, contentDescription = "Merge", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun RestoreBackupDialog(
    payload: BeatzBackupPayload,
    onRestore: (replaceExisting: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val dateStr = remember(payload.exportedAt) {
        SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault()).format(Date(payload.exportedAt))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.glassBorderOnly(RoundedCornerShape(24.dp)),
        icon = { Icon(Icons.Default.Restore, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Restore Beatz Backup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Backup from $dateStr",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = payload.summaryText(),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Merge keeps your current queues/playlists and adds items from the backup. Replace overwrites them with the backup snapshot.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = { onRestore(false) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Merge with Current Data")
                }
                Button(
                    onClick = { onRestore(true) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Replace Existing Data")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
