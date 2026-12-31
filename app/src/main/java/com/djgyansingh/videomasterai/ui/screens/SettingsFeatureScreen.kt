
package com.djgyansingh.videomasterai.ui.screens

import androidx.compose.runtime.Composable
import com.djgyansingh.videomasterai.settings.SettingsScreen

@Composable
fun SettingsFeatureScreen(
    onBack: () -> Unit
) {
    SettingsScreen(
        onBackClick = onBack
    )
}
