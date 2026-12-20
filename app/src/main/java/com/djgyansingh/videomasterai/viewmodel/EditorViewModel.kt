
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
import com.djgyansingh.videomasterai.media.Media3ExportEngine
import com.djgyansingh.videomasterai.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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

    // ---------------------------------------------------------
    // CONTEXT AND DRAFTS
    // ---------------------------------------------------------

    fun attachContextAndLoadPersistedDrafts(context: Context) {
        val ctx = context.applicationContext
        appContextRef = ctx

        val persisted: List<ProjectDraftSummary> =
            DraftStorage.loadDrafts(ctx)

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

        if (undoStack.size >= 35) {
            undoStack.removeFirst()
        }

        undoStack.addLast(current)
        redoStack.clear()

        triggerAutoSaveIfEnabled(context)
    }

    private fun triggerAutoSaveIfEnabled(context: Context? = appContextRef) {
        val current = _uiState.value

        if (!current.settings.autoSaveEnabled) {
            _uiState.update {
                it.copy(
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty()
                )
            }
            return
        }

        val now = SimpleDateFormat(
            "hh:mm:ss a",
            Locale.getDefault()
        ).format(Date())

        _uiState.update { state ->
            val currentDraft = buildDraftSummary(
                id = "active_draft",
                name = "Project (${state.clips.size} clips)",
                updatedAt = now,
                state = state
            )

            val others = state.drafts.filterNot {
                it.id == "active_draft"
            }

            val updatedDrafts = listOf(currentDraft) + others

            context?.let {
                DraftStorage.saveDrafts(it, updatedDrafts)
            }

            state.copy(
                lastAutoSavedTime = now,
                drafts = updatedDrafts,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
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

        _uiState.update { state ->
            val draft = buildDraftSummary(
                id = UUID.randomUUID().toString(),
                name = name.ifBlank {
                    "DJ Gyan Mix #${state.drafts.size + 1}"
                },
                updatedAt = now,
                state = state
            )

            val updatedDrafts = listOf(draft) + state.drafts

            DraftStorage.saveDrafts(context, updatedDrafts)

            state.copy(
                lastAutoSavedTime = now,
                drafts = updatedDrafts
            )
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

        val restoredPip: List<PipLayerItem> =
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

        val restoredAudio: List<AudioTrackItem> =
            if (draft.audioSnapshot.isNotEmpty()) {
                draft.audioSnapshot.map { aud ->
                    val uri = Uri.parse(aud.uriString)
                    persistUriPermission(context, uri)
                    aud.copy(uri = uri)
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
    }

    fun deleteDraft(context: Context, id: String) {
        appContextRef = context.applicationContext

        _uiState.update { state ->
            val updated = state.drafts.filterNot { it.id == id }

            DraftStorage.saveDrafts(context, updated)

            state.copy(drafts = updated)
        }
    }

    // ---------------------------------------------------------
    // SETTINGS
    // ---------------------------------------------------------

    fun updateSettings(transform: (StudioSettings) -> StudioSettings) {
        _uiState.update { state ->
            state.copy(settings = transform(state.settings))
        }

        if (_uiState.value.settings.autoSaveEnabled) {
            triggerAutoSaveIfEnabled()
        }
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
        recordSnapshot()
        _uiState.update {
            it.copy(aspectRatio = ratio)
        }
    }

    fun setCanvasBackground(bg: CanvasBackgroundType) {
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

        val prev = undoStack.removeLast()
        redoStack.addLast(_uiState.value)

        _uiState.value = prev.copy(
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty()
        )
    }

    fun redo() {
        if (redoStack.isEmpty()) return

        val next = redoStack.removeLast()
        undoStack.addLast(_uiState.value)

        _uiState.value = next.copy(
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty()
        )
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
        recordSnapshot(context)

        val durationMs = extractDurationMs(context, uri)

        val newClip = VideoClipItem(
            uri = uri,
            uriString = uri.toString(),
            title = title,
            sourceDurationMs = durationMs,
            trimStartMs = 0L,
            trimEndMs = durationMs
        )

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
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    fun selectClip(id: String) {
        _uiState.update {
            it.copy(selectedClipId = id)
        }
    }

    fun moveClip(fromIndex: Int, toIndex: Int) {
        val list = _uiState.value.clips.toMutableList()

        if (fromIndex !in list.indices || toIndex !in list.indices) {
            return
        }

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
                add(
                    if (idx >= 0) idx + 1 else size,
                    copyItem
                )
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

        val maxDur = selected.sourceDurationMs.coerceAtLeast(400L)

        val safeStart = startMs.coerceIn(
            0L,
            maxDur - 300L
        )

        val safeEnd = endMs.coerceIn(
            safeStart + 300L,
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
        if (span < 800L) return

        val splitPoint = (
            selected.trimStartMs +
                (span * fraction.coerceIn(0.15f, 0.85f)).toLong()
            ).coerceIn(
                selected.trimStartMs + 300L,
                selected.trimEndMs - 300L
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

        recordSnapshot()

        val current = state.clips[idx]
        val next = state.clips[idx + 1]

        val merged = current.copy(
            title = "${current.title}+${next.title}",
            trimEndMs = maxOf(
                current.trimEndMs,
                next.trimEndMs
            ).coerceAtMost(current.sourceDurationMs)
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

    fun applySpeedCurvePreset(preset: SpeedCurvePreset) {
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

        val safeSpeed = speed.coerceIn(0.25f, 3.0f)

        recordSnapshot()

        updateSelectedClip { clip ->
            clip.copy(
                speed = safeSpeed,
                speedCurve = SpeedCurvePreset.NORMAL,
                curvePoints = listOf(
                    safeSpeed,
                    safeSpeed,
                    safeSpeed,
                    safeSpeed
                )
            )
        }
    }

    fun updateCustomCurvePoint(
        index: Int,
        value: Float,
        commitUndo: Boolean = true
    ) {
        if (commitUndo) recordSnapshot()

        updateSelectedClip { clip ->
            val basePts =
                if (clip.curvePoints.isNotEmpty()) {
                    clip.curvePoints
                } else {
                    SpeedCurvePreset.JUMP_CUT.points
                }

            val pts = basePts.toMutableList()

            if (index in pts.indices) {
                pts[index] = value.coerceIn(0.25f, 3.0f)
            }

            clip.copy(
                speed = pts.average().toFloat().coerceIn(0.25f, 3.0f),
                speedCurve = SpeedCurvePreset.JUMP_CUT,
                curvePoints = pts
            )
        }
    }

    fun toggleReverseSelectedClip() {
        recordSnapshot()

        updateSelectedClip {
            it.copy(reverse = !it.reverse)
        }
    }

    fun freezeSelectedClip() {
        val selected = getSelectedClip() ?: return

        recordSnapshot()

        val freezeClip = selected.copy(
            id = UUID.randomUUID().toString(),
            title = "${selected.title} [Freeze 3s]",
            trimEndMs = (
                selected.trimStartMs + 3000L
                ).coerceAtMost(selected.sourceDurationMs),
            speed = 0.25f,
            speedCurve = SpeedCurvePreset.NORMAL,
            curvePoints = listOf(
                0.25f,
                0.25f,
                0.25f,
                0.25f
            ),
            isFrozenFrame = true
        )

        _uiState.update { state ->
            val idx = state.clips.indexOfFirst {
                it.id == selected.id
            }

            val updated = state.clips.toMutableList().apply {
                add(
                    if (idx >= 0) idx + 1 else size,
                    freezeClip
                )
            }

            state.copy(
                clips = updated,
                selectedClipId = freezeClip.id
            )
        }
    }

    fun setSelectedClipVolume(
        vol: Float,
        commitUndo: Boolean = true
    ) {
        if (commitUndo) recordSnapshot()

        updateSelectedClip {
            it.copy(volume = vol.coerceIn(0f, 2f))
        }
    }

    fun rotateSelectedClip(deltaDeg: Int) {
        recordSnapshot()

        updateSelectedClip {
            it.copy(rotationDeg = (it.rotationDeg + deltaDeg) % 360)
        }
    }

    fun flipSelectedClip(horizontal: Boolean) {
        recordSnapshot()

        updateSelectedClip {
            if (horizontal) {
                it.copy(flipHorizontal = !it.flipHorizontal)
            } else {
                it
            }
        }
    }

    fun setSelectedCropZoom(
        zoom: Float,
        commitUndo: Boolean = true
    ) {
        if (commitUndo) recordSnapshot()

        updateSelectedClip {
            it.copy(cropZoom = zoom.coerceIn(0.5f, 3.0f))
        }
    }

    fun setSelectedFilter(filter: String) {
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
        recordSnapshot()

        updateSelectedClip {
            it.copy(fx = fx)
        }
    }

    fun setSelectedTransition(
        transition: TransitionType,
        durationMs: Long? = null
    ) {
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

    fun toggleSelectedChromaKey(autoMatte: Boolean) {
        recordSnapshot()

        updateSelectedClip {
            if (autoMatte) {
                it.copy(autoBgMatte = !it.autoBgMatte)
            } else {
                it.copy(chromaKeyEnabled = !it.chromaKeyEnabled)
            }
        }
    }

    fun addKeyframeOnSelectedClip(
        zoom: Float,
        rotationDeg: Float,
        opacity: Float
    ) {
        recordSnapshot()

        updateSelectedClip { clip ->
            val kf = ClipKeyframe(
                positionFraction = (
                    clip.keyframes.size * 0.25f
                    ).coerceAtMost(1f),
                zoom = zoom,
                rotationDeg = rotationDeg,
                opacity = opacity
            )

            clip.copy(keyframes = clip.keyframes + kf)
        }
    }

    fun clearKeyframesOnSelectedClip() {
        recordSnapshot()

        updateSelectedClip {
            it.copy(keyframes = emptyList())
        }
    }

    // ---------------------------------------------------------
    // PIP
    // ---------------------------------------------------------

    fun addPipLayer(
        context: Context,
        uri: Uri,
        title: String
    ) {
        appContextRef = context.applicationContext
        persistUriPermission(context, uri)
        recordSnapshot(context)

        _uiState.update {
            it.copy(
                pipLayers = it.pipLayers + PipLayerItem(
                    uri = uri,
                    uriString = uri.toString(),
                    title = title
                )
            )
        }
    }

    fun updatePipLayer(
        id: String,
        x: Float,
        y: Float,
        scale: Float,
        rot: Float,
        opacity: Float,
        commitUndo: Boolean = true
    ) {
        if (commitUndo) recordSnapshot()

        _uiState.update { state ->
            state.copy(
                pipLayers = state.pipLayers.map {
                    if (it.id == id) {
                        it.copy(
                            x = x,
                            y = y,
                            scale = scale,
                            rotationDeg = rot,
                            opacity = opacity
                        )
                    } else it
                }
            )
        }
    }

    fun removePipLayer(id: String) {
        if (_uiState.value.pipLayers.none { it.id == id }) return

        recordSnapshot()

        _uiState.update {
            it.copy(
                pipLayers = it.pipLayers.filterNot { pip ->
                    pip.id == id
                }
            )
        }
    }

    // ---------------------------------------------------------
    // AUDIO TIMELINE
    // ---------------------------------------------------------

    fun addAudioTrack(
        context: Context,
        title: String,
        uri: Uri?,
        type: String
    ) {
        val safeUri = uri ?: return

        appContextRef = context.applicationContext
        persistUriPermission(context, safeUri)

        val duration = extractDurationMs(context, safeUri)

        recordSnapshot(context)

        val audio = AudioTrackItem(
            title = title,
            uri = safeUri,
            uriString = safeUri.toString(),
            type = type,
            durationMs = duration,
            positionMs = 0L,
            trimStartMs = 0L,
            trimEndMs = duration
        )

        _uiState.update { state ->
            state.copy(
                audioTracks = state.audioTracks + audio
            )
        }
    }

    fun moveAudioTrack(
        id: String,
        newPositionMs: Long,
        commitUndo: Boolean = true
    ) {
        val track = _uiState.value.audioTracks
            .firstOrNull { it.id == id } ?: return

        val position = newPositionMs.coerceAtLeast(0L)

        if (track.positionMs == position) return

        if (commitUndo) recordSnapshot()

        _uiState.update { state ->
            state.copy(
                audioTracks = state.audioTracks.map { audio ->
                    if (audio.id == id) {
                        audio.copy(positionMs = position)
                    } else audio
                }
            )
        }
    }

    fun trimAudioTrack(
        id: String,
        startMs: Long,
        endMs: Long,
        commitUndo: Boolean = true
    ) {
        val track = _uiState.value.audioTracks
            .firstOrNull { it.id == id } ?: return

        val duration = track.durationMs

        if (duration < 300L) return

        val safeStart = startMs.coerceIn(
            0L,
            duration - 300L
        )

        val safeEnd = endMs.coerceIn(
            safeStart + 300L,
            duration
        )

        if (
            safeStart == track.trimStartMs &&
            safeEnd == track.trimEndMs
        ) return

        if (commitUndo) recordSnapshot()

        _uiState.update { state ->
            state.copy(
                audioTracks = state.audioTracks.map { audio ->
                    if (audio.id == id) {
                        audio.copy(
                            trimStartMs = safeStart,
                            trimEndMs = safeEnd
                        )
                    } else audio
                }
            )
        }
    }

    fun splitAudioTrackAt(
        id: String,
        splitOffsetMs: Long
    ) {
        val track = _uiState.value.audioTracks
            .firstOrNull { it.id == id } ?: return

        val start = track.trimStartMs
        val end = track.trimEndMs

        if (end - start < 600L) return

        val split = start + splitOffsetMs

        if (split < start + 300L) return
        if (split > end - 300L) return

        recordSnapshot()

        val firstPart = track.copy(
            trimEndMs = split
        )

        val secondPart = track.copy(
            id = UUID.randomUUID().toString(),
            title = "${track.title} (2)",
            positionMs = track.positionMs + (split - start),
            trimStartMs = split,
            trimEndMs = end
        )

        _uiState.update { state ->
            val index = state.audioTracks.indexOfFirst {
                it.id == id
            }

            if (index < 0) return@update state

            val updated = state.audioTracks.toMutableList()
            updated[index] = firstPart
            updated.add(index + 1, secondPart)

            state.copy(audioTracks = updated)
        }
    }

    fun duplicateAudioTrack(id: String) {
        val track = _uiState.value.audioTracks
            .firstOrNull { it.id == id } ?: return

        recordSnapshot()

        val duplicate = track.copy(
            id = UUID.randomUUID().toString(),
            title = "${track.title} Copy",
            positionMs = track.timelineEndMs
        )

        _uiState.update { state ->
            state.copy(
                audioTracks = state.audioTracks + duplicate
            )
        }
    }

    fun toggleAudioMute(id: String) {
        val exists = _uiState.value.audioTracks.any {
            it.id == id
        }

        if (!exists) return

        recordSnapshot()

        _uiState.update { state ->
            state.copy(
                audioTracks = state.audioTracks.map { audio ->
                    if (audio.id == id) {
                        audio.copy(isMuted = !audio.isMuted)
                    } else audio
                }
            )
        }
    }

    fun updateAudioVolume(
        id: String,
        volume: Float,
        commitUndo: Boolean = true
    ) {
        val safeVolume = volume.coerceIn(0f, 2f)

        if (
            _uiState.value.audioTracks.none { it.id == id }
        ) return

        if (commitUndo) recordSnapshot()

        _uiState.update { state ->
            state.copy(
                audioTracks = state.audioTracks.map {
                    if (it.id == id) {
                        it.copy(volume = safeVolume)
                    } else it
                }
            )
        }
    }

    fun updateAudioFades(
        id: String,
        fadeInSec: Float,
        fadeOutSec: Float,
        commitUndo: Boolean = true
    ) {
        if (
            _uiState.value.audioTracks.none { it.id == id }
        ) return

        if (commitUndo) recordSnapshot()

        _uiState.update { state ->
            state.copy(
                audioTracks = state.audioTracks.map {
                    if (it.id == id) {
                        it.copy(
                            fadeInSec = fadeInSec.coerceAtLeast(0f),
                            fadeOutSec = fadeOutSec.coerceAtLeast(0f)
                        )
                    } else it
                }
            )
        }
    }

    fun addBeatMarker(id: String, markerMs: Long) {
        if (
            _uiState.value.audioTracks.none { it.id == id }
        ) return

        recordSnapshot()

        _uiState.update { state ->
            state.copy(
                audioTracks = state.audioTracks.map {
                    if (it.id == id) {
                        it.copy(
                            beatMarkersMs = (
                                it.beatMarkersMs +
                                    markerMs.coerceAtLeast(0L)
                                ).distinct().sorted()
                        )
                    } else it
                }
            )
        }
    }

    fun clearBeatMarkers(id: String) {
        val track = _uiState.value.audioTracks
            .firstOrNull { it.id == id } ?: return

        if (track.beatMarkersMs.isEmpty()) return

        recordSnapshot()

        _uiState.update { state ->
            state.copy(
                audioTracks = state.audioTracks.map {
                    if (it.id == id) {
                        it.copy(beatMarkersMs = emptyList())
                    } else it
                }
            )
        }
    }

    fun toggleAudioNoiseReduction(id: String) {
        if (
            _uiState.value.audioTracks.none { it.id == id }
        ) return

        recordSnapshot()

        _uiState.update { state ->
            state.copy(
                audioTracks = state.audioTracks.map {
                    if (it.id == id) {
                        it.copy(
                            noiseReduction = !it.noiseReduction
                        )
                    } else it
                }
            )
        }
    }

    fun removeAudioTrack(id: String) {
        if (
            _uiState.value.audioTracks.none { it.id == id }
        ) return

        recordSnapshot()

        _uiState.update {
            it.copy(
                audioTracks = it.audioTracks.filterNot { audio ->
                    audio.id == id
                }
            )
        }
    }

    // ---------------------------------------------------------
    // VOICEOVER RECORDING
    // ---------------------------------------------------------

    fun startVoiceoverRecording(context: Context) {
        appContextRef = context.applicationContext

        if (_uiState.value.isRecordingVoiceover) return

        try {
            val outDir = File(
                context.cacheDir,
                "voiceovers"
            ).apply {
                mkdirs()
            }

            val file = File(
                outDir,
                "vo_${System.currentTimeMillis()}.m4a"
            )

            val recorder =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    MediaRecorder(context)
                } else {
                    @Suppress("DEPRECATION")
                    MediaRecorder()
                }

            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128_000)
                setAudioSamplingRate(44_100)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }

            voiceRecorder = recorder
            currentVoiceFile = file

            _uiState.update {
                it.copy(isRecordingVoiceover = true)
            }

        } catch (e: Exception) {
            try {
                voiceRecorder?.release()
            } catch (_: Exception) {
            }

            voiceRecorder = null

            Toast.makeText(
                context,
                "Mic recording error: ${e.message}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun stopVoiceoverRecording(context: Context) {
        appContextRef = context.applicationContext

        if (!_uiState.value.isRecordingVoiceover) return

        try {
            voiceRecorder?.stop()
        } catch (_: Exception) {
        } finally {
            try {
                voiceRecorder?.release()
            } catch (_: Exception) {
            }

            voiceRecorder = null

            _uiState.update {
                it.copy(isRecordingVoiceover = false)
            }

            currentVoiceFile?.let { file ->
                if (file.exists() && file.length() > 0L) {
                    addAudioTrack(
                        context = context,
                        title = "Voiceover (${
                            SimpleDateFormat(
                                "HH:mm:ss",
                                Locale.getDefault()
                            ).format(Date())
                        })",
                        uri = Uri.fromFile(file),
                        type = "voiceover"
                    )
                }
            }

            currentVoiceFile = null
        }
    }

    // ---------------------------------------------------------
    // TEXT AND STICKER OVERLAYS
    // ---------------------------------------------------------

    fun addOverlay(
        text: String,
        isSticker: Boolean = false,
        isSubtitle: Boolean = false
    ) {
        if (text.isBlank()) return

        recordSnapshot()

        _uiState.update {
            it.copy(
                overlays = it.overlays + TextOverlayItem(
                    text = text,
                    isSticker = isSticker,
                    isSubtitle = isSubtitle
                )
            )
        }
    }

    fun removeOverlay(id: String) {
        if (_uiState.value.overlays.none { it.id == id }) return

        recordSnapshot()

        _uiState.update {
            it.copy(
                overlays = it.overlays.filterNot { overlay ->
                    overlay.id == id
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
            title = title,
            startMs = trimStartMs,
            endMs = trimEndMs,
            trimStartMs = trimStartMs,
            trimEndMs = trimEndMs,
            durationMs = sourceDurationMs,
            speed = speed,
            volume = volume,
            rotation = rotationDeg.toFloat(),
            isMuted = isMuted || volume <= 0f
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
                                "Export status: $message",
                                Toast.LENGTH_SHORT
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
                    "Export status: ${e.message}",
                    Toast.LENGTH_SHORT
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
                    } else it
                }
            )
        }
    }

    override fun onCleared() {
        try {
            voiceRecorder?.release()
        } catch (_: Exception) {
        }

        voiceRecorder = null
        super.onCleared()
    }
}
