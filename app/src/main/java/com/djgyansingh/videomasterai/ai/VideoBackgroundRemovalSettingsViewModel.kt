package com.djgyansingh.videomasterai.ai

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Holds Background Remover settings for the lifetime of the screen/ViewModel.
 *
 * The UI observes settings and calls updateSettings(). The export screen should
 * read settings.value and pass its values to VideoBackgroundRemovalExportPipeline.
 */
class VideoBackgroundRemovalSettingsViewModel : ViewModel() {

    private val _settings = MutableStateFlow(
        VideoBackgroundRemovalSettings.FULL_HD_1080P
    )
    val settings: StateFlow<VideoBackgroundRemovalSettings> =
        _settings.asStateFlow()

    fun updateSettings(updated: VideoBackgroundRemovalSettings) {
        // Constructing VideoBackgroundRemovalSettings validates its invariants.
        updated.validateForExport()
        _settings.value = updated
    }

    fun selectResolution(preset: VideoBackgroundRemovalSettings) {
        val current = _settings.value
        updateSettings(
            preset.copy(
                frameIntervalMs = current.frameIntervalMs,
                backgroundColor = current.backgroundColor,
                preserveOriginalAudio = current.preserveOriginalAudio
            )
        )
    }

    fun resetSettings() {
        _settings.value = VideoBackgroundRemovalSettings.FULL_HD_1080P
    }
}
