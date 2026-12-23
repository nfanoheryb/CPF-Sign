package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CpfDarkColorScheme = darkColorScheme(
    primary = Emerald400,
    onPrimary = Emerald950,
    primaryContainer = Emerald900,
    onPrimaryContainer = Mint100,
    secondary = Cyan400,
    onSecondary = Color(0xFF032336),
    secondaryContainer = Cyan900,
    onSecondaryContainer = Sky100,
    tertiary = Amber400,
    onTertiary = Amber950,
    tertiaryContainer = Amber950,
    onTertiaryContainer = Amber100,
    error = Rose400,
    onError = Rose950,
    errorContainer = Rose950,
    onErrorContainer = Rose100,
    background = ObsidianBg,
    onBackground = ObsidianText,
    surface = ObsidianSurface,
    onSurface = ObsidianText,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = ObsidianTextMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianCardHigh,
    surfaceContainerHighest = Color(0xFF23323E),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
)

private val CpfLightColorScheme = lightColorScheme(
    primary = Emerald600,
    onPrimary = Color.White,
    primaryContainer = Mint100,
    onPrimaryContainer = Emerald950,
    secondary = Cyan600,
    onSecondary = Color.White,
    secondaryContainer = Sky100,
    onSecondaryContainer = Cyan900,
    tertiary = Amber600,
    onTertiary = Color.White,
    tertiaryContainer = Amber100,
    onTertiaryContainer = Amber950,
    error = Rose600,
    onError = Color.White,
    errorContainer = Rose100,
    onErrorContainer = Rose950,
    background = CrispBg,
    onBackground = CrispText,
    surface = CrispSurface,
    onSurface = CrispText,
    surfaceVariant = CrispSurfaceLow,
    onSurfaceVariant = CrispTextMuted,
    surfaceContainerLowest = CrispSurface,
    surfaceContainerLow = CrispSurfaceLow,
    surfaceContainer = CrispSurface,
    surfaceContainerHigh = CrispSurfaceHigh,
    surfaceContainerHighest = Color(0xFFD5E1DD),
    outline = CrispOutline,
    outlineVariant = CrispOutlineSubtle,
)

val CpfShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun CpfSignTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    // Use our intentional fintech Emerald/Obsidian palette rather than generic dynamic purple
    val colorScheme = if (darkTheme) CpfDarkColorScheme else CpfLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CpfTypography,
        shapes = CpfShapes,
        content = content,
    )
}
