package com.example.ui.theme

import android.graphics.Color as AndroidColor
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Resolved bottom-to-top vertical gradient stops plus peak-hold cap tint
 * for the 28-band live PCM frequency bars visualizer.
 */
data class VisualizerGradient(
    val bottom: Color,
    val mid: Color,
    val top: Color,
    val peakCap: Color,
    val mutedRest: Color
)

/**
 * Selectable gradient presets derived exclusively from the active track's
 * album artwork palette (falling back smoothly to Material 3 theme tokens
 * when a track has no cover art).
 */
enum class VisualizerColorTheme(
    val displayName: String,
    val tagline: String
) {
    ARTWORK_VIVID(
        displayName = "Artwork Vivid",
        tagline = "Balanced cover glow"
    ),
    ARTWORK_DUAL_TONE(
        displayName = "Artwork Dual-Tone",
        tagline = "Two-hue cover blend"
    ),
    ARTWORK_SOFT_GLOW(
        displayName = "Artwork Soft Glow",
        tagline = "Muted luminous fade"
    ),
    ARTWORK_ELECTRIC(
        displayName = "Artwork Electric",
        tagline = "Boosted peak punch"
    ),
    ARTWORK_HORIZON(
        displayName = "Artwork Horizon",
        tagline = "Inverted bright base"
    ),
    ARTWORK_MONOCHROME(
        displayName = "Artwork Monochrome",
        tagline = "Single-hue studio ladder"
    );

    fun next(): VisualizerColorTheme {
        val list = entries
        return list[(ordinal + 1) % list.size]
    }

    fun resolveGradient(palette: ArtworkPalette): VisualizerGradient {
        return when (this) {
            ARTWORK_VIVID -> VisualizerGradient(
                bottom = palette.dominant,
                mid = palette.vibrant,
                top = palette.highlight,
                peakCap = palette.highlight,
                mutedRest = palette.muted.copy(alpha = 0.65f)
            )

            ARTWORK_DUAL_TONE -> {
                val bridge = lerp(palette.secondary, palette.vibrant, 0.50f)
                val cap = lerp(palette.vibrant, palette.highlight, 0.45f)
                VisualizerGradient(
                    bottom = palette.secondary,
                    mid = bridge,
                    top = cap,
                    peakCap = cap,
                    mutedRest = palette.muted.copy(alpha = 0.62f)
                )
            }

            ARTWORK_SOFT_GLOW -> {
                val softTop = boostHsv(palette.highlight, satScale = 0.68f, minVal = 0.88f, maxVal = 0.99f)
                val softMid = lerp(palette.muted, palette.vibrant, 0.42f)
                VisualizerGradient(
                    bottom = palette.muted,
                    mid = softMid,
                    top = softTop,
                    peakCap = softTop,
                    mutedRest = palette.muted.copy(alpha = 0.52f)
                )
            }

            ARTWORK_ELECTRIC -> {
                val base = boostHsv(palette.dominant, satScale = 1.25f, minVal = 0.44f, maxVal = 0.68f)
                val mid = boostHsv(palette.vibrant, satScale = 1.32f, minVal = 0.72f, maxVal = 0.96f)
                val top = boostHsv(palette.highlight, satScale = 1.15f, minVal = 0.92f, maxVal = 1.0f)
                VisualizerGradient(
                    bottom = base,
                    mid = mid,
                    top = top,
                    peakCap = top,
                    mutedRest = palette.vibrant.copy(alpha = 0.48f)
                )
            }

            ARTWORK_HORIZON -> {
                val bottom = boostHsv(palette.highlight, satScale = 0.92f, minVal = 0.86f, maxVal = 0.98f)
                val mid = palette.vibrant
                val top = palette.dominant
                VisualizerGradient(
                    bottom = bottom,
                    mid = mid,
                    top = top,
                    peakCap = palette.vibrant,
                    mutedRest = palette.muted.copy(alpha = 0.62f)
                )
            }

            ARTWORK_MONOCHROME -> {
                val deep = boostHsv(palette.vibrant, satScale = 0.78f, minVal = 0.24f, maxVal = 0.38f)
                val mid = boostHsv(palette.vibrant, satScale = 0.62f, minVal = 0.56f, maxVal = 0.70f)
                val top = boostHsv(palette.vibrant, satScale = 0.28f, minVal = 0.88f, maxVal = 0.98f)
                VisualizerGradient(
                    bottom = deep,
                    mid = mid,
                    top = top,
                    peakCap = top,
                    mutedRest = mid.copy(alpha = 0.52f)
                )
            }
        }
    }

    companion object {
        fun fromName(name: String?): VisualizerColorTheme {
            if (name.isNullOrBlank()) return ARTWORK_VIVID
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: ARTWORK_VIVID
        }
    }
}

private fun boostHsv(
    color: Color,
    satScale: Float,
    minVal: Float,
    maxVal: Float
): Color {
    val argb = AndroidColor.argb(
        255,
        (color.red * 255f).toInt().coerceIn(0, 255),
        (color.green * 255f).toInt().coerceIn(0, 255),
        (color.blue * 255f).toInt().coerceIn(0, 255)
    )
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(argb, hsv)
    hsv[1] = (hsv[1] * satScale).coerceIn(0.08f, 1.0f)
    hsv[2] = hsv[2].coerceIn(minVal, maxVal)
    return Color(AndroidColor.HSVToColor(hsv))
}

@Composable
fun rememberVisualizerGradient(
    theme: VisualizerColorTheme,
    artworkUri: String?,
    fallbackPrimary: Color,
    fallbackSecondary: Color
): VisualizerGradient {
    val palette = rememberArtworkPalette(
        artworkUri = artworkUri,
        fallbackPrimary = fallbackPrimary,
        fallbackSecondary = fallbackSecondary
    )
    val target = remember(theme, palette) { theme.resolveGradient(palette) }

    val animSpec = tween<Color>(durationMillis = 520)
    val bottom by animateColorAsState(target.bottom, animSpec, label = "viz_grad_bottom")
    val mid by animateColorAsState(target.mid, animSpec, label = "viz_grad_mid")
    val top by animateColorAsState(target.top, animSpec, label = "viz_grad_top")
    val peakCap by animateColorAsState(target.peakCap, animSpec, label = "viz_grad_cap")
    val mutedRest by animateColorAsState(target.mutedRest, animSpec, label = "viz_grad_muted")

    return VisualizerGradient(
        bottom = bottom,
        mid = mid,
        top = top,
        peakCap = peakCap,
        mutedRest = mutedRest
    )
}
