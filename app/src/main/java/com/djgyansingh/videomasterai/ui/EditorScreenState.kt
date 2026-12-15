package com.djgyansingh.videomasterai.ui

import com.djgyansingh.videomasterai.ai.AiOrchestratorUiState
import com.djgyansingh.videomasterai.ai.AiVisualStyle
import com.djgyansingh.videomasterai.export.ExportCoordinatorState
import com.djgyansingh.videomasterai.model.AiGenerationMode
import com.djgyansingh.videomasterai.model.AspectRatioOption
import com.djgyansingh.videomasterai.model.AudioTrack
import com.djgyansingh.videomasterai.model.ColorGradingParams
import com.djgyansingh.videomasterai.model.ExportConfig
import com.djgyansingh.videomasterai.model.ExportPreset
import com.djgyansingh.videomasterai.model.FilterPreset
import com.djgyansingh.videomasterai.model.SpeedCurvePreset
import com.djgyansingh.videomasterai.model.StickerOverlay
import com.djgyansingh.videomasterai.model.TextOverlay
import com.djgyansingh.videomasterai.model.TimelineState
import com.djgyansingh.videomasterai.model.TransitionType
import com.djgyansingh.videomasterai.model.VideoEffectType

enum class EditorBottomTool {
    NONE,
    TRIM_SPLIT,
    SPEED,
    TRANSITIONS,
    PIP,
    TEXT,
    STICKER,
    FILTERS,
    COLOR,
    EFFECTS,
    AUDIO,
    VOICEOVER,
    AI_GENERATOR,
    EXPORT
}

data class EditorScreenState(
    val projectId: String = "project_default",
    val projectTitle: String = "Untitled Project",
    val timeline: TimelineState = TimelineState(),
    val audioTracks: List<AudioTrack> = emptyList(),
    val selectedClipId: String? = null,
    val selectedOverlayId: String? = null,
    val activeTool: EditorBottomTool = EditorBottomTool.NONE,
    val isPlaying: Boolean = false,
    val playheadPositionMs: Long = 0L,
    val aspectRatio: AspectRatioOption = AspectRatioOption.RATIO_9_16,
    val speedPreset: SpeedCurvePreset = SpeedCurvePreset.NORMAL,
    val transitionType: TransitionType = TransitionType.DISSOLVE,
    val filterPreset: FilterPreset = FilterPreset.NONE,
    val colorGrading: ColorGradingParams = ColorGradingParams(),
    val activeEffect: VideoEffectType = VideoEffectType.NONE,
    val textOverlays: List<TextOverlay> = emptyList(),
    val stickerOverlays: List<StickerOverlay> = emptyList(),
    val exportConfig: ExportConfig = ExportConfig(preset = ExportPreset.REELS_1080P_60),
    val exportState: ExportCoordinatorState = ExportCoordinatorState(),
    val aiPrompt: String = "",
    val aiMode: AiGenerationMode = AiGenerationMode.TEXT_TO_VIDEO,
    val aiStyle: AiVisualStyle = AiVisualStyle.CINEMATIC_REALISTIC,
    val aiSourceImageUri: String? = null,
    val aiDurationSeconds: Int = 6,
    val aiState: AiOrchestratorUiState = AiOrchestratorUiState(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isSaving: Boolean = false,
    val bannerMessage: String? = null,
    val errorMessage: String? = null
)
