package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R

@Composable
fun ArtworkImage(
    artworkUri: String?,
    initials: String,
    contentDescription: String,
    size: Dp,
    cornerRadius: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(cornerRadius)
    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current

    val model: Any? = when {
        artworkUri.isNullOrBlank() -> null
        artworkUri.endsWith("img_cover_midnight") -> R.drawable.img_cover_midnight
        artworkUri.endsWith("img_cover_focus") -> R.drawable.img_cover_focus
        artworkUri.endsWith("img_cover_pulse") -> R.drawable.img_cover_pulse
        artworkUri.endsWith("img_hero_studio") -> R.drawable.img_hero_studio
        else -> artworkUri
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        MaterialTheme.colorScheme.primaryContainer
                    )
                )
            )
            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials.ifBlank { "BZ" }.take(2),
            style = if (size >= 120.dp) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        if (model != null) {
            val previewPainter = if (isPreview && model is Int) painterResource(model) else null
            AsyncImage(
                model = if (model is Int) model else ImageRequest.Builder(context)
                    .data(model)
                    .crossfade(120)
                    .build(),
                contentDescription = contentDescription,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
