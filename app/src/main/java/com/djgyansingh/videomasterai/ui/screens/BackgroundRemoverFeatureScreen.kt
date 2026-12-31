package com.djgyansingh.videomasterai.ui.screens

import androidx.compose.runtime.Composable

/**
 * Dedicated navigation entry for the Background Remover feature.
 * Uses the existing document-picker and VideoBackgroundRemovalExportPipeline
 * integration; it does not create a placeholder processing screen.
 */
@Composable
fun BackgroundRemoverFeatureScreen(
    onBack: () -> Unit
) {
    VideoBackgroundRemoverRoute(onBack = onBack)
}
