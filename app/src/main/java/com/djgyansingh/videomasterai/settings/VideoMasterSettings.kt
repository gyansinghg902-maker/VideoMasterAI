
package com.djgyansingh.videomasterai.settings

enum class OverlayTrackHeight {
    COMPACT, SMALL, MEDIUM, LARGE
}

data class EditorSettings(
    val autoRipple: Boolean = true,
    val subTrackExtension: Boolean = false,
    val trackLinkage: Boolean = true,
    val objectSnapping: Boolean = true,
    val previewFps: Int = 30,
    val overlayTrackHeight: OverlayTrackHeight = OverlayTrackHeight.MEDIUM,
    val showAudioTrack: Boolean = true,
    val showTextTrack: Boolean = true,
    val showOverlayTrack: Boolean = true
)

data class ExportSettings(
    val resolutionWidth: Int = 1080,
    val resolutionHeight: Int = 1920,
    val fps: Int = 30,
    val bitrateMbps: Int = 12,
    val hdrEnabled: Boolean = false,
    val audioSampleRateHz: Int = 48000,
    val audioBitrateKbps: Int = 192
)

data class VideoMasterSettings(
    val editor: EditorSettings = EditorSettings(),
    val export: ExportSettings = ExportSettings()
)
