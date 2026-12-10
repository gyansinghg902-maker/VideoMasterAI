package com.djgyansingh.videomasterai.viewmodel

import com.djgyansingh.videomasterai.model.AudioTrackItem
import com.djgyansingh.videomasterai.model.ExportFps
import com.djgyansingh.videomasterai.model.ExportResolution
import com.djgyansingh.videomasterai.model.PipLayerItem
import com.djgyansingh.videomasterai.model.TextOverlayItem
import com.djgyansingh.videomasterai.model.TimelineClip

data class EditorUiState(
    val clips: List<TimelineClip> = emptyList(),
    val selectedClipId: String? = null,
    val pipLayers: List<PipLayerItem> = emptyList(),
    val audioTracks: List<AudioTrackItem> = emptyList(),
    val overlays: List<TextOverlayItem> = emptyList(),
    val defaultResolution: ExportResolution = ExportResolution.RES_720P,
    val exportFps: ExportFps = ExportFps.FPS_30,
    val exporting: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false
)
