
package com.djgyansingh.videomasterai.ui

import com.djgyansingh.videomasterai.ai.AiOrchestratorUiState
import com.djgyansingh.videomasterai.ai.AiVisualStyle
import com.djgyansingh.videomasterai.export.ExportCoordinatorState
import com.djgyansingh.videomasterai.model.AiGenerationMode
import com.djgyansingh.videomasterai.model.AudioTrackItem
import com.djgyansingh.videomasterai.model.CanvasAspectRatio
import com.djgyansingh.videomasterai.model.ColorGradingParams
import com.djgyansingh.videomasterai.model.EffectItem
import com.djgyansingh.videomasterai.model.ExportConfig
import com.djgyansingh.videomasterai.model.ExportFrameRate
import com.djgyansingh.videomasterai.model.ExportResolution
import com.djgyansingh.videomasterai.model.SpeedCurvePreset
import com.djgyansingh.videomasterai.model.StickerPlacement
import com.djgyansingh.videomasterai.model.TextOverlayItem
import com.djgyansingh.videomasterai.model.TimelineState

enum class FilterPreset(val label: String) {
    NORMAL("Normal"),
    WARM("Warm"),
    COOL("Cool"),
    VINTAGE("Vintage"),
    CINEMATIC("Cinematic"),
    VIVID("Vivid"),
    BLACK_AND_WHITE("Black & White")
}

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

    val audioTracks: List<AudioTrackItem> = emptyList(),

    val selectedClipId: String? = null,
    val selectedOverlayId: String? = null,

    val activeTool: EditorBottomTool = EditorBottomTool.NONE,

    val isPlaying: Boolean = false,
    val playheadPositionMs: Long = 0L,

    val aspectRatio: CanvasAspectRatio =
        CanvasAspectRatio.RATIO_9_16,

    val speedPreset: SpeedCurvePreset =
        SpeedCurvePreset.NORMAL,

    val transitionType: String = "DISSOLVE",

    val filterPreset: FilterPreset =
        FilterPreset.NORMAL,

    val colorGrading: ColorGradingParams =
        ColorGradingParams(),

    val activeEffect: EffectItem? = null,

    val textOverlays: List<TextOverlayItem> = emptyList(),

    val stickerOverlays: List<StickerPlacement> = emptyList(),

    val exportConfig: ExportConfig = ExportConfig(
        resolution = ExportResolution.RES_1080P,
        frameRate = ExportFrameRate.FPS_30
    ),

    val exportState: ExportCoordinatorState =
        ExportCoordinatorState(),

    val aiPrompt: String = "",

    val aiMode: AiGenerationMode =
        AiGenerationMode.TEXT_TO_VIDEO,

    val aiStyle: AiVisualStyle =
        AiVisualStyle.CINEMATIC_REALISTIC,

    val aiSourceImageUri: String? = null,

    val aiDurationSeconds: Int = 6,

    val aiState: AiOrchestratorUiState =
        AiOrchestratorUiState(),

    val canUndo: Boolean = false,
    val canRedo: Boolean = false,

    val isSaving: Boolean = false,

    val bannerMessage: String? = null,
    val errorMessage: String? = null
)
