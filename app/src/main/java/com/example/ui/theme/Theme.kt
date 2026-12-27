package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class AppTheme(
    val displayName: String,
    val tagline: String,
    val isDark: Boolean,
    val previewBg: Color,
    val previewCard: Color,
    val previewAccent: Color,
    val previewInk: Color
) {
    OBSIDIAN_EMERALD(
        displayName = "Obsidian Emerald",
        tagline = "Signature studio dark",
        isDark = true,
        previewBg = ObsidianVoid,
        previewCard = ObsidianContainer,
        previewAccent = ElectricEmerald,
        previewInk = TextPrimary
    ),
    MIDNIGHT_INDIGO(
        displayName = "Midnight Indigo",
        tagline = "Deep twilight slate",
        isDark = true,
        previewBg = IndigoVoid,
        previewCard = IndigoContainer,
        previewAccent = ElectricIndigo,
        previewInk = IndigoTextPrimary
    ),
    SUNSET_AMBER(
        displayName = "Sunset Amber",
        tagline = "Warm analog console",
        isDark = true,
        previewBg = AmberVoid,
        previewCard = AmberContainer,
        previewAccent = WarmAmber,
        previewInk = AmberTextPrimary
    ),
    CRIMSON_STUDIO(
        displayName = "Crimson Studio",
        tagline = "Bold late-night vinyl",
        isDark = true,
        previewBg = CrimsonVoid,
        previewCard = CrimsonContainer,
        previewAccent = StudioCrimson,
        previewInk = CrimsonTextPrimary
    ),
    LIGHT_PAPER(
        displayName = "Light Paper",
        tagline = "Crisp daylight editorial",
        isDark = false,
        previewBg = PaperBackground,
        previewCard = PaperSurface,
        previewAccent = PaperEmerald,
        previewInk = PaperTextPrimary
    );

    companion object {
        fun fromName(name: String): AppTheme =
            entries.firstOrNull { it.name == name } ?: OBSIDIAN_EMERALD
    }
}

private val ObsidianEmeraldScheme = darkColorScheme(
    primary = ElectricEmerald,
    onPrimary = OnElectricEmerald,
    primaryContainer = DeepEmeraldContainer,
    onPrimaryContainer = MintHighlight,
    secondary = CrispCyan,
    onSecondary = ObsidianVoid,
    secondaryContainer = CrispCyanContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = MintHighlight,
    onTertiary = OnElectricEmerald,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianContainer,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianContainerLow,
    surfaceContainer = ObsidianContainer,
    surfaceContainerHigh = ObsidianContainerHigh,
    surfaceContainerHighest = ObsidianContainerHighest,
    outline = HairlineOutline,
    outlineVariant = HairlineSubtle,
    error = AlertCoral,
    onError = ObsidianVoid,
    errorContainer = AlertCoralContainer,
    onErrorContainer = AlertCoral
)

private val MidnightIndigoScheme = darkColorScheme(
    primary = ElectricIndigo,
    onPrimary = OnIndigoAccent,
    primaryContainer = DeepIndigoContainer,
    onPrimaryContainer = SkyPeriwinkle,
    secondary = SkyPeriwinkle,
    onSecondary = IndigoVoid,
    secondaryContainer = IndigoContainerHigh,
    onSecondaryContainer = IndigoTextPrimary,
    tertiary = CrispCyan,
    onTertiary = IndigoVoid,
    background = IndigoVoid,
    onBackground = IndigoTextPrimary,
    surface = IndigoSurface,
    onSurface = IndigoTextPrimary,
    surfaceVariant = IndigoContainer,
    onSurfaceVariant = IndigoTextSecondary,
    surfaceContainerLowest = IndigoVoid,
    surfaceContainerLow = IndigoContainerLow,
    surfaceContainer = IndigoContainer,
    surfaceContainerHigh = IndigoContainerHigh,
    surfaceContainerHighest = IndigoContainerHighest,
    outline = IndigoOutline,
    outlineVariant = IndigoOutlineSubtle,
    error = AlertCoral,
    onError = IndigoVoid,
    errorContainer = AlertCoralContainer,
    onErrorContainer = AlertCoral
)

