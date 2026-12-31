
package com.djgyansingh.videomasterai.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class ExportPreset(
    val name: String,
    val width: Int,
    val height: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportSettingsFeatureScreen(
    onBack: () -> Unit,
    onApply: (
        width: Int,
        height: Int,
        fps: Int,
        bitrateMbps: Int,
        hdrEnabled: Boolean,
        audioSampleRateHz: Int,
        audioBitrateKbps: Int
    ) -> Unit = { _, _, _, _, _, _, _ -> }
) {
    val presets = listOf(
        ExportPreset("720p HD", 720, 1280),
        ExportPreset("1080p Full HD", 1080, 1920),
        ExportPreset("4K Ultra HD", 2160, 3840)
    )

    var selectedPreset by remember { mutableIntStateOf(1) }
    var fps by remember { mutableIntStateOf(30) }
    var bitrate by remember { mutableIntStateOf(12) }
    var hdrEnabled by remember { mutableStateOf(false) }
    var sampleRate by remember { mutableIntStateOf(48000) }
    var audioBitrate by remember { mutableIntStateOf(192) }
    var quality by remember { mutableFloatStateOf(0.75f) }

    val preset = presets[selectedPreset]

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Export Settings",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                "Video Export Configuration",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Resolution", fontWeight = FontWeight.Bold)

                    presets.forEachIndexed { index, option ->
                        FilterChip(
                            selected = selectedPreset == index,
                            onClick = { selectedPreset = index },
                            label = {
                                Text(
                                    "${option.name} (${option.width}x${option.height})"
                                )
                            }
                        )
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Frame Rate", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(24, 30, 60).forEach { option ->
                            FilterChip(
                                selected = fps == option,
                                onClick = { fps = option },
                                label = { Text("$option FPS") }
                            )
                        }
                    }

                    Text("Video Bitrate: $bitrate Mbps")
                    Slider(
                        value = bitrate.toFloat(),
                        onValueChange = { bitrate = it.toInt() },
                        valueRange = 4f..40f,
                        steps = 8
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("HDR Export", fontWeight = FontWeight.Medium)
                            Text(
                                "केवल समर्थित डिवाइस और export engine पर लागू होगा।",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = hdrEnabled,
                            onCheckedChange = { hdrEnabled = it }
                        )
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Audio Export", fontWeight = FontWeight.Bold)

                    Text("Sample Rate")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(44100, 48000, 96000).forEach { option ->
                            FilterChip(
                                selected = sampleRate == option,
                                onClick = { sampleRate = option },
                                label = { Text("${option / 1000} kHz") }
                            )
                        }
                    }

                    Text("Audio Bitrate")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(128, 192, 256, 320).forEach { option ->
                            FilterChip(
                                selected = audioBitrate == option,
                                onClick = { audioBitrate = option },
                                label = { Text("$option Kbps") }
                            )
                        }
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        "Quality Preview",
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Quality preference: ${(quality * 100).toInt()}%"
                    )
                    Slider(
                        value = quality,
                        onValueChange = { quality = it },
                        valueRange = 0.25f..1f
                    )
                    Text(
                        "यह preference preview है; वास्तविक encoding bitrate और export engine पर निर्भर करेगी।",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Export Summary", fontWeight = FontWeight.Bold)
                    Text("Resolution: ${preset.width} x ${preset.height}")
                    Text("Frame rate: $fps FPS")
                    Text("Bitrate: $bitrate Mbps")
                    Text("HDR: ${if (hdrEnabled) "Enabled" else "Disabled"}")
                    Text("Audio: $sampleRate Hz / $audioBitrate Kbps")
                }
            }

            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    onApply(
                        preset.width,
                        preset.height,
                        fps,
                        bitrate,
                        hdrEnabled,
                        sampleRate,
                        audioBitrate
                    )
                }
            ) {
                Text("Apply Export Settings")
            }

            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    selectedPreset = 1
                    fps = 30
                    bitrate = 12
                    hdrEnabled = false
                    sampleRate = 48000
                    audioBitrate = 192
                    quality = 0.75f
                }
            ) {
                Text("Reset Settings")
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}
