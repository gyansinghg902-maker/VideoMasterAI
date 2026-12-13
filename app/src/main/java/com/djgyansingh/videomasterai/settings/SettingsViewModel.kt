
package com.djgyansingh.videomasterai.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository = SettingsRepository(
        application.applicationContext
    )

    // Real-time Settings State
    val settingsState: StateFlow<VideoMasterSettings> =
        repository.settingsFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = VideoMasterSettings()
        )

    // ---------------- EDITOR SETTINGS ----------------

    fun toggleAutoRipple(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoRipple(enabled)
        }
    }

    fun toggleSubTrackExtension(enabled: Boolean) {
        viewModelScope.launch {
            repository.setSubTrackExtension(enabled)
        }
    }

    fun toggleTrackLinkage(enabled: Boolean) {
        viewModelScope.launch {
            repository.setTrackLinkage(enabled)
        }
    }

    fun toggleObjectSnapping(enabled: Boolean) {
        viewModelScope.launch {
            repository.setObjectSnapping(enabled)
        }
    }

    fun updatePreviewFps(fps: Int) {
        viewModelScope.launch {
            repository.setPreviewFps(fps)
        }
    }

    fun updateOverlayTrackHeight(height: OverlayTrackHeight) {
        viewModelScope.launch {
            repository.setOverlayTrackHeight(height)
        }
    }

    fun toggleAudioTrack(show: Boolean) {
        viewModelScope.launch {
            repository.setShowAudioTrack(show)
        }
    }

    fun toggleTextTrack(show: Boolean) {
        viewModelScope.launch {
            repository.setShowTextTrack(show)
        }
    }

    fun toggleOverlayTrack(show: Boolean) {
        viewModelScope.launch {
            repository.setShowOverlayTrack(show)
        }
    }

    // ---------------- EXPORT SETTINGS ----------------

    fun updateResolution(width: Int, height: Int) {
        viewModelScope.launch {
            repository.setExportResolution(width, height)
        }
    }

    fun updateExportFps(fps: Int) {
        viewModelScope.launch {
            repository.setExportFps(fps)
        }
    }

    fun updateBitrateMbps(bitrate: Int) {
        viewModelScope.launch {
            repository.setExportBitrate(bitrate)
        }
    }

    fun toggleHdr(enabled: Boolean) {
        viewModelScope.launch {
            repository.setHdrEnabled(enabled)
        }
    }

    fun updateAudioSampleRate(hz: Int) {
        viewModelScope.launch {
            repository.setAudioSampleRate(hz)
        }
    }

    fun updateAudioBitrate(kbps: Int) {
        viewModelScope.launch {
            repository.setAudioBitrate(kbps)
        }
    }

    // ---------------- RESET SETTINGS ----------------

    fun resetDefaults() {
        viewModelScope.launch {
            repository.resetToDefaults()
        }
    }
}
