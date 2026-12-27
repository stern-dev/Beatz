package com.example.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Immutable
data class GlassStyle(
    val enabled: Boolean,
    val isDark: Boolean,
    val isAmoled: Boolean,
    val baseBackground: Color,
    val cardFill: Color,
    val cardFillStrong: Color,
    val sheenTop: Color,
    val sheenBottom: Color,
    val barFill: Color,
    val dialogFill: Color,
    val borderTopLeft: Color,
    val borderMid: Color,
    val borderBottomRight: Color,
    val dividerColor: Color,
    val orbPrimary: Color,
    val orbSecondary: Color,
    val orbTertiary: Color
) {
    fun surfaceBrush(strong: Boolean = false): Brush =
        Brush.verticalGradient(
            colors = if (strong) {
                listOf(sheenTop, cardFillStrong)
            } else {
                listOf(sheenTop.copy(alpha = sheenTop.alpha * 0.85f), cardFill)
            }
        )

    fun borderBrush(): Brush =
        Brush.linearGradient(
            colors = listOf(borderTopLeft, borderMid, borderBottomRight)
        )

    fun borderStroke(width: Dp = 1.dp): BorderStroke =
        BorderStroke(width, borderBrush())
}

val LocalGlassStyle = staticCompositionLocalOf {
    GlassStyle(
        enabled = false,
        isDark = true,
        isAmoled = false,
        baseBackground = ObsidianVoid,
        cardFill = ObsidianContainer,
        cardFillStrong = ObsidianContainerHigh,
        sheenTop = ObsidianContainerHigh,
        sheenBottom = ObsidianContainer,
        barFill = ObsidianSurface,
        dialogFill = ObsidianContainer,
        borderTopLeft = HairlineSubtle,
        borderMid = HairlineSubtle,
        borderBottomRight = HairlineSubtle,
        dividerColor = HairlineSubtle,
        orbPrimary = Color.Transparent,
        orbSecondary = Color.Transparent,
        orbTertiary = Color.Transparent
    )
}

fun buildGlassStyle(
    enabled: Boolean,
    appTheme: AppTheme,
    amoledBlack: Boolean,
    colorScheme: ColorScheme
): GlassStyle {
    val isAmoled = appTheme.isDark && amoledBlack
    if (!enabled) {
        return GlassStyle(
            enabled = false,
            isDark = appTheme.isDark,
            isAmoled = isAmoled,
            baseBackground = colorScheme.background,
            cardFill = colorScheme.surfaceContainer,
            cardFillStrong = colorScheme.surfaceContainerHigh,
            sheenTop = colorScheme.surfaceContainerHigh,
            sheenBottom = colorScheme.surfaceContainer,
            barFill = colorScheme.surface,
            dialogFill = colorScheme.surfaceContainer,
            borderTopLeft = colorScheme.outlineVariant,
            borderMid = colorScheme.outlineVariant,
            borderBottomRight = colorScheme.outlineVariant,
            dividerColor = colorScheme.outlineVariant,
            orbPrimary = Color.Transparent,
            orbSecondary = Color.Transparent,
            orbTertiary = Color.Transparent
        )
    }

    return when {
        isAmoled -> GlassStyle(
            enabled = true,
            isDark = true,
            isAmoled = true,
            baseBackground = Color.Black,
            cardFill = Color(0xFF10141A).copy(alpha = 0.56f),
            cardFillStrong = Color(0xFF181D26).copy(alpha = 0.66f),
            sheenTop = Color.White.copy(alpha = 0.11f),
            sheenBottom = Color(0xFF0A0D12).copy(alpha = 0.52f),
            barFill = Color.Black.copy(alpha = 0.66f),
            dialogFill = Color(0xFF11151C).copy(alpha = 0.90f),
            borderTopLeft = Color.White.copy(alpha = 0.24f),
            borderMid = Color.White.copy(alpha = 0.08f),
            borderBottomRight = colorScheme.primary.copy(alpha = 0.26f),
            dividerColor = Color.White.copy(alpha = 0.11f),
            orbPrimary = colorScheme.primary.copy(alpha = 0.20f),
            orbSecondary = colorScheme.secondary.copy(alpha = 0.14f),
            orbTertiary = colorScheme.tertiary.copy(alpha = 0.11f)
        )

        appTheme.isDark -> GlassStyle(
            enabled = true,
            isDark = true,
            isAmoled = false,
            baseBackground = colorScheme.background,
            cardFill = colorScheme.surfaceContainer.copy(alpha = 0.58f),
            cardFillStrong = colorScheme.surfaceContainerHigh.copy(alpha = 0.70f),
            sheenTop = Color.White.copy(alpha = 0.12f),
            sheenBottom = colorScheme.surfaceContainer.copy(alpha = 0.52f),
            barFill = colorScheme.surface.copy(alpha = 0.64f),
            dialogFill = colorScheme.surfaceContainer.copy(alpha = 0.88f),
            borderTopLeft = Color.White.copy(alpha = 0.24f),
            borderMid = colorScheme.outline.copy(alpha = 0.16f),
            borderBottomRight = colorScheme.primary.copy(alpha = 0.22f),
            dividerColor = Color.White.copy(alpha = 0.11f),
            orbPrimary = colorScheme.primary.copy(alpha = 0.26f),
            orbSecondary = colorScheme.secondary.copy(alpha = 0.18f),
            orbTertiary = colorScheme.tertiary.copy(alpha = 0.15f)
        )

        else -> GlassStyle(
            enabled = true,
            isDark = false,
            isAmoled = false,
            baseBackground = colorScheme.background,
            cardFill = Color.White.copy(alpha = 0.72f),
            cardFillStrong = Color.White.copy(alpha = 0.84f),
            sheenTop = Color.White.copy(alpha = 0.88f),
            sheenBottom = colorScheme.surfaceContainerLow.copy(alpha = 0.68f),
            barFill = Color.White.copy(alpha = 0.74f),
            dialogFill = Color.White.copy(alpha = 0.92f),
            borderTopLeft = Color.White.copy(alpha = 0.92f),
            borderMid = colorScheme.outline.copy(alpha = 0.24f),
            borderBottomRight = colorScheme.primary.copy(alpha = 0.22f),
            dividerColor = colorScheme.onSurface.copy(alpha = 0.09f),
            orbPrimary = colorScheme.primary.copy(alpha = 0.18f),
            orbSecondary = colorScheme.secondary.copy(alpha = 0.13f),
            orbTertiary = colorScheme.tertiary.copy(alpha = 0.12f)
        )
    }
}

