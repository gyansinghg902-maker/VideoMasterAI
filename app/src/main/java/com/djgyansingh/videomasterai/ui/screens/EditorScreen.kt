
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
import com.djgyansingh.videomasterai.model.ExportResolution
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
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        uris.forEachIndexed { index, uri ->
            editorViewModel.importClip(context, uri, "Video ${index + 1}")
        }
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

            Button(
                onClick = { videoPicker.launch("video/*") },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("＋ Add Videos")
            }

            Spacer(Modifier.height(12.dp))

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
                if (state.clips.isEmpty()) {
                    Text("Select a video to start editing")
                } else {
                    Text("Video Preview\n${state.clips.size} video(s) added")
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                "Timeline",
                style = MaterialTheme.typography.titleMedium
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 150.dp)
            ) {
                items(state.clips) { clip ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        onClick = {
                            editorViewModel.selectClip(clip.id)
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = clip.title,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (state.selectedClipId == clip.id)
                                    "Selected" else "Clip"
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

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
                    onClick = {
                        val clip = state.clips.firstOrNull {
                            it.id == state.selectedClipId
                        }
                        if (clip != null) {
                            editorViewModel.trimSelectedClip(
                                clip.trimStartMs,
                                clip.trimEndMs
                            )
                        }
                    }
                ) { Text("Trim") }

                OutlinedButton(
                    onClick = {
                        editorViewModel.setSelectedSpeed(2f)
                    }
                ) { Text("2x Speed") }

                OutlinedButton(
                    onClick = {
                        editorViewModel.setSelectedClipVolume(0f)
                    }
                ) { Text("Mute") }

                OutlinedButton(
                    onClick = {
                        editorViewModel.duplicateSelectedClip()
                    }
                ) { Text("Duplicate") }

                OutlinedButton(
                    onClick = {
                        editorViewModel.cutDeleteSelectedClip()
                    }
                ) { Text("Delete") }

                OutlinedButton(
                    onClick = {
                        editorViewModel.undo()
                    }
                ) { Text("Undo") }

                OutlinedButton(
                    onClick = {
                        editorViewModel.redo()
                    }
                ) { Text("Redo") }
            }

            Spacer(Modifier.height(10.dp))

            Button(
                onClick = {
                    editorViewModel.exportToMp4(
                        context,
                        state.settings.defaultResolution
                    )
                    onExport()
                },
                enabled = state.clips.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Export Video")
            }

            if (state.exportProgress > 0f) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { state.exportProgress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (state.statusMessage.isNotBlank()) {
                Text(
                    text = state.statusMessage,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
