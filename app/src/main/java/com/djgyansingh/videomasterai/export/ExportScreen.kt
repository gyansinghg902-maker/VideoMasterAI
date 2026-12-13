
package com.djgyansingh.videomasterai.export

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(
    onBackClick: () -> Unit,
    viewModel: ExportViewModel = viewModel()
) {
    val exportSettings by
        viewModel.exportSettings.collectAsStateWithLifecycle()

    val uiState by
        viewModel.uiState.collectAsStateWithLifecycle()

    // Gallery video picker
    val videoPicker =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent()
        ) { selectedVideoUri ->

            selectedVideoUri?.let { uri ->
                val mediaItem = MediaItem.fromUri(uri)

                viewModel.startExport(
                    mediaItem,
                    exportSettings
                )
            }
        }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Export Video",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { paddingValues ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            // EXPORT PROFILE
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {

                    Text(
                        text = "Current Export Profile",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    HorizontalDivider()

                    ExportInfoRow(
                        "Resolution",
                        "${exportSettings.resolutionWidth} x ${exportSettings.resolutionHeight}"
                    )

                    ExportInfoRow(
                        "Frame Rate",
                        "${exportSettings.fps} FPS"
                    )

                    ExportInfoRow(
                        "Video Bitrate",
                        "${exportSettings.bitrateMbps} Mbps"
                    )

                    ExportInfoRow(
                        "HDR Mode",
                        if (exportSettings.hdrEnabled) {
                            "Enabled (Keep HDR)"
                        } else {
                            "Disabled (SDR / Tone Map)"
                        }
                    )

                    ExportInfoRow(
                        "Audio Sample Rate",
                        "${exportSettings.audioSampleRateHz} Hz"
                    )

                    ExportInfoRow(
                        "Audio Bitrate",
                        "${exportSettings.audioBitrateKbps} Kbps"
                    )
                }
            }

            // EXPORT STATUS
            when (val state = uiState) {

                is ExportUiState.Idle -> {

                    Text(
                        text = "Export is ready",
                        style = MaterialTheme.typography.titleMedium
                    )

                    Button(
                        onClick = {
                            videoPicker.launch("video/*")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("गैलरी से वीडियो चुनें और Export करें")
                    }
                }

                is ExportUiState.Exporting -> {

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {

                        Text(
                            text = "Exporting Video...",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        LinearProgressIndicator(
                            progress = {
                                state.progressPercent / 100f
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = "${state.progressPercent}% Completed"
                        )

                        OutlinedButton(
                            onClick = viewModel::cancelExport,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Cancel Export")
                        }
                    }
                }

                is ExportUiState.Success -> {

                    Text(
                        text = "Export Completed Successfully",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )

                    Text(state.summary)

                    OutlinedButton(
                        onClick = viewModel::resetState,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Export Again")
                    }
                }

                is ExportUiState.Error -> {

                    Text(
                        text = "Export Failed",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = state.message,
                        color = MaterialTheme.colorScheme.error
                    )

                    Button(
                        onClick = viewModel::resetState,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Retry")
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ExportInfoRow(
    title: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}
