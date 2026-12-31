package com.djgyansingh.videomasterai.ui.screens

import androidx.compose.runtime.Composable
import com.djgyansingh.videomasterai.viewmodel.EditorUiState
import com.djgyansingh.videomasterai.viewmodel.EditorViewModel

/**
 * Dedicated Video Editor route.
 * Uses the app's real timeline editor instead of a separate preview-only screen.
 * The caller must provide the shared EditorViewModel state and export action.
 */
@Composable
fun VideoEditorFeatureScreen(
    state: EditorUiState,
    viewModel: EditorViewModel,
    onBack: () -> Unit,
    onExport: () -> Unit
) {
    EditorScreen(
        state = state,
        vm = viewModel,
        onBack = onBack,
        onExport = onExport
    )
}
