package com.djgyansingh.videomasterai.ui

import com.djgyansingh.videomasterai.ai.AiGenerationMode
import com.djgyansingh.videomasterai.ai.AiProjectIntegrationBridge
import com.djgyansingh.videomasterai.ai.AiVideoOrchestrator
import com.djgyansingh.videomasterai.ai.AiVisualStyle
import com.djgyansingh.videomasterai.ai.CreditPlan
import com.djgyansingh.videomasterai.ai.PaymentOrderRequest
import com.djgyansingh.videomasterai.editing.ClipEditEngine
import com.djgyansingh.videomasterai.editing.SpeedCurveEngine
import com.djgyansingh.videomasterai.editing.TimelineController
import com.djgyansingh.videomasterai.editing.UndoRedoManager
import com.djgyansingh.videomasterai.export.ExportCoordinator
import com.djgyansingh.videomasterai.export.ExportShareHelper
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class EditorViewModel(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val timelineController: TimelineController = TimelineController(),
    private val clipEditEngine: ClipEditEngine = ClipEditEngine(),
    private val speedCurveEngine: SpeedCurveEngine = SpeedCurveEngine(),
    private val undoRedoManager: UndoRedoManager = UndoRedoManager(),
    private val exportCoordinator: ExportCoordinator? = null,
    private val exportShareHelper: ExportShareHelper? = null,
    private val aiOrchestrator: AiVideoOrchestrator = AiVideoOrchestrator(),
    private val aiIntegrationBridge: AiProjectIntegrationBridge = AiProjectIntegrationBridge()
) {

    private val _uiState = MutableStateFlow(EditorScreenState())
    val uiState: StateFlow<EditorScreenState> = _uiState.asStateFlow()

    private var stateSyncJob: Job? = null

    init {
        observeSubsystems()
    }

    private fun observeSubsystems() {
        stateSyncJob?.cancel()
        stateSyncJob = scope.launch {
            launch {
                aiOrchestrator.uiState.collect { aiUi ->
                    _uiState.value = _uiState.value.copy(aiState = aiUi)
                }
            }
            exportCoordinator?.state?.let { expFlow ->
                launch {
                    expFlow.collect { expUi ->
                        _uiState.value = _uiState.value.copy(exportState = expUi)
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
        aiOrchestrator.initialize(
            firebaseAppId = firebaseAppId,
            razorpayKeyId = razorpayKeyId
        )
        _uiState.value = _uiState.value.copy(
            projectId = projectId,
            projectTitle = projectTitle,
            timeline = initialTimeline,
            playheadPositionMs = 0L,
            isPlaying = false,
            canUndo = false,
            canRedo = false,
            bannerMessage = null,
            errorMessage = null
        )
    }

    fun selectTool(tool: EditorBottomTool) {
        val nextTool = if (_uiState.value.activeTool == tool) EditorBottomTool.NONE else tool
        _uiState.value = _uiState.value.copy(activeTool = nextTool)
    }

    fun selectClip(clipId: String?) {
        _uiState.value = _uiState.value.copy(selectedClipId = clipId)
    }

    fun selectOverlay(overlayId: String?) {
        _uiState.value = _uiState.value.copy(selectedOverlayId = overlayId)
    }

    fun setPlaying(playing: Boolean) {
        _uiState.value = _uiState.value.copy(isPlaying = playing)
    }

    fun seekTo(positionMs: Long) {
        val maxMs = _uiState.value.timeline.totalDurationMs.coerceAtLeast(0L)
        val clamped = positionMs.coerceIn(0L, maxMs)
        _uiState.value = _uiState.value.copy(
            playheadPositionMs = clamped,
            timeline = _uiState.value.timeline.copy(playheadMs = clamped)
        )
    }

    fun setAspectRatio(option: AspectRatioOption) {
        _uiState.value = _uiState.value.copy(aspectRatio = option)
    }

    fun splitSelectedClipAtPlayhead() {
        val clipId = _uiState.value.selectedClipId ?: return
        val splitAt = _uiState.value.playheadPositionMs
        pushUndoSnapshot()
        val updated = clipEditEngine.splitClip(_uiState.value.timeline, clipId, splitAt)
        commitTimeline(updated, "Clip split")
    }

    fun deleteSelectedClip() {
        val clipId = _uiState.value.selectedClipId ?: return
        pushUndoSnapshot()
        val updated = clipEditEngine.deleteClip(_uiState.value.timeline, clipId)
        _uiState.value = _uiState.value.copy(selectedClipId = null)
        commitTimeline(updated, "Clip deleted")
    }

    fun applySpeedPreset(preset: SpeedCurvePreset) {
        val clipId = _uiState.value.selectedClipId
        pushUndoSnapshot()
        val updated = if (clipId != null) {
            speedCurveEngine.applyPresetToClip(_uiState.value.timeline, clipId, preset)
        } else {
            _uiState.value.timeline
        }
        _uiState.value = _uiState.value.copy(speedPreset = preset)
        commitTimeline(updated, "Speed curve: ${preset.name}")
    }

    fun setTransitionType(transitionType: TransitionType) {
        _uiState.value = _uiState.value.copy(
            transitionType = transitionType,
            bannerMessage = "Transition selected: ${transitionType.name}"
        )
    }

    fun setFilterPreset(preset: FilterPreset) {
        _uiState.value = _uiState.value.copy(
            filterPreset = preset,
            bannerMessage = "Filter applied: ${preset.name}"
        )
    }

    fun updateColorGrading(params: ColorGradingParams) {
        _uiState.value = _uiState.value.copy(colorGrading = params)
    }

    fun setVideoEffect(effect: VideoEffectType) {
        _uiState.value = _uiState.value.copy(
            activeEffect = effect,
            bannerMessage = "Effect: ${effect.name}"
        )
    }

    fun addTextOverlay(overlay: TextOverlay) {
        _uiState.value = _uiState.value.copy(
            textOverlays = _uiState.value.textOverlays + overlay,
            selectedOverlayId = overlay.id
        )
    }

    fun addStickerOverlay(overlay: StickerOverlay) {
        _uiState.value = _uiState.value.copy(
            stickerOverlays = _uiState.value.stickerOverlays + overlay,
            selectedOverlayId = overlay.id
        )
    }

    fun addAudioTrack(track: AudioTrack) {
        _uiState.value = _uiState.value.copy(
            audioTracks = _uiState.value.audioTracks + track
        )
    }

    fun setExportPreset(preset: ExportPreset) {
        _uiState.value = _uiState.value.copy(
            exportConfig = ExportConfig(preset = preset)
        )
    }

    fun updateExportConfig(config: ExportConfig) {
        _uiState.value = _uiState.value.copy(exportConfig = config)
    }

    fun startExport(customDisplayName: String? = null) {
        val coordinator = exportCoordinator
        if (coordinator == null) {
            _uiState.value = _uiState.value.copy(errorMessage = "ExportCoordinator not attached")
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
        val exp = _uiState.value.exportState
        val helper = exportShareHelper ?: return false
        val path = exp.tempOutputFilePath ?: return false
        return helper.shareVideo(
            filePath = path,
            directContentUri = exp.galleryContentUri
        )
    }

    fun updateAiPrompt(prompt: String) {
        _uiState.value = _uiState.value.copy(aiPrompt = prompt)
    }

    fun updateAiMode(mode: AiGenerationMode) {
        val currentPrompt = _uiState.value.aiPrompt
        val nextPrompt = if (currentPrompt.isBlank()) {
            aiIntegrationBridge.buildDefaultPromptForMode(mode = mode, languageCode = "hi")
        } else {
            currentPrompt
        }
        _uiState.value = _uiState.value.copy(
            aiMode = mode,
            aiPrompt = nextPrompt
        )
    }

    fun updateAiStyle(style: AiVisualStyle) {
        _uiState.value = _uiState.value.copy(aiStyle = style)
    }

    fun updateAiSourceImage(imageUri: String?) {
        _uiState.value = _uiState.value.copy(aiSourceImageUri = imageUri)
    }

    fun updateAiDurationSeconds(seconds: Int) {
        _uiState.value = _uiState.value.copy(aiDurationSeconds = seconds.coerceIn(3, 15))
    }

    fun generateAiVideo(languageCode: String = "hi") {
        val s = _uiState.value
        val effectivePrompt = s.aiPrompt.ifBlank {
            aiIntegrationBridge.buildDefaultPromptForMode(mode = s.aiMode, languageCode = languageCode)
        }
        aiOrchestrator.startGeneration(
            scope = scope,
            prompt = effectivePrompt,
            mode = s.aiMode,
            style = s.aiStyle,
            sourceImageUri = s.aiSourceImageUri,
            aspectRatio = s.aspectRatio.ratioLabel,
            durationSeconds = s.aiDurationSeconds,
            languageCode = languageCode
        )
    }

    fun insertGeneratedAiClipIntoTimeline(): Boolean {
        val outputUri = _uiState.value.aiState.outputUri ?: return false
        val durationMs = _uiState.value.aiDurationSeconds * 1000L
        pushUndoSnapshot()
        val insertRes = aiIntegrationBridge.appendGeneratedClipToTimeline(
            timeline = _uiState.value.timeline,
            generatedVideoUri = outputUri,
            durationMs = durationMs
        )
        if (!insertRes.success) {
            _uiState.value = _uiState.value.copy(errorMessage = insertRes.errorMessage)
            return false
        }
        commitTimeline(insertRes.updatedTimeline, "AI clip added to timeline")
        return true
    }

    fun createCheckoutOrder(plan: CreditPlan): PaymentOrderRequest {
        return aiOrchestrator.initiatePlanCheckout(plan)
    }

    fun onPaymentSuccess(order: PaymentOrderRequest, paymentId: String) {
        aiOrchestrator.completePlanCheckout(order = order, razorpayPaymentId = paymentId)
    }

    fun onPaymentFailed(order: PaymentOrderRequest, reason: String) {
        aiOrchestrator.failPlanCheckout(order = order, reason = reason)
    }

    fun undo() {
        val snapshot = undoRedoManager.undo(_uiState.value.timeline) ?: return
        _uiState.value = _uiState.value.copy(
            timeline = snapshot,
            canUndo = undoRedoManager.canUndo,
            canRedo = undoRedoManager.canRedo,
            bannerMessage = "Undid last change"
        )
    }

    fun redo() {
        val snapshot = undoRedoManager.redo(_uiState.value.timeline) ?: return
        _uiState.value = _uiState.value.copy(
            timeline = snapshot,
            canUndo = undoRedoManager.canUndo,
            canRedo = undoRedoManager.canRedo,
            bannerMessage = "Redid change"
        )
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(
            bannerMessage = null,
            errorMessage = null
        )
    }

    private fun pushUndoSnapshot() {
        undoRedoManager.recordState(_uiState.value.timeline)
    }

    private fun commitTimeline(updated: TimelineState, message: String) {
        timelineController.updateTimeline(updated)
        _uiState.value = _uiState.value.copy(
            timeline = updated,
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
