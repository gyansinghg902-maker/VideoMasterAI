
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
import com.djgyansingh.videomasterai.ui.editor.VideoPortraitPreviewFrame
import com.djgyansingh.videomasterai.ui.theme.AmethystBright
import com.djgyansingh.videomasterai.ui.theme.DjGyanGold
import com.djgyansingh.videomasterai.ui.theme.RoyalPurple
import com.djgyansingh.videomasterai.ui.theme.StudioElevated
import com.djgyansingh.videomasterai.ui.theme.StudioObsidian
import com.djgyansingh.videomasterai.ui.theme.StudioSurface
import com.djgyansingh.videomasterai.viewmodel.EditorUiState
import com.djgyansingh.videomasterai.viewmodel.EditorViewModel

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
                selectedClip.trimEndMs.coerceAtLeast(
                    selectedClip.trimStartMs
                )
            )
        }
    }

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
                .padding(horizontal = 7.dp, vertical = 3.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {

            // COMPACT PROJECT HEADER
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = {
                        isPlaying = false
                        onBack()
                    },
                    contentPadding = PaddingValues(
                        horizontal = 5.dp,
                        vertical = 0.dp
                    )
                ) {
                    Text(
                        "‹ Back",
                        color = AmethystBright,
                        fontSize = 11.sp
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "DJ GYAN Mix",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )

                    Text(
                        "${state.clips.size} video clips",
                        color = Color(0xFFAAA4B8),
                        fontSize = 9.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        enabled = state.canUndo,
                        onClick = {
                            isPlaying = false
                            vm.undo()
                        },
                        contentPadding = PaddingValues(3.dp)
                    ) {
                        Text("↶", color = Color.White, fontSize = 17.sp)
                    }

                    TextButton(
                        enabled = state.canRedo,
                        onClick = {
                            isPlaying = false
                            vm.redo()
                        },
                        contentPadding = PaddingValues(3.dp)
                    ) {
                        Text("↷", color = Color.White, fontSize = 17.sp)
                    }

                    Button(
                        onClick = {
                            isPlaying = false
                            onExport()
                        },
                        enabled = state.clips.isNotEmpty() &&
                            !state.exporting,
                        contentPadding = PaddingValues(
                            horizontal = 9.dp,
                            vertical = 3.dp
                        ),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RoyalPurple
                        )
                    ) {
                        Text("Export", fontSize = 10.sp)
                    }
                }
            }

            // LARGE 9:16 VIDEO PREVIEW
            VideoPortraitPreviewFrame(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { previewModifier ->

                Box(
                    modifier = previewModifier
                        .clip(RoundedCornerShape(10.dp))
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
                            textPosX = state.overlays.firstOrNull()?.x
                                ?: 0.5f,
                            textPosY = state.overlays.firstOrNull()?.y
                                ?: 0.8f,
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
                                fontSize = 36.sp
                            )

                            Spacer(Modifier.height(5.dp))

                            Text(
                                "अपना वीडियो चुनें",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )

                            Text(
                                "DJ GYAN Mix • 9:16 Portrait",
                                color = Color(0xFFAAA4B8),
                                fontSize = 9.sp
                            )

                            TextButton(
                                onClick = {
                                    videoPicker.launch(arrayOf("video/*"))
                                },
                                contentPadding = PaddingValues(5.dp)
                            ) {
                                Text(
                                    "＋ Add Video",
                                    color = AmethystBright,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }

            // COMPACT PLAYBACK CONTROLS
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(35.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    formatTime(previewPositionMs),
                    color = Color.White,
                    fontSize = 9.sp
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        modifier = Modifier.size(31.dp),
                        enabled = selectedClip != null,
                        onClick = {
                            isPlaying = false
                            previewPositionMs =
                                (previewPositionMs - 33L)
                                    .coerceAtLeast(startMs)
                        }
                    ) {
                        Text(
                            "|◀",
                            color = Color.White,
                            fontSize = 11.sp
                        )
                    }

                    FilledIconButton(
                        modifier = Modifier.size(34.dp),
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
                            color = Color.White,
                            fontSize = 13.sp
                        )
                    }

                    IconButton(
                        modifier = Modifier.size(31.dp),
                        enabled = selectedClip != null,
                        onClick = {
                            isPlaying = false
                            previewPositionMs =
                                (previewPositionMs + 33L)
                                    .coerceAtMost(endMs)
                        }
                    ) {
                        Text(
                            "▶|",
                            color = Color.White,
                            fontSize = 11.sp
                        )
                    }
                }

                Text(
                    formatTime(previewDurationMs),
                    color = Color(0xFFAAA4B8),
                    fontSize = 9.sp
                )
            }

            // COMPACT FRAME SEEKER
            Slider(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp),
                value = previewPositionMs
                    .coerceIn(startMs, endMs)
                    .toFloat(),
                onValueChange = {
                    isPlaying = false
                    previewPositionMs =
                        it.toLong().coerceIn(startMs, endMs)
                },
                valueRange = startMs.toFloat()..endMs.toFloat(),
                enabled = selectedClip != null,
                colors = SliderDefaults.colors(
                    thumbColor = DjGyanGold,
                    activeTrackColor = RoyalPurple
                )
            )

            // COMPACT TIMELINE HEADER
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(27.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "TIMELINE",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )

                Spacer(Modifier.weight(1f))

                Text(
                    "${state.clips.size} clips • ${
                        formatTime(
                            state.clips.sumOf {
                                it.timelineDurationMs
                            }
                        )
                    }",
                    color = Color(0xFFAAA4B8),
                    fontSize = 9.sp
                )

                TextButton(
                    onClick = {
                        videoPicker.launch(arrayOf("video/*"))
                    },
                    contentPadding = PaddingValues(
                        horizontal = 5.dp,
                        vertical = 0.dp
                    )
                ) {
                    Text(
                        "＋ Add",
                        color = AmethystBright,
                        fontSize = 10.sp
                    )
                }
            }

            // COMPACT MULTI-TRACK TIMELINE
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(StudioSurface)
                    .padding(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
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

            // COMPACT EDITING TOOLS
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(43.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EditorTool("Audio", "♫", true) {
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

                        if (previewPositionMs >
                            clip.trimStartMs + 300L
                        ) {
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

                        if (previewPositionMs <
                            clip.trimEndMs - 300L
                        ) {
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

            // EXPORT PROGRESS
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
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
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
                                    contentPadding = PaddingValues(3.dp)
                                ) {
                                    Text("${speed}x", fontSize = 11.sp)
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
                TextButton(
                    onClick = { showSpeedDialog = false }
                ) {
                    Text("Done", color = AmethystBright)
                }
            }
        )
    }

    // VOLUME DIALOG
    if (showVolumeDialog && selectedClip != null) {
        var volume by remember(selectedClip.id) {
            mutableFloatStateOf(
                selectedClip.volume.coerceIn(0f, 2f)
            )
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
                TextButton(
                    onClick = { showVolumeDialog = false }
                ) {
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
                    verticalArrangement = Arrangement.spacedBy(3.dp)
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
                TextButton(
                    onClick = { showFilterDialog = false }
                ) {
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

// VIDEO TIMELINE LANE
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
            .height(45.dp)
            .padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "VIDEO",
            modifier = Modifier.width(43.dp),
            color = Color(0xFFB8B3C7),
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            clips.forEachIndexed { index, clip ->
                var dragDistance by remember(clip.id) {
                    mutableFloatStateOf(0f)
                }

                val tileWidth = (
                    clip.timelineDurationMs / 95L
                ).toInt().coerceIn(70, 170)

                Surface(
                    modifier = Modifier
                        .width(tileWidth.dp)
                        .height(36.dp)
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
                    shape = RoundedCornerShape(6.dp),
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
                                .width(35.dp)
                                .fillMaxHeight()
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 3.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                clip.title,
                                color = Color.White,
                                fontSize = 8.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Text(
                                "${clip.timelineDurationMs / 1000f}s",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 7.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

// VIDEO THUMBNAIL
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
            Text("▶", color = Color.White, fontSize = 10.sp)
        }
    }
}

// PIP / AUDIO / TEXT TIMELINE LANE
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
            .height(32.dp)
            .padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            modifier = Modifier.width(43.dp),
            color = Color(0xFFB8B3C7),
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .width(65.dp)
                        .height(23.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(StudioElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "+ Add",
                        color = Color(0xFF777184),
                        fontSize = 8.sp
                    )
                }
            } else {
                items.forEachIndexed { index, item ->
                    val width = (
                        item.second / 110L
                    ).toInt().coerceIn(55, 150)

                    Surface(
                        modifier = Modifier
                            .width(width.dp)
                            .height(23.dp),
                        shape = RoundedCornerShape(5.dp),
                        color = accent.copy(
                            alpha = if (index == selectedIndex) {
                                0.85f
                            } else {
                                0.42f
                            }
                        ),
                        onClick = {
                            onItemClick?.invoke(index)
                        }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 5.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                item.first,
                                color = Color.White,
                                fontSize = 8.sp,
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

// COMPACT EDITOR TOOL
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
        shape = RoundedCornerShape(7.dp),
        color = StudioElevated
    ) {
        Column(
            modifier = Modifier
                .width(53.dp)
                .height(38.dp)
                .padding(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                icon,
                color = if (enabled) AmethystBright else Color.Gray,
                fontSize = 13.sp
            )

            Text(
                title,
                color = if (enabled) Color.White else Color.Gray,
                fontSize = 7.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// TIME FORMATTER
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
