package com.djgyansingh.videomasterai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val StudioObsidian = Color(0xFF090612)
val StudioSurface = Color(0xFF130D22)
val StudioElevated = Color(0xFF1C1433)
val RoyalPurple = Color(0xFF9333EA)
val AmethystBright = Color(0xFFA855F7)
val DjGyanGold = Color(0xFFF59E0B)
val TextPrimary = Color(0xFFF5F3FF)
val TextSecondary = Color(0xFFA79EC4)

private val DarkPurplePalette = darkColorScheme(
    primary = RoyalPurple,
    secondary = DjGyanGold,
    tertiary = AmethystBright,
    background = StudioObsidian,
    surface = StudioSurface,
    surfaceVariant = StudioElevated,
    onPrimary = Color.White,
    onSecondary = StudioObsidian,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary
)

@Composable
fun VideoMasterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkPurplePalette,
        content = content
    )
}
