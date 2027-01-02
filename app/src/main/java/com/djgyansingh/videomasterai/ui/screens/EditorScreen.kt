
package com.djgyansingh.videomasterai.ui.screens

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.djgyansingh.videomasterai.model.VideoClipItem
import com.djgyansingh.videomasterai.ui.AudioMixerPanel
import com.djgyansingh.videomasterai.ui.ColorAdjustState
import com.djgyansingh.videomasterai.ui.components.LivePreviewBox
import com.djgyansingh.videomasterai.ui.theme.AmethystBright
import com.djgyansingh.videomasterai.ui.theme.DjGyanGold
import com.djgyansingh.videomasterai.ui.theme.RoyalPurple
import com.djgyansingh.videomasterai.ui.theme.StudioElevated
import com.djgyansingh.videomasterai.ui.theme.StudioObsidian
import com.djgyansingh.videomasterai.ui.theme.StudioSurface
import com.djgyansingh.videomasterai.viewmodel.EditorUiState
import com.djgyansingh.videomasterai.viewmodel.EditorViewModel
import com.djgyansingh.videomasterai.ui.editor.VideoPortraitPreviewFrame

@Composable
fun EditorScreen(
    state: EditorUiState,
    vm: EditorViewModel,
    onBack: () -> Unit = {},
    onExport: () -> Unit = {}
) {
    val context = LocalContext.current

    var isPlaying by remember { mutableStateOf(false) }
    var previewPositionMs by remember { mutableLongStateOf(0L) }
    var previewDurationMs by remember { mutableLongStateOf(0L) }

    var showAudioMixer by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showVolumeDialog by remember { mutableStateOf(false) }
    var showFilterDialog by remember { mutableStateOf(false) }

    val colorAdjust = remember { ColorAdjustState() }

    val selectedClip = state.clips.firstOrNull {
        it.id == state.selectedClipId
    }

    val startMs = selectedClip?.trimStartMs ?: 0L
    val endMs = (selectedClip?.trimEndMs ?: 1L)
        .coerceAtLeast(startMs + 1L)

    LaunchedEffect(context) {
        vm.attachContextAndLoadPersistedDrafts(context)
    }

    LaunchedEffect(selectedClip?.id) {
        isPlaying = false
        previewPositionMs = selectedClip?.trimStartMs ?: 0L
        previewDurationMs = selectedClip?.sourceDurationMs ?: 0L
        if (selectedClip != null) {
            previewPositionMs = previewPositionMs.coerceIn(
                selectedClip.trimStartMs,
                selectedClip.trimEndMs.coerceAtLeast(selectedClip.trimStartMs)
            )
        }
    }

    // Playback position is driven by LivePreviewBox/Media3 callbacks.
    // Do not synthesize a 33ms timer here: repeatedly changing seekToMs
    // while the player is running causes continuous seeks and stuttering.

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        uris.forEachIndexed { index, uri ->
            vm.persistUriPermission(context, uri)
            vm.importClip(context, uri, "Video ${index + 1}")
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = StudioObsidian
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {

            // PROJECT HEADER
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = {
                        isPlaying = false
                        onBack()
                    }
                ) {
                    Text("‹ Back", color = AmethystBright)
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "DJ GYAN Mix",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )

                    Text(
                        "${state.clips.size} video clips",
                        color = Color(0xFFAAA4B8),
                        fontSize = 10.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        enabled = state.canUndo,
                        onClick = {
                            isPlaying = false
                            vm.undo()
                        }
                    ) {
                        Text("↶", color = Color.White, fontSize = 20.sp)
                    }

                    TextButton(
                        enabled = state.canRedo,
                        onClick = {
                            isPlaying = false
                            vm.redo()
                        }
                    ) {
                        Text("↷", color = Color.White, fontSize = 20.sp)
                    }

                    Button(
                        onClick = {
                            isPlaying = false
                            onExport()
                        },
                        enabled = state.clips.isNotEmpty() && !state.exporting,
                        contentPadding = PaddingValues(
                            horizontal = 12.dp,
                            vertical = 5.dp
                        ),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RoyalPurple
                        )
                    ) {
                        Text("Export", fontSize = 12.sp)
                    }
                }
            }

            // VIDEO PREVIEW
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF050408)),
                contentAlignment = Alignment.Center
            ) {
                if (selectedClip != null) {
                    LivePreviewBox(
                        videoUri = selectedClip.uri,
                        isPlaying = isPlaying,
                        seekToMs = previewPositionMs,
                        colorAdjust = colorAdjust,
                        overlayText = state.overlays.firstOrNull()
                            ?.text.orEmpty(),
                        textPosX = state.overlays.firstOrNull()?.x ?: 0.5f,
                        textPosY = state.overlays.firstOrNull()?.y ?: 0.8f,
                        onPositionChanged = { position ->
                            previewPositionMs =
                                position.coerceIn(startMs, endMs)
                        },
                        onDurationLoaded = { duration ->
                            previewDurationMs = duration
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "▣",
                            color = AmethystBright,
                            fontSize = 42.sp
                        )

                        Spacer(Modifier.height(8.dp))

                        Text(
                            "अपना वीडियो चुनें",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )

                        Text(
                            "Video editing timeline",
                            color = Color(0xFFAAA4B8),
                            fontSize = 11.sp
                        )

                        TextButton(
                            onClick = {
                                videoPicker.launch(arrayOf("video/*"))
                            }
                        ) {
                            Text("＋ Add Video", color = AmethystBright)
                        }
                    }
                }
            }

            // PLAYBACK CONTROLS
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    formatTime(previewPositionMs),
                    color = Color.White,
                    fontSize = 11.sp
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        enabled = selectedClip != null,
                        onClick = {
                            isPlaying = false
                            previewPositionMs =
                                (previewPositionMs - 33L).coerceAtLeast(startMs)
                        }
                    ) {
                        Text("|◀", color = Color.White, fontSize = 13.sp)
                    }

                    FilledIconButton(
                        enabled = selectedClip != null,
                        onClick = {
                            if (isPlaying) {
                                isPlaying = false
                            } else {
                                if (previewPositionMs >= endMs) {
                                    previewPositionMs = startMs
                                }
                                isPlaying = true
                            }
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = RoyalPurple
                        )
                    ) {
                        Text(
                            if (isPlaying) "Ⅱ" else "▶",
                            color = Color.White
                        )
                    }

                    IconButton(
                        enabled = selectedClip != null,
                        onClick = {
                            isPlaying = false
                            previewPositionMs =
                                (previewPositionMs + 33L).coerceAtMost(endMs)
                        }
                    ) {
                        Text("▶|", color = Color.White, fontSize = 13.sp)
                    }
                }

                Text(
                    formatTime(previewDurationMs),
                    color = Color(0xFFAAA4B8),
                    fontSize = 11.sp
                )
            }

            // FRAME SEEKER
            Slider(
                value = previewPositionMs
                    .coerceIn(startMs, endMs)
                    .toFloat(),
                onValueChange = {
                    isPlaying = false
                    previewPositionMs = it.toLong().coerceIn(startMs, endMs)
                },
                valueRange = startMs.toFloat()..endMs.toFloat(),
                enabled = selectedClip != null,
                colors = SliderDefaults.colors(
                    thumbColor = DjGyanGold,
                    activeTrackColor = RoyalPurple
                )
            )

            // TIMELINE HEADER
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "TIMELINE",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )

                Spacer(Modifier.weight(1f))

                Text(
                    "${state.clips.size} clips • ${
                        formatTime(state.clips.sumOf {
                            it.timelineDurationMs
                        })
                    }",
                    color = Color(0xFFAAA4B8),
                    fontSize = 10.sp
                )

                TextButton(
                    onClick = {
                        videoPicker.launch(arrayOf("video/*"))
                    }
                ) {
                    Text(
                        "＋ Add",
                        color = AmethystBright,
                        fontSize = 12.sp
                    )
                }
            }

            // MULTI TRACK TIMELINE
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioSurface)
                    .padding(vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                VideoTimelineLane(
                    clips = state.clips,
                    selectedId = state.selectedClipId,
                    onItemClick = { clip ->
                        isPlaying = false
                        vm.selectClip(clip.id)
                    },
                    onMove = { from, to ->
                        isPlaying = false
                        vm.moveClip(from, to)
                    }
                )

                TimelineLane(
                    title = "PIP",
                    items = state.pipLayers.map {
                        it.title to 5000L
                    },
                    accent = Color(0xFF168C86)
                )

                TimelineLane(
                    title = "AUDIO",
                    items = state.audioTracks.map {
                        it.title to it.durationMs.coerceAtLeast(2500L)
                    },
                    accent = Color(0xFFB78A22)
                )

                TimelineLane(
                    title = "TEXT",
                    items = state.overlays.map {
                        (it.text.ifBlank { "Text layer" }) to 3000L
                    },
                    accent = Color(0xFFB64F9B)
                )
            }

            // EDITING TOOLS
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                EditorTool("Audio Mixer", "♫", true) {
                    isPlaying = false
                    showAudioMixer = true
                }

                EditorTool("Split", "✂", selectedClip != null) {
                    selectedClip?.let { clip ->
                        isPlaying = false
                        val span = (
                            clip.trimEndMs - clip.trimStartMs
                        ).coerceAtLeast(1L)

                        vm.splitSelectedAt(
                            (
                                (previewPositionMs - clip.trimStartMs)
                                    .toFloat() / span
                            ).coerceIn(0.15f, 0.85f)
                        )
                    }
                }

                EditorTool("Trim In", "⌁", selectedClip != null) {
                    selectedClip?.let { clip ->
                        isPlaying = false
                        if (previewPositionMs > clip.trimStartMs + 300L) {
                            vm.trimSelectedClip(
                                previewPositionMs,
                                clip.trimEndMs
                            )
                        }
                    }
                }

                EditorTool("Trim Out", "⌁", selectedClip != null) {
                    selectedClip?.let { clip ->
                        isPlaying = false
                        if (previewPositionMs < clip.trimEndMs - 300L) {
                            vm.trimSelectedClip(
                                clip.trimStartMs,
                                previewPositionMs
                            )
                        }
                    }
                }

                EditorTool("Move ◀", "←", selectedClip != null) {
                    val index = state.clips.indexOfFirst {
                        it.id == state.selectedClipId
                    }
                    if (index > 0) {
                        isPlaying = false
                        vm.moveClip(index, index - 1)
                    }
                }

                EditorTool("Move ▶", "→", selectedClip != null) {
                    val index = state.clips.indexOfFirst {
                        it.id == state.selectedClipId
                    }
                    if (index >= 0 && index < state.clips.lastIndex) {
                        isPlaying = false
                        vm.moveClip(index, index + 1)
                    }
                }

                EditorTool("Speed", "2×", selectedClip != null) {
                    isPlaying = false
                    showSpeedDialog = true
                }

                EditorTool("Volume", "◖", selectedClip != null) {
                    isPlaying = false
                    showVolumeDialog = true
                }

                EditorTool("Filter", "◐", selectedClip != null) {
                    isPlaying = false
                    showFilterDialog = true
                }

                EditorTool("Duplicate", "▣", selectedClip != null) {
                    isPlaying = false
                    vm.duplicateSelectedClip()
                }

                EditorTool("Delete", "⌫", selectedClip != null) {
                    isPlaying = false
                    vm.cutDeleteSelectedClip()
                }
            }

            if (state.exporting) {
                LinearProgressIndicator(
                    progress = {
                        state.exportProgress.coerceIn(0f, 1f)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    color = AmethystBright
                )
            }
        }
    }

    // SPEED DIALOG
    if (showSpeedDialog && selectedClip != null) {
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            containerColor = StudioSurface,
            title = {
                Text("Video Speed", color = Color.White)
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Current: ${selectedClip.speed}x",
                        color = AmethystBright
                    )

                    listOf(
                        0.25f, 0.5f, 0.75f, 1f, 1.25f,
                        1.5f, 2f, 2.5f, 3f
                    ).chunked(3).forEach { group ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            group.forEach { speed ->
                                Button(
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        vm.setSelectedSpeed(speed)
                                        showSpeedDialog = false
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (
                                            selectedClip.speed == speed
                                        ) RoyalPurple else StudioElevated
                                    ),
                                    contentPadding = PaddingValues(4.dp)
                                ) {
                                    Text("${speed}x", fontSize = 12.sp)
                                }
                            }
                            repeat(3 - group.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpeedDialog = false }) {
                    Text("Done", color = AmethystBright)
                }
            }
        )
    }

    // VOLUME DIALOG
    if (showVolumeDialog && selectedClip != null) {
        var volume by remember(selectedClip.id) {
            mutableFloatStateOf(selectedClip.volume.coerceIn(0f, 2f))
        }

        AlertDialog(
            onDismissRequest = { showVolumeDialog = false },
            containerColor = StudioSurface,
            title = {
                Text("Clip Volume", color = Color.White)
            },
            text = {
                Column {
                    Text(
                        "${(volume * 100).toInt()}%",
                        color = AmethystBright
                    )
                    Slider(
                        value = volume,
                        onValueChange = { volume = it },
                        valueRange = 0f..2f,
                        colors = SliderDefaults.colors(
                            thumbColor = DjGyanGold,
                            activeTrackColor = RoyalPurple
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Mute", color = Color.White)
                        Text("200%", color = Color.White)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.setSelectedClipVolume(volume)
                        showVolumeDialog = false
                    }
                ) {
                    Text("Apply", color = AmethystBright)
                }
            },
            dismissButton = {
                TextButton(onClick = { showVolumeDialog = false }) {
                    Text("Cancel", color = Color.LightGray)
                }
            }
        )
    }

    // FILTER DIALOG
    if (showFilterDialog && selectedClip != null) {
        val filters = listOf(
            "None",
            "Vintage",
            "Black & White",
            "Warm",
            "Cool",
            "Sepia",
            "Cinematic",
            "Fade"
        )

        AlertDialog(
            onDismissRequest = { showFilterDialog = false },
            containerColor = StudioSurface,
            title = {
                Text("Video Filters", color = Color.White)
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    filters.forEach { filter ->
                        TextButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                vm.setSelectedFilter(filter)
                                showFilterDialog = false
                            }
                        ) {
                            Text(
                                if (selectedClip.filter == filter) {
                                    "✓ $filter"
                                } else {
                                    filter
                                },
                                color = if (selectedClip.filter == filter) {
                                    AmethystBright
                                } else {
                                    Color.White
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFilterDialog = false }) {
                    Text("Done", color = AmethystBright)
                }
            }
        )
    }

    // AUDIO MIXER
    if (showAudioMixer) {
        AlertDialog(
            onDismissRequest = {
                showAudioMixer = false
            },
            title = {
                Text(
                    "Audio Mixer",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp)
                ) {
                    AudioMixerPanel(
                        state = state,
                        vm = vm
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAudioMixer = false
                    }
                ) {
                    Text("Done", color = AmethystBright)
                }
            },
            containerColor = StudioSurface
        )
    }
}

