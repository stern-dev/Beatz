package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.AudioDeviceCategory
import com.example.data.local.AudioDeviceProfileCodec
import com.example.data.local.CrossfeedMode
import com.example.data.local.DeviceAudioProfile
import com.example.data.local.EqPreset
import com.example.data.local.PlaylistWithTracks
import com.example.data.local.QueueWithTracks
import com.example.data.local.ReplayGainMode
import com.example.data.local.SleepTimerState
import com.example.data.local.TrackBookmarkEntity
import com.example.data.local.TrackEntity
import com.example.data.lyrics.LrcParser
import com.example.data.power.ReplayGainScanner
import com.example.ui.theme.glassContainerColor
import com.example.ui.theme.glassDialogColor
import com.example.ui.theme.glassDividerColor
import com.example.ui.theme.glassPanel
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Box
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.example.data.power.AudioInfoInspector
import com.example.data.power.AudioTechnicalInfo
import com.example.playback.LiveAudioSpectrum
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun EqualizerDialog(
    enabled: Boolean,
    activePreset: EqPreset,
    bandGainsDb: List<Float>,
    bassBoostStrength: Int,
    virtualizerStrength: Int,
    loudnessGainMb: Int,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onBandChange: (Int, Float) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit,
    onLoudnessChange: (Int) -> Unit,
    onDismiss: () -> Unit,
    preampDb: Float = 0f,
    audioBalance: Float = 0f,
    monoAudioEnabled: Boolean = false,
    onAudioPrecisionChange: (preampDb: Float, balance: Float, mono: Boolean) -> Unit = { _, _, _ -> },
    autoSwitchByDevice: Boolean = true,
    activeDeviceKey: String = AudioDeviceProfileCodec.KEY_SPEAKER,
    activeDeviceName: String = AudioDeviceProfileCodec.NAME_SPEAKER,
    deviceProfiles: List<DeviceAudioProfile> = emptyList(),
    onToggleAutoSwitchByDevice: (Boolean) -> Unit = {},
    onUpdateDeviceProfile: (DeviceAudioProfile) -> Unit = {},
    onResetDeviceProfile: (String) -> Unit = {},
    onDeleteDeviceProfile: (String) -> Unit = {},
    initialDeviceKey: String? = null,
    currentTrack: TrackEntity? = null,
    replayGainMode: ReplayGainMode = ReplayGainMode.OFF,
    replayGainPreampDb: Float = 0f,
    replayGainPreventClipping: Boolean = true,
    crossfeedMode: CrossfeedMode = CrossfeedMode.OFF,
    onReplayGainChange: (ReplayGainMode, Float, Boolean) -> Unit = { _, _, _ -> },
    onCrossfeedChange: (CrossfeedMode) -> Unit = {},
    onScanCurrentTrackLoudness: (TrackEntity) -> Unit = {}
) {
    var editingDeviceKey by remember(initialDeviceKey, activeDeviceKey) {
        mutableStateOf(initialDeviceKey ?: activeDeviceKey)
    }
    val selectedProfile = remember(autoSwitchByDevice, editingDeviceKey, deviceProfiles, activeDeviceKey) {
        if (autoSwitchByDevice && deviceProfiles.isNotEmpty()) {
            deviceProfiles.firstOrNull { it.key == editingDeviceKey }
                ?: deviceProfiles.firstOrNull { it.key == activeDeviceKey }
                ?: deviceProfiles.first()
        } else {
            null
        }
    }
    val isEditingConnected = selectedProfile == null || selectedProfile.key == activeDeviceKey

    val shownEnabled = selectedProfile?.eqEnabled ?: enabled
    val shownPreset = selectedProfile?.eqPreset ?: activePreset
    val shownBands = selectedProfile?.bandsDb ?: bandGainsDb
    val shownBass = selectedProfile?.bassBoost ?: bassBoostStrength
    val shownVirt = selectedProfile?.virtualizer ?: virtualizerStrength
    val shownLoud = selectedProfile?.loudnessMb ?: loudnessGainMb
    val shownPreamp = selectedProfile?.preampDb ?: preampDb
    val shownBalance = selectedProfile?.balance ?: audioBalance
    val shownMono = selectedProfile?.monoEnabled ?: monoAudioEnabled

    val applyToggleEnabled: (Boolean) -> Unit = { next ->
        if (selectedProfile != null) {
            onUpdateDeviceProfile(selectedProfile.copy(eqEnabled = next))
        } else {
            onToggleEnabled(next)
        }
    }
    val applySelectPreset: (EqPreset) -> Unit = { preset ->
        if (selectedProfile != null) {
            onUpdateDeviceProfile(
                selectedProfile.copy(eqEnabled = true, presetName = preset.name, bandsDb = preset.gainsDb)
            )
        } else {
            onSelectPreset(preset)
        }
    }
    val applyBandChange: (Int, Float) -> Unit = { idx, gain ->
        if (selectedProfile != null) {
            val nextBands = selectedProfile.bandsDb.toMutableList()
            while (nextBands.size < 5) nextBands.add(0f)
            nextBands[idx] = gain.coerceIn(-12f, 12f)
            onUpdateDeviceProfile(
                selectedProfile.copy(eqEnabled = true, presetName = EqPreset.CUSTOM.name, bandsDb = nextBands)
            )
        } else {
            onBandChange(idx, gain)
        }
    }
    val applyBassChange: (Int) -> Unit = { strength ->
        if (selectedProfile != null) {
            onUpdateDeviceProfile(selectedProfile.copy(eqEnabled = true, bassBoost = strength.coerceIn(0, 1000)))
        } else {
            onBassBoostChange(strength)
        }
    }
    val applyVirtChange: (Int) -> Unit = { strength ->
        if (selectedProfile != null) {
            onUpdateDeviceProfile(selectedProfile.copy(eqEnabled = true, virtualizer = strength.coerceIn(0, 1000)))
        } else {
            onVirtualizerChange(strength)
        }
    }
    val applyLoudChange: (Int) -> Unit = { gainMb ->
        if (selectedProfile != null) {
            onUpdateDeviceProfile(selectedProfile.copy(eqEnabled = true, loudnessMb = gainMb.coerceIn(0, 1000)))
        } else {
            onLoudnessChange(gainMb)
        }
    }
    val applyPrecisionChange: (Float, Float, Boolean) -> Unit = { nextPreamp, nextBal, nextMono ->
        if (selectedProfile != null) {
            onUpdateDeviceProfile(
                selectedProfile.copy(
                    preampDb = nextPreamp.coerceIn(-12f, 12f),
                    balance = nextBal.coerceIn(-1f, 1f),
                    monoEnabled = nextMono
                )
            )
        } else {
            onAudioPrecisionChange(nextPreamp, nextBal, nextMono)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainer),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("5-Band Equalizer", style = MaterialTheme.typography.titleLarge)
                }
                Switch(
                    checked = shownEnabled,
                    onCheckedChange = applyToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("eq_enable_switch")
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Borderless Output Device Profile Selector Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val badgeIcon = when (selectedProfile?.category) {
                                    AudioDeviceCategory.BLUETOOTH -> Icons.Default.BluetoothAudio
                                    AudioDeviceCategory.WIRED -> Icons.Default.Headphones
                                    else -> when (activeDeviceKey) {
                                        AudioDeviceProfileCodec.KEY_WIRED -> Icons.Default.Headphones
                                        AudioDeviceProfileCodec.KEY_SPEAKER -> Icons.Default.VolumeUp
                                        else -> Icons.Default.BluetoothAudio
                                    }
                                }
                                Icon(
                                    imageVector = badgeIcon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = if (autoSwitchByDevice) {
                                            if (isEditingConnected) "Connected · ${selectedProfile?.displayName ?: activeDeviceName}"
                                            else "Editing · ${selectedProfile?.displayName ?: activeDeviceName}"
                                        } else {
                                            "Auto-switch off"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (autoSwitchByDevice) {
                                            if (isEditingConnected) "Device profile overrides queue EQ"
                                            else "Saved offline · tap ${activeDeviceName} to return"
                                        } else {
                                            "Using manual / per-queue EQ"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = autoSwitchByDevice,
                                onCheckedChange = { next ->
                                    onToggleAutoSwitchByDevice(next)
                                    if (next) editingDeviceKey = activeDeviceKey
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("eq_auto_switch_device_switch")
                            )
                        }

                        if (autoSwitchByDevice && deviceProfiles.isNotEmpty()) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = PaddingValues(vertical = 2.dp)
                            ) {
                                items(deviceProfiles, key = { it.key }) { profile ->
                                    val isSelected = selectedProfile?.key == profile.key
                                    val isConnected = profile.key == activeDeviceKey
                                    val chipIcon = when (profile.category) {
                                        AudioDeviceCategory.BLUETOOTH -> Icons.Default.BluetoothAudio
                                        AudioDeviceCategory.WIRED -> Icons.Default.Headphones
                                        AudioDeviceCategory.SPEAKER -> Icons.Default.VolumeUp
                                    }
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { editingDeviceKey = profile.key },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = chipIcon,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = if (isConnected) "${profile.displayName} •" else profile.displayName,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        border = null,
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                                        ),
                                        modifier = Modifier.testTag("eq_device_chip_${profile.key}")
                                    )
                                }
                            }

                            if (selectedProfile != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = { onResetDeviceProfile(selectedProfile.key) },
                                        modifier = Modifier.testTag("eq_reset_device_profile_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Reset", style = MaterialTheme.typography.labelSmall)
                                    }
                                    if (selectedProfile.category == AudioDeviceCategory.BLUETOOTH && !isEditingConnected) {
                                        TextButton(
                                            onClick = {
                                                val keyToRemove = selectedProfile.key
                                                editingDeviceKey = activeDeviceKey
                                                onDeleteDeviceProfile(keyToRemove)
                                            },
                                            modifier = Modifier.testTag("eq_delete_device_profile_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Remove", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    modifier = Modifier.testTag("eq_preset_row")
                ) {
                    items(EqPreset.entries) { preset ->
                        FilterChip(
                            selected = shownPreset == preset,
                            onClick = { applySelectPreset(preset) },
                            label = { Text(preset.displayName, style = MaterialTheme.typography.labelSmall) },
                            border = null,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("eq_preset_chip_${preset.name.lowercase()}")
                        )
                    }
                }
                if (shownPreset.description.isNotBlank()) {
                    Text(
                        text = "${shownPreset.displayName} • ${shownPreset.description}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("eq_preset_description")
                    )
                }

                // Interactive Frequency Response Curve
                InteractiveEqCurve(
                    enabled = shownEnabled,
                    bandGainsDb = shownBands,
                    onBandTapSet = applyBandChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .testTag("eq_curve_canvas")
                )

                HorizontalDivider(color = glassDividerColor())

                EqPreset.BAND_LABELS.forEachIndexed { idx, label ->
                    val gain = shownBands.getOrElse(idx) { 0f }
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = String.format(Locale.US, "%+.1f dB", gain),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (shownEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Slider(
                            value = gain,
                            onValueChange = { applyBandChange(idx, it) },
                            valueRange = -12f..12f,
                            enabled = shownEnabled,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                            )
                        )
                    }
                }

                HorizontalDivider(color = glassDividerColor())

                // Bass Boost Control
                val bassPercent = (shownBass / 10f).roundToInt()
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Bass Boost",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$bassPercent%",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (shownEnabled && bassPercent > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Slider(
                        value = shownBass.toFloat(),
                        onValueChange = { applyBassChange(it.roundToInt()) },
                        valueRange = 0f..1000f,
                        enabled = shownEnabled,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.testTag("eq_bass_boost_slider")
                    )
                }

                // Virtualizer Control
                val virtPercent = (shownVirt / 10f).roundToInt()
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Virtualizer (3D Space)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$virtPercent%",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (shownEnabled && virtPercent > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Slider(
                        value = shownVirt.toFloat(),
                        onValueChange = { applyVirtChange(it.roundToInt()) },
                        valueRange = 0f..1000f,
                        enabled = shownEnabled,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.testTag("eq_virtualizer_slider")
                    )
                }

                // Loudness Boost Control
                val loudnessDb = shownLoud / 100f
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Loudness Boost",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = String.format(Locale.US, "+%.1f dB", loudnessDb),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (shownEnabled && shownLoud > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Slider(
                        value = shownLoud.toFloat(),
                        onValueChange = { applyLoudChange(it.roundToInt()) },
                        valueRange = 0f..1000f,
                        enabled = shownEnabled,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.testTag("eq_loudness_slider")
                    )
                }

                HorizontalDivider(color = glassDividerColor())

                Text(
                    text = "Precision Output (Always Active)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                // Preamp Gain (-12..+12 dB) with live soft-limiter gain-reduction meter
                var displayedGrDb by remember { mutableFloatStateOf(0f) }
                LaunchedEffect(Unit) {
                    while (true) {
                        val raw = LiveAudioSpectrum.readFreshLimiterReductionDb(maxAgeMs = 500L)
                        displayedGrDb = if (raw >= displayedGrDb) {
                            displayedGrDb + (raw - displayedGrDb) * 0.65f
                        } else {
                            val next = displayedGrDb + (raw - displayedGrDb) * 0.22f
                            if (next < 0.04f) 0f else next
                        }
                        delay(50L)
                    }
                }
                val isLimiting = displayedGrDb >= 0.1f
                val isHeavyLimiting = displayedGrDb > 4.0f
                val meterContainerColor by animateColorAsState(
                    targetValue = when {
                        isHeavyLimiting -> MaterialTheme.colorScheme.errorContainer
                        isLimiting -> MaterialTheme.colorScheme.tertiaryContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    label = "limiter_meter_container"
                )
                val meterAccentColor by animateColorAsState(
                    targetValue = when {
                        isHeavyLimiting -> MaterialTheme.colorScheme.error
                        isLimiting -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    },
                    label = "limiter_meter_accent"
                )
                val meterTextColor by animateColorAsState(
                    targetValue = when {
                        isHeavyLimiting -> MaterialTheme.colorScheme.onErrorContainer
                        isLimiting -> MaterialTheme.colorScheme.onTertiaryContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    label = "limiter_meter_text"
                )
                val meterFraction = (displayedGrDb / 9f).coerceIn(0f, 1f)

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Preamp Gain",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = String.format(Locale.US, "%+.1f dB", shownPreamp),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (kotlin.math.abs(shownPreamp) > 0.05f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (kotlin.math.abs(shownPreamp) > 0.05f) {
                                TextButton(onClick = { applyPrecisionChange(0f, shownBalance, shownMono) }) {
                                    Text("Reset", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    Surface(
                        color = meterContainerColor,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 2.dp)
                            .testTag("eq_limiter_meter")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(meterAccentColor)
                            )
                            Text(
                                text = if (isLimiting) {
                                    String.format(Locale.US, "Limiting -%.1f dB", displayedGrDb)
                                } else {
                                    "Limiter ready"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = meterTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Box(
                                modifier = Modifier
                                    .width(84.dp)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (meterFraction > 0.005f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(meterFraction)
                                            .height(3.dp)
                                            .clip(CircleShape)
                                            .background(meterAccentColor)
                                    )
                                }
                            }
                        }
                    }
                    Slider(
                        value = shownPreamp,
                        onValueChange = { applyPrecisionChange(it, shownBalance, shownMono) },
                        valueRange = -12f..12f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.testTag("eq_preamp_slider")
                    )
                }

                // L/R Stereo Balance
                val balanceLabel = when {
                    shownBalance < -0.05f -> "L ${(shownBalance * -100f).roundToInt()}%"
                    shownBalance > 0.05f -> "R ${(shownBalance * 100f).roundToInt()}%"
                    else -> "Center"
                }
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "L / R Balance",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = balanceLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (kotlin.math.abs(shownBalance) > 0.05f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (kotlin.math.abs(shownBalance) > 0.05f) {
                                TextButton(onClick = { applyPrecisionChange(shownPreamp, 0f, shownMono) }) {
                                    Text("Center", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    Slider(
                        value = shownBalance,
                        onValueChange = {
                            val snapped = if (kotlin.math.abs(it) < 0.05f) 0f else it
                            applyPrecisionChange(shownPreamp, snapped, shownMono)
                        },
                        valueRange = -1f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.testTag("eq_balance_slider")
                    )
                }

                // Stereo-to-Mono Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Mono Audio",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Sum left & right channels equally",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = shownMono,
                        onCheckedChange = { applyPrecisionChange(shownPreamp, shownBalance, it) },
                        modifier = Modifier.testTag("eq_mono_switch")
                    )
                }

                HorizontalDivider(color = glassDividerColor())

                // ReplayGain Loudness Normalization
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ReplayGain Loudness",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Target -18.0 LUFS for consistent volume",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val appliedGainDb = ReplayGainScanner.resolveGainDb(
                            track = currentTrack,
                            mode = replayGainMode,
                            rgPreampDb = replayGainPreampDb,
                            preventClipping = replayGainPreventClipping
                        )
                        val hasTrackRg = currentTrack?.replayGainTrackDb != null || currentTrack?.replayGainAlbumDb != null
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (replayGainMode != ReplayGainMode.OFF && hasTrackRg) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.testTag("eq_replaygain_badge")
                        ) {
                            Text(
                                text = when {
                                    currentTrack == null -> "No track"
                                    !hasTrackRg -> "Unscanned"
                                    replayGainMode == ReplayGainMode.OFF -> String.format(Locale.US, "%+.1f dB", currentTrack.replayGainTrackDb ?: 0f)
                                    else -> String.format(Locale.US, "%+.1f dB", appliedGainDb)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (replayGainMode != ReplayGainMode.OFF && hasTrackRg) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReplayGainMode.entries.forEach { mode ->
                            FilterChip(
                                selected = replayGainMode == mode,
                                onClick = { onReplayGainChange(mode, replayGainPreampDb, replayGainPreventClipping) },
                                label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("eq_replaygain_mode_${mode.name.lowercase()}")
                            )
                        }
                    }

                    if (replayGainMode != ReplayGainMode.OFF) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "RG Preamp",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = String.format(Locale.US, "%+.1f dB", replayGainPreampDb),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = replayGainPreampDb,
                            onValueChange = { onReplayGainChange(replayGainMode, it, replayGainPreventClipping) },
                            valueRange = -6f..6f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.testTag("eq_replaygain_preamp_slider")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Prevent clipping (peak guard)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = replayGainPreventClipping,
                                onCheckedChange = { onReplayGainChange(replayGainMode, replayGainPreampDb, it) },
                                modifier = Modifier.testTag("eq_replaygain_clip_switch")
                            )
                        }
                    }

                    if (currentTrack != null && currentTrack.replayGainTrackDb == null) {
                        TextButton(
                            onClick = { onScanCurrentTrackLoudness(currentTrack) },
                            modifier = Modifier.testTag("eq_replaygain_measure_button")
                        ) {
                            Text("Measure current track loudness", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                HorizontalDivider(color = glassDividerColor())

                // Bauer BS2B Headphone Crossfeed
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Headphone Crossfeed",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = crossfeedMode.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CrossfeedMode.entries.forEach { mode ->
                            FilterChip(
                                selected = crossfeedMode == mode,
                                onClick = { onCrossfeedChange(mode) },
                                label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
                                modifier = Modifier.testTag("eq_crossfeed_${mode.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Done")
            }
        }
    )
}

@Composable
private fun InteractiveEqCurve(
    enabled: Boolean,
    bandGainsDb: List<Float>,
    onBandTapSet: (Int, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val lineColor = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val fillTop = if (enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f) else Color.Transparent
    val zeroLineColor = MaterialTheme.colorScheme.outlineVariant

    Canvas(
        modifier = modifier.pointerInput(enabled) {
            detectTapGestures { offset ->
                if (!enabled) return@detectTapGestures
                val padX = 18.dp.toPx()
                val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                val step = usableW / 4f
                val bandIdx = ((offset.x - padX) / step).roundToInt().coerceIn(0, 4)
                val padY = 14.dp.toPx()
                val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
                val normY = ((offset.y - padY) / usableH).coerceIn(0f, 1f)
                val gainDb = (1f - normY) * 24f - 12f
                onBandTapSet(bandIdx, gainDb)
            }
        }
    ) {
        val padX = 18.dp.toPx()
        val padY = 14.dp.toPx()
        val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
        val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
        val zeroY = padY + usableH / 2f

        // 0dB reference line
        drawLine(
            color = zeroLineColor,
            start = Offset(padX, zeroY),
            end = Offset(size.width - padX, zeroY),
            strokeWidth = 1.dp.toPx()
        )

        val points = (0..4).map { idx ->
            val x = padX + (usableW / 4f) * idx
            val gain = bandGainsDb.getOrElse(idx) { 0f }.coerceIn(-12f, 12f)
            val norm = (gain + 12f) / 24f
            val y = padY + usableH * (1f - norm)
            Offset(x, y)
        }

        val curvePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.lastIndex) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val midX = (p0.x + p1.x) / 2f
                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(curvePath)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }

        if (enabled) {
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(fillTop, Color.Transparent),
                    startY = 0f,
                    endY = size.height
                )
            )
        }

        drawPath(
            path = curvePath,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        points.forEach { pt ->
            drawCircle(color = lineColor, radius = 4.5.dp.toPx(), center = pt)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepTimerDialog(
    state: SleepTimerState,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfTrack: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onSelectTracks: (Int) -> Unit = {},
    onToggleFadeOut: () -> Unit = {}
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainer),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sleep Timer", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.isActive) {
                    val statusText = when {
                        state.stopAfterCurrentTrack -> "Will pause when the current song finishes"
                        state.remainingTracks > 0 -> "Will pause after ${state.remainingTracks} track(s)"
                        else -> "Remaining: ${LrcParser.formatDuration(state.remainingSeconds * 1000L)}"
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                listOf(15, 30, 60).forEach { mins ->
                    Surface(
                        onClick = {
                            onSelectMinutes(mins)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = glassContainerColor(MaterialTheme.colorScheme.surfaceContainerHigh, strong = true),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("$mins minutes", style = MaterialTheme.typography.bodyLarge)
                            if (state.label == "${mins}m" && state.remainingSeconds > 0L) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                Surface(
                    onClick = {
                        onSelectEndOfTrack()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = glassContainerColor(MaterialTheme.colorScheme.surfaceContainerHigh, strong = true),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Stop after current song", style = MaterialTheme.typography.bodyLarge)
                        if (state.stopAfterCurrentTrack) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                HorizontalDivider(color = glassDividerColor())

                Text(
                    text = "Pause after N tracks",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(2, 3, 5, 10, 15, 20).forEach { count ->
                        FilterChip(
                            selected = state.remainingTracks == count,
                            onClick = {
                                onSelectTracks(count)
                                onDismiss()
                            },
                            label = { Text("$count") },
                            modifier = Modifier.testTag("sleep_tracks_chip_$count")
                        )
                    }
                }

                HorizontalDivider(color = glassDividerColor())

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Gentle fade-out", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Softly lower volume in the last 8 seconds",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.fadeOutEnabled,
                        onCheckedChange = { onToggleFadeOut() },
                        modifier = Modifier.testTag("sleep_fade_out_switch")
                    )
                }
            }
        },
        dismissButton = {
            if (state.isActive) {
                TextButton(onClick = {
                    onCancel()
                    onDismiss()
                }) {
                    Text("Turn Off", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
fun EditInfoDialog(
    track: TrackEntity,
    onSave: (title: String?, artist: String?, album: String?) -> Unit,
    onSaveExtended: ((title: String?, artist: String?, album: String?, genre: String?, year: Int?, trackNumber: Int?, albumArtist: String?) -> Unit)? = null,
    onPickCoverArt: (Uri) -> Unit,
    onDismiss: () -> Unit,
    onSetRating: ((Int) -> Unit)? = null,
    onResetCoverArt: (() -> Unit)? = null
) {
    var title by remember(track.id) { mutableStateOf(track.displayTitle) }
    var artist by remember(track.id) { mutableStateOf(track.displayArtist) }
    var album by remember(track.id) { mutableStateOf(track.displayAlbum) }
    var showMoreTags by remember(track.id) {
        mutableStateOf(
            track.displayGenre.isNotBlank() ||
                track.displayYear != null ||
                track.displayTrackNumber != null ||
                track.displayAlbumArtist.isNotBlank()
        )
    }
    var genre by remember(track.id) { mutableStateOf(track.displayGenre) }
    var yearText by remember(track.id) { mutableStateOf(track.displayYear?.toString().orEmpty()) }
    var trackNumText by remember(track.id) { mutableStateOf(track.displayTrackNumber?.toString().orEmpty()) }
    var albumArtist by remember(track.id) { mutableStateOf(track.displayAlbumArtist) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickCoverArt(uri)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainer),
        title = { Text("Edit Track Info", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val hasCustomCover = track.artworkUri?.contains("/custom_${track.id}_") == true
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArtworkImage(
                        artworkUri = track.artworkUri,
                        initials = track.initials,
                        contentDescription = "Track cover preview",
                        size = 56.dp,
                        cornerRadius = 10.dp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("edit_info_pick_art_button")
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pick Cover Art")
                        }
                        if (hasCustomCover && onResetCoverArt != null) {
                            TextButton(
                                onClick = onResetCoverArt,
                                modifier = Modifier.testTag("edit_info_reset_art_button")
                            ) {
                                Text("Reset Cover", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                if (onSetRating != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (track.rating > 0) "Rating (${track.rating}★)" else "Rating",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            (1..5).forEach { star ->
                                IconButton(
                                    onClick = {
                                        val next = if (track.rating == star) 0 else star
                                        onSetRating(next)
                                    },
                                    modifier = Modifier.testTag("edit_info_rate_star_$star")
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
                    }
                }

                Text(
                    text = "Saved locally in Beatz without modifying the original audio file.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_info_title_input")
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text("Artist") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_info_artist_input")
                )
                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it },
                    label = { Text("Album") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_info_album_input")
                )

                TextButton(
                    onClick = { showMoreTags = !showMoreTags },
                    modifier = Modifier.testTag("edit_info_more_tags_toggle")
                ) {
                    Text(if (showMoreTags) "Hide More Tags" else "More Tags (Genre, Year, Track #, Album Artist)")
                }

                if (showMoreTags) {
                    OutlinedTextField(
                        value = genre,
                        onValueChange = { genre = it },
                        label = { Text("Genre") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_info_genre_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = yearText,
                            onValueChange = { yearText = it.filter { ch -> ch.isDigit() }.take(4) },
                            label = { Text("Year") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("edit_info_year_input")
                        )
                        OutlinedTextField(
                            value = trackNumText,
                            onValueChange = { trackNumText = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("Track #") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("edit_info_tracknum_input")
                        )
                    }
                    OutlinedTextField(
                        value = albumArtist,
                        onValueChange = { albumArtist = it },
                        label = { Text("Album Artist") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_info_album_artist_input")
                    )
                }
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = {
                        if (onSaveExtended != null) {
                            onSaveExtended(null, null, null, null, null, null, null)
                        } else {
                            onSave(null, null, null)
                        }
                        onDismiss()
                    },
                    modifier = Modifier.testTag("edit_info_reset_tags_button")
                ) {
                    Text("Reset Tags", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (onSaveExtended != null) {
                        onSaveExtended(
                            title,
                            artist,
                            album,
                            genre.trim().ifEmpty { null },
                            yearText.toIntOrNull(),
                            trackNumText.toIntOrNull(),
                            albumArtist.trim().ifEmpty { null }
                        )
                    } else {
                        onSave(title, artist, album)
                    }
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("edit_info_save_button")
            ) {
                Text("Save")
            }
        }
    )
}

@Composable
fun EditLyricsDialog(
    trackTitle: String,
    initialRawLrc: String,
    currentPositionMs: Long,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    isPlaying: Boolean = false,
    onTogglePlay: () -> Unit = {},
    onSeek: (Long) -> Unit = {},
    onOpenFullStudio: ((String) -> Unit)? = null
) {
    var rawText by remember(trackTitle, initialRawLrc) { mutableStateOf(initialRawLrc) }
    var syncMode by remember { mutableStateOf(false) }
    var syncDrafts by remember(trackTitle, initialRawLrc) {
        mutableStateOf(LrcParser.toSyncDrafts(initialRawLrc))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainer),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Edit Synced Lyrics", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = trackTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !syncMode,
                        onClick = {
                            if (syncMode) {
                                rawText = LrcParser.serializeSyncDrafts(syncDrafts)
                                syncMode = false
                            }
                        },
                        label = { Text("Text") },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_lyrics_mode_text")
                    )
                    FilterChip(
                        selected = syncMode,
                        onClick = {
                            if (!syncMode) {
                                syncDrafts = LrcParser.toSyncDrafts(rawText)
                                syncMode = true
                            }
                        },
                        label = { Text("Live Sync") },
                        leadingIcon = { Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_lyrics_mode_sync")
                    )
                }

                if (onOpenFullStudio != null) {
                    OutlinedButton(
                        onClick = {
                            val currentRaw = if (syncMode) LrcParser.serializeSyncDrafts(syncDrafts) else rawText
                            onOpenFullStudio(currentRaw)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_lyrics_open_studio_button")
                    ) {
                        Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Full-Screen Sync Studio")
                    }
                }

                if (syncMode) {
                    LyricsLiveSyncBody(
                        drafts = syncDrafts,
                        currentPositionMs = currentPositionMs,
                        isPlaying = isPlaying,
                        onTogglePlay = onTogglePlay,
                        onSeek = onSeek,
                        onDraftsChange = { syncDrafts = it }
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Format: [mm:ss.xx] Lyric line",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = {
                            val tag = LrcParser.formatTag(currentPositionMs)
                            rawText = if (rawText.isEmpty() || rawText.endsWith("\n")) {
                                "$rawText$tag "
                            } else {
                                "$rawText\n$tag "
                            }
                        }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = LrcParser.formatTag(currentPositionMs),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    OutlinedTextField(
                        value = rawText,
                        onValueChange = { rawText = it },
                        placeholder = { Text("Paste plain lyrics or [00:04.00] First line...") },
                        textStyle = MaterialTheme.typography.labelMedium,
                        minLines = 6,
                        maxLines = 10,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_lyrics_input")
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
                    val output = if (syncMode) LrcParser.serializeSyncDrafts(syncDrafts) else rawText
                    onSave(output)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("edit_lyrics_save_button")
            ) {
                Text("Save")
            }
        }
    )
}

@Composable
fun TextPromptDialog(
    title: String,
    label: String,
    initialValue: String = "",
    confirmLabel: String = "Save",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember(title, initialValue) { mutableStateOf(initialValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainer),
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("text_prompt_input")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (text.trim().isNotEmpty()) {
                        onConfirm(text.trim())
                        onDismiss()
                    }
                },
                enabled = text.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("text_prompt_confirm_button")
            ) {
                Text(confirmLabel)
            }
        }
    )
}

@Composable
fun QueuePickerDialog(
    queues: List<QueueWithTracks>,
    title: String = "Add to Queue",
    onSelectQueue: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainer),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                items(queues, key = { it.queue.id }) { q ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectQueue(q.queue.id)
                                onDismiss()
                            }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(q.queue.name, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = "${q.tracks.size} tracks",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(color = glassDividerColor())
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun PlaylistPickerDialog(
    playlists: List<PlaylistWithTracks>,
    title: String = "Add to Playlist",
    onSelectPlaylist: (Long) -> Unit,
    onCreateNew: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainer),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column {
                if (playlists.isEmpty()) {
                    Text(
                        text = "No playlists yet. Create one to organize your tracks.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                        items(playlists, key = { it.playlist.id }) { p ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectPlaylist(p.playlist.id)
                                        onDismiss()
                                    }
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(p.playlist.name, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = "${p.tracks.size} tracks",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            HorizontalDivider(color = glassDividerColor())
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(onClick = {
                    onDismiss()
                    onCreateNew()
                }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Create New Playlist")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun BookmarksDialog(
    trackTitle: String,
    currentPositionMs: Long,
    bookmarks: List<TrackBookmarkEntity>,
    onAddBookmark: (positionMs: Long, note: String) -> Unit,
    onJumpTo: (positionMs: Long) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainer),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Bookmarks", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = trackTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note at ${LrcParser.formatDuration(currentPositionMs)}") },
                    placeholder = { Text("e.g., Guitar solo, key quote...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bookmark_note_input")
                )
                Button(
                    onClick = {
                        onAddBookmark(currentPositionMs, note.trim().ifEmpty { "Bookmark" })
                        note = ""
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("add_bookmark_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Bookmark (${LrcParser.formatDuration(currentPositionMs)})")
                }

                HorizontalDivider(color = glassDividerColor())

                if (bookmarks.isEmpty()) {
                    Text(
                        text = "No bookmarks on this track yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                        items(bookmarks, key = { it.id }) { mark ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onJumpTo(mark.positionMs)
                                        onDismiss()
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = LrcParser.formatDuration(mark.positionMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = mark.note,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2
                                )
                                IconButton(
                                    onClick = { onDeleteBookmark(mark.id) },
                                    modifier = Modifier.testTag("delete_bookmark_${mark.id}")
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete bookmark",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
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
fun BatchEditTagsDialog(
    trackCount: Int,
    onSave: (artist: String?, album: String?) -> Unit,
    onSaveExtended: ((artist: String?, album: String?, genre: String?, year: Int?, albumArtist: String?) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var artist by remember { mutableStateOf("") }
    var album by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("") }
    var yearText by remember { mutableStateOf("") }
    var albumArtist by remember { mutableStateOf("") }
    val hasChanges = artist.trim().isNotEmpty() || album.trim().isNotEmpty() ||
        genre.trim().isNotEmpty() || yearText.toIntOrNull() != null || albumArtist.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainer),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Edit Tags ($trackCount)", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Update tags for all $trackCount selected track(s). Leave a field blank to keep existing values.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text("Artist (leave blank to keep)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("batch_edit_artist_input")
                )
                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it },
                    label = { Text("Album (leave blank to keep)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("batch_edit_album_input")
                )
                OutlinedTextField(
                    value = genre,
                    onValueChange = { genre = it },
                    label = { Text("Genre (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = yearText,
                        onValueChange = { yearText = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("Year") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = albumArtist,
                        onValueChange = { albumArtist = it },
                        label = { Text("Album Artist") },
                        singleLine = true,
                        modifier = Modifier.weight(1.6f)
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
                    if (onSaveExtended != null) {
                        onSaveExtended(
                            artist.trim().ifEmpty { null },
                            album.trim().ifEmpty { null },
                            genre.trim().ifEmpty { null },
                            yearText.toIntOrNull(),
                            albumArtist.trim().ifEmpty { null }
                        )
                    } else {
                        onSave(artist.trim().ifEmpty { null }, album.trim().ifEmpty { null })
                    }
                    onDismiss()
                },
                enabled = hasChanges,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("batch_edit_save_button")
            ) {
                Text("Apply")
            }
        }
    )
}

@Composable
fun ConfirmDeleteTracksDialog(
    trackCount: Int,
    singleTrackTitle: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainer),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (trackCount == 1) "Delete Track?" else "Delete $trackCount Tracks?",
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Text(
                text = if (trackCount == 1 && !singleTrackTitle.isNullOrBlank()) {
                    "Remove \"$singleTrackTitle\" from your Beatz library, queues, and playlists? Your original audio file on device storage will remain untouched."
                } else {
                    "Remove $trackCount selected tracks from your Beatz library, queues, and playlists? Original audio files on device storage remain untouched."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("confirm_delete_tracks_button")
            ) {
                Text("Delete")
            }
        }
    )
}

@Composable
fun ShareLyricQuoteDialog(
    initialQuote: String,
    trackTitle: String,
    artist: String,
    accentColor: Color,
    onShare: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var quoteText by remember(initialQuote) { mutableStateOf(initialQuote) }
    val bgColor = MaterialTheme.colorScheme.surfaceContainerLowest
    val inkColor = MaterialTheme.colorScheme.onSurface

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainer),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Share, contentDescription = null, tint = accentColor)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Share Lyric Quote", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Live mini preview of the exported card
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
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "“",
                            style = MaterialTheme.typography.displaySmall,
                            color = accentColor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = quoteText.ifBlank { "Your lyric quote preview..." },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = inkColor,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                        HorizontalDivider(
                            color = accentColor.copy(alpha = 0.55f),
                            modifier = Modifier.width(42.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = trackTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = inkColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = artist,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = inkColor.copy(alpha = 0.7f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "BEATZ",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = quoteText,
                    onValueChange = { quoteText = it },
                    label = { Text("Lyric text") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("share_lyric_quote_input")
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = quoteText.trim()
                    if (trimmed.isNotEmpty()) {
                        onShare(trimmed)
                        onDismiss()
                    }
                },
                enabled = quoteText.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("share_lyric_quote_confirm_button")
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share Image")
            }
        }
    )
}

@Composable
fun AudioDetailsDialog(
    track: TrackEntity,
    onDismiss: () -> Unit,
    rawLyrics: String? = null
) {
    val context = LocalContext.current
    var techInfo by remember(track.id) { mutableStateOf<AudioTechnicalInfo?>(null) }
    var pathCopied by remember(track.id) { mutableStateOf(false) }

    LaunchedEffect(track.id, track.contentUri) {
        techInfo = AudioInfoInspector.inspect(context, track)
    }

    val lyricsStatus = remember(rawLyrics) {
        val text = rawLyrics.orEmpty()
        if (text.isBlank()) {
            "None"
        } else {
            val parsed = LrcParser.parse(text)
            if (parsed.isNotEmpty()) {
                "Synced lyrics (${parsed.size} lines)"
            } else {
                val plainLines = text.lines().count { it.isNotBlank() }
                "Plain lyrics ($plainLines lines)"
            }
        }
    }

    val lastPlayedText = remember(track.lastPlayedAt) {
        if (track.lastPlayedAt > 0L) {
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(Date(track.lastPlayedAt))
        } else {
            "Never"
        }
    }

    val displayPath = techInfo?.locationLabel ?: "${track.folderPath}/${track.fileName}".trimStart('/')

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glassDialogColor(MaterialTheme.colorScheme.surfaceContainer),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("File & Audio Info", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ArtworkImage(
                        artworkUri = track.artworkUri,
                        initials = track.initials,
                        contentDescription = "",
                        size = 48.dp,
                        cornerRadius = 10.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.displayTitle,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${track.displayArtist} • ${track.displayAlbum}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                HorizontalDivider(color = glassDividerColor())

                val info = techInfo
                if (info == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Inspecting audio header…", style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    InfoDetailRow("Format", info.formatLabel)
                    InfoDetailRow("Codec / MIME", info.codecLabel)
                    InfoDetailRow("Bitrate", info.bitrateLabel)
                    InfoDetailRow("Sample Rate", info.sampleRateLabel)
                    InfoDetailRow("Channels", info.channelsLabel)
                    InfoDetailRow("File Size", info.fileSizeLabel)
                    if (info.cueSegmentLabel != null) {
                        InfoDetailRow("CUE Track", "Virtual split (lossless)")
                        InfoDetailRow("Segment", info.cueSegmentLabel)
                    }
                    InfoDetailRow("Cover Art", info.embeddedCoverLabel)
                    InfoDetailRow("Lyrics", lyricsStatus)
                    InfoDetailRow("Location", info.locationLabel)
                }

                HorizontalDivider(color = glassDividerColor())

                InfoDetailRow("Duration", LrcParser.formatDuration(track.durationMs))
                if (track.displayGenre.isNotBlank()) InfoDetailRow("Genre", track.displayGenre)
                track.displayYear?.let { InfoDetailRow("Year", it.toString()) }
                track.displayTrackNumber?.let { InfoDetailRow("Track #", it.toString()) }
                InfoDetailRow("Play Count", "${track.playCount}")
                if (track.rating in 1..5) InfoDetailRow("Rating", "${"★".repeat(track.rating)}${"☆".repeat(5 - track.rating)} (${track.rating}/5)")
                InfoDetailRow("Last Played", lastPlayedText)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText("Audio File Path", displayPath))
                    pathCopied = true
                },
                modifier = Modifier.testTag("audio_info_copy_path_button")
            ) {
                Icon(
                    imageVector = if (pathCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (pathCopied) "Copied" else "Copy Path")
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("audio_info_close_button")
            ) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun InfoDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(96.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}
