
package com.djgyansingh.videomasterai.viewmodel

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.djgyansingh.videomasterai.data.DraftStorage
import com.djgyansingh.videomasterai.engine.TimelineClip
import com.djgyansingh.videomasterai.media.Media3ExportEngine
import com.djgyansingh.videomasterai.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class EditorViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<EditorUiState>()
    private val redoStack = ArrayDeque<EditorUiState>()

    private var voiceRecorder: MediaRecorder? = null
    private var currentVoiceFile: File? = null
    private var appContextRef: Context? = null

    companion object {
        private const val MAX_UNDO = 35
        private const val MIN_CLIP_DURATION_MS = 300L
        private const val MIN_SPLIT_DURATION_MS = 800L
        private const val MIN_AUDIO_SEGMENT_MS = 100L
    }

    // ---------------------------------------------------------
    // CONTEXT AND DRAFTS
    // ---------------------------------------------------------

    fun attachContextAndLoadPersistedDrafts(context: Context) {
        val ctx = context.applicationContext
        appContextRef = ctx

        val persisted = DraftStorage.loadDrafts(ctx)

        if (persisted.isNotEmpty() && _uiState.value.drafts.isEmpty()) {
            val firstSettings =
                persisted.firstOrNull()?.settings ?: _uiState.value.settings

            _uiState.update { state ->
                state.copy(
                    drafts = persisted,
                    settings = firstSettings
                )
            }
        }
    }

    fun persistUriPermission(context: Context, uri: Uri?) {
        if (uri == null || uri.scheme != "content") return

        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }

    private fun buildDraftSummary(
        id: String,
        name: String,
        updatedAt: String,
        state: EditorUiState
    ): ProjectDraftSummary {
        return ProjectDraftSummary(
            id = id,
            name = name,
            updatedAt = updatedAt,
            clipCount = state.clips.size,
            aspectRatio = state.aspectRatio,
            canvasBackground = state.canvasBackground,
            settings = state.settings,
            clipUris = state.clips.map { it.uriString },
            pipUris = state.pipLayers.map { it.uriString },
            audioUris = state.audioTracks.map { it.uriString },
            clipsSnapshot = state.clips,
            pipSnapshot = state.pipLayers,
            audioSnapshot = state.audioTracks,
            overlaysSnapshot = state.overlays
        )
    }

    private fun recordSnapshot(context: Context? = appContextRef) {
        val current = _uiState.value

        if (undoStack.size >= MAX_UNDO) {
            undoStack.removeFirst()
        }

        undoStack.addLast(current)
        redoStack.clear()

        _uiState.update {
            it.copy(
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }

        viewModelScope.launch {
            yield()
            triggerAutoSaveIfEnabled(context)
        }
    }

    private fun triggerAutoSaveIfEnabled(context: Context? = appContextRef) {
        val current = _uiState.value

        if (!current.settings.autoSaveEnabled) return

        val now = SimpleDateFormat(
            "hh:mm:ss a",
            Locale.getDefault()
        ).format(Date())

        val currentDraft = buildDraftSummary(
            id = "active_draft",
            name = "Project (${current.clips.size} clips)",
            updatedAt = now,
            state = current
        )

        val updatedDrafts = listOf(currentDraft) +
            current.drafts.filterNot { it.id == "active_draft" }

        _uiState.update { state ->
            state.copy(
                lastAutoSavedTime = now,
                drafts = updatedDrafts,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }

        context?.let { ctx ->
            runCatching {
                DraftStorage.saveDrafts(ctx, updatedDrafts)
            }
        }
    }

    fun saveManualDraft(context: Context, name: String) {
        appContextRef = context.applicationContext

        val current = _uiState.value

        current.clips.forEach {
            persistUriPermission(context, it.uri)
        }

        current.pipLayers.forEach {
            persistUriPermission(context, it.uri)
        }

        current.audioTracks.forEach {
            persistUriPermission(context, it.uri)
        }

        val now = SimpleDateFormat(
            "dd MMM, hh:mm a",
            Locale.getDefault()
        ).format(Date())

        val draft = buildDraftSummary(
            id = UUID.randomUUID().toString(),
            name = name.ifBlank {
                "DJ Gyan Mix #${current.drafts.size + 1}"
            },
            updatedAt = now,
            state = current
        )

        val updatedDrafts = listOf(draft) + current.drafts

        _uiState.update {
            it.copy(
                lastAutoSavedTime = now,
                drafts = updatedDrafts
            )
        }

        runCatching {
            DraftStorage.saveDrafts(context, updatedDrafts)
        }
    }

    fun loadDraft(context: Context, draft: ProjectDraftSummary) {
        appContextRef = context.applicationContext
        recordSnapshot(context)

        val restoredClips =
            if (draft.clipsSnapshot.isNotEmpty()) {
                draft.clipsSnapshot.map { clip ->
                    val uri = Uri.parse(clip.uriString)
                    persistUriPermission(context, uri)
                    clip.copy(uri = uri)
                }
            } else {
                draft.clipUris.mapIndexed { idx, rawUri ->
                    val uri = Uri.parse(rawUri)
                    persistUriPermission(context, uri)

                    VideoClipItem(
                        uri = uri,
                        uriString = rawUri,
                        title = "Restored Clip ${idx + 1}"
                    )
                }
            }

        val restoredPip =
            if (draft.pipSnapshot.isNotEmpty()) {
                draft.pipSnapshot.map { pip ->
                    val uri = Uri.parse(pip.uriString)
                    persistUriPermission(context, uri)
                    pip.copy(uri = uri)
                }
            } else {
                draft.pipUris.mapIndexed { idx, rawUri ->
                    val uri = Uri.parse(rawUri)
                    persistUriPermission(context, uri)

                    PipLayerItem(
                        uri = uri,
                        uriString = rawUri,
                        title = "PIP ${idx + 1}"
                    )
                }
            }

        val restoredAudio =
            if (draft.audioSnapshot.isNotEmpty()) {
                draft.audioSnapshot.map { audio ->
                    val uri = Uri.parse(audio.uriString)
                    persistUriPermission(context, uri)
                    audio.copy(uri = uri)
                }
            } else {
                draft.audioUris.mapIndexed { idx, rawUri ->
                    val uri = Uri.parse(rawUri)
                    persistUriPermission(context, uri)

                    val duration = extractDurationMs(context, uri)

                    AudioTrackItem(
                        title = "Audio ${idx + 1}",
                        uri = uri,
                        uriString = rawUri,
                        durationMs = duration,
                        trimStartMs = 0L,
                        trimEndMs = duration
                    )
                }
            }

        _uiState.update {
            it.copy(
                clips = restoredClips,
                selectedClipId = restoredClips.firstOrNull()?.id,
                pipLayers = restoredPip,
                audioTracks = restoredAudio,
                overlays = draft.overlaysSnapshot,
                aspectRatio = draft.aspectRatio,
                canvasBackground = draft.canvasBackground,
                settings = draft.settings
            )
        }

        Toast.makeText(
            context,
            "Draft loaded: ${draft.name}",
            Toast.LENGTH_SHORT
        ).show()

        triggerAutoSaveIfEnabled(context)
    }

    fun deleteDraft(context: Context, id: String) {
        appContextRef = context.applicationContext

        val updated = _uiState.value.drafts.filterNot {
            it.id == id
        }

        _uiState.update {
            it.copy(drafts = updated)
        }

        runCatching {
            DraftStorage.saveDrafts(context, updated)
        }
    }

    // ---------------------------------------------------------
    // SETTINGS
    // ---------------------------------------------------------

    fun updateSettings(transform: (StudioSettings) -> StudioSettings) {
        _uiState.update { state ->
            state.copy(settings = transform(state.settings))
        }

        triggerAutoSaveIfEnabled()
    }

    fun setAutoSave(enabled: Boolean) {
        updateSettings {
            it.copy(autoSaveEnabled = enabled)
        }
    }

    fun setWatermark(
        enabled: Boolean,
        customText: String? = null
    ) {
        updateSettings {
            it.copy(
                watermarkEnabled = enabled,
                watermarkText = customText ?: it.watermarkText
            )
        }
    }

    fun setAspectRatio(ratio: CanvasAspectRatio) {
        if (_uiState.value.aspectRatio == ratio) return

        recordSnapshot()
        _uiState.update {
            it.copy(aspectRatio = ratio)
        }
    }

    fun setCanvasBackground(bg: CanvasBackgroundType) {
        if (_uiState.value.canvasBackground == bg) return

        recordSnapshot()
        _uiState.update {
            it.copy(canvasBackground = bg)
        }
    }

    fun updatePlaybackState(
        playing: Boolean,
        positionMs: Long
    ) {
        _uiState.update {
            it.copy(
                isPlaying = playing,
                currentPositionMs = positionMs.coerceAtLeast(0L)
            )
        }
    }

    // ---------------------------------------------------------
    // UNDO / REDO
    // ---------------------------------------------------------

    fun undo() {
        if (undoStack.isEmpty()) return

        val previous = undoStack.removeLast()
        redoStack.addLast(_uiState.value)

        _uiState.value = previous.copy(
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty()
        )

        triggerAutoSaveIfEnabled()
    }

    fun redo() {
        if (redoStack.isEmpty()) return

        val next = redoStack.removeLast()
        undoStack.addLast(_uiState.value)

        _uiState.value = next.copy(
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty()
        )

        triggerAutoSaveIfEnabled()
    }

    // ---------------------------------------------------------
    // VIDEO CLIPS
    // ---------------------------------------------------------

    fun importClip(
        context: Context,
        uri: Uri,
        title: String
    ) {
        appContextRef = context.applicationContext
        persistUriPermission(context, uri)

        val durationMs = extractDurationMs(context, uri)

        val newClip = VideoClipItem(
            uri = uri,
            uriString = uri.toString(),
            title = title,
            sourceDurationMs = durationMs,
            trimStartMs = 0L,
            trimEndMs = durationMs
        )

        recordSnapshot(context)

        _uiState.update { state ->
            state.copy(
                clips = state.clips + newClip,
                selectedClipId = newClip.id
            )
        }
    }

    private fun extractDurationMs(
        context: Context,
        uri: Uri
    ): Long {
        val retriever = MediaMetadataRetriever()

        return try {
            retriever.setDataSource(context, uri)

            val timeStr = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_DURATION
            )

            (timeStr?.toLongOrNull() ?: 10_000L)
                .coerceAtLeast(1_000L)
        } catch (_: Exception) {
            10_000L
        } finally {
            runCatching {
                retriever.release()
            }
        }
    }

    fun selectClip(id: String) {
        if (_uiState.value.clips.none { it.id == id }) return

        _uiState.update {
            it.copy(selectedClipId = id)
        }
    }

    fun moveClip(fromIndex: Int, toIndex: Int) {
        val list = _uiState.value.clips.toMutableList()

        if (fromIndex !in list.indices || toIndex !in list.indices) return
        if (fromIndex == toIndex) return

        recordSnapshot()

        val item = list.removeAt(fromIndex)
        list.add(toIndex, item)

        _uiState.update {
            it.copy(clips = list)
        }
    }

    fun duplicateSelectedClip() {
        val selected = getSelectedClip() ?: return

        recordSnapshot()

        val copyItem = selected.copy(
            id = UUID.randomUUID().toString(),
            title = "${selected.title} Copy"
        )

        _uiState.update { state ->
            val idx = state.clips.indexOfFirst {
                it.id == selected.id
            }

            val updated = state.clips.toMutableList().apply {
                add(if (idx >= 0) idx + 1 else size, copyItem)
            }

            state.copy(
                clips = updated,
                selectedClipId = copyItem.id
            )
        }
    }

    fun cutDeleteSelectedClip() {
        val selected = getSelectedClip() ?: return

        recordSnapshot()

        _uiState.update { state ->
            val remaining = state.clips.filterNot {
                it.id == selected.id
            }

            state.copy(
                clips = remaining,
                selectedClipId = remaining.firstOrNull()?.id
            )
        }
    }

    fun trimSelectedClip(
        startMs: Long,
        endMs: Long,
        commitUndo: Boolean = true
    ) {
        val selected = getSelectedClip() ?: return
        val maxDur = selected.sourceDurationMs

        if (maxDur < MIN_CLIP_DURATION_MS) return

        val safeStart = startMs.coerceIn(
            0L,
            maxDur - MIN_CLIP_DURATION_MS
        )

        val safeEnd = endMs.coerceIn(
            safeStart + MIN_CLIP_DURATION_MS,
            maxDur
        )

        if (
            safeStart == selected.trimStartMs &&
            safeEnd == selected.trimEndMs
        ) return

        if (commitUndo) recordSnapshot()

        updateSelectedClip { clip ->
            clip.copy(
                trimStartMs = safeStart,
                trimEndMs = safeEnd
            )
        }
    }

    fun splitSelectedAt(fraction: Float) {
        val selected = getSelectedClip() ?: return
        val span = selected.trimEndMs - selected.trimStartMs

        if (span < MIN_SPLIT_DURATION_MS) return

        val splitPoint = (
            selected.trimStartMs +
                (span * fraction.coerceIn(0.15f, 0.85f)).toLong()
            ).coerceIn(
                selected.trimStartMs + MIN_CLIP_DURATION_MS,
                selected.trimEndMs - MIN_CLIP_DURATION_MS
            )

        recordSnapshot()

        val firstPart = selected.copy(
            title = "${selected.title} (1)",
            trimEndMs = splitPoint
        )

        val secondPart = selected.copy(
            id = UUID.randomUUID().toString(),
            title = "${selected.title} (2)",
            trimStartMs = splitPoint
        )

        _uiState.update { state ->
            val idx = state.clips.indexOfFirst {
                it.id == selected.id
            }

            if (idx < 0) return@update state

            val updated = state.clips.toMutableList().apply {
                removeAt(idx)
                add(idx, firstPart)
                add(idx + 1, secondPart)
            }

            state.copy(
                clips = updated,
                selectedClipId = secondPart.id
            )
        }
    }

    fun mergeWithNext() {
        val state = _uiState.value

        val idx = state.clips.indexOfFirst {
            it.id == state.selectedClipId
        }

        if (idx < 0 || idx >= state.clips.lastIndex) return

        val current = state.clips[idx]
        val next = state.clips[idx + 1]

        val canMerge =
            current.uriString == next.uriString &&
            current.trimEndMs == next.trimStartMs &&
            current.speed == next.speed &&
            current.volume == next.volume &&
            current.rotationDeg == next.rotationDeg &&
            current.flipHorizontal == next.flipHorizontal &&
            current.cropZoom == next.cropZoom &&
            current.filter == next.filter &&
            current.fx == next.fx &&
            current.reverse == next.reverse &&
            current.isMuted == next.isMuted

        if (!canMerge) return

        recordSnapshot()

        val merged = current.copy(
            title = "${current.title}+${next.title}",
            trimEndMs = next.trimEndMs
        )

        val updated = state.clips.toMutableList().apply {
            removeAt(idx + 1)
            set(idx, merged)
        }

        _uiState.update {
            it.copy(
                clips = updated,
                selectedClipId = merged.id
            )
        }
    }

    // ---------------------------------------------------------
    // SPEED AND REVERSE
    // ---------------------------------------------------------

    fun applySpeedCurvePreset(preset: SpeedCurvePreset) {
        if (getSelectedClip() == null) return

        recordSnapshot()

        updateSelectedClip { clip ->
            val pts = preset.points
            val avg = pts.average().toFloat().coerceIn(0.25f, 3.0f)

            clip.copy(
                speed = avg,
                speedCurve = preset,
                curvePoints = pts
            )
        }
    }

    fun setSelectedSpeed(
        speed: Float,
        curvePreset: SpeedCurvePreset? = null
    ) {
        if (curvePreset != null) {
            applySpeedCurvePreset(curvePreset)
            return
        }

        if (getSelectedClip() == null) return

        val safeSpeed = speed.coerceIn(0.25f, 3.0f)

        recordSnapshot()

        updateSelectedClip { clip ->
            clip.copy(
                speed = safeSpeed,
                speedCurve = SpeedCurvePreset.NORMAL,
                curvePoints = List(4) { safeSpeed }
            )
        }
    }

    fun updateCustomCurvePoint(
        index: Int,
        value: Float,
        commitUndo: Boolean = true
    ) {
        if (getSelectedClip() == null) return

        val current = getSelectedClip() ?: return
        val basePts = current.curvePoints.ifEmpty {
            SpeedCurvePreset.JUMP_CUT.points
        }

        if (index !in basePts.indices) return

        if (commitUndo) recordSnapshot()

        updateSelectedClip { clip ->
            val pts = clip.curvePoints.ifEmpty {
                SpeedCurvePreset.JUMP_CUT.points
            }.toMutableList()

            pts[index] = value.coerceIn(0.25f, 3.0f)

            clip.copy(
                speed = pts.average().toFloat().coerceIn(0.25f, 3.0f),
                speedCurve = SpeedCurvePreset.JUMP_CUT,
                curvePoints = pts
            )
        }
    }

    fun toggleReverseSelectedClip() {
        if (getSelectedClip() == null) return

        recordSnapshot()
        updateSelectedClip {
            it.copy(reverse = !it.reverse)
        }
    }

    fun freezeSelectedClip() {
        val selected = getSelectedClip() ?: return

        if (selected.sourceDurationMs <= 0L) return

        recordSnapshot()

        val freezeClip = selected.copy(
            id = UUID.randomUUID().toString(),
            title = "${selected.title} [Freeze 3s]",
            trimEndMs = (
                selected.trimStartMs + 3000L
                ).coerceAtMost(selected.sourceDurationMs),
            speed = 0.25f,
            speedCurve = SpeedCurvePreset.NORMAL,
            curvePoints = List(4) { 0.25f },
            isFrozenFrame = true
        )

        _uiState.update { state ->
            val idx = state.clips.indexOfFirst {
                it.id == selected.id
            }

            val updated = state.clips.toMutableList().apply {
                add(if (idx >= 0) idx + 1 else size, freezeClip)
            }

            state.copy(
                clips = updated,
                selectedClipId = freezeClip.id
            )
        }
    }

    // ---------------------------------------------------------
    // CLIP AUDIO AND TRANSFORM
    // ---------------------------------------------------------

    fun setSelectedClipVolume(
        vol: Float,
        commitUndo: Boolean = true
    ) {
        if (getSelectedClip() == null) return
        if (commitUndo) recordSnapshot()

        updateSelectedClip {
            it.copy(volume = vol.coerceIn(0f, 2f))
        }
    }

    fun rotateSelectedClip(deltaDeg: Int) {
        if (getSelectedClip() == null) return
        recordSnapshot()

        updateSelectedClip {
            it.copy(rotationDeg = (it.rotationDeg + deltaDeg) % 360)
        }
    }

    fun flipSelectedClip(horizontal: Boolean) {
        if (getSelectedClip() == null || !horizontal) return

        recordSnapshot()
        updateSelectedClip {
            it.copy(flipHorizontal = !it.flipHorizontal)
        }
    }

    fun setSelectedCropZoom(
        zoom: Float,
        commitUndo: Boolean = true
    ) {
        if (getSelectedClip() == null) return
        if (commitUndo) recordSnapshot()

        updateSelectedClip {
            it.copy(cropZoom = zoom.coerceIn(0.5f, 3.0f))
        }
    }

    // ---------------------------------------------------------
    // FILTERS, COLOR GRADING AND FX
    // ---------------------------------------------------------

    fun setSelectedFilter(filter: String) {
        if (getSelectedClip() == null) return
        recordSnapshot()

        updateSelectedClip {
            it.copy(filter = filter)
        }
    }

    fun setSelectedColorGrading(
        exposure: Float? = null,
        saturation: Float? = null,
        warmth: Float? = null,
        brightness: Float? = null,
        contrast: Float? = null,
        commitUndo: Boolean = true
    ) {
        if (getSelectedClip() == null) return
        if (commitUndo) recordSnapshot()

        updateSelectedClip {
            it.copy(
                exposure = exposure ?: it.exposure,
                saturation = saturation ?: it.saturation,
                warmth = warmth ?: it.warmth,
                brightness = brightness ?: it.brightness,
                contrast = contrast ?: it.contrast
            )
        }
    }

    fun setSelectedFx(fx: String) {
        if (getSelectedClip() == null) return
        recordSnapshot()

        updateSelectedClip {
            it.copy(fx = fx)
        }
    }

    fun setSelectedTransition(
        transition: TransitionType,
        durationMs: Long? = null
    ) {
        if (getSelectedClip() == null) return
        recordSnapshot()

        updateSelectedClip { clip ->
            val safeDuration = (
                durationMs ?: clip.transitionDurationMs
                ).coerceIn(200L, 3000L)

            val clipTransition = runCatching {
                ClipTransitionType.valueOf(transition.name)
            }.getOrDefault(ClipTransitionType.NONE)

            clip.copy(
                transition = clipTransition,
                transitionDurationMs =
                    if (
                        clipTransition == ClipTransitionType.NONE ||
                        clipTransition == ClipTransitionType.CUT
                    ) {
                        0L
                    } else {
                        safeDuration
                    }
            )
        }
    }

    // ---------------------------------------------------------
    // CHROMA KEY AND KEYFRAMES
    // ---------------------------------------------------------

    fun toggleSelectedChromaKey(enabled: Boolean) {
        if (getSelectedClip() == null) return
        recordSnapshot()

        updateSelectedClip {
            it.copy(chromaKeyEnabled = enabled)
        }
    }

    fun setSelectedAutoBgMatte(enabled: Boolean) {
        if (getSelectedClip() == null) return
        recordSnapshot()

        updateSelectedClip {
            it.copy(autoBgMatte = enabled)
        }
    }

    fun addKeyframeOnSelectedClip(
        timeMs: Long,
        value: Float
    ) {
        if (getSelectedClip() == null) return
        recordSnapshot()

        updateSelectedClip { clip ->
            val keyframe = ClipKeyframe(
                timeMs = timeMs.coerceAtLeast(0L),
                value = value
            )

            val updated = (
                clip.keyframes.filterNot {
                    it.timeMs == keyframe.timeMs
                } + keyframe
            ).sortedBy { it.timeMs }

            clip.copy(keyframes = updated)
        }
    }

    fun clearKeyframesOnSelectedClip() {
        if (getSelectedClip() == null) return
        recordSnapshot()

        updateSelectedClip {
            it.copy(keyframes = emptyList())
        }
    }

    // ---------------------------------------------------------
    // PIP LAYERS
    // ---------------------------------------------------------

    fun addPipLayer(
        context: Context,
        uri: Uri,
        title: String
    ) {
        appContextRef = context.applicationContext
        persistUriPermission(context, uri)

        val duration = extractDurationMs(context, uri)

        val layer = PipLayerItem(
            uri = uri,
            uriString = uri.toString(),
            title = title,
            durationMs = duration
        )

        recordSnapshot(context)

        _uiState.update { state ->
            state.copy(
                pipLayers = state.pipLayers + layer
            )
        }
    }

    fun updatePipLayer(
        id: String,
        transform: (PipLayerItem) -> PipLayerItem
    ) {
        if (_uiState.value.pipLayers.none { it.id == id }) return

        recordSnapshot()

        _uiState.update { state ->
            state.copy(
                pipLayers = state.pipLayers.map {
                    if (it.id == id) transform(it) else it
                }
            )
        }
    }

    fun removePipLayer(id: String) {
        if (_uiState.value.pipLayers.none { it.id == id }) return

        recordSnapshot()

        _uiState.update { state ->
            state.copy(
                pipLayers = state.pipLayers.filterNot {
                    it.id == id
                }
            )
        }
    }

    // ---------------------------------------------------------
    // AUDIO TRACKS
    // ---------------------------------------------------------

    fun addAudioTrack(
        context: Context,
        uri: Uri,
        title: String
    ) {
        appContextRef = context.applicationContext
        persistUriPermission(context, uri)

        val duration = extractDurationMs(context, uri)

        val audio = AudioTrackItem(
            title = title,
            uri = uri,
            uriString = uri.toString(),
            durationMs = duration,
            positionMs = 0L,
            trimStartMs = 0L,
            trimEndMs = duration
        )

        recordSnapshot(context)

        _uiState.update { state ->
            state.copy(
                audioTracks = state.audioTracks + audio
            )
        }
    }

    fun moveAudioTrack(
        id: String,
        positionMs: Long
    ) {
        if (_uiState.value.audioTracks.none { it.id == id }) return

        recordSnapshot()

        _uiState.update { state ->
            state.copy(
                audioTracks = state.audioTracks.map { audio ->
                    if (audio.id == id) {
                        audio.copy(
                            positionMs = positionMs.coerceAtLeast(0L)
                        )
                    } else {
                        audio
                    }
                }
            )
        }
    }

    fun trimAudioTrack(
        id: String,
        startMs: Long,
        endMs: Long
    ) {
        val audio = _uiState.value.audioTracks
            .firstOrNull { it.id == id } ?: return

        if (audio.durationMs < MIN_AUDIO_SEGMENT_MS * 2) return

        val safeStart = startMs.coerceIn(
            0L,
            audio.durationMs - MIN_AUDIO_SEGMENT_MS
        )

        val safeEnd = endMs.coerceIn(
            safeStart + MIN_AUDIO_SEGMENT_MS,
            audio.durationMs
        )

        if (
            safeStart == audio.trimStartMs &&
            safeEnd == audio.trimEndMs
        ) return

        recordSnapshot()

        _uiState.update { state ->
            state.copy(
                audioTracks = state.audioTracks.map {
                    if (it.id == id) {
                        it.copy(
                            trimStartMs = safeStart,
                            trimEndMs = safeEnd
                        )
                    } else {
                        it
                    }
                }
            )
        }
    }

    fun splitAudioTrackAt(
        id: String,
        splitOffsetMs: Long
    ) {
        val audio = _uiState.value.audioTracks
            .firstOrNull { it.id == id } ?: return

        if (
            audio.trimEndMs - audio.trimStartMs <
            MIN_AUDIO_SEGMENT_MS * 2
        ) return

        val split = splitOffsetMs.coerceIn(
            audio.trimStartMs + MIN_AUDIO_SEGMENT_MS,
            audio.trimEndMs - MIN_AUDIO_SEGMENT_MS
        )

        if (split <= audio.trimStartMs || split >= audio.trimEndMs) return

        recordSnapshot()

        val first = audio.copy(
            trimEndMs = split
        )

        val second = audio.copy(
            id = UUID.randomUUID().toString(),
            title = "${audio.title} (2)",
            trimStartMs = split,
            positionMs = audio.positionMs +
                (split - audio.trimStartMs)
        )

        _uiState.update { state ->
            val index = state.audioTracks.indexOfFirst {
                it.id == id
            }

            if (index < 0) return@update state

            val updated = state.audioTracks.toMutableList().apply {
                set(index, first)
                add(index + 1, second)
            }

            state.copy(audioTracks = updated)
        }
    }

    fun duplicateAudioTrack(id: String) {
        val audio = _uiState.value.audioTracks
            .firstOrNull { it.id == id } ?: return

        recordSnapshot()

        val duplicate = audio.copy(
            id = UUID.randomUUID().toString(),
            title = "${audio.title} Copy",
            positionMs = audio.positionMs + audio.trimmedDurationMs
        )

        _uiState.update { state ->
            val index = state.audioTracks.indexOfFirst {
                it.id == id
            }

            val updated = state.audioTracks.toMutableList().apply {
                add(if (index >= 0) index + 1 else size, duplicate)
            }

            state.copy(audioTracks = updated)
        }
    }

    fun toggleAudioMute(id: String) {
        val audio = _uiState.value.audioTracks
            .firstOrNull { it.id == id } ?: return

        recordSnapshot()

        _uiState.update { state ->
            state.copy(
                audioTracks = state.audioTracks.map {
                    if (it.id == id) {
                        it.copy(isMuted = !audio.isMuted)
                    } else {
                        it
                    }
                }
            )
        }
    }

    fun updateAudioVolume(
        id: String,
        volume: Float
    ) {
        if (_uiState.value.audioTracks.none { it.id == id }) return

        recordSnapshot()

        _uiState.update { state ->
            state.copy(
                audioTracks = state.audioTracks.map {
                    if (it.id == id) {
                        it.copy(volume = volume.coerceIn(0f, 2f))
                    } else {
                        it
                    }
                }
            )
        }
    }

    fun updateAudioFades(
        id: String,
        fadeInSec: Float? = null,
        fadeOutSec: Float? = null
    ) {
        if (_uiState.value.audioTracks.none { it.id == id }) return

        recordSnapshot()

        _uiState.update { state ->
            state.copy(
                audioTracks = state.audioTracks.map { audio ->
                    if (audio.id == id) {
                        audio.copy(
                            fadeInSec = (
                                fadeInSec ?: audio.fadeInSec
                            ).coerceAtLeast(0f),
                            fadeOutSec = (
                                fadeOutSec ?: audio.fadeOutSec
                            ).coerceAtLeast(0f)
                        )
                    } else {
                        audio
                    }
                }
            )
        }
    }

    fun addBeatMarker(
        id: String,
        timeMs: Long
    ) {
        if (_uiState.value.audioTracks.none { it.id == id }) return

        recordSnapshot()

        _uiState.update { state ->
            state.copy(
                audioTracks = state.audioTracks.map { audio ->
                    if (audio.id == id) {
                        audio.copy(
                            beatMarkersMs = (
                                audio.beatMarkersMs + timeMs.coerceAtLeast(0L)
                            ).distinct().sorted()
                        )
                    } else {
                        audio
                    }
                }
            )
        }
    }

    fun clearBeatMarkers(id: String) {
        if (_uiState.value.audioTracks.none { it.id == id }) return

        recordSnapshot()

        _uiState.update { state ->
            state.copy(
                audioTracks = state.audioTracks.map {
                    if (it.id == id) {
                        it.copy(beatMarkersMs = emptyList())
                    } else {
                        it
                    }
                }
            )
        }
    }

    fun toggleAudioNoiseReduction(id: String) {
        val audio = _uiState.value.audioTracks
            .firstOrNull { it.id == id } ?: return

        recordSnapshot()

        _uiState.update { state ->
            state.copy(
                audioTracks = state.audioTracks.map {
                    if (it.id == id) {
                        it.copy(noiseReduction = !audio.noiseReduction)
                    } else {
                        it
                    }
                }
            )
        }
    }

    fun removeAudioTrack(id: String) {
        if (_uiState.value.audioTracks.none { it.id == id }) return

        recordSnapshot()

        _uiState.update { state ->
            state.copy(
                audioTracks = state.audioTracks.filterNot {
                    it.id == id
                }
            )
        }
    }

    // ---------------------------------------------------------
    // VOICEOVER RECORDING
    // ---------------------------------------------------------

    fun startVoiceoverRecording(context: Context) {
        if (_uiState.value.isRecordingVoiceover) return

        appContextRef = context.applicationContext

        try {
            val outputFile = File(
                context.cacheDir,
                "voiceover_${System.currentTimeMillis()}.m4a"
            )

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioEncodingBitRate(128_000)
            recorder.setAudioSamplingRate(44_100)
            recorder.setOutputFile(outputFile.absolutePath)

            recorder.prepare()
            recorder.start()

            voiceRecorder = recorder
            currentVoiceFile = outputFile

            _uiState.update {
                it.copy(isRecordingVoiceover = true)
            }
        } catch (error: Exception) {
            runCatching {
                voiceRecorder?.reset()
                voiceRecorder?.release()
            }

            voiceRecorder = null
            currentVoiceFile = null

            _uiState.update {
                it.copy(isRecordingVoiceover = false)
            }

            Toast.makeText(
                context,
                "Voice recording failed: ${error.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun stopVoiceoverRecording(context: Context) {
        val recorder = voiceRecorder ?: return
        val outputFile = currentVoiceFile

        try {
            recorder.stop()
        } catch (_: RuntimeException) {
            outputFile?.delete()
        } finally {
            runCatching {
                recorder.reset()
                recorder.release()
            }

            voiceRecorder = null
            currentVoiceFile = null

            _uiState.update {
                it.copy(isRecordingVoiceover = false)
            }
        }

        if (
            outputFile == null ||
            !outputFile.exists() ||
            outputFile.length() <= 0L
        ) {
            Toast.makeText(
                context,
                "Voice recording file नहीं बनी।",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val uri = Uri.fromFile(outputFile)
        val duration = extractDurationMs(context, uri)

        val audio = AudioTrackItem(
            title = "Voiceover",
            uri = uri,
            uriString = uri.toString(),
            type = "voiceover",
            durationMs = duration,
            positionMs = _uiState.value.currentPositionMs,
            trimStartMs = 0L,
            trimEndMs = duration
        )

        recordSnapshot(context)

        _uiState.update { state ->
            state.copy(
                audioTracks = state.audioTracks + audio
            )
        }

        Toast.makeText(
            context,
            "Voiceover timeline में जोड़ दिया गया।",
            Toast.LENGTH_SHORT
        ).show()
    }

    // ---------------------------------------------------------
    // TEXT / STICKER OVERLAYS
    // ---------------------------------------------------------

    fun addOverlay(overlay: TextOverlayItem) {
        recordSnapshot()

        _uiState.update { state ->
            state.copy(overlays = state.overlays + overlay)
        }
    }

    fun removeOverlay(id: String) {
        if (_uiState.value.overlays.none { it.id == id }) return

        recordSnapshot()

        _uiState.update { state ->
            state.copy(
                overlays = state.overlays.filterNot {
                    it.id != id
                }
            )
        }
    }

    // ---------------------------------------------------------
    // EXPORT SETTINGS
    // ---------------------------------------------------------

    fun setDefaultResolution(res: ExportResolution) {
        updateSettings {
            it.copy(defaultResolution = res)
        }
    }

    fun setExportFps(fps: ExportFps) {
        updateSettings {
            it.copy(defaultFps = fps)
        }
    }

    fun setExportBitrate(bitrate: ExportBitrate) {
        updateSettings {
            it.copy(defaultBitrate = bitrate)
        }
    }

    // ---------------------------------------------------------
    // MEDIA3 EXPORT
    // ---------------------------------------------------------

    private fun VideoClipItem.toTimelineClip(): TimelineClip {
        return TimelineClip(
            id = id,
            uri = uri,
            startMs = trimStartMs,
            endMs = trimEndMs,
            speed = speed,
            volume = volume,
            isMuted = isMuted || volume <= 0f,
            isReversed = reverse,
            durationMs = sourceDurationMs
        )
    }

    fun exportToMp4(
        context: Context,
        resolution: ExportResolution
    ) {
        val state = _uiState.value

        if (state.clips.isEmpty() || state.exporting) return

        val timelineClips = state.clips.map {
            it.toTimelineClip()
        }

        appContextRef = context.applicationContext

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    exporting = true,
                    exportProgress = 0.1f
                )
            }

            try {
                Media3ExportEngine.export(
                    context = context,
                    clips = timelineClips,
                    resolution = resolution,
                    callback = object : Media3ExportEngine.ExportCallback {

                        override fun onProgress(progress: Int) {
                            val fraction = (
                                progress / 100f
                            ).coerceIn(0.1f, 0.99f)

                            _uiState.update {
                                it.copy(exportProgress = fraction)
                            }
                        }

                        override fun onCompleted(file: File) {
                            _uiState.update {
                                it.copy(
                                    exporting = false,
                                    exportProgress = 1f
                                )
                            }

                            Toast.makeText(
                                context,
                                "Export Complete: ${resolution.label} (${file.name})",
                                Toast.LENGTH_LONG
                            ).show()
                        }

                        override fun onError(message: String) {
                            _uiState.update {
                                it.copy(
                                    exporting = false,
                                    exportProgress = 0f
                                )
                            }

                            Toast.makeText(
                                context,
                                "Export failed: $message",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                )
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        exporting = false,
                        exportProgress = 0f
                    )
                }

                Toast.makeText(
                    context,
                    "Export failed: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // ---------------------------------------------------------
    // SELECTED CLIP HELPERS
    // ---------------------------------------------------------

    private fun getSelectedClip(): VideoClipItem? {
        val state = _uiState.value

        return state.clips.find {
            it.id == state.selectedClipId
        } ?: state.clips.firstOrNull()
    }

    private fun updateSelectedClip(
        transform: (VideoClipItem) -> VideoClipItem
    ) {
        val targetId = getSelectedClip()?.id ?: return

        _uiState.update { state ->
            state.copy(
                clips = state.clips.map {
                    if (it.id == targetId) {
                        transform(it)
                    } else {
                        it
                    }
                }
            )
        }
    }

    override fun onCleared() {
        runCatching {
            voiceRecorder?.stop()
        }

        runCatching {
            voiceRecorder?.release()
        }

        voiceRecorder = null
        currentVoiceFile = null

        super.onCleared()
    }
}
