package com.djgyansingh.videomasterai.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.djgyansingh.videomasterai.model.ExportFps
import com.djgyansingh.videomasterai.model.ExportResolution
import com.djgyansingh.videomasterai.ui.theme.*
import com.djgyansingh.videomasterai.viewmodel.EditorUiState
import com.djgyansingh.videomasterai.viewmodel.EditorViewModel

@Composable
fun EditorScreen(
    state: EditorUiState,
    vm: EditorViewModel
) {
    val context = LocalContext.current
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris: List<Uri> ->
        uris.forEachIndexed { idx, uri -> vm.importClip(context, uri, "Clip ${state.clips.size + idx + 1}") }
    }
    val pipPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) vm.addPipLayer(uri, "PIP Overlay")
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) vm.addAudioTrack("Custom Track", uri, "music")
    }

    val selectedClip = state.clips.find { it.id == state.selectedClipId } ?: state.clips.firstOrNull()
    val exoPlayer = remember { ExoPlayer.Builder(context).build() }

    LaunchedEffect(selectedClip?.uri) {
        selectedClip?.uri?.let {
            exoPlayer.setMediaItem(MediaItem.fromUri(it))
            exoPlayer.prepare()
        }
    }
    DisposableEffect(Unit) { onDispose { exoPlayer.release() } }

    var textDraft by remember { mutableStateOf("DJ GYAN SINGH") }
    var activeTool by remember { mutableStateOf("Trim") }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.fillMaxWidth().height(220.dp).background(StudioObsidian), contentAlignment = Alignment.Center) {
            if (selectedClip != null) {
                AndroidView(
                    factory = { ctx -> PlayerView(ctx).apply { player = exoPlayer } },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Button(onClick = { videoPicker.launch("video/*") }, colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)) {
                    Text("Import Video Clip to Start")
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.undo() }, enabled = state.canUndo, modifier = Modifier.weight(1f)) { Text("Undo") }
            OutlinedButton(onClick = { vm.redo() }, enabled = state.canRedo, modifier = Modifier.weight(1f)) { Text("Redo") }
            Button(
                onClick = { vm.exportToMp4(context, state.defaultResolution) },
                enabled = !state.exporting && state.clips.isNotEmpty(),
                modifier = Modifier.weight(1.5f),
                colors = ButtonDefaults.buttonColors(containerColor = DjGyanGold, contentColor = StudioObsidian)
            ) {
                Text(if (state.exporting) "Exporting..." else "Export ${state.defaultResolution.label} ${state.exportFps.fps}fps")
            }
        }

        // Resolution (480p - 4K) & FPS (24/30/60) Selectors
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(ExportResolution.entries) { _, res ->
                FilterChip(
                    selected = state.defaultResolution == res,
                    onClick = { vm.setDefaultResolution(res) },
                    label = { Text(res.label) }
                )
            }
            itemsIndexed(ExportFps.entries) { _, fps ->
                FilterChip(
                    selected = state.exportFps == fps,
                    onClick = { vm.setExportFps(fps) },
                    label = { Text("${fps.fps} FPS") }
                )
            }
        }

        // Multi-Track Clip Timeline with Touch Move Reordering
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(state.clips) { idx, clip ->
                val active = clip.id == selectedClip?.id
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (active && idx > 0) {
                        IconButton(onClick = { vm.moveClip(idx, idx - 1) }) { Text("◀") }
                    }
                    Button(
                        onClick = { vm.selectClip(clip.id) },
                        colors = ButtonDefaults.buttonColors(containerColor = if (active) RoyalPurple else StudioElevated)
                    ) {
                        Text("${clip.title} (${clip.activeDurationMs / 1000}s)")
                    }
                    if (active && idx < state.clips.lastIndex) {
                        IconButton(onClick = { vm.moveClip(idx, idx + 1) }) { Text("▶") }
                    }
                }
            }
            item {
                OutlinedButton(onClick = { videoPicker.launch("video/*") }) { Text("+ Clip") }
            }
        }

        // Pro Tool Menu Strip
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(listOf("Trim", "Speed", "Crop", "Color", "FX/Chroma", "PIP", "Keyframes", "Audio", "Text")) { _, tab ->
                FilterChip(selected = activeTool == tab, onClick = { activeTool = tab }, label = { Text(tab) })
            }
        }

        if (selectedClip != null) {
            Card(colors = CardDefaults.cardColors(containerColor = StudioSurface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (activeTool) {
                        "Trim" -> {
                            Text("Trim Start: ${selectedClip.trimStartMs / 1000f}s")
                            Slider(
                                value = selectedClip.trimStartMs.toFloat(),
                                onValueChange = { vm.trimSelectedClip(it.toLong(), selectedClip.trimEndMs) },
                                valueRange = 0f..(selectedClip.trimEndMs - 400L).coerceAtLeast(100L).toFloat()
                            )
                            val minEndMs = (selectedClip.trimStartMs + 400L)
                                .coerceAtMost((selectedClip.sourceDurationMs - 100L).coerceAtLeast(400L))
                            val maxEndMs = selectedClip.sourceDurationMs.coerceAtLeast(minEndMs + 100L)
                            Text("Trim End: ${selectedClip.trimEndMs / 1000f}s")
                            Slider(
                                value = selectedClip.trimEndMs.toFloat().coerceIn(minEndMs.toFloat(), maxEndMs.toFloat()),
                                onValueChange = { vm.trimSelectedClip(selectedClip.trimStartMs, it.toLong()) },
                                valueRange = minEndMs.toFloat()..maxEndMs.toFloat()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { vm.splitSelectedAt(0.5f) }, modifier = Modifier.weight(1f)) { Text("Split") }
                                Button(onClick = { vm.mergeWithNext() }, modifier = Modifier.weight(1f)) { Text("Merge") }
                                OutlinedButton(onClick = { vm.cutDeleteSelectedClip() }, modifier = Modifier.weight(1f)) { Text("Cut") }
                            }
                        }
                        "Speed" -> {
                            Text("Speed: ${selectedClip.speed}x (${selectedClip.speedCurve})")
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(0.5f, 1.0f, 1.5f, 2.0f, 3.0f).forEach { sp ->
                                    Button(onClick = { vm.setSelectedSpeed(sp) }) { Text("${sp}x") }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { vm.setSelectedSpeed(selectedClip.speed, "hero") }, modifier = Modifier.weight(1f)) { Text("Hero Curve") }
                                Button(onClick = { vm.toggleReverseSelectedClip() }, modifier = Modifier.weight(1f)) { Text(if (selectedClip.reverse) "Reverse: ON" else "Reverse") }
                                Button(onClick = { vm.freezeSelectedClip() }, modifier = Modifier.weight(1f)) { Text("Freeze") }
                            }
                        }
                        "Crop" -> {
                            Text("Rotate & Crop Zoom: ${selectedClip.cropZoom}x")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { vm.rotateSelectedClip(-90) }) { Text("-90°") }
                                Button(onClick = { vm.rotateSelectedClip(90) }) { Text("+90°") }
                                Button(onClick = { vm.flipSelectedClip(true) }) { Text("Flip H") }
                            }
                            Slider(value = selectedClip.cropZoom, onValueChange = { vm.setSelectedCropZoom(it) }, valueRange = 0.5f..3f)
                        }
                        "Color" -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("original", "royal-purple", "bw-cinema").forEach { f ->
                                    Button(onClick = { vm.setSelectedFilter(f) }) { Text(f) }
                                }
                            }
                            Text("Exposure & Warmth & Saturation")
                            Slider(value = selectedClip.exposure, onValueChange = { vm.setSelectedColorGrading(exposure = it) }, valueRange = -0.5f..0.5f)
                            Slider(value = selectedClip.saturation, onValueChange = { vm.setSelectedColorGrading(saturation = it) }, valueRange = -0.8f..0.8f)
                            Slider(value = selectedClip.warmth, onValueChange = { vm.setSelectedColorGrading(warmth = it) }, valueRange = 0f..0.8f)
                        }
                        "FX/Chroma" -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { vm.setSelectedFx("neon-edge") }) { Text("Neon Edge") }
                                Button(onClick = { vm.setSelectedFx("beat-pulse") }) { Text("Beat Pulse") }
                                Button(onClick = { vm.setSelectedTransition("purple-flash") }) { Text("Flash Cut") }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { vm.toggleSelectedChromaKey(false) }, modifier = Modifier.weight(1f)) { Text("Green Screen") }
                                Button(onClick = { vm.toggleSelectedChromaKey(true) }, modifier = Modifier.weight(1f)) { Text("Auto BG Matte") }
                            }
                        }
                        "PIP" -> {
                            Button(onClick = { pipPicker.launch("*/*") }, modifier = Modifier.fillMaxWidth()) {
                                Text("Add PIP Layer (${state.pipLayers.size} active)")
                            }
                        }
                        "Keyframes" -> {
                            Text("Keyframes on Clip: ${selectedClip.keyframes.size}")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { vm.addKeyframeOnSelectedClip(1.0f, 0f, 1.0f) }, modifier = Modifier.weight(1f)) { Text("Add 1.0x KF") }
                                Button(onClick = { vm.addKeyframeOnSelectedClip(1.35f, 8f, 1.0f) }, modifier = Modifier.weight(1f)) { Text("Add Zoom KF") }
                            }
                        }
                        "Audio" -> {
                            Button(onClick = { audioPicker.launch("audio/*") }, modifier = Modifier.fillMaxWidth()) { Text("Import MP3 / WAV Audio") }
                            Button(onClick = { vm.addAudioTrack("DJ Gyan Bass Drop", null, "music") }, modifier = Modifier.fillMaxWidth()) { Text("Add DJ Gyan Bass Drop (Builtin)") }
                            Button(onClick = { vm.addAudioTrack("Club Riser Whoosh", null, "sfx") }, modifier = Modifier.fillMaxWidth()) { Text("Add SFX Whoosh") }
                            state.audioTracks.forEach { tr ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(tr.title, modifier = Modifier.weight(1f))
                                    OutlinedButton(onClick = { vm.toggleAudioNoiseReduction(tr.id) }) {
                                        Text(if (tr.noiseReduction) "Denoise ON" else "Denoise OFF")
                                    }
                                }
                            }
                        }
                        "Text" -> {
                            OutlinedTextField(value = textDraft, onValueChange = { textDraft = it }, label = { Text("Overlay / Subtitle Text") }, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { vm.addOverlay(textDraft, isSticker = false) }, modifier = Modifier.weight(1f)) { Text("+ Text") }
                                OutlinedButton(onClick = { vm.addOverlay(textDraft, isSubtitle = true) }, modifier = Modifier.weight(1f)) { Text("+ Subtitle") }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("🔥", "🎧", "👑", "DJ GYAN MIX").forEach { st ->
                                    OutlinedButton(onClick = { vm.addOverlay(st, isSticker = true) }) { Text(st) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
