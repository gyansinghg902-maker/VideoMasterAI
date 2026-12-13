
package com.djgyansingh.videomasterai.export

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.djgyansingh.videomasterai.settings.ExportSettings
import com.djgyansingh.videomasterai.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ExportUiState {

    data object Idle : ExportUiState

    data class Exporting(
        val progressPercent: Int
    ) : ExportUiState

    data class Success(
        val summary: String
    ) : ExportUiState

    data class Error(
        val message: String
    ) : ExportUiState
}

class ExportViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val settingsRepository =
        SettingsRepository(application.applicationContext)

    // Real-time Export Settings
    val exportSettings: StateFlow<ExportSettings> =
        settingsRepository.settingsFlow
            .map { it.export }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = ExportSettings()
            )

    // Export UI State
    private val _uiState =
        MutableStateFlow<ExportUiState>(ExportUiState.Idle)

    val uiState: StateFlow<ExportUiState> =
        _uiState.asStateFlow()

    private var exportJobActive = false

    /**
     * Prepare export configuration.
     *
     * Actual Media3 export must be connected
     * through Media3ExportEngine.
     */
    fun startExport(settings: ExportSettings = exportSettings.value) {

        if (exportJobActive) return

        viewModelScope.launch {

            exportJobActive = true

            try {
                _uiState.value = ExportUiState.Exporting(0)

                val resolved =
                    ExportConfigMapper.toResolvedConfig(settings)

                // Configuration validation
                require(resolved.width >= 360) {
                    "Invalid export width"
                }

                require(resolved.height >= 360) {
                    "Invalid export height"
                }

                require(resolved.fps in 15..60) {
                    "Unsupported FPS setting"
                }

                require(resolved.bitrateBps > 0) {
                    "Invalid video bitrate"
                }

                /*
                 * Media3ExportEngine integration is pending.
                 * Do not report success until Transformer
                 * actually completes the export.
                 */

                _uiState.value = ExportUiState.Error(
                    "Media3 Export Engine अभी कनेक्ट नहीं है।"
                )

            } catch (e: Exception) {

                _uiState.value = ExportUiState.Error(
                    e.message ?: "Export configuration failed"
                )

            } finally {
                exportJobActive = false
            }
        }
    }

    /**
     * Update progress from Media3 Transformer listener.
     */
    fun updateExportProgress(progress: Int) {
        if (!exportJobActive) return

        _uiState.value = ExportUiState.Exporting(
            progress.coerceIn(0, 100)
        )
    }

    /**
     * Call only when Media3 Transformer completes successfully.
     */
    fun onExportCompleted(summary: String) {
        exportJobActive = false
        _uiState.value = ExportUiState.Success(summary)
    }

    /**
     * Call when Media3 Transformer reports an error.
     */
    fun onExportFailed(message: String) {
        exportJobActive = false
        _uiState.value = ExportUiState.Error(
            message.ifBlank { "Export failed" }
        )
    }

    fun resetState() {
        if (!exportJobActive) {
            _uiState.value = ExportUiState.Idle
        }
    }
}
