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
import com.example.data.power.SmartPlaylistEngine
import com.example.data.power.SmartRule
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
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var matchAll by remember { mutableStateOf(initial?.matchAll ?: true) }
    val rules = remember {
        mutableStateListOf<SmartRule>().apply {
            val decoded = initial?.let { SmartPlaylistEngine.decodeRules(it.rulesJson) }.orEmpty()
            if (decoded.isNotEmpty()) addAll(decoded) else add(SmartRule(SmartRuleField.NEVER_PLAYED))
        }
    }
    var pendingField by remember { mutableStateOf<SmartRuleField?>(null) }
    var pendingValue by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.glassBorderOnly(RoundedCornerShape(24.dp)),
        icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(if (initial == null) "New Smart List" else "Edit Smart List") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Smart List Name") },
                    placeholder = { Text("e.g. Fresh Unplayed Gems") },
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
                    Switch(checked = matchAll, onCheckedChange = { matchAll = it })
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

                Text(
                    text = "ADD RULE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SmartRuleField.entries.forEach { field ->
                        FilterChip(
                            selected = pendingField == field,
                            onClick = {
                                if (field.needsValue) {
                                    pendingField = field
                                    pendingValue = ""
                                } else {
                                    if (rules.none { it.field == field }) {
                                        rules += SmartRule(field)
                                    }
                                    pendingField = null
                                }
                            },
                            label = { Text(field.label, maxLines = 1) }
                        )
                    }
                }

                pendingField?.let { field ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = pendingValue,
                            onValueChange = { pendingValue = it },
                            label = { Text(field.label) },
                            placeholder = { Text(field.placeholder) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                if (pendingValue.isNotBlank()) {
                                    rules += SmartRule(field, pendingValue.trim())
                                    pendingField = null
                                    pendingValue = ""
                                }
                            }
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add rule", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val encoded = SmartPlaylistEngine.encodeRules(rules.toList())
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