private val SunsetAmberScheme = darkColorScheme(
    primary = WarmAmber,
    onPrimary = OnAmberAccent,
    primaryContainer = DeepAmberContainer,
    onPrimaryContainer = SoftGold,
    secondary = SoftGold,
    onSecondary = AmberVoid,
    secondaryContainer = AmberContainerHigh,
    onSecondaryContainer = AmberTextPrimary,
    tertiary = ElectricEmerald,
    onTertiary = AmberVoid,
    background = AmberVoid,
    onBackground = AmberTextPrimary,
    surface = AmberSurface,
    onSurface = AmberTextPrimary,
    surfaceVariant = AmberContainer,
    onSurfaceVariant = AmberTextSecondary,
    surfaceContainerLowest = AmberVoid,
    surfaceContainerLow = AmberContainerLow,
    surfaceContainer = AmberContainer,
    surfaceContainerHigh = AmberContainerHigh,
    surfaceContainerHighest = AmberContainerHighest,
    outline = AmberOutline,
    outlineVariant = AmberOutlineSubtle,
    error = AlertCoral,
    onError = AmberVoid,
    errorContainer = AlertCoralContainer,
    onErrorContainer = AlertCoral
)

private val CrimsonStudioScheme = darkColorScheme(
    primary = StudioCrimson,
    onPrimary = OnCrimsonAccent,
    primaryContainer = DeepCrimsonContainer,
    onPrimaryContainer = BlushRose,
    secondary = BlushRose,
    onSecondary = CrimsonVoid,
    secondaryContainer = CrimsonContainerHigh,
    onSecondaryContainer = CrimsonTextPrimary,
    tertiary = SoftGold,
    onTertiary = CrimsonVoid,
    background = CrimsonVoid,
    onBackground = CrimsonTextPrimary,
    surface = CrimsonSurface,
    onSurface = CrimsonTextPrimary,
    surfaceVariant = CrimsonContainer,
    onSurfaceVariant = CrimsonTextSecondary,
    surfaceContainerLowest = CrimsonVoid,
    surfaceContainerLow = CrimsonContainerLow,
    surfaceContainer = CrimsonContainer,
    surfaceContainerHigh = CrimsonContainerHigh,
    surfaceContainerHighest = CrimsonContainerHighest,
    outline = CrimsonOutline,
    outlineVariant = CrimsonOutlineSubtle,
    error = AlertCoral,
    onError = CrimsonVoid,
    errorContainer = AlertCoralContainer,
    onErrorContainer = AlertCoral
)

private val LightPaperScheme = lightColorScheme(
    primary = PaperEmerald,
    onPrimary = OnPaperEmerald,
    primaryContainer = PaperEmeraldContainer,
    onPrimaryContainer = PaperTextPrimary,
    secondary = PaperSlate,
    onSecondary = Color.White,
    secondaryContainer = PaperSlateContainer,
    onSecondaryContainer = PaperTextPrimary,
    tertiary = Color(0xFF0F766E),
    onTertiary = Color.White,
    background = PaperBackground,
    onBackground = PaperTextPrimary,
    surface = PaperSurface,
    onSurface = PaperTextPrimary,
    surfaceVariant = PaperContainer,
    onSurfaceVariant = PaperTextSecondary,
    surfaceContainerLowest = PaperSurface,
    surfaceContainerLow = PaperContainerLow,
    surfaceContainer = PaperContainer,
    surfaceContainerHigh = PaperContainerHigh,
    surfaceContainerHighest = PaperContainerHighest,
    outline = PaperOutline,
    outlineVariant = PaperOutlineSubtle,
    error = PaperError,
    onError = Color.White,
    errorContainer = PaperErrorContainer,
    onErrorContainer = PaperError
)

private fun ColorScheme.withAmoledBlack(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF07090B),
    surfaceContainer = Color(0xFF0E1115),
    surfaceContainerHigh = Color(0xFF15191F),
    surfaceContainerHighest = Color(0xFF1C2229),
    outlineVariant = Color(0xFF1C2229)
)

private val BeatzShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun BeatzTheme(
    appTheme: AppTheme = AppTheme.OBSIDIAN_EMERALD,
    amoledBlack: Boolean = false,
    glassmorphism: Boolean = false,
    content: @Composable () -> Unit
) {
    val baseScheme = when (appTheme) {
        AppTheme.OBSIDIAN_EMERALD -> ObsidianEmeraldScheme
        AppTheme.MIDNIGHT_INDIGO -> MidnightIndigoScheme
        AppTheme.SUNSET_AMBER -> SunsetAmberScheme
        AppTheme.CRIMSON_STUDIO -> CrimsonStudioScheme
        AppTheme.LIGHT_PAPER -> LightPaperScheme
    }
    val finalScheme = if (appTheme.isDark && amoledBlack) {
        baseScheme.withAmoledBlack()
    } else {
        baseScheme
    }
    val glassStyle = buildGlassStyle(
        enabled = glassmorphism,
        appTheme = appTheme,
        amoledBlack = amoledBlack,
        colorScheme = finalScheme
    )
    CompositionLocalProvider(LocalGlassStyle provides glassStyle) {
        MaterialTheme(
            colorScheme = finalScheme,
            typography = BeatzTypography,
            shapes = BeatzShapes,
            content = content
        )
    }
}
