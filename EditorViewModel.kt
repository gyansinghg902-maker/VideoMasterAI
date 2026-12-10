package com.djgyansingh.videomasterai.viewmodel

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.lifecycle.ViewModel
import com.djgyansingh.videomasterai.media.Media3ExportEngine
import com.djgyansingh.videomasterai.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.UUID

data class EditorUiState(
    val projectId: String = UUID.randomUUID().toString(),
    val title: String = "DJ Gyan Mix",
    val ratio: AspectRatio = AspectRatio.RATIO_9_16,
    val clips: List<TimelineClip> = emptyList(),
    val pipLayers: List<PipLayerItem> = emptyList(),
    val selectedClipId: String? = null,
    val audioTracks: List<AudioTrackItem> = emptyList(),
    val overlays: List<TextOverlayItem> = emptyList(),
    val playheadMs: Long = 0L,
    val defaultResolution: ExportResolution = ExportResolution.RES_1080P,
    val exportFps: ExportFps = ExportFps.FPS_30,
    val exportQuality: ExportQuality = ExportQuality.HIGH,
    val bitrateMbps: Int = 12,
    val autoSaveEnabled: Boolean = true,
    val snapToBeats: Boolean = true,
    val showSafeGuides: Boolean = false,
    val credits: Int = 5,
    val activePlan: String = "free",
    val languageCode: String = "en",
    val userName: String? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val historyLabels: List<String> = emptyList(),
    val exporting: Boolean = false,
    val exportHistory: List<ExportHistoryRecord> = emptyList(),
    val isOnline: Boolean = true,
    val statusMessage: String? = null
)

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
            canRedo = false,
            historyLabels = undoStack.map { it.first }
        )
    }

    fun setNetworkStatus(online: Boolean) {
        _state.value = _state.value.copy(
            isOnline = online,
            statusMessage = if (online) "Online features restored"
            else "Offline Mode active"
        )
    }

    fun saveLocalState(context: Context) {
        val s = _state.value
        if (!s.autoSaveEnabled) return

        context.getSharedPreferences(
            "videomaster_local_state",
            Context.MODE_PRIVATE
        ).edit()
            .putString("title", s.title)
            .putString("ratio", s.ratio.name)
            .putString("lang", s.languageCode)
            .putInt("credits", s.credits)
            .putString("plan", s.activePlan)
            .putBoolean("autosave", s.autoSaveEnabled)
            .apply()
    }

    fun restoreLocalState(context: Context) {
        val p = context.getSharedPreferences(
            "videomaster_local_state",
            Context.MODE_PRIVATE
        )

        val ratio = AspectRatio.entries.find {
            it.name == p.getString("ratio", "RATIO_9_16")
        } ?: AspectRatio.RATIO_9_16

        _state.value = _state.value.copy(
            title = p.getString("title", "DJ Gyan Mix") ?: "DJ Gyan Mix",
            ratio = ratio,
            languageCode = p.getString("lang", "en") ?: "en",
            credits = p.getInt("credits", 5),
            activePlan = p.getString("plan", "free") ?: "free",
            autoSaveEnabled = p.getBoolean("autosave", true)
        )
    }

    fun clearStatus() {
        _state.value = _state.value.copy(statusMessage = null)
    }

    fun setTitle(title: String) =
        commit("Rename project") { it.copy(title = title) }

    fun setRatio(ratio: AspectRatio) =
        commit("Change ratio") {
            it.copy(ratio = ratio, statusMessage = "Ratio: ${ratio.label}")
        }

    fun setDefaultResolution(res: ExportResolution) {
        val bitrate = when (res) {
            ExportResolution.RES_480P -> 4
            ExportResolution.RES_720P -> 8
            ExportResolution.RES_1080P -> 12
            ExportResolution.RES_2K -> 20
            ExportResolution.RES_4K -> 32
        }

        commit("Export resolution") {
            it.copy(defaultResolution = res, bitrateMbps = bitrate)
        }
    }

    fun setExportFps(fps: ExportFps) =
        commit("Export FPS") { it.copy(exportFps = fps) }

    fun setBitrateMbps(mbps: Int) =
        commit("Bitrate") { it.copy(bitrateMbps = mbps.coerceIn(2, 45)) }

    fun setExportQuality(quality: ExportQuality) =
        commit("Export quality") { it.copy(exportQuality = quality) }

    fun setAutoSave(enabled: Boolean) =
        _state.value.copy(autoSaveEnabled = enabled).also {
            _state.value = it
        }

    fun setWorkspaceGuides(beats: Boolean, guides: Boolean) =
        _state.value.copy(snapToBeats = beats, showSafeGuides = guides).also {
            _state.value = it
        }

    fun setPlayhead(positionMs: Long) {
        _state.value = _state.value.copy(playheadMs = positionMs.coerceAtLeast(0))
    }

    fun selectClip(id: String) {
        _state.value = _state.value.copy(selectedClipId = id)
    }

    fun signInDemo(name: String) {
        _state.value = _state.value.copy(
            userName = name,
            statusMessage = "Signed in as $name"
        )
    }

    fun signOut() {
        _state.value = _state.value.copy(
            userName = null,
            statusMessage = "Signed out"
        )
    }

    fun applyTemplate(tpl: StudioTemplate) =
        commit("Load template") { s ->
            s.copy(
                title = tpl.title,
                ratio = tpl.ratio,
                clips = s.clips.map {
                    it.copy(filterId = tpl.filterId, lutId = tpl.lutId)
                },
                overlays = listOf(
                    TextOverlayItem(
                        id = UUID.randomUUID().toString(),
                        text = tpl.defaultText,
                        startMs = 0,
                        durationMs = 4000
                    )
                ),
                statusMessage = "Template loaded: ${tpl.title}"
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
            trimStartMs = 0,
            trimEndMs = duration
        )

        commit("Import video") {
            it.copy(
                clips = it.clips + clip,
                selectedClipId = clip.id,
                statusMessage = "Imported $title"
            )
        }
    }

    fun duplicateSelectedClip() = commit("Duplicate clip") { s ->
        val clip = s.clips.find { it.id == s.selectedClipId }
            ?: return@commit s

        val copy = clip.copy(
            id = UUID.randomUUID().toString(),
            title = "${clip.title} Copy"
        )

        val index = s.clips.indexOf(clip)
        val list = s.clips.toMutableList()
        list.add(index + 1, copy)

        s.copy(clips = list, selectedClipId = copy.id)
    }

    fun moveClip(fromIdx: Int, toIdx: Int) =
        commit("Reorder clip") { s ->
            if (fromIdx !in s.clips.indices ||
                toIdx !in s.clips.indices ||
                fromIdx == toIdx
            ) return@commit s

            val list = s.clips.toMutableList()
            val clip = list.removeAt(fromIdx)
            list.add(toIdx, clip)
            s.copy(clips = list)
        }

    fun addPipLayer(uri: Uri, title: String) =
        commit("Add PIP") { s ->
            s.copy(
                pipLayers = s.pipLayers + PipLayerItem(
                    id = UUID.randomUUID().toString(),
                    title = title,
                    uri = uri
                ),
                statusMessage = "PIP added"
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

    fun removePipLayer(id: String) =
        commit("Remove PIP") {
            it.copy(pipLayers = it.pipLayers.filterNot { p -> p.id == id })
        }

    fun toggleSelectedChromaKey(autoMatte: Boolean = false) =
        commit("Chroma key") { s ->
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

    fun addKeyframeOnSelectedClip(
        scale: Float,
        rotationDeg: Float,
        opacity: Float
    ) = commit("Add keyframe") { s ->
        val id = s.selectedClipId ?: return@commit s
        val keyframe = TransformKeyframe(
            id = UUID.randomUUID().toString(),
            timeMs = s.playheadMs,
            scale = scale,
            rotationDeg = rotationDeg,
            opacity = opacity
        )
        s.copy(clips = s.clips.map {
            if (it.id == id) it.copy(
                keyframes = (it.keyframes + keyframe).sortedBy { k -> k.timeMs }
            ) else it
        })
    }

    fun addAudioTrack(
        title: String,
        uri: Uri?,
        sourceType: String = "music"
    ) = commit("Add audio") { s ->
        s.copy(
            audioTracks = s.audioTracks + AudioTrackItem(
                id = UUID.randomUUID().toString(),
                title = title,
                artist = "DJ Gyan Singh",
                sourceType = sourceType,
                uri = uri
            ),
            statusMessage = "Audio added: $title"
        )
    }

    fun removeAudioTrack(id: String) =
        commit("Remove audio") {
            it.copy(audioTracks = it.audioTracks.filterNot { a -> a.id == id })
        }

    fun updateAudioVolume(id: String, volume: Float) =
        commit("Audio volume") {
            it.copy(audioTracks = it.audioTracks.map { a ->
                if (a.id == id) a.copy(volume = volume.coerceIn(0f, 1f))
                else a
            })
        }

    fun toggleAudioNoiseReduction(id: String) =
        commit("Noise reduction") { s ->
            s.copy(audioTracks = s.audioTracks.map {
                if (it.id == id) it.copy(noiseReduction = !it.noiseReduction)
                else it
            })
        }

    fun trimSelectedClip(startMs: Long, endMs: Long) =
        commit("Trim clip") { s ->
            val id = s.selectedClipId ?: return@commit s
            s.copy(clips = s.clips.map {
                if (it.id == id &&
                    startMs >= 0 &&
                    endMs <= it.sourceDurationMs &&
                    endMs - startMs >= 300
                ) it.copy(trimStartMs = startMs, trimEndMs = endMs)
                else it
            })
        }

    fun splitSelectedAt(fraction: Float) =
        commit("Split clip") { s ->
            val id = s.selectedClipId ?: return@commit s
            val index = s.clips.indexOfFirst { it.id == id }
            if (index < 0) return@commit s

            val clip = s.clips[index]
            val split = clip.trimStartMs +
                ((clip.trimEndMs - clip.trimStartMs) *
                    fraction.coerceIn(0.1f, 0.9f)).toLong()

            if (split - clip.trimStartMs < 300 ||
                clip.trimEndMs - split < 300
            ) return@commit s

            val left = clip.copy(trimEndMs = split)
            val right = clip.copy(
                id = UUID.randomUUID().toString(),
                title = "${clip.title} (2)",
                trimStartMs = split
            )

            val list = s.clips.toMutableList()
            list.removeAt(index)
            list.addAll(index, listOf(left, right))

            s.copy(
                clips = list,
                selectedClipId = right.id,
                statusMessage = "Clip split"
            )
        }

    fun freezeSelectedClip() = commit("Freeze frame") { s ->
        val clip = s.clips.find { it.id == s.selectedClipId }
            ?: return@commit s

        val index = s.clips.indexOf(clip)
        val freeze = clip.copy(
            id = UUID.randomUUID().toString(),
            title = "${clip.title} Freeze",
            isFreezeFrame = true,
            speed = 1f,
            trimEndMs = (clip.trimStartMs + 2500)
                .coerceAtMost(clip.sourceDurationMs)
        )

        val list = s.clips.toMutableList()
        list.add(index + 1, freeze)

        s.copy(
            clips = list,
            selectedClipId = freeze.id,
            statusMessage = "Freeze segment inserted"
        )
    }

    fun toggleReverseSelectedClip() =
        commit("Reverse") { s ->
            val id = s.selectedClipId ?: return@commit s
            s.copy(clips = s.clips.map {
                if (it.id == id) it.copy(reverse = !it.reverse) else it
            })
        }

    fun cutDeleteSelectedClip() =
        commit("Delete clip") { s ->
            val id = s.selectedClipId ?: return@commit s
            val list = s.clips.filterNot { it.id == id }
            s.copy(
                clips = list,
                selectedClipId = list.firstOrNull()?.id,
                statusMessage = "Clip deleted"
            )
        }

    fun mergeWithNext() = commit("Merge clips") { s ->
        val index = s.clips.indexOfFirst { it.id == s.selectedClipId }
        if (index < 0 || index >= s.clips.lastIndex) return@commit s

        val current = s.clips[index]
        val next = s.clips[index + 1]

        if (current.uri != next.uri) {
            return@commit s.copy(
                clips = s.clips.map {
                    if (it.id == current.id)
                        it.copy(transitionAfter = "crossfade")
                    else it
                },
                statusMessage = "Transition applied; clips remain separate"
            )
        }

        val merged = current.copy(
            trimEndMs = maxOf(current.trimEndMs, next.trimEndMs)
        )

        val list = s.clips.toMutableList()
        list[index] = merged
        list.removeAt(index + 1)

        s.copy(clips = list, statusMessage = "Same-source clips combined")
    }

    fun rotateSelectedClip(degrees: Int) =
        commit("Rotate") { s ->
            val id = s.selectedClipId ?: return@commit s
            s.copy(clips = s.clips.map {
                if (it.id == id) it.copy(
                    rotationDeg = (it.rotationDeg + degrees + 360) % 360
                ) else it
            })
        }

    fun flipSelectedClip(horizontal: Boolean) =
        commit("Flip") { s ->
            val id = s.selectedClipId ?: return@commit s
            s.copy(clips = s.clips.map {
                if (it.id != id) it
                else if (horizontal) it.copy(flipH = !it.flipH)
                else it.copy(flipV = !it.flipV)
            })
        }

    fun setSelectedSpeed(speed: Float, curve: String = "linear") =
        commit("Speed") { s ->
            val id = s.selectedClipId ?: return@commit s
            s.copy(clips = s.clips.map {
                if (it.id == id) it.copy(
                    speed = speed.coerceIn(0.25f, 4f),
                    speedCurve = curve
                ) else it
            })
        }

    fun setSelectedCropZoom(zoom: Float) =
        commit("Crop zoom") { s ->
            val id = s.selectedClipId ?: return@commit s
            s.copy(clips = s.clips.map {
                if (it.id == id) it.copy(cropZoom = zoom.coerceIn(0.5f, 3f))
                else it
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

    fun setSelectedFilter(filterId: String, lutId: String? = null) =
        commit("Filter") { s ->
            val id = s.selectedClipId ?: return@commit s
            s.copy(clips = s.clips.map {
                if (it.id == id) it.copy(
                    filterId = filterId,
                    lutId = lutId ?: it.lutId
                ) else it
            })
        }

    fun setSelectedFx(fxId: String, maskShape: String? = null) =
        commit("Video FX") { s ->
            val id = s.selectedClipId ?: return@commit s
            s.copy(clips = s.clips.map {
                if (it.id == id) it.copy(
                    fxId = fxId,
                    maskShape = maskShape ?: it.maskShape
                ) else it
            })
        }

    fun setSelectedTransition(transitionId: String) =
        commit("Transition") { s ->
            val id = s.selectedClipId ?: return@commit s
            s.copy(clips = s.clips.map {
                if (it.id == id) it.copy(transitionAfter = transitionId)
                else it
            })
        }

    fun addOverlay(
        text: String,
        isSticker: Boolean = false,
        isSubtitle: Boolean = false
    ) = commit("Add text") { s ->
        s.copy(
            overlays = s.overlays + TextOverlayItem(
                id = UUID.randomUUID().toString(),
                text = text,
                startMs = s.playheadMs,
                durationMs = 3500,
                isSticker = isSticker,
                isSubtitle = isSubtitle
            ),
            statusMessage = "Overlay added"
        )
    }

    fun updateOverlay(
        id: String,
        text: String? = null,
        startMs: Long? = null,
        durationMs: Long? = null
    ) = commit("Edit overlay") { s ->
        s.copy(overlays = s.overlays.map {
            if (it.id == id) it.copy(
                text = text ?: it.text,
                startMs = (startMs ?: it.startMs).coerceAtLeast(0),
                durationMs = (durationMs ?: it.durationMs).coerceAtLeast(100)
            ) else it
        })
    }

    fun removeOverlay(id: String) =
        commit("Remove overlay") {
            it.copy(overlays = it.overlays.filterNot { o -> o.id == id })
        }

    fun exportToMp4(context: Context, resolution: ExportResolution) {
        val s = _state.value

        if (s.clips.isEmpty()) {
            _state.value = s.copy(statusMessage = "Import a video first")
            return
        }

        if (s.exporting) return

        val file = File(
            context.getExternalFilesDir(null) ?: context.filesDir,
            "VideoMaster_${System.currentTimeMillis()}_${resolution.label}_${s.exportFps.fps}fps.mp4"
        )

        _state.value = s.copy(
            exporting = true,
            statusMessage = "Exporting ${resolution.label}..."
        )

        try {
            Media3ExportEngine.exportProject(
                context = context,
                clips = s.clips,
                pipLayers = s.pipLayers,
                audioTracks = s.audioTracks,
                ratio = s.ratio,
                resolution = resolution,
                fps = s.exportFps,
                bitrateMbps = s.bitrateMbps,
                outputFile = file,
                onCompleted = { output ->
                    val record = ExportHistoryRecord(
                        id = UUID.randomUUID().toString(),
                        title = s.title,
                        resolution = resolution,
                        fps = s.exportFps.fps,
                        bitrateMbps = s.bitrateMbps,
                        ratio = s.ratio,
                        file = output,
                        createdAt = System.currentTimeMillis()
                    )

                    _state.value = _state.value.copy(
                        exporting = false,
                        exportHistory = listOf(record) +
                            _state.value.exportHistory,
                        statusMessage = "Export completed: ${output.name}"
                    )
                },
                onError = { error ->
                    _state.value = _state.value.copy(
                        exporting = false,
                        statusMessage = "Export failed: ${error.localizedMessage}"
                    )
                }
            )
        } catch (error: Exception) {
            _state.value = _state.value.copy(
                exporting = false,
                statusMessage = "Export failed: ${error.localizedMessage}"
            )
        }
    }

    // Payment must be verified by the payment backend before calling this.
    fun purchaseTier(tier: CreditPlanTier) {
        _state.value = _state.value.copy(
            statusMessage = "Payment verification required for ${tier.title}"
        )
    }

    fun applyVerifiedPurchase(tier: CreditPlanTier) {
        _state.value = _state.value.copy(
            credits = _state.value.credits + tier.credits,
            activePlan = if (tier.isUnlimited) tier.id
            else _state.value.activePlan,
            statusMessage = "${tier.title} activated"
        )
    }

    fun consumeCreditForAi(): Boolean {
        val s = _state.value

        if (s.activePlan != "free") return true

        if (s.credits <= 0) {
            _state.value = s.copy(
                statusMessage = "No credits left. Upgrade your plan."
            )
            return false
        }

        _state.value = s.copy(credits = s.credits - 1)
        return true
    }

    fun setLanguage(code: String) {
        _state.value = _state.value.copy(
            languageCode = code,
            statusMessage = "Language updated"
        )
    }

    fun undo() {
        val entry = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(entry.first to _state.value)

        _state.value = entry.second.copy(
            canUndo = undoStack.isNotEmpty(),
            canRedo = true,
            historyLabels = undoStack.map { it.first },
            statusMessage = "Undid: ${entry.first}"
        )
    }

    fun redo() {
        val entry = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(entry.first to _state.value)

        _state.value = entry.second.copy(
            canUndo = true,
            canRedo = redoStack.isNotEmpty(),
            historyLabels = undoStack.map { it.first },
            statusMessage = "Redid: ${entry.first}"
        )
    }
}
