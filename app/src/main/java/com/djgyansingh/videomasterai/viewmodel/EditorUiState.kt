
package com.djgyansingh.videomasterai.viewmodel

import com.djgyansingh.videomasterai.model.AudioTrackItem
import com.djgyansingh.videomasterai.model.CanvasAspectRatio
import com.djgyansingh.videomasterai.model.CanvasBackgroundType
import com.djgyansingh.videomasterai.model.ExportResolution
import com.djgyansingh.videomasterai.model.PipLayerItem
import com.djgyansingh.videomasterai.model.ProjectDraftSummary
import com.djgyansingh.videomasterai.model.StudioSettings
import com.djgyansingh.videomasterai.model.TextOverlayItem
import com.djgyansingh.videomasterai.model.VideoClipItem

data class EditorUiState(
    val clips: List<VideoClipItem> = emptyList(),
    val selectedClipId: String? = null,
    val pipLayers: List<PipLayerItem> = emptyList(),
    val audioTracks: List<AudioTrackItem> = emptyList(),
    val overlays: List<TextOverlayItem> = emptyList(),
    val aspectRatio: CanvasAspectRatio = CanvasAspectRatio.RATIO_9_16,
    val canvasBackground: CanvasBackgroundType = CanvasBackgroundType.BLACK,
    val settings: StudioSettings = StudioSettings(),
    val defaultResolution: ExportResolution = ExportResolution.HD_720,
    val lastAutoSavedTime: String = "Ready",
    val drafts: List<ProjectDraftSummary> = emptyList(),
    val isRecordingVoiceover: Boolean = false,
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 0L,
    val exporting: Boolean = false,
    val exportProgress: Float = 0f,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false
)
