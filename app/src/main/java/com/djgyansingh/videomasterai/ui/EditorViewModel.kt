
package com.djgyansingh.videomasterai.ui

import com.djgyansingh.videomasterai.ai.AiVideoOrchestrator
import com.djgyansingh.videomasterai.ai.AiVisualStyle
import com.djgyansingh.videomasterai.ai.AiPromptBuilder
import com.djgyansingh.videomasterai.ai.CreditPlan
import com.djgyansingh.videomasterai.ai.PaymentOrderRequest
import com.djgyansingh.videomasterai.engine.ClipEditEngine
import com.djgyansingh.videomasterai.engine.SpeedCurveEngine
import com.djgyansingh.videomasterai.engine.TimelineController
import com.djgyansingh.videomasterai.engine.UndoRedoManager
import com.djgyansingh.videomasterai.export.ExportCoordinator
import com.djgyansingh.videomasterai.export.ExportShareHelper
import com.djgyansingh.videomasterai.model.AiGenerationMode
import com.djgyansingh.videomasterai.model.AudioTrackItem
import com.djgyansingh.videomasterai.model.CanvasAspectRatio
import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.EffectItem
import com.djgyansingh.videomasterai.model.ExportConfig
import com.djgyansingh.videomasterai.model.LayerType
import com.djgyansingh.videomasterai.model.MediaSourceType
import com.djgyansingh.videomasterai.model.SpeedCurvePreset
import com.djgyansingh.videomasterai.model.SpeedCurveType
import com.djgyansingh.videomasterai.model.StickerPlacement
import com.djgyansingh.videomasterai.model.TextOverlayItem
import com.djgyansingh.videomasterai.model.TimelineState
import com.djgyansingh.videomasterai.model.TimelineTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class EditorViewModel(
    private val scope: CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val timelineController: TimelineController =
        TimelineController(),
    private val clipEditEngine: ClipEditEngine =
        ClipEditEngine(),
    private val speedCurveEngine: SpeedCurveEngine =
        SpeedCurveEngine(),
    private val undoRedoManager: UndoRedoManager =
        UndoRedoManager(35),
    private val exportCoordinator: ExportCoordinator? = null,
    private val exportShareHelper: ExportShareHelper? = null,
    private val aiOrchestrator: AiVideoOrchestrator =
        AiVideoOrchestrator(),
    private val aiPromptBuilder: AiPromptBuilder =
        AiPromptBuilder()
) {

    private val _uiState =
        MutableStateFlow(EditorScreenState())

    val uiState: StateFlow<EditorScreenState> =
        _uiState.asStateFlow()

    private var stateSyncJob: Job? = null

    init {
        observeSubsystems()
    }

    private fun observeSubsystems() {
        stateSyncJob?.cancel()

        stateSyncJob = scope.launch {
            launch {
                aiOrchestrator.uiState.collect { aiUi ->
                    _uiState.value =
                        _uiState.value.copy(aiState = aiUi)
                }
            }

            exportCoordinator?.state?.let { flow ->
                launch {
                    flow.collect { exportUi ->
                        _uiState.value =
                            _uiState.value.copy(exportState = exportUi)
                    }
                }
            }
        }
    }

    fun initializeProject(
        projectId: String = "project_default",
        projectTitle: String = "VideoMasterAI Project",
        initialTimeline: TimelineState = TimelineState(),
        firebaseAppId: String? = null,
        razorpayKeyId: String? = null
    ) {
        undoRedoManager.clear()

        val timeline =
            timelineController.ensureDefaultTracks(initialTimeline)

        aiOrchestrator.initialize(
            firebaseAppId = firebaseAppId,
            razorpayKeyId = razorpayKeyId
        )

        _uiState.value = _uiState.value.copy(
            projectId = projectId,
            projectTitle = projectTitle,
            timeline = timeline,
            playheadPositionMs = 0L,
            isPlaying = false,
            selectedClipId = null,
            canUndo = false,
            canRedo = false,
            bannerMessage = null,
            errorMessage = null
        )
    }

    fun selectTool(tool: EditorBottomTool) {
        val nextTool =
            if (_uiState.value.activeTool == tool) {
                EditorBottomTool.NONE
            } else {
                tool
            }

        _uiState.value =
            _uiState.value.copy(activeTool = nextTool)
    }

    fun selectClip(clipId: String?) {
        val timeline = timelineController.selectClip(
            _uiState.value.timeline,
            clipId
        )

        _uiState.value = _uiState.value.copy(
            selectedClipId = clipId,
            timeline = timeline
        )
    }

    fun selectOverlay(overlayId: String?) {
        _uiState.value =
            _uiState.value.copy(selectedOverlayId = overlayId)
    }

    fun setPlaying(playing: Boolean) {
        _uiState.value =
            _uiState.value.copy(isPlaying = playing)
    }

    fun seekTo(positionMs: Long) {
        val timeline = timelineController.seekTo(
            _uiState.value.timeline,
            positionMs
        )

        _uiState.value = _uiState.value.copy(
            playheadPositionMs = timeline.playheadPositionMs,
            timeline = timeline
        )
    }

    fun setAspectRatio(option: CanvasAspectRatio) {
        _uiState.value =
            _uiState.value.copy(aspectRatio = option)
    }

    fun splitSelectedClipAtPlayhead() {
        val state = _uiState.value
        val clipId = state.selectedClipId ?: return

        val updated = clipEditEngine.splitClipAt(
            state = state.timeline,
            clipId = clipId,
            splitTimeMs = state.playheadPositionMs
        )

        if (updated == state.timeline) {
            _uiState.value = state.copy(
                errorMessage = "Clip cannot be split at this position"
            )
            return
        }

        pushUndoSnapshot()

        commitTimeline(
            updated,
            "Clip split successfully"
        )
    }

    fun deleteSelectedClip() {
        val state = _uiState.value
        val clipId = state.selectedClipId ?: return

        if (state.timeline.tracks.none {
                track -> track.clips.any { it.id == clipId }
            }) return

        pushUndoSnapshot()

        val updated = timelineController.removeClip(
            state.timeline,
            clipId
        )

        _uiState.value = _uiState.value.copy(
            selectedClipId = null,
            selectedOverlayId = null
        )

        commitTimeline(updated, "Clip deleted")
    }

    fun applySpeedPreset(preset: SpeedCurvePreset) {
        val state = _uiState.value
        val clipId = state.selectedClipId ?: run {
            _uiState.value = state.copy(
                errorMessage = "Please select a clip first"
            )
            return
        }

        val curveType = when (preset) {
            SpeedCurvePreset.NORMAL ->
                SpeedCurveType.NORMAL

            SpeedCurvePreset.MONTAGE ->
                SpeedCurveType.MONTAGE

            SpeedCurvePreset.BULLET ->
                SpeedCurveType.BULLET

            SpeedCurvePreset.JUMP_CUT ->
                SpeedCurveType.JUMP_CUT

            SpeedCurvePreset.SLOW_MOTION ->
                SpeedCurveType.CUSTOM

            SpeedCurvePreset.FAST ->
                SpeedCurveType.CUSTOM

            SpeedCurvePreset.CUSTOM ->
                SpeedCurveType.CUSTOM
        }

        val multiplier = when (preset) {
            SpeedCurvePreset.SLOW_MOTION -> 0.5f
            SpeedCurvePreset.FAST -> 2f
            else -> 1f
        }

        pushUndoSnapshot()

        val updated = speedCurveEngine.applySpeedCurve(
            state = state.timeline,
            clipId = clipId,
            curveType = curveType,
            customMultiplier = multiplier
        )

        _uiState.value = _uiState.value.copy(
            speedPreset = preset
        )

        commitTimeline(
            updated,
            "Speed curve applied: ${preset.name}"
        )
    }

    fun setTransitionType(transitionType: String) {
        _uiState.value = _uiState.value.copy(
            transitionType = transitionType,
            bannerMessage = "Transition selected: $transitionType"
        )
    }

    fun setFilterPreset(preset: FilterPreset) {
        _uiState.value = _uiState.value.copy(
            filterPreset = preset,
            bannerMessage = "Filter selected: ${preset.label}"
        )
    }

    fun updateColorGrading(
        params: com.djgyansingh.videomasterai.model.ColorGradingParams
    ) {
        _uiState.value =
            _uiState.value.copy(colorGrading = params)
    }

    fun setVideoEffect(effect: EffectItem?) {
        _uiState.value = _uiState.value.copy(
            activeEffect = effect,
            bannerMessage = effect?.name ?: "Effect removed"
        )
    }

    fun addTextOverlay(overlay: TextOverlayItem) {
        _uiState.value = _uiState.value.copy(
            textOverlays = _uiState.value.textOverlays + overlay,
            selectedOverlayId = overlay.id,
            bannerMessage = "Text added"
        )
    }

    fun updateTextOverlay(overlay: TextOverlayItem) {
        _uiState.value = _uiState.value.copy(
            textOverlays = _uiState.value.textOverlays.map {
                if (it.id == overlay.id) overlay else it
            }
        )
    }

    fun deleteTextOverlay(overlayId: String) {
        _uiState.value = _uiState.value.copy(
            textOverlays = _uiState.value.textOverlays.filterNot {
                it.id == overlayId
            },
            selectedOverlayId = null
        )
    }

    fun addStickerOverlay(overlay: StickerPlacement) {
        _uiState.value = _uiState.value.copy(
            stickerOverlays = _uiState.value.stickerOverlays + overlay,
            selectedOverlayId = overlay.id,
            bannerMessage = "Sticker added"
        )
    }

    fun addAudioTrack(track: AudioTrackItem) {
        _uiState.value = _uiState.value.copy(
            audioTracks = _uiState.value.audioTracks + track,
            bannerMessage = "Audio track added"
        )
    }

    fun removeAudioTrack(trackId: String) {
        _uiState.value = _uiState.value.copy(
            audioTracks = _uiState.value.audioTracks.filterNot {
                it.id == trackId
            }
        )
    }

    fun updateExportConfig(config: ExportConfig) {
        _uiState.value =
            _uiState.value.copy(exportConfig = config)
    }

    fun startExport(customDisplayName: String? = null) {
        val coordinator = exportCoordinator

        if (coordinator == null) {
            _uiState.value = _uiState.value.copy(
                errorMessage = "ExportCoordinator not attached"
            )
            return
        }

        if (_uiState.value.timeline.tracks
                .none { it.clips.isNotEmpty() }) {
            _uiState.value = _uiState.value.copy(
                errorMessage = "Timeline is empty"
            )
            return
        }

        coordinator.beginExport(
            scope = scope,
            timeline = _uiState.value.timeline,
            config = _uiState.value.exportConfig,
            useForegroundService = true,
            autoSaveToGallery = true,
            customDisplayName = customDisplayName
        )
    }

    fun cancelExport() {
        exportCoordinator?.cancelExport()
    }

    fun shareExportedVideo(): Boolean {
        val exportState = _uiState.value.exportState
        val helper = exportShareHelper ?: return false

        val path = exportState.tempOutputFilePath.orEmpty()
        val uri = exportState.galleryContentUri

        if (path.isBlank() && uri == null) return false

        return helper.shareVideo(
            filePath = path,
            directContentUri = uri
        )
    }

    fun updateAiPrompt(prompt: String) {
        _uiState.value =
            _uiState.value.copy(aiPrompt = prompt)
    }

    fun updateAiMode(mode: AiGenerationMode) {
        val state = _uiState.value

        val prompt = if (state.aiPrompt.isBlank()) {
            aiPromptBuilder.buildPrompt(
                userPrompt = "",
                mode = mode,
                languageCode = "hi"
            )
        } else {
            state.aiPrompt
        }

        _uiState.value = state.copy(
            aiMode = mode,
            aiPrompt = prompt
        )
    }

    fun updateAiStyle(style: AiVisualStyle) {
        _uiState.value =
            _uiState.value.copy(aiStyle = style)
    }

    fun updateAiSourceImage(imageUri: String?) {
        _uiState.value =
            _uiState.value.copy(aiSourceImageUri = imageUri)
    }

    fun updateAiDurationSeconds(seconds: Int) {
        _uiState.value = _uiState.value.copy(
            aiDurationSeconds = seconds.coerceIn(3, 15)
        )
    }

    fun generateAiVideo(languageCode: String = "hi") {
        val state = _uiState.value

        val prompt = aiPromptBuilder.buildPrompt(
            userPrompt = state.aiPrompt,
            mode = state.aiMode,
            style = state.aiStyle,
            aspectRatio = when (state.aspectRatio) {
                CanvasAspectRatio.RATIO_9_16 -> "9:16"
                CanvasAspectRatio.RATIO_16_9 -> "16:9"
                CanvasAspectRatio.RATIO_1_1 -> "1:1"
                CanvasAspectRatio.RATIO_4_5 -> "4:5"
            },
            languageCode = languageCode
        )

        if (prompt.isBlank()) {
            _uiState.value = state.copy(
                errorMessage = "Please enter an AI video prompt"
            )
            return
        }

        aiOrchestrator.startGeneration(
            scope = scope,
            prompt = prompt,
            mode = state.aiMode,
            style = state.aiStyle,
            sourceImageUri = state.aiSourceImageUri,
            aspectRatio = when (state.aspectRatio) {
                CanvasAspectRatio.RATIO_9_16 -> "9:16"
                CanvasAspectRatio.RATIO_16_9 -> "16:9"
                CanvasAspectRatio.RATIO_1_1 -> "1:1"
                CanvasAspectRatio.RATIO_4_5 -> "4:5"
            },
            durationSeconds = state.aiDurationSeconds,
            languageCode = languageCode
        )
    }

    fun insertGeneratedAiClipIntoTimeline(): Boolean {
        val state = _uiState.value
        val outputUri = state.aiState.outputUri ?: return false

        val timeline = timelineController.ensureDefaultTracks(
            state.timeline
        )

        val videoTrack = timeline.tracks.firstOrNull {
            it.layerType == LayerType.VIDEO && !it.isLocked
        } ?: run {
            _uiState.value = state.copy(
                errorMessage = "Video track is not available"
            )
            return false
        }

        val startTime = videoTrack.clips.maxOfOrNull {
            it.endTimeMs
        } ?: 0L

        val duration = state.aiDurationSeconds * 1000L

        val clip = Clip(
            id = "ai_${UUID.randomUUID()}",
            trackId = videoTrack.id,
            layerType = LayerType.VIDEO,
            sourceType = MediaSourceType.GENERATED_AI,
            sourceUri = outputUri,
            label = "AI Generated Video",
            startTimeMs = startTime,
            durationMs = duration,
            sourceStartOffsetMs = 0L,
            sourceEndOffsetMs = duration
        )

        pushUndoSnapshot()

        val updated = timelineController.addClipToTrack(
            state = timeline,
            trackId = videoTrack.id,
            clip = clip
        )

        commitTimeline(
            updated,
            "AI generated video added to timeline"
        )

        return true
    }

    fun createCheckoutOrder(plan: CreditPlan): PaymentOrderRequest {
        return aiOrchestrator.initiatePlanCheckout(plan)
    }

    fun onPaymentSuccess(
        order: PaymentOrderRequest,
        paymentId: String
    ) {
        aiOrchestrator.completePlanCheckout(
            order = order,
            razorpayPaymentId = paymentId
        )
    }

    fun onPaymentFailed(
        order: PaymentOrderRequest,
        reason: String
    ) {
        aiOrchestrator.failPlanCheckout(
            order = order,
            reason = reason
        )
    }

    fun undo() {
        val state = _uiState.value

        val snapshot = undoRedoManager.undo(state.timeline)
            ?: return

        val timeline = timelineController.recalculateDuration(snapshot)

        _uiState.value = state.copy(
            timeline = timeline,
            playheadPositionMs = timeline.playheadPositionMs,
            canUndo = undoRedoManager.canUndo,
            canRedo = undoRedoManager.canRedo,
            bannerMessage = "Undid last change",
            errorMessage = null
        )
    }

    fun redo() {
        val state = _uiState.value

        val snapshot = undoRedoManager.redo(state.timeline)
            ?: return

        val timeline = timelineController.recalculateDuration(snapshot)

        _uiState.value = state.copy(
            timeline = timeline,
            playheadPositionMs = timeline.playheadPositionMs,
            canUndo = undoRedoManager.canUndo,
            canRedo = undoRedoManager.canRedo,
            bannerMessage = "Redid change",
            errorMessage = null
        )
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(
            bannerMessage = null,
            errorMessage = null
        )
    }

    private fun pushUndoSnapshot() {
        undoRedoManager.recordState(
            _uiState.value.timeline
        )
    }

    private fun commitTimeline(
        updated: TimelineState,
        message: String
    ) {
        val timeline = timelineController.recalculateDuration(updated)

        _uiState.value = _uiState.value.copy(
            timeline = timeline,
            playheadPositionMs = timeline.playheadPositionMs,
            selectedClipId = timeline.selectedClipId
                ?: _uiState.value.selectedClipId,
            canUndo = undoRedoManager.canUndo,
            canRedo = undoRedoManager.canRedo,
            bannerMessage = message,
            errorMessage = null
        )
    }

    fun release() {
        stateSyncJob?.cancel()
        stateSyncJob = null
        aiOrchestrator.cancelGeneration()
    }
}
