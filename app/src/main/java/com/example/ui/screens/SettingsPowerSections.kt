package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CrossfeedMode
import com.example.data.local.HeadsetAction
import com.example.data.local.NotificationCustomAction
import com.example.data.local.PlayerQuickAction
import com.example.data.local.RememberPositionMode
import com.example.data.local.ReplayGainMode
import com.example.data.local.WidgetExtraAction
import com.example.data.power.ReplayGainScanState
import com.example.data.preferences.PlayerPreferences
import com.example.ui.BeatzTab
import com.example.ui.theme.glassBorderOnly
import com.example.ui.theme.glassDialogColor
import com.example.ui.theme.glassDividerColor
import com.example.ui.theme.glassPanel

private val FADE_OPTIONS_MS = listOf(0, 200, 400, 700, 1000)
private val MIN_DURATION_OPTIONS_SEC = listOf(0, 15, 30, 60, 120)
private val SKIP_INTERVAL_OPTIONS_SEC = listOf(5, 10, 15, 30)
private val SMART_REWIND_OPTIONS_SEC = listOf(0, 2, 3, 5, 10)
private val SMART_MIN_PAUSE_OPTIONS_SEC = listOf(15, 30, 60, 300)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsPowerSections(
    prefs: PlayerPreferences,
    onSetRememberPositionMode: (String) -> Unit,
    onSetFadeDurationMs: (Int) -> Unit,
    onSetHeadsetActions: (String, String) -> Unit,
    onSetMinTrackDurationSec: (Int) -> Unit,
    onRestoreExcludedFolder: (String) -> Unit,
    onFindLibraryDuplicates: () -> Unit,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onImportM3u: () -> Unit,
    onSetPlayerActionOrder: (String) -> Unit,
    onSetBottomTabConfig: (String, Set<String>) -> Unit,
    onSetNotificationCustomActions: (String) -> Unit,
    onSetWidgetConfig: (String, Boolean) -> Unit,
    onSetSkipIntervalSec: (Int) -> Unit = {},
    onToggleCompactListMode: () -> Unit = {},
    onSetSmartResumeRewindSec: (Int) -> Unit = {},
    onSetSmartResumeMinPauseSec: (Int) -> Unit = {},
    onSetAutoResumeOnLaunch: (Boolean) -> Unit = {},
    onSetKeepPlayingOnQueueSwitch: (Boolean) -> Unit = {},
    replayGainScanState: ReplayGainScanState = ReplayGainScanState(),
    scannedReplayGainCount: Int = 0,
    totalLibraryTrackCount: Int = 0,
    onSetReplayGainMode: (ReplayGainMode) -> Unit = {},
    onSetCrossfeedMode: (CrossfeedMode) -> Unit = {},
    onStartReplayGainScan: (onlyMissing: Boolean) -> Unit = {},
    onCancelReplayGainScan: () -> Unit = {},
    onClearReplayGainData: () -> Unit = {}
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 0. Audiophile DSP: ReplayGain Loudness Scanner & Bauer BS2B Crossfeed
        CollapsibleSettingsCategory(
            title = "Audiophile DSP & ReplayGain",
            subtitle = "$scannedReplayGainCount/$totalLibraryTrackCount tracks measured • Crossfeed ${CrossfeedMode.fromName(prefs.crossfeedMode).label}",
            icon = Icons.Default.Tune,
            testTag = "settings_cat_dsp"
        ) {
            PowerCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("ReplayGain Mode", style = MaterialTheme.typography.titleSmall)
                    val rgMode = ReplayGainMode.fromName(prefs.replayGainMode)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ReplayGainMode.entries.forEach { mode ->
                            FilterChip(
                                selected = rgMode == mode,
                                onClick = { onSetReplayGainMode(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("settings_rg_mode_${mode.name.lowercase()}")
                            )
                        }
                    }

                    HorizontalDivider(color = glassDividerColor())

                    Text("Headphone Crossfeed (BS2B)", style = MaterialTheme.typography.titleSmall)
                    val cfMode = CrossfeedMode.fromName(prefs.crossfeedMode)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        CrossfeedMode.entries.forEach { mode ->
                            FilterChip(
                                selected = cfMode == mode,
                                onClick = { onSetCrossfeedMode(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("settings_cf_mode_${mode.name.lowercase()}")
                            )
                        }
                    }
                    Text(
                        text = cfMode.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    HorizontalDivider(color = glassDividerColor())

                    Text("Library Loudness Scanner", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Reads embedded ReplayGain tags first, then runs offline BS.1770 loudness analysis.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (replayGainScanState.isScanning) {
                        val frac = if (replayGainScanState.totalCount > 0) {
                            (replayGainScanState.scannedCount.toFloat() / replayGainScanState.totalCount.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        LinearProgressIndicator(
                            progress = { frac },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_rg_scan_progress")
                        )
                        Text(
                            text = "${replayGainScanState.scannedCount}/${replayGainScanState.totalCount} • ${replayGainScanState.currentTitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        OutlinedButton(
                            onClick = onCancelReplayGainScan,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_rg_scan_cancel")
                        ) {
                            Text("Cancel Scan")
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onStartReplayGainScan(true) },
                                enabled = totalLibraryTrackCount > 0,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_rg_scan_missing")
                            ) {
                                Text("Scan Missing")
                            }
                            OutlinedButton(
                                onClick = { onStartReplayGainScan(false) },
                                enabled = totalLibraryTrackCount > 0,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_rg_scan_all")
                            ) {
                                Text("Rescan All")
                            }
                        }
                        if (scannedReplayGainCount > 0) {
                            TextButton(
                                onClick = onClearReplayGainData,
                                modifier = Modifier.testTag("settings_rg_clear_button")
                            ) {
                                Text("Clear Measured Loudness ($scannedReplayGainCount)")
                            }
                        }
                    }
                }
            }
        }

        // 1. Playback Precision & Headset Multi-Click
        CollapsibleSettingsCategory(
            title = "Playback & Headset",
            subtitle = "Position memory, fade, smart resume & headset clicks",
            icon = Icons.Default.Headphones,
            testTag = "settings_cat_precision"
        ) {
            PowerCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Per-Song Position Memory", style = MaterialTheme.typography.titleSmall)
                    val curMode = RememberPositionMode.fromName(prefs.rememberPositionMode)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        RememberPositionMode.entries.forEach { mode ->
                            FilterChip(
                                selected = curMode == mode,
                                onClick = { onSetRememberPositionMode(mode.name) },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    Text(
                        text = curMode.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    HorizontalDivider(color = glassDividerColor())

                    Text("Smart Resume Rewind", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Automatically jump back a few seconds after a pause so you never lose context.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SMART_REWIND_OPTIONS_SEC) { sec ->
                            FilterChip(
                                selected = prefs.smartResumeRewindSec == sec,
                                onClick = { onSetSmartResumeRewindSec(sec) },
                                label = { Text(if (sec == 0) "Off" else "-${sec}s") },
                                modifier = Modifier.testTag("settings_smart_rewind_${sec}")
                            )
                        }
                    }
                    if (prefs.smartResumeRewindSec > 0) {
                        Text(
                            text = "Trigger after paused for at least:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(SMART_MIN_PAUSE_OPTIONS_SEC) { sec ->
                                val lbl = when (sec) {
                                    60 -> "1m"
                                    300 -> "5m"
                                    else -> "${sec}s"
                                }
                                FilterChip(
                                    selected = prefs.smartResumeMinPauseSec == sec,
                                    onClick = { onSetSmartResumeMinPauseSec(sec) },
                                    label = { Text(lbl) },
                                    modifier = Modifier.testTag("settings_smart_min_pause_${sec}")
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Auto-Resume on App Launch", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Start active queue from its saved position when opened",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.autoResumeOnLaunch,
                            onCheckedChange = onSetAutoResumeOnLaunch,
                            modifier = Modifier.testTag("settings_auto_resume_launch_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Keep Playing on Queue Switch", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Resume the next queue immediately if music is already playing",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.keepPlayingOnQueueSwitch,
                            onCheckedChange = onSetKeepPlayingOnQueueSwitch,
                            modifier = Modifier.testTag("settings_keep_playing_queue_switch")
                        )
                    }

                    HorizontalDivider(color = glassDividerColor())

                    Text("Smooth Fade on Play / Pause", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(FADE_OPTIONS_MS) { ms ->
                            FilterChip(
                                selected = prefs.fadeDurationMs == ms,
                                onClick = { onSetFadeDurationMs(ms) },
                                label = { Text(if (ms == 0) "Off" else "${ms}ms") }
                            )
                        }
                    }

                    HorizontalDivider(color = glassDividerColor())

                    Text("Skip Backward / Forward Interval", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SKIP_INTERVAL_OPTIONS_SEC) { sec ->
                            FilterChip(
                                selected = prefs.skipIntervalSeconds == sec,
                                onClick = { onSetSkipIntervalSec(sec) },
                                label = { Text("${sec}s") },
                                modifier = Modifier.testTag("settings_skip_interval_${sec}")
                            )
                        }
                    }

                    HorizontalDivider(color = glassDividerColor())

                    val doubleAct = HeadsetAction.fromName(prefs.headsetDoubleClickAction, HeadsetAction.NEXT)
                    val tripleAct = HeadsetAction.fromName(prefs.headsetTripleClickAction, HeadsetAction.PREVIOUS)
                    HeadsetActionPickerRow(
                        label = "Double-click earphone button",
                        selected = doubleAct,
                        onSelect = { onSetHeadsetActions(it.name, tripleAct.name) }
                    )
                    HeadsetActionPickerRow(
                        label = "Triple-click earphone button",
                        selected = tripleAct,
                        onSelect = { onSetHeadsetActions(doubleAct.name, it.name) }
                    )
                }
            }
        }

        // 2. Library Filters & Duplicates
        CollapsibleSettingsCategory(
            title = "Filters & Hygiene",
            subtitle = "Short clip filter, hidden folders & duplicate finder",
            icon = Icons.Default.FilterAlt,
            testTag = "settings_cat_filters"
        ) {
            PowerCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Ignore Short Audio Clips", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(MIN_DURATION_OPTIONS_SEC) { sec ->
                            val lbl = when (sec) {
                                0 -> "Off"
                                120 -> "2m"
                                else -> "${sec}s"
                            }
                            FilterChip(
                                selected = prefs.minTrackDurationSec == sec,
                                onClick = { onSetMinTrackDurationSec(sec) },
                                label = { Text(lbl) }
                            )
                        }
                    }

                    HorizontalDivider(color = glassDividerColor())

                    Text(
                        text = "Hidden / Excluded Folders (${prefs.excludedFolders.size})",
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (prefs.excludedFolders.isEmpty()) {
                        Text(
                            text = "No hidden folders. Open any folder and tap the hide icon to exclude ringtones or voice memos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        prefs.excludedFolders.sorted().forEach { path ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.VisibilityOff, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = path,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { onRestoreExcludedFolder(path) }) {
                                    Icon(Icons.Default.Visibility, contentDescription = "Restore folder", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = glassDividerColor())

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onFindLibraryDuplicates)
                            .padding(vertical = 4.dp)
                            .testTag("settings_find_duplicates_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Find Duplicate Tracks", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Detect matching songs across your library",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // 3. Backup & M3U Portability
        CollapsibleSettingsCategory(
            title = "Backup & Portability",
            subtitle = "Export/restore JSON backups & import M3U playlists",
            icon = Icons.Default.Backup,
            testTag = "settings_cat_backup"
        ) {
            PowerCard {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    PowerActionRow(
                        icon = Icons.Default.FileDownload,
                        title = "Export Full Backup (.json)",
                        subtitle = "Save queues, playlists, smart lists, lyrics, bookmarks & Wrap history",
                        testTag = "settings_export_backup_row",
                        onClick = onExportBackup
                    )
                    HorizontalDivider(color = glassDividerColor())
                    PowerActionRow(
                        icon = Icons.Default.Restore,
                        title = "Restore Backup (.json)",
                        subtitle = "Merge or replace from a local Beatz backup file",
                        testTag = "settings_restore_backup_row",
                        onClick = onRestoreBackup
                    )
                    HorizontalDivider(color = glassDividerColor())
                    PowerActionRow(
                        icon = Icons.Default.FileUpload,
                        title = "Import M3U / M3U8 Playlist",
                        subtitle = "Match playlist tracks against your local Beatz library",
                        testTag = "settings_import_m3u_row",
                        onClick = onImportM3u
                    )
                }
            }
        }

        // 4. Player, Tabs, Notification & Widget Customization
        CollapsibleSettingsCategory(
            title = "Customization",
            subtitle = "List density, quick actions, tabs, notification & widget",
            icon = Icons.Default.Tune,
            testTag = "settings_cat_custom"
        ) {
            PowerCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Compact Track Lists", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Fit more songs per screen with tighter rows",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.compactListMode,
                            onCheckedChange = { onToggleCompactListMode() },
                            modifier = Modifier.testTag("settings_compact_list_switch")
                        )
                    }

                    HorizontalDivider(color = glassDividerColor())

                    // Player quick actions (up to 4)
                    val selectedQuick = PlayerQuickAction.parseList(prefs.playerActionOrder)
                    Text("Now Playing Quick Buttons (${selectedQuick.size}/4)", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PlayerQuickAction.entries.forEach { act ->
                            val isSelected = act in selectedQuick
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    val next = if (isSelected) {
                                        if (selectedQuick.size > 1) selectedQuick - act else selectedQuick
                                    } else {
                                        if (selectedQuick.size < 4) selectedQuick + act else selectedQuick
                                    }
                                    onSetPlayerActionOrder(next.joinToString(",") { it.name })
                                },
                                label = { Text(act.label) }
                            )
                        }
                    }

                    HorizontalDivider(color = glassDividerColor())

                    // Bottom tabs order & visibility
                    val orderedTabs = remember(prefs.bottomTabOrder) {
                        val parsed = prefs.bottomTabOrder.split(",").mapNotNull { token ->
                            BeatzTab.entries.firstOrNull { it.name == token.trim() }
                        }.distinct()
                        val missing = BeatzTab.entries.filterNot { it in parsed }
                        parsed + missing
                    }
                    val hiddenTabs = prefs.hiddenBottomTabs
                    Text("Bottom Navigation Tabs (min 2 visible)", style = MaterialTheme.typography.titleSmall)
                    orderedTabs.forEachIndexed { index, tab ->
                        val isHidden = tab.name in hiddenTabs
                        val visibleCount = orderedTabs.count { it.name !in hiddenTabs }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isHidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    val mut = orderedTabs.toMutableList()
                                    mut.add(index - 1, mut.removeAt(index))
                                    onSetBottomTabConfig(mut.joinToString(",") { it.name }, hiddenTabs)
                                },
                                enabled = index > 0
                            ) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "Move tab up", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = {
                                    val mut = orderedTabs.toMutableList()
                                    mut.add(index + 1, mut.removeAt(index))
                                    onSetBottomTabConfig(mut.joinToString(",") { it.name }, hiddenTabs)
                                },
                                enabled = index < orderedTabs.lastIndex
                            ) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "Move tab down", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = {
                                    val nextHidden = if (isHidden) hiddenTabs - tab.name
                                    else if (visibleCount > 2) hiddenTabs + tab.name
                                    else hiddenTabs
                                    onSetBottomTabConfig(orderedTabs.joinToString(",") { it.name }, nextHidden)
                                }
                            ) {
                                Icon(
                                    imageVector = if (isHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (isHidden) "Show tab" else "Hide tab",
                                    tint = if (isHidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = glassDividerColor())

                    // Notification custom actions (up to 2)
                    val notifActs = NotificationCustomAction.parseList(prefs.notificationCustomActions)
                    Text("Notification Extra Buttons (${notifActs.size}/2)", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        NotificationCustomAction.entries.forEach { act ->
                            val isSelected = act in notifActs
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    val next = if (isSelected) notifActs - act
                                    else if (notifActs.size < 2) notifActs + act
                                    else notifActs
                                    onSetNotificationCustomActions(next.joinToString(",") { it.name })
                                },
                                label = { Text(act.label) }
                            )
                        }
                    }

                    HorizontalDivider(color = glassDividerColor())

                    // Home-screen widget customization
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Widgets, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Text("Home Screen Widget", style = MaterialTheme.typography.titleSmall)
                    }
                    val widgetAct = WidgetExtraAction.fromName(prefs.widgetExtraAction)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        WidgetExtraAction.entries.forEach { act ->
                            FilterChip(
                                selected = widgetAct == act,
                                onClick = { onSetWidgetConfig(act.name, prefs.widgetShowQueueName) },
                                label = { Text(act.label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Show active queue name on widget", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = prefs.widgetShowQueueName,
                            onCheckedChange = { onSetWidgetConfig(widgetAct.name, it) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeadsetActionPickerRow(
    label: String,
    selected: HeadsetAction,
    onSelect: (HeadsetAction) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(selected.label, maxLines = 1)
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.glassBorderOnly(RoundedCornerShape(8.dp))
            ) {
                HeadsetAction.entries.forEach { act ->
                    DropdownMenuItem(
                        text = { Text(act.label) },
                        onClick = {
                            expanded = false
                            onSelect(act)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PowerActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PowerSectionHeader(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(horizontal = 4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun PowerCard(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .glassPanel(
                shape = RoundedCornerShape(16.dp),
                fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
    ) {
        content()
    }
}
