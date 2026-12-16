
package com.djgyansingh.videomasterai.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Density
import androidx.lifecycle.viewmodel.compose.viewModel
import com.djgyansingh.videomasterai.ui.ColorAdjustState
import com.djgyansingh.videomasterai.ui.LivePreviewBox
import com.djgyansingh.videomasterai.viewmodel.EditorViewModel
import kotlin.math.roundToInt

@Composable
fun EditorScreen(
    onBack: () -> Unit = {},
    onExport: () -> Unit = {},
    editorViewModel: EditorViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by editorViewModel.uiState.collectAsState()

    var isPlaying by remember { mutableStateOf(false) }
    var previewPositionMs by remember { mutableLongStateOf(0L) }
    var previewDurationMs by remember { mutableLongStateOf(0L) }

    val colorAdjust = remember {
        ColorAdjustState()
    }

    val selectedClip = state.clips.firstOrNull {
        it.id == state.selectedClipId
    }

    LaunchedEffect(context) {
        editorViewModel.attachContextAndLoadPersistedDrafts(context)
    }

    // Selected video बदलने पर Preview reset
    LaunchedEffect(selectedClip?.id) {
        isPlaying = false
        previewPositionMs = selectedClip?.trimStartMs ?: 0L
        previewDurationMs = selectedClip?.sourceDurationMs ?: 0L
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        uris.forEachIndexed { index, uri ->
            editorViewModel.persistUriPermission(context, uri)
            editorViewModel.importClip(
                context,
                uri,
                "Video ${index + 1}"
            )
        }
    }

    val startMs = selectedClip?.trimStartMs ?: 0L
    val endMs = selectedClip?.trimEndMs ?: 1L
    val safeEnd = endMs.coerceAtLeast(startMs + 1L)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {

            // HEADER
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Video Master AI",
                    style = MaterialTheme.typography.titleLarge
                )

                TextButton(onClick = {
                    isPlaying = false
                    onBack()
                }) {
                    Text("Back")
                }
            }

            Spacer(Modifier.height(10.dp))

            // IMPORT VIDEOS
            Button(
                onClick = {
                    videoPicker.launch(arrayOf("video/*"))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("＋ Add Videos")
            }

            Spacer(Modifier.height(12.dp))

            // REAL-TIME VIDEO PREVIEW
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(14.dp)
                    )
            ) {
                LivePreviewBox(
                    videoUri = selectedClip?.uri,
                    isPlaying = isPlaying,
                    seekToMs = previewPositionMs,
                    colorAdjust = colorAdjust,
                    overlayText = "",
                    onPositionChanged = { position ->
                        previewPositionMs = position.coerceIn(
                            startMs,
                            safeEnd
                        )
                    },
                    onDurationLoaded = { duration ->
                        previewDurationMs = duration
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(Modifier.height(8.dp))

            // PLAYBACK CONTROLS
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    enabled = selectedClip != null,
                    onClick = {
                        isPlaying = false
                        previewPositionMs =
                            (previewPositionMs - 33L).coerceAtLeast(startMs)
                    }
                ) {
                    Text("◀ Frame")
                }

                Button(
                    enabled = selectedClip != null,
                    onClick = {
                        isPlaying = !isPlaying
                    }
                ) {
                    Text(if (isPlaying) "❚❚ Pause" else "▶ Play")
                }

                TextButton(
                    enabled = selectedClip != null,
                    onClick = {
                        isPlaying = false
                        previewPositionMs =
                            (previewPositionMs + 33L).coerceAtMost(safeEnd)
                    }
                ) {
                    Text("Frame ▶")
                }
            }

            // TIME DISPLAY
            Text(
                text = "${formatTime(previewPositionMs)} / " +
                    formatTime(previewDurationMs),
                modifier = Modifier.align(Alignment.CenterHorizontally),
                style = MaterialTheme.typography.labelMedium
            )

            // FRAME SCRUBBER
            Slider(
                value = previewPositionMs
                    .coerceIn(startMs, safeEnd)
                    .toFloat(),
                onValueChange = { value ->
                    isPlaying = false
                    previewPositionMs = value.toLong()
                },
                valueRange = startMs.toFloat()..safeEnd.toFloat(),
                enabled = selectedClip != null
            )

            Spacer(Modifier.height(8.dp))

            // TIMELINE
            Text(
                "VIDEO TIMELINE (${state.clips.size} clips)",
                style = MaterialTheme.typography.titleMedium
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 155.dp)
            ) {
                items(
                    items = state.clips,
                    key = { it.id }
                ) { clip ->

                    val clipIndex = state.clips.indexOfFirst {
                        it.id == clip.id
                    }

                    var dragDistance by remember(clip.id) {
                        mutableFloatStateOf(0f)
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .pointerInput(
                                clip.id,
                                state.clips.size
                            ) {
                                detectDragGestures(
                                    onDragStart = {
                                        dragDistance = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragDistance += dragAmount.y
                                    },
                                    onDragEnd = {
                                        val rowHeightPx =
                                            76.dp.toPx()

                                        val steps = (
                                            dragDistance / rowHeightPx
                                        ).roundToInt()

                                        val targetIndex =
                                            (clipIndex + steps).coerceIn(
                                                0,
                                                state.clips.lastIndex
                                            )

                                        if (
                                            clipIndex >= 0 &&
                                            targetIndex != clipIndex
                                        ) {
                                            editorViewModel.moveClip(
                                                clipIndex,
                                                targetIndex
                                            )
                                        }

                                        dragDistance = 0f
                                    },
                                    onDragCancel = {
                                        dragDistance = 0f
                                    }
                                )
                            },
                        onClick = {
                            isPlaying = false
                            editorViewModel.selectClip(clip.id)
                        },
                        colors = CardDefaults.cardColors(
                            containerColor =
                                if (state.selectedClipId == clip.id)
                                    MaterialTheme.colorScheme.primaryContainer
                                else
                                    MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("☰")

                            Spacer(Modifier.width(10.dp))

                            Column(
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    clip.title,
                                    style = MaterialTheme.typography.titleSmall
                                )

                                Text(
                                    "${formatTime(clip.trimStartMs)} - " +
                                        formatTime(clip.trimEndMs),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }

                            Text(
                                if (state.selectedClipId == clip.id)
                                    "Selected"
                                else
                                    "Video"
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // TRACK OVERVIEW
            Text(
                "Project Tracks",
                style = MaterialTheme.typography.titleMedium
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TrackLabel("VIDEO", state.clips.size)
                TrackLabel("PIP", state.pipLayers.size)
                TrackLabel("AUDIO", state.audioTracks.size)
                TrackLabel("TEXT", state.overlays.size)
            }

            Spacer(Modifier.height(8.dp))

            // EDITING TOOLS
            Text(
                "Editing Tools",
                style = MaterialTheme.typography.titleMedium
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    enabled = selectedClip != null,
                    onClick = {
                        selectedClip?.let {
                            editorViewModel.trimSelectedClip(
                                it.trimStartMs,
                                it.trimEndMs
                            )
                        }
                    }
                ) {
                    Text("Trim")
                }

                OutlinedButton(
                    enabled = selectedClip != null,
                    onClick = {
                        editorViewModel.setSelectedSpeed(2f)
                    }
                ) {
                    Text("2x Speed")
                }

                OutlinedButton(
                    enabled = selectedClip != null,
                    onClick = {
                        editorViewModel.setSelectedClipVolume(0f)
                    }
                ) {
                    Text("Mute")
                }

                OutlinedButton(
                    enabled = selectedClip != null,
                    onClick = {
                        editorViewModel.setSelectedClipVolume(1f)
                    }
                ) {
                    Text("Unmute")
                }

                OutlinedButton(
                    enabled = selectedClip != null,
                    onClick = {
                        editorViewModel.duplicateSelectedClip()
                    }
                ) {
                    Text("Duplicate")
                }

                OutlinedButton(
                    enabled = selectedClip != null,
                    onClick = {
                        isPlaying = false
                        editorViewModel.cutDeleteSelectedClip()
                    }
                ) {
                    Text("Delete")
                }

                OutlinedButton(
                    enabled = state.canUndo,
                    onClick = {
                        editorViewModel.undo()
                    }
                ) {
                    Text("Undo")
                }

                OutlinedButton(
                    enabled = state.canRedo,
                    onClick = {
                        editorViewModel.redo()
                    }
                ) {
                    Text("Redo")
                }
            }

            Spacer(Modifier.height(10.dp))

            // EXPORT
            Button(
                onClick = {
                    isPlaying = false

                    editorViewModel.exportToMp4(
                        context = context,
                        resolution = state.settings.defaultResolution
                    )

                    onExport()
                },
                enabled = state.clips.isNotEmpty() && !state.exporting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    if (state.exporting)
                        "Exporting..."
                    else
                        "Export Video"
                )
            }

            if (state.exporting) {
                Spacer(Modifier.height(8.dp))

                LinearProgressIndicator(
                    progress = {
                        state.exportProgress.coerceIn(0f, 1f)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun TrackLabel(
    name: String,
    count: Int
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            "$name ($count)",
            modifier = Modifier.padding(
                horizontal = 12.dp,
                vertical = 8.dp
            ),
            fontSize = 12.sp
        )
    }
}

private fun formatTime(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val minutes = safeMs / 60000L
    val seconds = (safeMs % 60000L) / 1000L
    val millis = (safeMs % 1000L) / 10L

    return "%02d:%02d.%02d".format(
        minutes,
        seconds,
        millis
    )
}
