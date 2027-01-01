package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Album
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.AppTheme
import com.example.ui.theme.GlassAmbientBackdrop
import com.example.ui.theme.VisualizerColorTheme
import com.example.ui.theme.VisualizerGradient
import com.example.ui.theme.glassBarColor
import com.example.ui.theme.glassContainerColor
import com.example.ui.theme.glassDividerColor
import com.example.ui.theme.glassPanel
import com.example.ui.theme.rememberArtworkPalette
import kotlin.math.abs

private val SETTINGS_CROSSFADE_OPTIONS = listOf(0, 2, 4, 6, 8)
private val SETTINGS_SPEED_OPTIONS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
private val SETTINGS_PITCH_OPTIONS = listOf(0.75f, 0.9f, 1.0f, 1.1f, 1.25f, 1.5f)

data class BeatzStatsSummary(
    val totalTracks: Int,
    val favoritesCount: Int,
    val totalPlays: Int,
    val queuesCount: Int,
    val maxQueues: Int,
    val syncedLyricsCount: Int,
    val bookmarksCount: Int,
    val savedFoldersCount: Int
)

@Composable
fun SettingsScreen(
    selectedTheme: AppTheme,
    amoledBlackEnabled: Boolean,
    glassmorphismEnabled: Boolean,
    vinylArtworkStyle: Boolean,
    volumeNormalizationEnabled: Boolean,
    pauseOnDisconnect: Boolean,
    resumeOnConnect: Boolean,
    autoRescanOnLaunch: Boolean,
    crossfadeSeconds: Int,
    skipSilenceEnabled: Boolean,
    playbackSpeed: Float,
    playbackPitch: Float,
    eqEnabled: Boolean,
    stats: BeatzStatsSummary,
    onSelectTheme: (AppTheme) -> Unit,
    onToggleAmoledBlack: () -> Unit,
    onToggleGlassmorphism: () -> Unit,
    onToggleVinylArtwork: () -> Unit,
    onToggleVolumeNormalization: () -> Unit,
    onTogglePauseOnDisconnect: () -> Unit,
    onToggleResumeOnConnect: () -> Unit,
    onToggleAutoRescanOnLaunch: () -> Unit,
    onRemoveMissingFiles: () -> Unit,
    onSelectCrossfade: (Int) -> Unit,
    onToggleSkipSilence: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSelectPitch: (Float) -> Unit,
    onOpenEqualizer: () -> Unit,
    onRescanFolders: () -> Unit,
    onImportFolder: () -> Unit,
    onImportFiles: () -> Unit,
    onLoadDemoTracks: () -> Unit,
    onOpenWrap: () -> Unit = {},
    hasAudioPermission: Boolean = false,
    onScanDeviceMusic: () -> Unit = {},
    eqProfilesSummary: String = "",
    onOpenEqProfiles: () -> Unit = {},
    visualizerTheme: VisualizerColorTheme = VisualizerColorTheme.ARTWORK_VIVID,
    currentArtworkUri: String? = null,
    onSelectVisualizerTheme: (VisualizerColorTheme) -> Unit = {},
    powerSectionsContent: (@Composable () -> Unit)? = null,
    onDismiss: () -> Unit
) {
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
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("settings_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Close settings",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Settings",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .align(Alignment.TopCenter),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. APPEARANCE & THEMES
                    item {
                        val appearanceSummary = buildList {
                            add(selectedTheme.displayName)
                            if (amoledBlackEnabled && selectedTheme.isDark) add("AMOLED")
                            if (glassmorphismEnabled) add("Glass")
                            if (vinylArtworkStyle) add("Vinyl")
                            if (visualizerTheme != VisualizerColorTheme.ARTWORK_VIVID) add(visualizerTheme.displayName)
                        }.joinToString(" • ")
                        CollapsibleSettingsCategory(
                            title = "Appearance",
                            subtitle = appearanceSummary,
                            icon = Icons.Default.Palette,
                            initiallyExpanded = true,
                            testTag = "settings_cat_appearance"
                        ) {
                            SettingsCard {
                                Column(
                                    modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Color Theme",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(AppTheme.entries) { theme ->
                                            ThemeSwatchCard(
                                                theme = theme,
                                                selected = theme == selectedTheme,
                                                onClick = { onSelectTheme(theme) }
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = glassDividerColor())
                                    val amoledApplies = selectedTheme.isDark
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .alpha(if (amoledApplies) 1f else 0.55f)
                                            .clickable(enabled = amoledApplies, onClick = onToggleAmoledBlack)
                                            .padding(horizontal = 16.dp, vertical = 10.dp)
                                            .testTag("settings_amoled_row"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Contrast,
                                            contentDescription = null,
                                            tint = if (amoledApplies && amoledBlackEnabled) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Pure AMOLED Black",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = if (amoledApplies) "True #000000 background for dark themes"
                                                else "Applies to dark themes only",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = amoledBlackEnabled && amoledApplies,
                                            onCheckedChange = { if (amoledApplies) onToggleAmoledBlack() },
                                            enabled = amoledApplies,
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                                checkedTrackColor = MaterialTheme.colorScheme.primary
                                            ),
                                            modifier = Modifier.testTag("settings_amoled_switch")
                                        )
                                    }
                                    HorizontalDivider(color = glassDividerColor())
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(onClick = onToggleGlassmorphism)
                                            .padding(horizontal = 16.dp, vertical = 10.dp)
                                            .testTag("settings_glass_row"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = if (glassmorphismEnabled) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Glassmorphism",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Frosted translucent panes & ambient glow",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = glassmorphismEnabled,
                                            onCheckedChange = { onToggleGlassmorphism() },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                                checkedTrackColor = MaterialTheme.colorScheme.primary
                                            ),
                                            modifier = Modifier.testTag("settings_glass_switch")
                                        )
                                    }
                                    HorizontalDivider(color = glassDividerColor())
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(onClick = onToggleVinylArtwork)
                                            .padding(horizontal = 16.dp, vertical = 10.dp)
                                            .testTag("settings_vinyl_row"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Album,
                                            contentDescription = null,
                                            tint = if (vinylArtworkStyle) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Spinning Vinyl Artwork",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Rotating grooved disc with center art label",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = vinylArtworkStyle,
                                            onCheckedChange = { onToggleVinylArtwork() },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                                checkedTrackColor = MaterialTheme.colorScheme.primary
                                            ),
                                            modifier = Modifier.testTag("settings_vinyl_switch")
                                        )
                                    }
                                    HorizontalDivider(color = glassDividerColor())
                                    val previewPalette = rememberArtworkPalette(
                                        artworkUri = currentArtworkUri,
                                        fallbackPrimary = MaterialTheme.colorScheme.primary,
                                        fallbackSecondary = MaterialTheme.colorScheme.tertiary
                                    )
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp, bottom = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "Visualizer Palette",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Dynamic gradients from current cover art",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.testTag("settings_visualizer_theme_row")
                                        ) {
                                            items(VisualizerColorTheme.entries) { preset ->
                                                VisualizerSwatchCard(
                                                    preset = preset,
                                                    gradient = remember(preset, previewPalette) {
                                                        preset.resolveGradient(previewPalette)
                                                    },
                                                    selected = preset == visualizerTheme,
                                                    onClick = { onSelectVisualizerTheme(preset) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. AUDIO ENGINE
                    item {
                        val audioSummary = buildList {
                            add(if (crossfadeSeconds == 0) "No crossfade" else "Crossfade ${crossfadeSeconds}s")
                            add("${playbackSpeed}× speed")
                            if (eqEnabled) add("EQ on")
                        }.joinToString(" • ")
                        CollapsibleSettingsCategory(
                            title = "Audio Engine",
                            subtitle = audioSummary,
                            icon = Icons.Default.GraphicEq,
                            testTag = "settings_cat_audio"
                        ) {
                            SettingsCard {
                                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                                    // Crossfade
                                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Crossfade",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = if (crossfadeSeconds == 0) "Off" else "${crossfadeSeconds}s",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (crossfadeSeconds > 0) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(SETTINGS_CROSSFADE_OPTIONS) { sec ->
                                                FilterChip(
                                                    selected = crossfadeSeconds == sec,
                                                    onClick = { onSelectCrossfade(sec) },
                                                    label = { Text(if (sec == 0) "Off" else "${sec}s") },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                                    ),
                                                    modifier = Modifier.testTag("settings_crossfade_$sec")
                                                )
                                            }
                                        }
                                    }

                                    HorizontalDivider(color = glassDividerColor())

                                    // Skip Silence
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(onClick = onToggleSkipSilence)
                                            .padding(horizontal = 16.dp, vertical = 10.dp)
                                            .testTag("settings_skip_silence_row"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Skip Silence",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Trim quiet gaps in podcasts and voice notes",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = skipSilenceEnabled,
                                            onCheckedChange = { onToggleSkipSilence() },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                                checkedTrackColor = MaterialTheme.colorScheme.primary
                                            ),
                                            modifier = Modifier.testTag("settings_skip_silence_switch")
                                        )
                                    }

                                    HorizontalDivider(color = glassDividerColor())

                                    // Volume Normalization
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(onClick = onToggleVolumeNormalization)
                                            .padding(horizontal = 16.dp, vertical = 10.dp)
                                            .testTag("settings_normalization_row"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.VolumeUp,
                                            contentDescription = null,
                                            tint = if (volumeNormalizationEnabled) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Volume Normalization",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Smoothly balance loud and quiet tracks",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = volumeNormalizationEnabled,
                                            onCheckedChange = { onToggleVolumeNormalization() },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                                checkedTrackColor = MaterialTheme.colorScheme.primary
                                            ),
                                            modifier = Modifier.testTag("settings_normalization_switch")
                                        )
                                    }

                                    HorizontalDivider(color = glassDividerColor())

                                    // Pause on Headset Disconnect
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(onClick = onTogglePauseOnDisconnect)
                                            .padding(horizontal = 16.dp, vertical = 10.dp)
                                            .testTag("settings_pause_disconnect_row"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Headphones,
                                            contentDescription = null,
                                            tint = if (pauseOnDisconnect) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Pause on Disconnect",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Auto-pause when headphones unplug or disconnect",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = pauseOnDisconnect,
                                            onCheckedChange = { onTogglePauseOnDisconnect() },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                                checkedTrackColor = MaterialTheme.colorScheme.primary
                                            ),
                                            modifier = Modifier.testTag("settings_pause_disconnect_switch")
                                        )
                                    }

                                    HorizontalDivider(color = glassDividerColor())

                                    // Auto-Resume on Headset Connect
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(onClick = onToggleResumeOnConnect)
                                            .padding(horizontal = 16.dp, vertical = 10.dp)
                                            .testTag("settings_resume_connect_row"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Headphones,
                                            contentDescription = null,
                                            tint = if (resumeOnConnect) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Resume on Connect",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Resume playback when headphones reconnect",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = resumeOnConnect,
                                            onCheckedChange = { onToggleResumeOnConnect() },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                                checkedTrackColor = MaterialTheme.colorScheme.primary
                                            ),
                                            modifier = Modifier.testTag("settings_resume_connect_switch")
                                        )
                                    }

                                    HorizontalDivider(color = glassDividerColor())

                                    // Speed
                                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Playback Speed",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${playbackSpeed}x",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (abs(playbackSpeed - 1.0f) > 0.02f) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(SETTINGS_SPEED_OPTIONS) { speed ->
                                                FilterChip(
                                                    selected = abs(playbackSpeed - speed) < 0.02f,
                                                    onClick = { onSelectSpeed(speed) },
                                                    label = { Text("${speed}x") },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                                    )
                                                )
                                            }
                                        }
                                    }

                                    HorizontalDivider(color = glassDividerColor())

                                    // Pitch
                                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Playback Pitch",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${playbackPitch}x",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (abs(playbackPitch - 1.0f) > 0.02f) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(SETTINGS_PITCH_OPTIONS) { pitch ->
                                                FilterChip(
                                                    selected = abs(playbackPitch - pitch) < 0.02f,
                                                    onClick = { onSelectPitch(pitch) },
                                                    label = { Text("${pitch}x") },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                                    )
                                                )
                                            }
                                        }
                                    }

                                    HorizontalDivider(color = glassDividerColor())

                                    // Equalizer shortcut
                                    SettingsActionRow(
                                        icon = Icons.Default.GraphicEq,
                                        title = "Equalizer & Effects",
                                        subtitle = if (eqEnabled) "Active • 5-band EQ, Bass Boost, Virtualizer & Loudness"
                                        else "5-band EQ, Bass Boost, Virtualizer & Loudness",
                                        highlight = eqEnabled,
                                        onClick = onOpenEqualizer,
                                        modifier = Modifier.testTag("settings_open_eq_row")
                                    )

                                    HorizontalDivider(color = glassDividerColor())

                                    // Dedicated Equalizer Profiles screen shortcut
                                    SettingsActionRow(
                                        icon = Icons.Default.Headphones,
                                        title = "Equalizer Profiles",
                                        subtitle = eqProfilesSummary.ifBlank {
                                            "Manage, rename & backup per-device EQ profiles"
                                        },
                                        onClick = onOpenEqProfiles,
                                        modifier = Modifier.testTag("settings_open_eq_profiles_row")
                                    )
                                }
                            }
                        }
                    }

                    // 3. LIBRARY MANAGEMENT
                    item {
                        CollapsibleSettingsCategory(
                            title = "Library Management",
                            subtitle = "${stats.totalTracks} tracks • ${stats.savedFoldersCount} linked folders",
                            icon = Icons.Default.CreateNewFolder,
                            testTag = "settings_cat_library"
                        ) {
                            SettingsCard {
                                Column {
                                    SettingsActionRow(
                                        icon = Icons.Default.Refresh,
                                        title = "Rescan Saved Folders",
                                        subtitle = when {
                                            hasAudioPermission && stats.savedFoldersCount > 0 ->
                                                "Device audio + ${stats.savedFoldersCount} linked subfolder(s)"
                                            hasAudioPermission -> "Check device folders for new audio"
                                            stats.savedFoldersCount > 0 -> "${stats.savedFoldersCount} saved folder(s) linked"
                                            else -> "No folders saved yet"
                                        },
                                        enabled = stats.savedFoldersCount > 0 || hasAudioPermission,
                                        onClick = {
                                            onRescanFolders()
                                            onDismiss()
                                        },
                                        modifier = Modifier.testTag("settings_rescan_folders_row")
                                    )
                                    HorizontalDivider(color = glassDividerColor())
                                    SettingsActionRow(
                                        icon = Icons.Default.FolderOpen,
                                        title = "Scan Device Music",
                                        subtitle = "Find audio in all folders, including Downloads",
                                        onClick = {
                                            onDismiss()
                                            onScanDeviceMusic()
                                        },
                                        modifier = Modifier.testTag("settings_scan_device_music_row")
                                    )
                                    HorizontalDivider(color = glassDividerColor())
                                    SettingsActionRow(
                                        icon = Icons.Default.CreateNewFolder,
                                        title = "Pick Subfolder (+ .lrc)",
                                        subtitle = "Select an allowed subfolder to auto-match .lrc lyrics",
                                        onClick = {
                                            onDismiss()
                                            onImportFolder()
                                        },
                                        modifier = Modifier.testTag("settings_import_folder_row")
                                    )
                                    HorizontalDivider(color = glassDividerColor())
                                    SettingsActionRow(
                                        icon = Icons.Default.AudioFile,
                                        title = "Add Audio Files",
                                        subtitle = "Pick individual MP3, FLAC, WAV, OGG, or M4A files",
                                        onClick = {
                                            onDismiss()
                                            onImportFiles()
                                        },
                                        modifier = Modifier.testTag("settings_import_files_row")
                                    )
                                    HorizontalDivider(color = glassDividerColor())
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(onClick = onToggleAutoRescanOnLaunch)
                                            .padding(horizontal = 16.dp, vertical = 10.dp)
                                            .testTag("settings_auto_rescan_row"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = null,
                                            tint = if (autoRescanOnLaunch) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Auto-Rescan on Launch",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Quietly check saved folders for new audio on start",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = autoRescanOnLaunch,
                                            onCheckedChange = { onToggleAutoRescanOnLaunch() },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                                checkedTrackColor = MaterialTheme.colorScheme.primary
                                            ),
                                            modifier = Modifier.testTag("settings_auto_rescan_switch")
                                        )
                                    }
                                    HorizontalDivider(color = glassDividerColor())
                                    SettingsActionRow(
                                        icon = Icons.Default.DeleteSweep,
                                        title = "Remove Missing Files",
                                        subtitle = "Clean up broken or deleted audio entries",
                                        enabled = stats.totalTracks > 0,
                                        onClick = {
                                            onRemoveMissingFiles()
                                        },
                                        modifier = Modifier.testTag("settings_remove_missing_row")
                                    )
                                    HorizontalDivider(color = glassDividerColor())
                                    SettingsActionRow(
                                        icon = Icons.Default.MusicNote,
                                        title = "Load Demo Tracks",
                                        subtitle = "Add bundled offline audio loops with synced lyrics",
                                        onClick = {
                                            onLoadDemoTracks()
                                            onDismiss()
                                        },
                                        modifier = Modifier.testTag("settings_load_demo_row")
                                    )
                                }
                            }
                        }
                    }

                    // 4. PLAYBACK STATS & APP INFO
                    item {
                        CollapsibleSettingsCategory(
                            title = "Stats & About",
                            subtitle = "${stats.favoritesCount} favorites • ${stats.queuesCount} queues • Beatz v1.0",
                            icon = Icons.Default.Shield,
                            testTag = "settings_cat_stats"
                        ) {
                            SettingsCard {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        StatTile(
                                            icon = Icons.Default.MusicNote,
                                            label = "Tracks",
                                            value = stats.totalTracks.toString(),
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatTile(
                                            icon = Icons.Default.Favorite,
                                            label = "Favorites",
                                            value = stats.favoritesCount.toString(),
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatTile(
                                            icon = Icons.Default.PlayArrow,
                                            label = "Plays",
                                            value = stats.totalPlays.toString(),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        StatTile(
                                            icon = Icons.Default.QueueMusic,
                                            label = "Queues",
                                            value = "${stats.queuesCount}/${stats.maxQueues}",
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatTile(
                                            icon = Icons.Default.Lyrics,
                                            label = "LRC Files",
                                            value = stats.syncedLyricsCount.toString(),
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatTile(
                                            icon = Icons.Default.Bookmark,
                                            label = "Marks",
                                            value = stats.bookmarksCount.toString(),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    HorizontalDivider(color = glassDividerColor())

                                    SettingsActionRow(
                                        icon = Icons.Default.AutoAwesome,
                                        title = "Monthly & Yearly Wrap",
                                        subtitle = "Explore your listening recap, streaks & top tracks",
                                        highlight = true,
                                        onClick = {
                                            onDismiss()
                                            onOpenWrap()
                                        },
                                        modifier = Modifier.testTag("settings_open_wrap_row")
                                    )

                                    HorizontalDivider(color = glassDividerColor())

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(R.drawable.ic_beatz_foreground),
                                            contentDescription = "Beatz app logo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .graphicsLayer {
                                                    scaleX = 1.10f
                                                    scaleY = 1.10f
                                                }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Beatz v1.0",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "100% Offline • Local Storage Only • Zero Tracking",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (powerSectionsContent != null) {
                        item { powerSectionsContent() }
                    }

                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }
            }
        }
    }
    }
}

@Composable
internal fun CollapsibleSettingsCategory(
    title: String,
    subtitle: String,
    icon: ImageVector,
    initiallyExpanded: Boolean = false,
    testTag: String = "",
    content: @Composable () -> Unit
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val chevronRotation by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "cat_chevron_$title"
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            onClick = { expanded = !expanded },
            shape = RoundedCornerShape(16.dp),
            color = glassContainerColor(
                if (expanded) MaterialTheme.colorScheme.surfaceContainerHigh
                else MaterialTheme.colorScheme.surfaceContainer
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(chevronRotation)
                )
            }
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            content()
        }
    }
}

