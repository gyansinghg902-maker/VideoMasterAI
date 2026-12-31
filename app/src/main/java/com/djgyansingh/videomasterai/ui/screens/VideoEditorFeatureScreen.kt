
package com.djgyansingh.videomasterai.ui.screens

import androidx.compose.runtime.Composable
import com.djgyansingh.videomasterai.viewmodel.EditorUiState
import com.djgyansingh.videomasterai.viewmodel.EditorViewModel

/**
 * Dedicated Video Editor screen.
 * Uses the shared editor state, timeline, editing tools and export action.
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
