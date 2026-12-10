package com.djgyansingh.videomasterai.viewmodel

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.lifecycle.ViewModel
import com.djgyansingh.videomasterai.export.Media3ExportEngine
import com.djgyansingh.videomasterai.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.UUID

class EditorViewModel : ViewModel() {

    private val _state = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    private val undoStack = ArrayDeque<Pair<String, EditorUiState>>()
    private val redoStack = ArrayDeque<Pair<String, EditorUiState>>()

    private fun commit(
        label: String = "Edit",
        transform: (EditorUiState) -> EditorUiState
    ) {
        val current = _state.value
        val updated = transform(current)
        if (updated == current) return

        undoStack.addLast(label to current)
        if (undoStack.size > 40) undoStack.removeFirst()
        redoStack.clear()

        _state.value = updated.copy(
            canUndo = true,
            canRedo = false
        )
    }

    fun importClip(context: Context, uri: Uri, title: String) {
        val duration = MediaMetadataRetriever().let { retriever ->
            try {
                retriever.setDataSource(context, uri)
                retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION
                )?.toLongOrNull()?.coerceAtLeast(1000L) ?: 6000L
            } catch (_: Exception) {
                6000L
            } finally {
                runCatching { retriever.release() }
            }
        }

        val clip = TimelineClip(
            id = UUID.randomUUID().toString(),
            title = title,
            uri = uri,
            sourceDurationMs = duration,
            trimStartMs = 0L,
            trimEndMs = duration
        )

