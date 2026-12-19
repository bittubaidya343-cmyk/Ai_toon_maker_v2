package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ToonMakerDarkColorScheme = darkColorScheme(
    primary = StudioViolet,
    onPrimary = TextPrimary,
    primaryContainer = StudioVioletContainer,
    onPrimaryContainer = OnStudioVioletContainer,
    secondary = StudioCyan,
    onSecondary = ObsidianVoid,
    secondaryContainer = StudioCyanContainer,
    onSecondaryContainer = OnStudioCyanContainer,
    tertiary = StudioMagenta,
    onTertiary = ObsidianVoid,
    tertiaryContainer = StudioMagentaContainer,
    onTertiaryContainer = OnStudioMagentaContainer,
    background = ObsidianBase,
    onBackground = TextPrimary,
    surface = ObsidianCard,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianBase,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianElevated,
    surfaceContainerHighest = ObsidianHigh,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = StudioError,
    onError = ObsidianVoid,
    errorContainer = StudioErrorContainer,
    onErrorContainer = OnStudioErrorContainer
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ToonMakerTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ToonMakerDarkColorScheme,
        typography = Typography,
        shapes = StudioShapes,
        content = content
    )
}
