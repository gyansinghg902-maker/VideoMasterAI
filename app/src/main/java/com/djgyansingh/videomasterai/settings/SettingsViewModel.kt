package com.djgyansingh.videomasterai.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Owns the settings screen state and persists every user change through DataStore. */
class SettingsViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository = SettingsRepository(application.applicationContext)

    val settingsState: StateFlow<VideoMasterSettings> =
        repository.settingsFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = VideoMasterSettings()
        )

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    /** Clears the most recent persistence/validation error shown by the UI. */
    fun clearError() {
        _errorMessage.value = null
    }

    /** Atomically saves a complete settings snapshot. */
    fun saveSettings(settings: VideoMasterSettings) {
        launchSave {
            repository.save(settings)
        }
    }

    // ---------------- EDITOR SETTINGS ----------------

    fun toggleAutoRipple(enabled: Boolean) = launchSave { repository.setAutoRipple(enabled) }

    fun toggleSubTrackExtension(enabled: Boolean) =
        launchSave { repository.setSubTrackExtension(enabled) }

    fun toggleTrackLinkage(enabled: Boolean) =
        launchSave { repository.setTrackLinkage(enabled) }

    fun toggleObjectSnapping(enabled: Boolean) =
        launchSave { repository.setObjectSnapping(enabled) }

    fun updatePreviewFps(fps: Int) = launchSave { repository.setPreviewFps(fps) }

    fun updateOverlayTrackHeight(height: OverlayTrackHeight) =
        launchSave { repository.setOverlayTrackHeight(height) }

    fun toggleAudioTrack(show: Boolean) =
        launchSave { repository.setShowAudioTrack(show) }

    fun toggleTextTrack(show: Boolean) =
        launchSave { repository.setShowTextTrack(show) }

    fun toggleOverlayTrack(show: Boolean) =
        launchSave { repository.setShowOverlayTrack(show) }

    // ---------------- EXPORT SETTINGS ----------------

    fun updateResolution(width: Int, height: Int) =
        launchSave { repository.setExportResolution(width, height) }

    fun updateExportFps(fps: Int) = launchSave { repository.setExportFps(fps) }

    fun updateBitrateMbps(bitrate: Int) =
        launchSave { repository.setExportBitrate(bitrate) }

    fun toggleHdr(enabled: Boolean) = launchSave { repository.setHdrEnabled(enabled) }

    fun updateAudioSampleRate(hz: Int) =
        launchSave { repository.setAudioSampleRate(hz) }

    fun updateAudioBitrate(kbps: Int) =
        launchSave { repository.setAudioBitrate(kbps) }

    // ---------------- RESET SETTINGS ----------------

    fun resetDefaults() {
        launchSave { repository.resetToDefaults() }
    }

    private fun launchSave(block: suspend () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            _errorMessage.value = null
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _errorMessage.value = error.message ?: "Settings save nahi ho sakin. Dobara koshish karein."
            } finally {
                _isSaving.value = false
            }
        }
    }
}