@Composable
fun Modifier.glassPanel(
    shape: Shape,
    strong: Boolean = false,
    fallbackColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    fallbackBorderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    borderWidth: Dp = 1.dp
): Modifier {
    val glass = LocalGlassStyle.current
    return if (glass.enabled) {
        this
            .clip(shape)
            .background(brush = glass.surfaceBrush(strong = strong), shape = shape)
            .border(width = borderWidth, brush = glass.borderBrush(), shape = shape)
    } else {
        this
            .clip(shape)
            .background(color = fallbackColor, shape = shape)
            .border(width = borderWidth, color = fallbackBorderColor, shape = shape)
    }
}

@Composable
fun Modifier.glassBorderOnly(
    shape: Shape,
    borderWidth: Dp = 1.dp,
    fallbackColor: Color = MaterialTheme.colorScheme.outlineVariant
): Modifier {
    val glass = LocalGlassStyle.current
    return if (glass.enabled) {
        this.border(width = borderWidth, brush = glass.borderBrush(), shape = shape)
    } else {
        this.border(width = borderWidth, color = fallbackColor, shape = shape)
    }
}

@Composable
fun glassContainerColor(
    fallback: Color = MaterialTheme.colorScheme.surfaceContainer,
    strong: Boolean = false
): Color {
    val glass = LocalGlassStyle.current
    return if (glass.enabled) {
        if (strong) glass.cardFillStrong else glass.cardFill
    } else {
        fallback
    }
}

@Composable
fun glassDialogColor(
    fallback: Color = MaterialTheme.colorScheme.surfaceContainer
): Color {
    val glass = LocalGlassStyle.current
    return if (glass.enabled) glass.dialogFill else fallback
}

@Composable
fun glassBarColor(
    fallback: Color = MaterialTheme.colorScheme.surface
): Color {
    val glass = LocalGlassStyle.current
    return if (glass.enabled) glass.barFill else fallback
}

@Composable
fun glassDividerColor(
    fallback: Color = MaterialTheme.colorScheme.outlineVariant
): Color {
    val glass = LocalGlassStyle.current
    return if (glass.enabled) glass.dividerColor else fallback
}

@Composable
fun GlassAmbientBackdrop(
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassStyle.current
    if (!glass.enabled) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        )
        return
    }

    val infiniteTransition = rememberInfiniteTransition(label = "glass_orbs")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 22_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_phase"
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(glass.baseBackground)
    ) {
        val w = size.width
        val h = size.height
        val minDim = w.coerceAtMost(h)

        // Orb 1 — top-left primary accent glow
        val c1 = Offset(
            x = w * (0.20f + 0.14f * cos(phase)),
            y = h * (0.18f + 0.10f * sin(phase))
        )
        val r1 = minDim * 0.85f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glass.orbPrimary, Color.Transparent),
                center = c1,
                radius = r1
            ),
            radius = r1,
            center = c1
        )

        // Orb 2 — mid-right secondary accent glow
        val c2 = Offset(
            x = w * (0.82f + 0.12f * sin(phase * 1.15f + 1.2f)),
            y = h * (0.48f + 0.14f * cos(phase * 0.85f + 0.6f))
        )
        val r2 = minDim * 0.92f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glass.orbSecondary, Color.Transparent),
                center = c2,
                radius = r2
            ),
            radius = r2,
            center = c2
        )

        // Orb 3 — bottom-left tertiary accent glow
        val c3 = Offset(
            x = w * (0.30f + 0.16f * sin(phase * 0.9f + 2.8f)),
            y = h * (0.82f + 0.09f * cos(phase * 1.1f + 2.1f))
        )
        val r3 = minDim * 0.80f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glass.orbTertiary, Color.Transparent),
                center = c3,
                radius = r3
            ),
            radius = r3,
            center = c3
        )
    }
}
