package com.djgyansingh.videomasterai.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val CompressorPurple = Color(0xFF8B5CF6)
private val CompressorGold = Color(0xFFD6B66A)
private val CompressorBackground = Color(0xFF100B1D)
private val CompressorPanel = Color(0xFF211832)

private data class CompressionPreset(
    val title: String,
    val description: String,
    val width: Int,
    val height: Int,
    val bitrateMbps: Float
)

private val compressionPresets = listOf(
    CompressionPreset("Small Size", "कम फाइल साइज, सामान्य गुणवत्ता", 854, 480, 1.5f),
    CompressionPreset("Balanced", "साइज और गुणवत्ता का संतुलन", 1280, 720, 3f),
    CompressionPreset("High Quality", "बेहतर गुणवत्ता", 1920, 1080, 6f),
    CompressionPreset("Original 4K", "4K आउटपुट के लिए", 3840, 2160, 16f)
)

/**
 * Dedicated Video Compressor settings screen.
 *
 * The screen selects a video and prepares compression settings.
 * Connect the selected URI and settings to the app's Media3 export
 * coordinator before enabling a real compression/export operation.
 */
@Composable
fun VideoCompressorScreen(
    onBack: () -> Unit
) {
    var selectedVideo by remember { mutableStateOf<Uri?>(null) }
    var selectedPreset by remember { mutableStateOf(1) }
    var bitrate by remember { mutableFloatStateOf(3f) }
    var keepAudio by remember { mutableStateOf(true) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) selectedVideo = uri
    }

    val preset = compressionPresets[selectedPreset]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CompressorBackground)
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        OutlinedButton(
            onClick = onBack,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CompressorPurple)
        ) {
            Text("‹ Home")
        }

        Text(
            text = "Video Compressor",
            color = CompressorGold,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "वीडियो का resolution और bitrate चुनकर compression तैयार करें।",
            color = Color.LightGray,
            style = MaterialTheme.typography.bodyMedium
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CompressorPanel)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("1. वीडियो चुनें", color = Color.White, fontWeight = FontWeight.Bold)
                Text(
                    selectedVideo?.lastPathSegment ?: "अभी कोई वीडियो नहीं चुना गया",
                    color = if (selectedVideo == null) Color.LightGray else CompressorGold
                )
                Button(
                    onClick = { picker.launch("video/*") },
                    colors = ButtonDefaults.buttonColors(containerColor = CompressorPurple)
                ) {
                    Text("Choose Video")
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CompressorPanel)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("2. Compression preset", color = Color.White, fontWeight = FontWeight.Bold)

                compressionPresets.forEachIndexed { index, item ->
                    OutlinedButton(
                        onClick = {
                            selectedPreset = index
                            bitrate = item.bitrateMbps
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (selectedPreset == index) CompressorGold else Color.White
                        ),
                        border = ButtonDefaults.outlinedButtonBorder
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (selectedPreset == index) "✓ ${item.title}" else item.title,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${item.description} • ${item.width}×${item.height}",
                                color = Color.LightGray,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CompressorPanel)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("3. Output settings", color = Color.White, fontWeight = FontWeight.Bold)
                Text(
                    "Video bitrate: ${"%.1f".format(bitrate)} Mbps",
                    color = CompressorGold
                )
                Slider(
                    value = bitrate,
                    onValueChange = { bitrate = it },
                    valueRange = 0.5f..20f
                )
                Text(
                    "Resolution: ${preset.width} × ${preset.height}",
                    color = Color.White
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Keep original audio", color = Color.White)
                    androidx.compose.material3.Switch(
                        checked = keepAudio,
                        onCheckedChange = { keepAudio = it }
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF382A18))
        ) {
            Text(
                text = "ध्यान दें: यह स्क्रीन वीडियो और compression settings चुनती है। वास्तविक compressed file बनाने के लिए इसे Media3 Export Coordinator से जोड़ना बाकी है।",
                color = Color(0xFFFFDFA0),
                modifier = Modifier.padding(14.dp),
                style = MaterialTheme.typography.bodySmall
            )
        }

        Button(
            onClick = { /* Connect to Media3 ExportCoordinator before enabling export. */ },
            enabled = false,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            colors = ButtonDefaults.buttonColors(
                disabledContainerColor = Color(0xFF51466A),
                disabledContentColor = Color.LightGray
            )
        ) {
            Text("Compression Export — engine integration pending")
        }
    }
}
