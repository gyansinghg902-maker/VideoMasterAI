
package com.djgyansingh.videomasterai.viewmodel

import com.djgyansingh.videomasterai.model.AudioTrack
import com.djgyansingh.videomasterai.model.ExportFps
import com.djgyansingh.videomasterai.model.ExportResolution
import com.djgyansingh.videomasterai.model.PipLayer
import com.djgyansingh.videomasterai.model.TextOverlay
import com.djgyansingh.videomasterai.model.TimelineClip

data class EditorUiState(
    val clips: List<TimelineClip> = emptyList(),
    val selectedClipId: String? = null,
    val pipLayers: List<PipLayer> = emptyList(),
    val audioTracks: List<AudioTrack> = emptyList(),
    val overlays: List<TextOverlay> = emptyList(),
    val defaultResolution: ExportResolution = ExportResolution.HD_720,
    val exportFps: ExportFps = ExportFps.FPS_30,
    val exporting: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false
)