@Composable
private fun SectionLabel(text: String, icon: ImageVector) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(horizontal = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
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

@Composable
private fun VisualizerSwatchCard(
    preset: VisualizerColorTheme,
    gradient: VisualizerGradient,
    selected: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = Modifier
            .width(142.dp)
            .clickable(onClick = onClick)
            .testTag("visualizer_card_${preset.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val heights = floatArrayOf(0.42f, 0.78f, 0.96f, 0.62f, 0.86f)
                    val peaks = floatArrayOf(0.56f, 0.90f, 1.0f, 0.78f, 0.95f)
                    val count = heights.size
                    val gap = 6.dp.toPx()
                    val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(4.dp.toPx())
                    val capH = 2.5.dp.toPx()
                    val capGap = 2.dp.toPx()
                    val brush = Brush.verticalGradient(
                        colors = listOf(gradient.top, gradient.mid, gradient.bottom),
                        startY = 0f,
                        endY = size.height
                    )
                    for (i in 0 until count) {
                        val h = (heights[i] * size.height).coerceAtLeast(4.dp.toPx())
                        val x = i * (barW + gap)
                        val barTop = size.height - h
                        drawRoundRect(
                            brush = brush,
                            topLeft = Offset(x, barTop),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                        )
                        val peakH = (peaks[i] * size.height).coerceAtLeast(h)
                        val capTop = (size.height - peakH - capGap - capH)
                            .coerceIn(0f, (barTop - capGap - capH).coerceAtLeast(0f))
                        drawRoundRect(
                            color = gradient.peakCap,
                            topLeft = Offset(x, capTop),
                            size = Size(barW, capH),
                            cornerRadius = CornerRadius(capH / 2f, capH / 2f)
                        )
                    }
                }
                if (selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected visualizer palette",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = preset.displayName.removePrefix("Artwork "),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = preset.tagline,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ThemeSwatchCard(
    theme: AppTheme,
    selected: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = theme.previewBg,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = Modifier
            .width(142.dp)
            .clickable(onClick = onClick)
            .testTag("theme_card_${theme.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Miniature live palette preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(theme.previewCard)
                    .border(0.75.dp, theme.previewInk.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                    .padding(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(theme.previewAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected theme",
                                tint = if (theme.isDark) theme.previewBg else androidx.compose.ui.graphics.Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .width(54.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(theme.previewInk.copy(alpha = 0.85f))
                        )
                        Box(
                            modifier = Modifier
                                .width(34.dp)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(theme.previewAccent.copy(alpha = 0.75f))
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = theme.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    color = theme.previewInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = theme.tagline,
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.previewInk.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    highlight: Boolean = false
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StatTile(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.glassPanel(
            shape = RoundedCornerShape(12.dp),
            fallbackColor = MaterialTheme.colorScheme.surfaceContainerLow,
            fallbackBorderColor = MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