@Composable
private fun VideoTimelineLane(
    clips: List<VideoClipItem>,
    selectedId: String?,
    onItemClick: (VideoClipItem) -> Unit,
    onMove: (Int, Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(61.dp)
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "VIDEO",
            modifier = Modifier.width(48.dp),
            color = Color(0xFFB8B3C7),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            clips.forEachIndexed { index, clip ->
                var dragDistance by remember(clip.id) {
                    mutableFloatStateOf(0f)
                }

                val tileWidth = (
                    clip.timelineDurationMs / 95L
                ).toInt().coerceIn(82, 210)

                Surface(
                    modifier = Modifier
                        .width(tileWidth.dp)
                        .height(48.dp)
                        .pointerInput(clip.id, index) {
                            detectDragGestures(
                                onDragStart = {
                                    dragDistance = 0f
                                },
                                onDragEnd = {
                                    dragDistance = 0f
                                },
                                onDragCancel = {
                                    dragDistance = 0f
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragDistance += amount.x

                                    if (
                                        dragDistance > 45f &&
                                        index < clips.lastIndex
                                    ) {
                                        onMove(index, index + 1)
                                        dragDistance = 0f
                                    } else if (
                                        dragDistance < -45f &&
                                        index > 0
                                    ) {
                                        onMove(index, index - 1)
                                        dragDistance = 0f
                                    }
                                }
                            )
                        },
                    shape = RoundedCornerShape(7.dp),
                    color = if (clip.id == selectedId) {
                        RoyalPurple
                    } else {
                        Color(0xFF393047)
                    },
                    onClick = {
                        onItemClick(clip)
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VideoClipThumbnail(
                            uri = clip.uri,
                            modifier = Modifier
                                .width(48.dp)
                                .fillMaxHeight()
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 5.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                clip.title,
                                color = Color.White,
                                fontSize = 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Text(
                                "${clip.timelineDurationMs / 1000f}s",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 8.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoClipThumbnail(
    uri: Uri,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val bitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = uri
    ) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    retriever.getFrameAtTime(
                        0L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                    )
                } finally {
                    retriever.release()
                }
            }.getOrNull()
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = "Video thumbnail",
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = modifier.background(Color(0xFF51456A)),
            contentAlignment = Alignment.Center
        ) {
            Text("▶", color = Color.White)
        }
    }
}

@Composable
private fun TimelineLane(
    title: String,
    items: List<Pair<String, Long>>,
    selectedIndex: Int = -1,
    accent: Color,
    onItemClick: ((Int) -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(43.dp)
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            modifier = Modifier.width(48.dp),
            color = Color(0xFFB8B3C7),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .width(92.dp)
                        .height(29.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(StudioElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "+ Add",
                        color = Color(0xFF777184),
                        fontSize = 10.sp
                    )
                }
            } else {
                items.forEachIndexed { index, item ->
                    val width = (
                        item.second / 110L
                    ).toInt().coerceIn(66, 190)

                    Surface(
                        modifier = Modifier
                            .width(width.dp)
                            .height(31.dp),
                        shape = RoundedCornerShape(6.dp),
                        color = accent.copy(
                            alpha = if (index == selectedIndex) 0.85f
                            else 0.42f
                        ),
                        onClick = {
                            onItemClick?.invoke(index)
                        }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 7.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                item.first,
                                color = Color.White,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorTool(
    title: String,
    icon: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(9.dp),
        color = StudioElevated
    ) {
        Column(
            modifier = Modifier
                .width(65.dp)
                .height(55.dp)
                .padding(5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                icon,
                color = if (enabled) AmethystBright else Color.Gray,
                fontSize = 17.sp
            )

            Text(
                title,
                color = if (enabled) Color.White else Color.Gray,
                fontSize = 9.sp,
                maxLines = 1
            )
        }
    }
}

private fun formatTime(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val minutes = safeMs / 60000L
    val seconds = (safeMs % 60000L) / 1000L
    val centiseconds = (safeMs % 1000L) / 10L

    return "%02d:%02d.%02d".format(
        minutes,
        seconds,
        centiseconds
    )
}
