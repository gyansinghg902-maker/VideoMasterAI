
package com.djgyansingh.videomasterai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val VideoMasterDarkColorScheme = darkColorScheme(
    primary = RoyalPurple,
    onPrimary = TextPrimary,
    secondary = DjGyanGold,
    onSecondary = StudioObsidian,
    background = StudioObsidian,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioElevated,
    onSurfaceVariant = TextSecondary,
    error = ErrorRed
)

@Composable
fun VideoMasterTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VideoMasterDarkColorScheme,
        typography = VideoMasterTypography,
        content = content
    )
}
