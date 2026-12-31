package com.djgyansingh.videomasterai.ui.screens

import androidx.compose.runtime.Composable

/**
 * Dedicated navigation entry for the Effects & Filters feature.
 * Keeps this feature on its own screen while reusing the project's existing
 * video picker, preview, preset and adjustment implementation.
 */
@Composable
fun EffectsFiltersFeatureScreen(
    onBack: () -> Unit
) {
    EffectsFiltersScreen(onBack = onBack)
}
