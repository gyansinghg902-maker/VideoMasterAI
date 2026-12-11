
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
        painter = painterResource(id = R.drawable.dj_gyan_singh_logo),
        contentDescription = "DJ Gyan Singh Logo",
        modifier = modifier.size(72.dp),
        contentScale = ContentScale.Fit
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
        AppLogoBadge()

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
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        uris.forEachIndexed { index, uri ->
            vm.importClip(
                context,
                uri,
                "Clip ${state.clips.size + index + 1}"
            )
        }
    }

    val pipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            vm.addPipLayer(context, uri, "PIP Overlay")
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            vm.addAudioTrack(context, "Custom Track", uri, "music")
        }
    }

    val selectedClip = state.clips.find {
        it.id == state.selectedClipId
    } ?: state.clips.firstOrNull()

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build()
    }

    LaunchedEffect(selectedClip?.uri) {
        if (selectedClip != null) {
            exoPlayer.setMediaItem(
                MediaItem.fromUri(selectedClip.uri)
            )
            exoPlayer.prepare()
        } else {
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer.release()
        }
    }

    var activeTool by remember {
        mutableStateOf("Trim")
    }

    val currentResolution = state.settings.defaultResolution
    val currentFps = state.settings.defaultFps

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        // HEADER
        TopHeaderWithLogo()

        // VIDEO PREVIEW
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp),
            colors = CardDefaults.cardColors(
                containerColor = StudioObsidian
            )
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                if (selectedClip != null) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = exoPlayer
                                useController = true
                            }
                        },
                        update = { playerView ->
                            playerView.player = exoPlayer
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Button(
                        onClick = {
                            videoPicker.launch("video/*")
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RoyalPurple
                        )
                    ) {
                        Text("Import Video")
                    }
                }
            }
        }

        // UNDO / REDO / EXPORT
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
                    vm.exportToMp4(context, currentResolution)
                },
                enabled = !state.exporting && state.clips.isNotEmpty(),
                modifier = Modifier.weight(1.5f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DjGyanGold,
                    contentColor = StudioObsidian
                )
            ) {
                Text(
                    if (state.exporting) {
                        "Exporting..."
                    } else {
                        "Export ${currentResolution.label}"
                    }
                )
            }
        }

        if (state.exporting) {
            LinearProgressIndicator(
                progress = { state.exportProgress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // RESOLUTION
        Text(
            text = "Export Resolution",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(ExportResolution.entries) { _, resolution ->
                FilterChip(
                    selected = currentResolution == resolution,
                    onClick = {
                        vm.setDefaultResolution(resolution)
                    },
                    label = {
                        Text(resolution.label)
                    }
                )
            }
        }

        // FPS
        Text(
            text = "Frame Rate",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(ExportFps.entries) { _, fps ->
                FilterChip(
                    selected = currentFps == fps,
                    onClick = {
                        vm.setExportFps(fps)
                    },
                    label = {
                        Text("${fps.fps} FPS")
                    }
                )
            }
        }

        // TIMELINE
        Text(
            text = "Video Timeline",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(state.clips) { index, clip ->
                val isSelected = clip.id == selectedClip?.id

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Button(
                        onClick = {
                            vm.selectClip(clip.id)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSelected) {
                                RoyalPurple
                            } else {
                                StudioElevated
                            }
                        )
                    ) {
                        Text(clip.title)
                    }

                    Row(
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (index > 0) {
                            TextButton(
                                onClick = {
                                    vm.moveClip(index, index - 1)
                                }
                            ) {
                                Text("◀")
                            }
                        }

                        if (isSelected) {
                            TextButton(
                                onClick = {
                                    vm.duplicateSelectedClip()
                                }
                            ) {
                                Text("Duplicate")
                            }
                        }

                        if (index < state.clips.lastIndex) {
                            TextButton(
                                onClick = {
                                    vm.moveClip(index, index + 1)
                                }
                            ) {
                                Text("▶")
                            }
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = {
                        videoPicker.launch("video/*")
                    }
                ) {
                    Text("+ Clip")
                }
            }
        }

        // TOOL SELECTOR
        Text(
            text = "Editing Tools",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        val tools = listOf(
            "Trim",
            "Speed",
            "Crop",
            "Color",
            "FX",
            "PIP",
            "Audio"
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(tools) { _, tool ->
                FilterChip(
                    selected = activeTool == tool,
                    onClick = {
                        activeTool = tool
                    },
                    label = {
                        Text(tool)
                    }
                )
            }
        }

        // TOOL PANEL
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = StudioSurface
            )
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeTool) {

                    "Trim" -> {
                        if (selectedClip == null) {
                            Text("Pehle video import karein.")
                        } else {
                            val duration = selectedClip.sourceDurationMs
                                .coerceAtLeast(1000L)

                            val startValue = selectedClip.trimStartMs
                                .coerceIn(0L, duration - 100L)

                            val endValue = selectedClip.trimEndMs
                                .coerceIn(startValue + 100L, duration)

                            Text(
                                "Start: ${startValue / 1000f} seconds"
                            )

                            Slider(
                                value = startValue.toFloat(),
                                onValueChange = { value ->
                                    val newStart = value.toLong()
                                        .coerceIn(0L, endValue - 100L)

                                    vm.trimSelectedClip(
                                        newStart,
                                        endValue
                                    )
                                },
                                valueRange = 0f..(duration - 100L).toFloat()
                            )

                            Text(
                                "End: ${endValue / 1000f} seconds"
                            )

                            Slider(
                                value = endValue.toFloat(),
                                onValueChange = { value ->
                                    val newEnd = value.toLong()
                                        .coerceIn(startValue + 100L, duration)

                                    vm.trimSelectedClip(
                                        startValue,
                                        newEnd
                                    )
                                },
                                valueRange = (startValue + 100L).toFloat()..duration.toFloat()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        vm.splitSelectedAt(0.5f)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Split")
                                }

                                Button(
                                    onClick = {
                                        vm.mergeWithNext()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Merge")
                                }

                                OutlinedButton(
                                    onClick = {
                                        vm.cutDeleteSelectedClip()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Delete")
                                }
                            }
                        }
                    }

                    "Speed" -> {
                        Text("Speed Control")

                        Text(
                            "Speed: ${selectedClip?.speed ?: 1f}x"
                        )

                        selectedClip?.let { clip ->
                            Slider(
                                value = clip.speed.coerceIn(0.25f, 4f),
                                onValueChange = { speed ->
                                    vm.setSelectedSpeed(speed)
                                },
                                valueRange = 0.25f..4f
                            )
                        }
                    }

                    "Crop" -> {
                        Text("Crop / Zoom")

                        selectedClip?.let { clip ->
                            Text("Zoom: ${clip.cropZoom}x")

                            Slider(
                                value = clip.cropZoom.coerceIn(1f, 3f),
                                onValueChange = {
                                    vm.setSelectedCropZoom(it)
                                },
                                valueRange = 1f..3f
                            )
                        }
                    }

                    "Color" -> {
                        Text("Color Adjustments")

                        selectedClip?.let { clip ->
                            Text("Brightness: ${clip.brightness}")

                            Slider(
                                value = clip.brightness.coerceIn(-1f, 1f),
                                onValueChange = {
                                    vm.setSelectedColorGrading(
                                        brightness = it,
                                        contrast = clip.contrast,
                                        saturation = clip.saturation,
                                        warmth = clip.warmth,
                                        exposure = clip.exposure
                                    )
                                },
                                valueRange = -1f..1f
                            )

                            Text("Contrast: ${clip.contrast}")

                            Slider(
                                value = clip.contrast.coerceIn(0f, 2f),
                                onValueChange = {
                                    vm.setSelectedColorGrading(
                                        brightness = clip.brightness,
                                        contrast = it,
                                        saturation = clip.saturation,
                                        warmth = clip.warmth,
                                        exposure = clip.exposure
                                    )
                                },
                                valueRange = 0f..2f
                            )
                        }
                    }

                    "FX" -> {
                        Text("Effects and Filters")
                        Text(
                            "Effects controls depend on the filter and FX options implemented in EditorViewModel."
                        )
                    }

                    "PIP" -> {
                        Text("Picture in Picture")

                        Button(
                            onClick = {
                                pipPicker.launch("image/*")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Add PIP Image")
                        }
                    }

                    "Audio" -> {
                        Text("Audio Track")

                        Button(
                            onClick = {
                                audioPicker.launch("audio/*")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Add Audio / Music")
                        }
                    }
                }
            }
        }

        // PIP AND AUDIO COUNTS
        Text("PIP Layers: ${state.pipLayers.size}")
        Text("Audio Tracks: ${state.audioTracks.size}")

        // IMPORT BUTTON
        Button(
            onClick = {
                videoPicker.launch("video/*")
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = RoyalPurple
            )
        ) {
            Text("Import More Videos")
        }
    }
}
