
package com.djgyansingh.videomasterai.export

sealed class ExportUiState {

    data object Idle : ExportUiState()

    data class Exporting(
        val progressPercent: Int
    ) : ExportUiState()

    data class Success(
        val summary: String
    ) : ExportUiState()

    data class Error(
        val message: String
    ) : ExportUiState()
}