        commit("Import video") {
            it.copy(
                clips = it.clips + clip,
                selectedClipId = clip.id
            )
        }
    }

    fun selectClip(id: String) {
        _state.value = _state.value.copy(selectedClipId = id)
    }

    fun moveClip(fromIdx: Int, toIdx: Int) = commit("Reorder clip") { s ->
        if (fromIdx !in s.clips.indices || toIdx !in s.clips.indices || fromIdx == toIdx) {
            return@commit s
        }
        val list = s.clips.toMutableList()
        val clip = list.removeAt(fromIdx)
        list.add(toIdx, clip)
        s.copy(clips = list)
    }

    fun duplicateSelectedClip() = commit("Duplicate clip") { s ->
        val clip = s.clips.find { it.id == s.selectedClipId } ?: return@commit s
        val copy = clip.copy(
            id = UUID.randomUUID().toString(),
            title = "${clip.title} Copy"
        )
        val index = s.clips.indexOf(clip)
        val list = s.clips.toMutableList()
        list.add(index + 1, copy)
        s.copy(clips = list, selectedClipId = copy.id)
    }

    fun setDefaultResolution(res: ExportResolution) = commit("Export resolution") {
        it.copy(defaultResolution = res)
    }

    fun setExportFps(fps: ExportFps) = commit("Export FPS") {
        it.copy(exportFps = fps)
    }

    fun trimSelectedClip(startMs: Long, endMs: Long) = commit("Trim clip") { s ->
        val id = s.selectedClipId ?: return@commit s
        s.copy(clips = s.clips.map {
            if (it.id == id && startMs >= 0L && endMs <= it.sourceDurationMs && endMs - startMs >= 300L) {
                it.copy(trimStartMs = startMs, trimEndMs = endMs)
            } else it
        })
    }

    fun splitSelectedAt(fraction: Float) = commit("Split clip") { s ->
        val id = s.selectedClipId ?: return@commit s
        val index = s.clips.indexOfFirst { it.id == id }
        if (index < 0) return@commit s

        val clip = s.clips[index]
        val split = clip.trimStartMs + ((clip.trimEndMs - clip.trimStartMs) * fraction.coerceIn(0.1f, 0.9f)).toLong()
        if (split - clip.trimStartMs < 300L || clip.trimEndMs - split < 300L) return@commit s

        val left = clip.copy(trimEndMs = split)
        val right = clip.copy(
            id = UUID.randomUUID().toString(),
            title = "${clip.title} (2)",
            trimStartMs = split
        )

        val list = s.clips.toMutableList()
        list.removeAt(index)
        list.addAll(index, listOf(left, right))
        s.copy(clips = list, selectedClipId = right.id)
    }

    fun mergeWithNext() = commit("Merge clips") { s ->
        val index = s.clips.indexOfFirst { it.id == s.selectedClipId }
        if (index < 0 || index >= s.clips.lastIndex) return@commit s

        val current = s.clips[index]
        val next = s.clips[index + 1]

        if (current.uri != next.uri) {
            return@commit s.copy(
                clips = s.clips.map {
                    if (it.id == current.id) it.copy(transitionAfter = "crossfade") else it
                }
            )
        }

        val merged = current.copy(trimEndMs = maxOf(current.trimEndMs, next.trimEndMs))
        val list = s.clips.toMutableList()
        list[index] = merged
        list.removeAt(index + 1)
        s.copy(clips = list)
    }

    fun cutDeleteSelectedClip() = commit("Delete clip") { s ->
        val id = s.selectedClipId ?: return@commit s
        val list = s.clips.filterNot { it.id == id }
        s.copy(clips = list, selectedClipId = list.firstOrNull()?.id)
    }

    fun setSelectedSpeed(speed: Float, curve: String = "linear") = commit("Speed") { s ->
        val id = s.selectedClipId ?: return@commit s
        s.copy(clips = s.clips.map {
            if (it.id == id) it.copy(speed = speed.coerceIn(0.25f, 4f), speedCurve = curve) else it
        })
    }

    fun toggleReverseSelectedClip() = commit("Reverse") { s ->
        val id = s.selectedClipId ?: return@commit s
        s.copy(clips = s.clips.map {
            if (it.id == id) it.copy(reverse = !it.reverse) else it
        })
    }

    fun freezeSelectedClip() = commit("Freeze frame") { s ->
        val clip = s.clips.find { it.id == s.selectedClipId } ?: return@commit s
        val index = s.clips.indexOf(clip)
        val freeze = clip.copy(
            id = UUID.randomUUID().toString(),
            title = "${clip.title} Freeze",
            isFreezeFrame = true,
            speed = 1f,
            trimEndMs = (clip.trimStartMs + 2500L).coerceAtMost(clip.sourceDurationMs)
        )
        val list = s.clips.toMutableList()
        list.add(index + 1, freeze)
        s.copy(clips = list, selectedClipId = freeze.id)
    }

    fun rotateSelectedClip(degrees: Int) = commit("Rotate") { s ->
        val id = s.selectedClipId ?: return@commit s
        s.copy(clips = s.clips.map {
            if (it.id == id) it.copy(rotationDeg = (it.rotationDeg + degrees + 360) % 360) else it
        })
    }

    fun flipSelectedClip(horizontal: Boolean) = commit("Flip") { s ->
        val id = s.selectedClipId ?: return@commit s
        s.copy(clips = s.clips.map {
            if (it.id != id) it
            else if (horizontal) it.copy(flipH = !it.flipH)
            else it.copy(flipV = !it.flipV)
        })
    }

    fun setSelectedCropZoom(zoom: Float) = commit("Crop zoom") { s ->
        val id = s.selectedClipId ?: return@commit s
        s.copy(clips = s.clips.map {
            if (it.id == id) it.copy(cropZoom = zoom.coerceIn(0.5f, 3f)) else it
        })
    }

    fun setSelectedFilter(filterId: String, lutId: String? = null) = commit("Filter") { s ->
        val id = s.selectedClipId ?: return@commit s
        s.copy(clips = s.clips.map {
            if (it.id == id) it.copy(filterId = filterId, lutId = lutId ?: it.lutId) else it
        })
    }

    fun setSelectedColorGrading(
        brightness: Float? = null,
        exposure: Float? = null,
        contrast: Float? = null,
        saturation: Float? = null,
        hueShift: Float? = null,
        warmth: Float? = null,
        blurPx: Float? = null
    ) = commit("Color grading") { s ->
        val id = s.selectedClipId ?: return@commit s
        s.copy(clips = s.clips.map {
            if (it.id == id) it.copy(
                brightness = brightness ?: it.brightness,
                exposure = exposure ?: it.exposure,
                contrast = contrast ?: it.contrast,
                saturation = saturation ?: it.saturation,
                hueShift = hueShift ?: it.hueShift,
                warmth = warmth ?: it.warmth,
                blurPx = blurPx ?: it.blurPx
            ) else it
        })
    }

    fun setSelectedFx(fxId: String, maskShape: String? = null) = commit("Video FX") { s ->
        val id = s.selectedClipId ?: return@commit s
        s.copy(clips = s.clips.map {
            if (it.id == id) it.copy(fxId = fxId, maskShape = maskShape ?: it.maskShape) else it
        })
    }

    fun setSelectedTransition(transitionId: String) = commit("Transition") { s ->
        val id = s.selectedClipId ?: return@commit s
        s.copy(clips = s.clips.map {
            if (it.id == id) it.copy(transitionAfter = transitionId) else it
        })
    }

    fun toggleSelectedChromaKey(autoMatte: Boolean = false) = commit("Chroma key") { s ->
        val id = s.selectedClipId ?: return@commit s
        s.copy(clips = s.clips.map {
            if (it.id == id) it.copy(
                chromaKey = it.chromaKey.copy(
                    enabled = !it.chromaKey.enabled,
                    autoBgMatte = autoMatte
                )
            ) else it
        })
    }

    fun addPipLayer(uri: Uri, title: String) = commit("Add PIP") { s ->
        s.copy(
            pipLayers = s.pipLayers + PipLayerItem(
                id = UUID.randomUUID().toString(),
                title = title,
                uri = uri
            )
        )
    }

    fun updatePipLayer(
        id: String,
        x: Float? = null,
        y: Float? = null,
        scale: Float? = null,
        rotation: Float? = null,
        opacity: Float? = null
    ) = commit("Edit PIP") { s ->
        s.copy(pipLayers = s.pipLayers.map {
            if (it.id == id) it.copy(
                x = (x ?: it.x).coerceIn(0f, 1f),
                y = (y ?: it.y).coerceIn(0f, 1f),
                scale = (scale ?: it.scale).coerceIn(0.1f, 2f),
                rotationDeg = rotation ?: it.rotationDeg,
                opacity = (opacity ?: it.opacity).coerceIn(0f, 1f)
            ) else it
        })
    }

    fun removePipLayer(id: String) = commit("Remove PIP") {
        it.copy(pipLayers = it.pipLayers.filterNot { p -> p.id == id })
    }

    fun addKeyframeOnSelectedClip(scale: Float, rotationDeg: Float, opacity: Float) =
        commit("Add keyframe") { s ->
            val id = s.selectedClipId ?: return@commit s
            val keyframe = TransformKeyframe(
                id = UUID.randomUUID().toString(),
                timeMs = 0L,
                scale = scale,
                rotationDeg = rotationDeg,
                opacity = opacity
            )
            s.copy(clips = s.clips.map {
                if (it.id == id) it.copy(keyframes = it.keyframes + keyframe) else it
            })
        }

    fun addAudioTrack(title: String, uri: Uri?, sourceType: String = "music") =
        commit("Add audio") { s ->
            s.copy(
                audioTracks = s.audioTracks + AudioTrackItem(
                    id = UUID.randomUUID().toString(),
                    title = title,
                    artist = "DJ Gyan Singh",
                    sourceType = sourceType,
                    uri = uri
                )
            )
        }

    fun updateAudioVolume(id: String, volume: Float) = commit("Audio volume") {
        it.copy(audioTracks = it.audioTracks.map { a ->
            if (a.id == id) a.copy(volume = volume.coerceIn(0f, 1f)) else a
        })
    }

    fun toggleAudioNoiseReduction(id: String) = commit("Noise reduction") { s ->
        s.copy(audioTracks = s.audioTracks.map {
            if (it.id == id) it.copy(noiseReduction = !it.noiseReduction) else it
        })
    }

    fun removeAudioTrack(id: String) = commit("Remove audio") {
        it.copy(audioTracks = it.audioTracks.filterNot { a -> a.id == id })
    }

    fun addOverlay(text: String, isSticker: Boolean = false, isSubtitle: Boolean = false) =
        commit("Add text") { s ->
            s.copy(
                overlays = s.overlays + TextOverlayItem(
                    id = UUID.randomUUID().toString(),
                    text = text,
                    startMs = 0L,
                    durationMs = 3500L,
                    isSticker = isSticker,
                    isSubtitle = isSubtitle
                )
            )
        }

    fun removeOverlay(id: String) = commit("Remove overlay") {
        it.copy(overlays = it.overlays.filterNot { o -> o.id == id })
    }

    fun exportToMp4(context: Context, resolution: ExportResolution) {
        val s = _state.value
        if (s.clips.isEmpty() || s.exporting) return

        val file = File(
            context.getExternalFilesDir(null) ?: context.filesDir,
            "VideoMaster_${System.currentTimeMillis()}_${resolution.label}_${s.exportFps.fps}fps.mp4"
        )

        _state.value = s.copy(exporting = true)

        try {
            Media3ExportEngine.exportProject(
                context = context,
                clips = s.clips,
                pipLayers = s.pipLayers,
                audioTracks = s.audioTracks,
                ratio = AspectRatio.RATIO_9_16,
                resolution = resolution,
                fps = s.exportFps,
                bitrateMbps = 12,
                outputFile = file,
                onCompleted = {
                    _state.value = _state.value.copy(exporting = false)
                },
                onError = {
                    _state.value = _state.value.copy(exporting = false)
                }
            )
        } catch (_: Exception) {
            _state.value = _state.value.copy(exporting = false)
        }
    }

    fun undo() {
        val entry = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(entry.first to _state.value)
        _state.value = entry.second.copy(
            canUndo = undoStack.isNotEmpty(),
            canRedo = true
        )
    }

    fun redo() {
        val entry = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(entry.first to _state.value)
        _state.value = entry.second.copy(
            canUndo = true,
            canRedo = redoStack.isNotEmpty()
        )
    }
}
