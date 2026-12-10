package com.djgyansingh.videomasterai.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.djgyansingh.videomasterai.R
import com.djgyansingh.videomasterai.model.ExportFps
import com.djgyansingh.videomasterai.model.ExportResolution
import com.djgyansingh.videomasterai.ui.theme.*
import com.djgyansingh.videomasterai.viewmodel.EditorUiState
import com.djgyansingh.videomasterai.viewmodel.EditorViewModel

@Composable
fun AppLogoBadge(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(id = R.drawable.video_master_logo),
        contentDescription = "Video Master AI Logo",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
    )
}

@Composable
fun TopHeaderWithLogo(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AppLogoBadge(modifier = Modifier.size(46.dp))
        Text(
            text = "Video Master AI",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun EditorScreen(
    state: EditorUiState,
    vm: EditorViewModel
) {
    val context = LocalContext.current

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        uris.forEachIndexed { idx, uri ->
            vm.importClip(
                context,
                uri,
                "Clip ${state.clips.size + idx + 1}"
            )
        }
    }

    val pipPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) vm.addPipLayer(uri, "PIP Overlay")
    }

    val audioPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) vm.addAudioTrack("Custom Track", uri, "music")
    }

    val selectedClip =
        state.clips.find { it.id == state.selectedClipId }
            ?: state.clips.firstOrNull()

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build()
    }

    LaunchedEffect(selectedClip?.uri) {
        selectedClip?.uri?.let {
            exoPlayer.setMediaItem(MediaItem.fromUri(it))
            exoPlayer.prepare()
        }
    }

    DisposableEffect(Unit) {
        onDispose { exoPlayer.release() }
    }

    var textDraft by remember { mutableStateOf("DJ GYAN SINGH") }
    var activeTool by remember { mutableStateOf("Trim") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {

        // APP HEADER LOGO (BHITAR)
        TopHeaderWithLogo()

        // VIDEO PREVIEW
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .background(StudioObsidian),
            contentAlignment = Alignment.Center
        ) {
            if (selectedClip != null) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Button(
                    onClick = { videoPicker.launch("video/*") },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoyalPurple
                    )
                ) {
                    Text("Import Video Clip to Start")
                }
            }
        }

        // UNDO REDO EXPORT
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { vm.undo() },
                enabled = state.canUndo,
                modifier = Modifier.weight(1f)
            ) {
                Text("Undo")
            }

            OutlinedButton(
                onClick = { vm.redo() },
                enabled = state.canRedo,
                modifier = Modifier.weight(1f)
            ) {
                Text("Redo")
            }

            Button(
                onClick = {
                    vm.exportToMp4(context, state.defaultResolution)
                },
                enabled = !state.exporting && state.clips.isNotEmpty(),
                modifier = Modifier.weight(1.5f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DjGyanGold,
                    contentColor = StudioObsidian
                )
            ) {
                Text(
                    if (state.exporting) "Exporting..."
                    else "Export ${state.defaultResolution.label} ${state.exportFps.fps}fps"
                )
            }
        }

        // EXPORT RESOLUTION AND FPS
        Text("Export Resolution & FPS")

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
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

        // TIMELINE
        Text("Multi-Track Timeline")

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(state.clips) { idx, clip ->
                val active = clip.id == selectedClip?.id

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Button(
                        onClick = { vm.selectClip(clip.id) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor =
                                if (active) RoyalPurple
                                else StudioElevated
                        )
                    ) {
                        Text(
                            "${clip.title} (${clip.activeDurationMs / 1000}s)"
                        )
                    }

                    Row {
                        if (idx > 0) {
                            TextButton(
                                onClick = { vm.moveClip(idx, idx - 1) }
                            ) {
                                Text("◀")
                            }
                        }

                        if (active) {
                            TextButton(
                                onClick = { vm.duplicateSelectedClip() }
                            ) {
                                Text("Duplicate")
                            }
                        }

                        if (idx < state.clips.lastIndex) {
                            TextButton(
                                onClick = { vm.moveClip(idx, idx + 1) }
                            ) {
                                Text("▶")
                            }
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { videoPicker.launch("video/*") }
                ) {
                    Text("+ Clip")
                }
            }
        }

        // TOOL MENU
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(
                listOf(
                    "Trim",
                    "Speed",
                    "Crop",
                    "Color",
                    "FX/Chroma",
                    "PIP",
                    "Keyframes",
                    "Audio",
                    "Text"
                )
            ) { _, tab ->
                FilterChip(
                    selected = activeTool == tab,
                    onClick = { activeTool = tab },
                    label = { Text(tab) }
                )
            }
        }

        // EDITOR TOOLS
        Card(
            colors = CardDefaults.cardColors(
                containerColor = StudioSurface
            )
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                when (activeTool) {

                    // TRIM
                    "Trim" -> {
                        if (selectedClip == null) {
                            Text("Pehle video import karein.")
                        } else {
                            Text(
                                "Trim Start: ${selectedClip.trimStartMs / 1000f}s"
                            )

                            Slider(
                                value = selectedClip.trimStartMs.toFloat(),
                                onValueChange = {
                                    vm.trimSelectedClip(
                                        it.toLong(),
                                        selectedClip.trimEndMs
                                    )
                                },
                                valueRange = 0f..(
                                    selectedClip.trimEndMs - 400L
                                ).coerceAtLeast(100L).toFloat()
                            )

                            val minEndMs =
                                (selectedClip.trimStartMs + 400L)
                                    .coerceAtMost(
                                        (selectedClip.sourceDurationMs - 100L)
                                            .coerceAtLeast(400L)
                                    )

                            val maxEndMs =
                                selectedClip.sourceDurationMs
                                    .coerceAtLeast(minEndMs + 100L)

                            Text(
                                "Trim End: ${selectedClip.trimEndMs / 1000f}s"
                            )

                            Slider(
                                value = selectedClip.trimEndMs
                                    .toFloat()
                                    .coerceIn(
                                        minEndMs.toFloat(),
                                        maxEndMs.toFloat()
                                    ),
                                onValueChange = {
                                    vm.trimSelectedClip(
                                        selectedClip.trimStartMs,
                                        it.toLong()
                                    )
                                },
                                valueRange =
                                    minEndMs.toFloat()..maxEndMs.toFloat()
                            )

                            Row(
                                horizontalArrangement =
                                    Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { vm.splitSelectedAt(0.5f) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Split")
                                }

                                Button(
                                    onClick = { vm.mergeWithNext() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Merge")
                                }

                                OutlinedButton(
                                    onClick = { vm.cutDeleteSelectedClip() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Cut")
                                }
                            }
                        }
                    }

                    // SPEED
                    "Speed" -> {
                        if (selectedClip != null) {
                            Text(
                                "Speed: ${selectedClip.speed}x (${selectedClip.speedCurve})"
                            )

                            Row(
                                horizontalArrangement =
                                    Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(0.5f, 1f, 1.5f, 2f, 3f).forEach {
                                    Button(
                                        onClick = {
                                            vm.setSelectedSpeed(it)
                                        }
                                    ) {
                                        Text("${it}x")
                                    }
                                }
                            }

                            Row(
                                horizontalArrangement =
                                    Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        vm.setSelectedSpeed(
                                            selectedClip.speed,
                                            "hero"
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Hero Curve")
                                }

                                Button(
                                    onClick = {
                                        vm.toggleReverseSelectedClip()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        if (selectedClip.reverse)
                                            "Reverse: ON"
                                        else "Reverse"
                                    )
                                }

                                Button(
                                    onClick = { vm.freezeSelectedClip() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Freeze")
                                }
                            }
                        } else {
                            Text("Pehle video import karein.")
                        }
                    }

                    // CROP
                    "Crop" -> {
                        if (selectedClip != null) {
                            Text("Rotate & Crop Zoom: ${selectedClip.cropZoom}x")

                            Row(
                                horizontalArrangement =
                                    Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { vm.rotateSelectedClip(-90) }
                                ) {
                                    Text("-90°")
                                }

                                Button(
                                    onClick = { vm.rotateSelectedClip(90) }
                                ) {
                                    Text("+90°")
                                }

                                Button(
                                    onClick = {
                                        vm.flipSelectedClip(true)
                                    }
                                ) {
                                    Text("Flip H")
                                }
                            }

                            Slider(
                                value = selectedClip.cropZoom,
                                onValueChange = {
                                    vm.setSelectedCropZoom(it)
                                },
                                valueRange = 0.5f..3f
                            )
                        } else {
                            Text("Pehle video import karein.")
                        }
                    }

                    // COLOR
                    "Color" -> {
                        if (selectedClip != null) {
                            Row(
                                horizontalArrangement =
                                    Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "original",
                                    "royal-purple",
                                    "bw-cinema"
                                ).forEach { filter ->
                                    Button(
                                        onClick = {
                                            vm.setSelectedFilter(filter)
                                        }
                                    ) {
                                        Text(filter)
                                    }
                                }
                            }

                            Text("Exposure")
                            Slider(
                                value = selectedClip.exposure,
                                onValueChange = {
                                    vm.setSelectedColorGrading(exposure = it)
                                },
                                valueRange = -0.5f..0.5f
                            )

                            Text("Saturation")
                            Slider(
                                value = selectedClip.saturation,
                                onValueChange = {
                                    vm.setSelectedColorGrading(saturation = it)
                                },
                                valueRange = -0.8f..0.8f
                            )

                            Text("Warmth")
                            Slider(
                                value = selectedClip.warmth,
                                onValueChange = {
                                    vm.setSelectedColorGrading(warmth = it)
                                },
                                valueRange = 0f..0.8f
                            )

                            Text("Brightness / Contrast")
                            Slider(
                                value = selectedClip.brightness,
                                onValueChange = {
                                    vm.setSelectedColorGrading(
                                        brightness = it
                                    )
                                },
                                valueRange = -1f..1f
                            )

                            Slider(
                                value = selectedClip.contrast,
                                onValueChange = {
                                    vm.setSelectedColorGrading(
                                        contrast = it
                                    )
                                },
                                valueRange = -1f..1f
                            )
                        } else {
                            Text("Pehle video import karein.")
                        }
                    }

                    // FX AND CHROMA
                    "FX/Chroma" -> {
                        if (selectedClip != null) {
                            Row(
                                horizontalArrangement =
                                    Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        vm.setSelectedFx("neon-edge")
                                    }
                                ) {
                                    Text("Neon Edge")
                                }

                                Button(
                                    onClick = {
                                        vm.setSelectedFx("beat-pulse")
                                    }
                                ) {
                                    Text("Beat Pulse")
                                }
                            }

                            Button(
                                onClick = {
                                    vm.setSelectedTransition("purple-flash")
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Flash Cut")
                            }

                            Row(
                                horizontalArrangement =
                                    Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        vm.toggleSelectedChromaKey(false)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Green Screen")
                                }

                                Button(
                                    onClick = {
                                        vm.toggleSelectedChromaKey(true)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Auto BG Matte")
                                }
                            }
                        } else {
                            Text("Pehle video import karein.")
                        }
                    }

                    // PIP
                    "PIP" -> {
                        Button(
                            onClick = { pipPicker.launch("*/*") },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Add PIP Layer (${state.pipLayers.size} active)")
                        }

                        state.pipLayers.forEach { pip ->
                            HorizontalDivider()

                            Text(pip.title)

                            Text("Position X")
                            Slider(
                                value = pip.x,
                                onValueChange = {
                                    vm.updatePipLayer(
                                        pip.id,
                                        it,
                                        pip.y,
                                        pip.scale,
                                        pip.rotationDeg,
                                        pip.opacity
                                    )
                                },
                                valueRange = 0f..1f
                            )

                            Text("Position Y")
                            Slider(
                                value = pip.y,
                                onValueChange = {
                                    vm.updatePipLayer(
                                        pip.id,
                                        pip.x,
                                        it,
                                        pip.scale,
                                        pip.rotationDeg,
                                        pip.opacity
                                    )
                                },
                                valueRange = 0f..1f
                            )

                            Text("Scale")
                            Slider(
                                value = pip.scale,
                                onValueChange = {
                                    vm.updatePipLayer(
                                        pip.id,
                                        pip.x,
                                        pip.y,
                                        it,
                                        pip.rotationDeg,
                                        pip.opacity
                                    )
                                },
                                valueRange = 0.1f..1f
                            )

                            Text("Opacity")
                            Slider(
                                value = pip.opacity,
                                onValueChange = {
                                    vm.updatePipLayer(
                                        pip.id,
                                        pip.x,
                                        pip.y,
                                        pip.scale,
                                        pip.rotationDeg,
                                        it
                                    )
                                },
                                valueRange = 0f..1f
                            )

                            OutlinedButton(
                                onClick = { vm.removePipLayer(pip.id) }
                            ) {
                                Text("Remove PIP")
                            }
                        }
                    }

                    // KEYFRAMES
                    "Keyframes" -> {
                        if (selectedClip != null) {
                            Text("Keyframes: ${selectedClip.keyframes.size}")

                            Row(
                                horizontalArrangement =
                                    Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        vm.addKeyframeOnSelectedClip(
                                            1f,
                                            0f,
                                            1f
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Add 1.0x KF")
                                }

                                Button(
                                    onClick = {
                                        vm.addKeyframeOnSelectedClip(
                                            1.35f,
                                            8f,
                                            1f
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Add Zoom KF")
                                }
                            }
                        } else {
                            Text("Pehle video import karein.")
                        }
                    }

                    // AUDIO
                    "Audio" -> {
                        Button(
                            onClick = { audioPicker.launch("audio/*") },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Import MP3 / WAV Audio")
                        }

                        Button(
                            onClick = {
                                vm.addAudioTrack(
                                    "DJ Gyan Bass Drop",
                                    null,
                                    "music"
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Add DJ Gyan Bass Drop")
                        }

                        Button(
                            onClick = {
                                vm.addAudioTrack(
                                    "Club Riser Whoosh",
                                    null,
                                    "sfx"
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Add SFX Whoosh")
                        }

                        state.audioTracks.forEach { tr ->
                            HorizontalDivider()

                            Text(tr.title)

                            Text("Volume: ${(tr.volume * 100).toInt()}%")

                            Slider(
                                value = tr.volume,
                                onValueChange = {
                                    vm.updateAudioVolume(tr.id, it)
                                },
                                valueRange = 0f..1f
                            )

                            Row(
                                horizontalArrangement =
                                    Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        vm.toggleAudioNoiseReduction(tr.id)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        if (tr.noiseReduction)
                                            "Denoise ON"
                                        else "Denoise OFF"
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        vm.removeAudioTrack(tr.id)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Remove Audio")
                                }
                            }
                        }
                    }

                    // TEXT AND STICKERS
                    "Text" -> {
                        OutlinedTextField(
                            value = textDraft,
                            onValueChange = { textDraft = it },
                            label = { Text("Overlay / Subtitle Text") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            horizontalArrangement =
                                Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    vm.addOverlay(textDraft, isSticker = false)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("+ Text")
                            }

                            OutlinedButton(
                                onClick = {
                                    vm.addOverlay(textDraft, isSubtitle = true)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("+ Subtitle")
                            }
                        }

                        Row(
                            horizontalArrangement =
                                Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "🔥",
                                "🎧",
                                "👑",
                                "DJ GYAN MIX"
                            ).forEach { sticker ->
                                OutlinedButton(
                                    onClick = {
                                        vm.addOverlay(
                                            sticker,
                                            isSticker = true
                                        )
                                    }
                                ) {
                                    Text(sticker)
                                }
                            }
                        }

                        state.overlays.forEach { overlay ->
                            HorizontalDivider()

                            Text(overlay.text)

                            OutlinedButton(
                                onClick = {
                                    vm.removeOverlay(overlay.id)
                                }
                            ) {
                                Text("Remove Overlay")
                            }
                        }
                    }
                }
            }
        }
    }
}
