package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = OnEmeraldContainerLight,
    secondary = AmberGoldLight,
    onSecondary = Color.White,
    secondaryContainer = AmberGoldContainerLight,
    onSecondaryContainer = OnAmberGoldContainerLight,
    tertiary = VermilionBreaking,
    onTertiary = Color.White,
    tertiaryContainer = VermilionContainerLight,
    onTertiaryContainer = OnVermilionContainerLight,
    background = PaperLight,
    onBackground = InkDark,
    surface = PaperLight,
    onSurface = InkDark,
    surfaceVariant = SurfaceCardLight,
    onSurfaceVariant = InkSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = PaperLight,
    surfaceContainer = SurfaceCardLight,
    surfaceContainerHigh = SurfaceHighestLight,
    surfaceContainerHighest = SurfaceHighestLight,
    outline = HairlineLight,
    outlineVariant = HairlineLight,
    error = VermilionBreaking,
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = EmeraldDark,
    onPrimary = OnEmeraldDark,
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = OnEmeraldContainerDark,
    secondary = AmberGoldDark,
    onSecondary = Color(0xFF281C00),
    secondaryContainer = AmberGoldContainerDark,
    onSecondaryContainer = OnAmberGoldContainerDark,
    tertiary = VermilionDark,
    onTertiary = Color(0xFF410804),
    tertiaryContainer = VermilionContainerDark,
    onTertiaryContainer = OnVermilionContainerDark,
    background = ObsidianBg,
    onBackground = IvoryInk,
    surface = ObsidianBg,
    onSurface = IvoryInk,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = SageSecondaryDark,
    surfaceContainerLowest = Color(0xFF0A0E0C),
    surfaceContainerLow = ObsidianBg,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianHighest,
    surfaceContainerHighest = ObsidianHighest,
    outline = HairlineDark,
    outlineVariant = HairlineDark,
    error = VermilionDark,
    onError = Color(0xFF410804)
)

@Immutable
data class EditorialExtendedColors(
    val breakingBadgeBg: Color,
    val breakingBadgeText: Color,
    val nigeriaAccent: Color,
    val globalAccent: Color,
    val offlineBadgeBg: Color,
    val offlineBadgeText: Color,
    val goldAccent: Color,
    val hairline: Color
)

private val LightExtended = EditorialExtendedColors(
    breakingBadgeBg = VermilionBreaking,
    breakingBadgeText = Color.White,
    nigeriaAccent = EmeraldPrimary,
    globalAccent = Color(0xFF1F5769),
    offlineBadgeBg = AmberGoldContainerLight,
    offlineBadgeText = OnAmberGoldContainerLight,
    goldAccent = AmberGoldLight,
    hairline = HairlineLight
)

private val DarkExtended = EditorialExtendedColors(
    breakingBadgeBg = VermilionDark,
    breakingBadgeText = Color(0xFF1D0402),
    nigeriaAccent = EmeraldDark,
    globalAccent = Color(0xFF6BB7CE),
    offlineBadgeBg = AmberGoldContainerDark,
    offlineBadgeText = OnAmberGoldContainerDark,
    goldAccent = AmberGoldDark,
    hairline = HairlineDark
)

val LocalEditorialColors = staticCompositionLocalOf { LightExtended }

val NaijaPulseShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun NaijaPulseTheme(
    darkThemeOverride: Boolean? = null,
    content: @Composable () -> Unit
) {
    val isDark = darkThemeOverride ?: isSystemInDarkTheme()
    val colors = if (isDark) DarkColors else LightColors
    val extended = if (isDark) DarkExtended else LightExtended

    CompositionLocalProvider(LocalEditorialColors provides extended) {
        MaterialTheme(
            colorScheme = colors,
            typography = NaijaPulseTypography,
            shapes = NaijaPulseShapes,
            content = content
        )
    }
}
