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

    private fun commit(label: String = "Edit", transform: (EditorUiState) -> EditorUiState) {
        val current = _state.value
        undoStack.addLast(label to current)
        if (undoStack.size > 40) undoStack.removeFirst()
        redoStack.clear()
        _state.value = transform(current).copy(
            canUndo = true,
            canRedo = false,
            historyLabels = undoStack.map { it.first }
        )
    }

    fun setNetworkStatus(online: Boolean) {
        if (_state.value.isOnline != online) {
            _state.value = _state.value.copy(
                isOnline = online,
                statusMessage = if (online) "Online features restored" else "Offline Mode active — all local editing tools work"
            )
        }
    }

    fun saveLocalState(context: Context) {
        val st = _state.value
        if (!st.autoSaveEnabled) return
        val prefs = context.getSharedPreferences("videomaster_local_state", Context.MODE_PRIVATE)
        prefs.edit()
            .putString("title", st.title)
            .putString("ratio", st.ratio.name)
            .putString("lang", st.languageCode)
            .putInt("credits", st.credits)
            .putString("plan", st.activePlan)
            .apply()
    }

    fun restoreLocalState(context: Context) {
        val prefs = context.getSharedPreferences("videomaster_local_state", Context.MODE_PRIVATE)
        val savedTitle = prefs.getString("title", null) ?: return
        val savedRatio = prefs.getString("ratio", AspectRatio.RATIO_9_16.name)
            ?.let { name -> AspectRatio.entries.find { it.name == name } }
            ?: AspectRatio.RATIO_9_16
        val savedLang = prefs.getString("lang", "en") ?: "en"
        val savedCredits = prefs.getInt("credits", 5)
        val savedPlan = prefs.getString("plan", "free") ?: "free"
        _state.value = _state.value.copy(
            title = savedTitle,
            ratio = savedRatio,
            languageCode = savedLang,
            credits = savedCredits,
            activePlan = savedPlan
        )
    }

    fun clearStatus() {
        _state.value = _state.value.copy(statusMessage = null)
    }

    fun setTitle(title: String) = commit("Rename project") { it.copy(title = title) }
    fun setRatio(ratio: AspectRatio) = commit("Ratio ${ratio.label}") { it.copy(ratio = ratio, statusMessage = "Ratio set to ${ratio.label}") }
    fun setDefaultResolution(res: ExportResolution) {
        val recBitrate = when (res) {
            ExportResolution.RES_480P -> 4
            ExportResolution.RES_720P -> 8
            ExportResolution.RES_1080P -> 12
            ExportResolution.RES_2K -> 20
            ExportResolution.RES_4K -> 32
        }
        _state.value = _state.value.copy(defaultResolution = res, bitrateMbps = recBitrate)
    }
    fun setExportFps(fps: ExportFps) { _state.value = _state.value.copy(exportFps = fps) }
    fun setBitrateMbps(mbps: Int) { _state.value = _state.value.copy(bitrateMbps = mbps.coerceIn(2, 45)) }
    fun setAutoSave(enabled: Boolean) { _state.value = _state.value.copy(autoSaveEnabled = enabled) }
    fun setWorkspaceGuides(beats: Boolean, guides: Boolean) { _state.value = _state.value.copy(snapToBeats = beats, showSafeGuides = guides) }
    fun selectClip(id: String) { _state.value = _state.value.copy(selectedClipId = id) }
    fun signInDemo(name: String) { _state.value = _state.value.copy(userName = name, statusMessage = "Signed in as $name") }
    fun signOut() { _state.value = _state.value.copy(userName = null, statusMessage = "Signed out") }

    fun applyTemplate(tpl: StudioTemplate) = commit("Load template ${tpl.title}") { st ->
        val updatedClips = st.clips.map { it.copy(filterId = tpl.filterId, lutId = tpl.lutId) }
        st.copy(
            title = tpl.title,
            ratio = tpl.ratio,
            clips = updatedClips,
            overlays = listOf(TextOverlayItem("ov_tpl", tpl.defaultText, 0L, 4000L)),
            statusMessage = "Loaded template: ${tpl.title}"
        )
    }

    fun importClip(context: Context, uri: Uri, title: String) {
        val durationMs = run {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val d = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 6000L
                d.coerceAtLeast(1000L)
            } catch (_: Throwable) {
                6000L
            } finally {
                runCatching { retriever.release() }
            }
        }

        val clip = TimelineClip(
            id = "clip_${System.currentTimeMillis()}",
            title = title,
            uri = uri,
            sourceDurationMs = durationMs,
            trimStartMs = 0L,
            trimEndMs = durationMs
        )
        commit("Import $title") { st ->
            st.copy(
                clips = st.clips + clip,
                selectedClipId = clip.id,
                statusMessage = "Imported $title"
            )
        }
    }

    fun moveClip(fromIdx: Int, toIdx: Int) = commit("Reorder clip") { st ->
        if (fromIdx !in st.clips.indices || toIdx !in st.clips.indices || fromIdx == toIdx) return@commit st
        val mutable = st.clips.toMutableList()
        val moved = mutable.removeAt(fromIdx)
        mutable.add(toIdx, moved)
        st.copy(clips = mutable, statusMessage = "Reordered clip")
    }

    fun addPipLayer(uri: Uri, title: String) = commit("Add PIP $title") { st ->
        st.copy(
            pipLayers = st.pipLayers + PipLayerItem(
                id = "pip_${System.currentTimeMillis()}",
                title = title,
                uri = uri
            ),
            statusMessage = "Added PIP overlay: $title"
        )
    }

    fun toggleSelectedChromaKey(autoMatte: Boolean = false) = commit("Chroma / BG Matte") { st ->
        val id = st.selectedClipId ?: return@commit st
        st.copy(clips = st.clips.map {
            if (it.id == id) {
                it.copy(chromaKey = it.chromaKey.copy(enabled = !it.chromaKey.enabled, autoBgMatte = autoMatte))
            } else it
        }, statusMessage = if (autoMatte) "Toggled Auto BG Matte" else "Toggled Green Screen Chroma Key")
    }

    fun addKeyframeOnSelectedClip(scale: Float, rotationDeg: Float, opacity: Float) = commit("Add keyframe") { st ->
        val id = st.selectedClipId ?: return@commit st
        val kf = TransformKeyframe(
            id = "kf_${System.currentTimeMillis()}",
            timeMs = st.playheadMs,
            scale = scale,
            rotationDeg = rotationDeg,
            opacity = opacity
        )
        st.copy(clips = st.clips.map {
            if (it.id == id) it.copy(keyframes = (it.keyframes + kf).sortedBy { k -> k.timeMs }) else it
        }, statusMessage = "Saved Transform Keyframe")
    }

    fun addAudioTrack(title: String, uri: Uri?, sourceType: String = "music") = commit("Add $sourceType: $title") { st ->
        st.copy(
            audioTracks = st.audioTracks + AudioTrackItem(
                id = "aud_${System.currentTimeMillis()}",
                title = title,
                artist = "DJ Gyan Singh",
                sourceType = sourceType,
                uri = uri,
                noiseReduction = sourceType == "voice"
            ),
            statusMessage = "Added $sourceType: $title"
        )
    }

    fun toggleAudioNoiseReduction(trackId: String) = commit("Toggle Denoise") { st ->
        st.copy(audioTracks = st.audioTracks.map {
            if (it.id == trackId) it.copy(noiseReduction = !it.noiseReduction) else it
        }, statusMessage = "Updated Noise Reduction")
    }

    fun trimSelectedClip(startMs: Long, endMs: Long) = commit("Trim clip") { st ->
        val id = st.selectedClipId ?: return@commit st
        st.copy(clips = st.clips.map {
            if (it.id == id && endMs - startMs >= 300L) it.copy(trimStartMs = startMs, trimEndMs = endMs) else it
        })
    }

    fun splitSelectedAt(ratioFraction: Float) = commit("Split clip") { st ->
        val id = st.selectedClipId ?: return@commit st
        val idx = st.clips.indexOfFirst { it.id == id }
        if (idx < 0) return@commit st
        val clip = st.clips[idx]
        val splitMs = clip.trimStartMs + ((clip.trimEndMs - clip.trimStartMs) * ratioFraction.coerceIn(0.2f, 0.8f)).toLong()
        val left = clip.copy(trimEndMs = splitMs)
        val right = clip.copy(id = "${clip.id}_2", title = "${clip.title} (2)", trimStartMs = splitMs)
        val list = st.clips.toMutableList().apply {
            removeAt(idx)
            addAll(idx, listOf(left, right))
        }
        st.copy(clips = list, selectedClipId = right.id, statusMessage = "Clip split into 2 segments")
    }

    fun freezeSelectedClip() = commit("Freeze frame") { st ->
        val id = st.selectedClipId ?: return@commit st
        val idx = st.clips.indexOfFirst { it.id == id }
        if (idx < 0) return@commit st
        val clip = st.clips[idx]
        val freeze = clip.copy(
            id = "frz_${System.currentTimeMillis()}",
            title = "${clip.title} Freeze",
            isFreezeFrame = true,
            speed = 1.0f,
            trimStartMs = clip.trimStartMs,
            trimEndMs = (clip.trimStartMs + 2500L).coerceAtMost(clip.sourceDurationMs)
        )
        val list = st.clips.toMutableList().apply { add(idx + 1, freeze) }
        st.copy(clips = list, selectedClipId = freeze.id, statusMessage = "Inserted 2.5s Freeze Frame")
    }

    fun toggleReverseSelectedClip() = commit("Reverse clip") { st ->
        val id = st.selectedClipId ?: return@commit st
        st.copy(clips = st.clips.map {
            if (it.id == id) it.copy(reverse = !it.reverse) else it
        }, statusMessage = "Toggled reverse playback")
    }

    fun cutDeleteSelectedClip() = commit("Delete clip") { st ->
        val id = st.selectedClipId ?: return@commit st
        val next = st.clips.filterNot { it.id == id }
        st.copy(clips = next, selectedClipId = next.firstOrNull()?.id, statusMessage = "Clip removed")
    }

    fun mergeWithNext() = commit("Merge clips") { st ->
        val id = st.selectedClipId ?: return@commit st
        val idx = st.clips.indexOfFirst { it.id == id }
        if (idx < 0 || idx >= st.clips.size - 1) return@commit st
        val cur = st.clips[idx]
        val nxt = st.clips[idx + 1]
        val list = st.clips.toMutableList()
        if (cur.uri == nxt.uri) {
            list[idx] = cur.copy(trimEndMs = maxOf(cur.trimEndMs, nxt.trimEndMs))
            list.removeAt(idx + 1)
        } else {
            list[idx] = cur.copy(transitionAfter = "crossfade")
        }
        st.copy(clips = list, statusMessage = "Merged clips")
    }

    fun rotateSelectedClip(deltaDeg: Int) = commit("Rotate clip") { st ->
        val id = st.selectedClipId ?: return@commit st
        st.copy(clips = st.clips.map {
            if (it.id == id) it.copy(rotationDeg = ((it.rotationDeg + deltaDeg) % 360 + 360) % 360) else it
        })
    }

    fun flipSelectedClip(horizontal: Boolean) = commit("Flip clip") { st ->
        val id = st.selectedClipId ?: return@commit st
        st.copy(clips = st.clips.map {
            if (it.id == id) {
                if (horizontal) it.copy(flipH = !it.flipH) else it.copy(flipV = !it.flipV)
            } else it
        })
    }

    fun setSelectedSpeed(speed: Float, curve: String = "linear") = commit("Speed ${speed}x") { st ->
        val id = st.selectedClipId ?: return@commit st
        st.copy(clips = st.clips.map {
            if (it.id == id) it.copy(speed = speed.coerceIn(0.25f, 4.0f), speedCurve = curve) else it
        })
    }

    fun setSelectedCropZoom(zoom: Float) = commit("Crop resize") { st ->
        val id = st.selectedClipId ?: return@commit st
        st.copy(clips = st.clips.map {
            if (it.id == id) it.copy(cropZoom = zoom.coerceIn(0.5f, 3.0f)) else it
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
    ) = commit("Color grade") { st ->
        val id = st.selectedClipId ?: return@commit st
        st.copy(clips = st.clips.map {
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

    fun setSelectedFilter(filterId: String, lutId: String? = null) = commit("Filter $filterId") { st ->
        val id = st.selectedClipId ?: return@commit st
        st.copy(clips = st.clips.map {
            if (it.id == id) it.copy(filterId = filterId, lutId = lutId ?: it.lutId) else it
        }, statusMessage = "Filter: $filterId")
    }

    fun setSelectedFx(fxId: String, maskShape: String? = null) = commit("FX $fxId") { st ->
        val id = st.selectedClipId ?: return@commit st
        st.copy(clips = st.clips.map {
            if (it.id == id) it.copy(fxId = fxId, maskShape = maskShape ?: it.maskShape) else it
        }, statusMessage = "Applied FX: $fxId")
    }

    fun setSelectedTransition(transitionId: String) = commit("Transition $transitionId") { st ->
        val id = st.selectedClipId ?: return@commit st
        st.copy(clips = st.clips.map {
            if (it.id == id) it.copy(transitionAfter = transitionId) else it
        }, statusMessage = "Transition: $transitionId")
    }

    fun addOverlay(text: String, isSticker: Boolean = false, isSubtitle: Boolean = false) = commit("Add overlay") { st ->
        st.copy(
            overlays = st.overlays + TextOverlayItem(
                id = "ov_${System.currentTimeMillis()}",
                text = text,
                startMs = st.playheadMs,
                durationMs = 3500L,
                isSticker = isSticker,
                isSubtitle = isSubtitle
            ),
            statusMessage = "Added ${if (isSubtitle) "subtitle" else "overlay"}: $text"
        )
    }

    fun exportToMp4(context: Context, resolution: ExportResolution) {
        val st = _state.value
        if (st.clips.isEmpty()) {
            _state.value = st.copy(statusMessage = "Import a video clip first to export.")
            return
        }
        val outFile = File(
            context.getExternalFilesDir(null) ?: context.filesDir,
            "VideoMaster_${System.currentTimeMillis()}_${resolution.label}_${st.exportFps.fps}fps.mp4"
        )
        _state.value = st.copy(
            exporting = true,
            statusMessage = "Exporting ${resolution.label} @ ${st.exportFps.fps}fps (${st.bitrateMbps} Mbps)..."
        )

        Media3ExportEngine.exportProject(
            context = context,
            clips = st.clips,
            ratio = st.ratio,
            resolution = resolution,
            fps = st.exportFps,
            bitrateMbps = st.bitrateMbps,
            outputFile = outFile,
            onCompleted = { file ->
                val item = ExportHistoryRecord(
                    id = "exp_${System.currentTimeMillis()}",
                    title = st.title,
                    resolution = resolution,
                    fps = st.exportFps.fps,
                    bitrateMbps = st.bitrateMbps,
                    ratio = st.ratio,
                    file = file,
                    createdAt = System.currentTimeMillis()
                )
                _state.value = _state.value.copy(
                    exporting = false,
                    exportHistory = listOf(item) + _state.value.exportHistory,
                    statusMessage = "Exported ${file.name}"
                )
            },
            onError = { err ->
                _state.value = _state.value.copy(
                    exporting = false,
                    statusMessage = "Export error: ${err.localizedMessage}"
                )
            }
        )
    }

    fun purchaseTier(tier: CreditPlanTier) {
        val st = _state.value
        _state.value = st.copy(
            credits = st.credits + tier.credits,
            activePlan = if (tier.isUnlimited) tier.id else st.activePlan,
            statusMessage = "Activated ${tier.title} (₹${tier.priceInr})"
        )
    }

    fun consumeCreditForAi(): Boolean {
        val st = _state.value
        if (st.activePlan != "free") return true
        if (st.credits <= 0) {
            _state.value = st.copy(statusMessage = "0 credits left. Upgrade in Plans.")
            return false
        }
        _state.value = st.copy(credits = st.credits - 1)
        return true
    }

    fun setLanguage(code: String) {
        _state.value = _state.value.copy(languageCode = code, statusMessage = "Language updated")
    }

    fun undo() {
        val (label, prev) = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(label to _state.value)
        _state.value = prev.copy(
            canUndo = undoStack.isNotEmpty(),
            canRedo = true,
            historyLabels = undoStack.map { it.first },
            statusMessage = "Undid: $label"
        )
    }

    fun redo() {
        val (label, next) = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(label to _state.value)
        _state.value = next.copy(
            canUndo = true,
            canRedo = redoStack.isNotEmpty(),
            historyLabels = undoStack.map { it.first },
            statusMessage = "Redid: $label"
        )
    }
}
