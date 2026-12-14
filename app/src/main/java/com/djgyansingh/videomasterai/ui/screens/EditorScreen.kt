
package com.djgyansingh.videomasterai.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.djgyansingh.videomasterai.viewmodel.EditorViewModel

@Composable
fun EditorScreen(
    onBack: () -> Unit = {},
    onExport: () -> Unit = {},
    editorViewModel: EditorViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by editorViewModel.uiState.collectAsState()

    LaunchedEffect(context) {
        editorViewModel.attachContextAndLoadPersistedDrafts(context)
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

    val selectedClip = state.clips.firstOrNull {
        it.id == state.selectedClipId
    }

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

                TextButton(onClick = onBack) {
                    Text("Back")
                }
            }

            Spacer(Modifier.height(10.dp))

            // VIDEO PICKER
            Button(
                onClick = {
                    videoPicker.launch(arrayOf("video/*"))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("＋ Add Videos")
            }

            Spacer(Modifier.height(12.dp))

            // VIDEO PREVIEW PLACEHOLDER
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selectedClip == null) {
                    Text("Select a video to start editing")
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            selectedClip.title,
                            style = MaterialTheme.typography.titleMedium
                        )

                        Spacer(Modifier.height(8.dp))

                        Text("Video selected")
                        Text(
                            "Duration: ${
                                selectedClip.sourceDurationMs / 1000f
                            } seconds"
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // TIMELINE
            Text(
                "Timeline (${state.clips.size} clips)",
                style = MaterialTheme.typography.titleMedium
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 150.dp)
            ) {
                items(
                    items = state.clips,
                    key = { it.id }
                ) { clip ->

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        onClick = {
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
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                clip.title,
                                modifier = Modifier.weight(1f)
                            )

                            Text(
                                if (state.selectedClipId == clip.id)
                                    "Selected"
                                else
                                    "${clip.trimEndMs / 1000f}s"
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // EDITING TOOLS
            Text(
                "Editing Tools",
                style = MaterialTheme.typography.titleMedium
            )

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    enabled = selectedClip != null,
                    onClick = {
                        selectedClip?.let { clip ->
                            editorViewModel.trimSelectedClip(
                                startMs = clip.trimStartMs,
                                endMs = clip.trimEndMs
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

            Spacer(Modifier.height(12.dp))

            // EXPORT
            Button(
                onClick = {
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
