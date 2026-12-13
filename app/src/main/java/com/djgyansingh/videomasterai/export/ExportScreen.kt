
package com.djgyansingh.videomasterai.export

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(
    onBackClick: () -> Unit,
    viewModel: ExportViewModel = viewModel()
) {
    val context = LocalContext.current

    val exportSettings by
        viewModel.exportSettings.collectAsStateWithLifecycle()

    val uiState by
        VideoExportService.exportState.collectAsStateWithLifecycle()

    var selectedVideoUri by remember {
        mutableStateOf<android.net.Uri?>(null)
    }

    val videoPicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.GetContent()
        ) { uri ->
            if (uri != null) {
                selectedVideoUri = uri

                VideoExportService.startService(
                    context = context,
                    inputUri = uri,
                    width = exportSettings.resolutionWidth,
                    height = exportSettings.resolutionHeight,
                    fps = exportSettings.fps,
                    bitrateMbps = exportSettings.bitrateMbps,
                    hdrEnabled = exportSettings.hdrEnabled
                )
            }
        }

    val notificationPermission =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) {
            videoPicker.launch("video/*")
        }

    fun selectVideo() {
        if (
            Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(
                Manifest.permission.POST_NOTIFICATIONS
            )
        } else {
            videoPicker.launch("video/*")
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Video Export",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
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

            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {

                    Text(
                        "Current Export Profile",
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
                        if (exportSettings.hdrEnabled)
                            "Enabled"
                        else
                            "Disabled"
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

            when (val state = uiState) {

                is ExportUiState.Idle -> {

                    Text(
                        "Export is ready",
                        style = MaterialTheme.typography.titleMedium
                    )

                    Button(
                        onClick = { selectVideo() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("गैलरी से वीडियो चुनें और Export करें")
                    }
                }

                is ExportUiState.Exporting -> {

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {

                        Text(
                            "Background Export चल रहा है...",
                            fontWeight = FontWeight.Bold
                        )

                        LinearProgressIndicator(
                            progress = {
                                state.progressPercent / 100f
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            "${state.progressPercent}% Completed"
                        )

                        OutlinedButton(
                            onClick = {
                                VideoExportService.cancelService(context)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Cancel Export")
                        }

                        Text(
                            "आप ऐप को छोटा कर सकते हैं। Export Notification में प्रोग्रेस दिखाई देगी।",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                is ExportUiState.Success -> {

                    Text(
                        "Export Completed Successfully",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )

                    Text(state.summary)

                    Button(
                        onClick = { selectVideo() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Export Another Video")
                    }
                }

                is ExportUiState.Error -> {

                    Text(
                        "Export Failed",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        state.message,
                        color = MaterialTheme.colorScheme.error
                    )

                    Button(
                        onClick = { selectVideo() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Retry Export")
                    }
                }
            }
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
            title,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            value,
            fontWeight = FontWeight.SemiBold
        )
    }
}
