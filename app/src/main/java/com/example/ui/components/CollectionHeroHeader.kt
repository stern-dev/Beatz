package com.example.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TrackEntity
import com.example.ui.theme.glassContainerColor

fun formatCollectionDuration(tracks: List<TrackEntity>): String {
    val totalMs = tracks.sumOf { it.durationMs.coerceAtLeast(0L) }
    val totalMin = (totalMs / 60_000L).toInt()
    if (totalMin <= 0) return ""
    val hours = totalMin / 60
    val mins = totalMin % 60
    return if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
}

@Composable
fun CollectionHeroHeader(
    title: String,
    tracks: List<TrackEntity>,
    subtitlePrefix: String? = null,
    artworkUri: String? = null,
    initials: String = "",
    circularArtwork: Boolean = false,
    fallbackIcon: ImageVector? = null,
    onPlayAll: () -> Unit,
    onShufflePlay: () -> Unit,
    onQueueAll: (() -> Unit)? = null,
    playButtonTestTag: String = "collection_play_all_button",
    shuffleButtonTestTag: String = "collection_shuffle_button",
    queueButtonTestTag: String = "collection_queue_all_button",
    modifier: Modifier = Modifier
) {
    val countLabel = if (tracks.size == 1) "1 track" else "${tracks.size} tracks"
    val durationLabel = formatCollectionDuration(tracks)
    val metaParts = buildList {
        if (!subtitlePrefix.isNullOrBlank()) add(subtitlePrefix)
        add(countLabel)
        if (durationLabel.isNotBlank()) add(durationLabel)
    }
    val hasTracks = tracks.isNotEmpty()
    val effectiveArtUri = artworkUri ?: tracks.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri

    val heroColor = lerp(
        MaterialTheme.colorScheme.surfaceContainer,
        MaterialTheme.colorScheme.primary,
        0.055f
    )
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = glassContainerColor(heroColor),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (effectiveArtUri != null || fallbackIcon == null) {
                ArtworkImage(
                    artworkUri = effectiveArtUri,
                    initials = initials.ifBlank { title.take(2).uppercase() },
                    contentDescription = "$title artwork",
                    size = 64.dp,
                    cornerRadius = if (circularArtwork) 32.dp else 14.dp
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = fallbackIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = metaParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        onClick = onPlayAll,
                        enabled = hasTracks,
                        shape = RoundedCornerShape(12.dp),
                        color = if (hasTracks) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(42.dp)
                            .testTag(playButtonTestTag)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = if (hasTracks) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Play All",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (hasTracks) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }

                    IconButton(
                        onClick = onShufflePlay,
                        enabled = hasTracks,
                        modifier = Modifier.testTag(shuffleButtonTestTag)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shuffle,
                            contentDescription = "Shuffle play $title",
                            tint = if (hasTracks) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    if (onQueueAll != null) {
                        IconButton(
                            onClick = onQueueAll,
                            enabled = hasTracks,
                            modifier = Modifier.testTag(queueButtonTestTag)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                contentDescription = "Add $title to queue",
                                tint = if (hasTracks) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
