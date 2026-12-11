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
import com.djgyansingh.videomasterai.model.SpeedCurvePreset
import com.djgyansingh.videomasterai.model.TransitionType
import com.djgyansingh.videomasterai.ui.theme.*
import com.djgyansingh.videomasterai.viewmodel.EditorUiState
import com.djgyansingh.videomasterai.viewmodel.EditorViewModel

@Composable
fun AppLogoBadge(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(
            id = R.drawable.dj_gyan_singh_logo
        ),
        contentDescription = "DJ Gyan Singh Logo",
        modifier = modifier.size(100.dp),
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
        if (uri != null) vm.addPipLayer(context, uri, "PIP Overlay")
    }

    val audioPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) vm.addAudioTrack(context, "Custom Track", uri, "music")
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

    val currentResolution = state.settings.defaultResolution
    val currentFps = state.settings.defaultFps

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
                    if (state.exporting) "Exporting..."
                    else "Export ${currentResolution.label}${currentFps.fps}fps"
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
                    selected = currentResolution == res,
                    onClick = { vm.setDefaultResolution(res) },
                    label = { Text(res.label) }
                )
            }

            itemsIndexed(ExportFps.entries) { _, fps ->
                FilterChip(
                    selected = currentFps == fps,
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
                val clipDurationMs = (clip.trimEndMs - clip.trimStartMs).coerceAtLeast(0L)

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
                            "${clip.title} (${clipDurationMs / 1000}s)"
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
                                    modifier = Modifier.weight
