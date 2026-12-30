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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ConverterBackground = Color(0xFF100B1D)
private val ConverterPanel = Color(0xFF211832)
private val ConverterPurple = Color(0xFF8B5CF6)
private val ConverterGold = Color(0xFFD6B66A)

@Composable
fun VideoConverterScreen(onBack: () -> Unit) {
    var selectedVideo by remember { mutableStateOf<Uri?>(null) }
    var selectedFormat by remember { mutableStateOf("MP4") }
    var selectedResolution by remember { mutableStateOf("Original") }
    var keepAudio by remember { mutableStateOf(true) }
    var quality by remember { mutableStateOf(0.85f) }
    var formatMenuExpanded by remember { mutableStateOf(false) }
    var resolutionMenuExpanded by remember { mutableStateOf(false) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri -> selectedVideo = uri }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = ConverterBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onBack,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ConverterGold)
                ) { Text("← वापस") }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "VIDEO CONVERTER",
                    color = ConverterGold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }

            Text(
                text = "वीडियो को दूसरे फॉर्मेट में बदलें",
                color = Color.White,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "अपनी वीडियो चुनें और आउटपुट फॉर्मेट व क्वालिटी सेट करें।",
                color = Color(0xFFBDB5CA),
                fontSize = 14.sp
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = ConverterPanel)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("1. वीडियो चुनें", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = selectedVideo?.lastPathSegment ?: "अभी कोई वीडियो नहीं चुनी गई",
                        color = if (selectedVideo == null) Color(0xFFBDB5CA) else ConverterGold,
                        fontSize = 13.sp
                    )
                    Button(
                        onClick = { videoPicker.launch("video/*") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = ConverterPurple)
                    ) {
                        Text(if (selectedVideo == null) "फोन से वीडियो चुनें" else "दूसरी वीडियो चुनें")
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = ConverterPanel)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("2. आउटपुट फॉर्मेट", color = Color.White, fontWeight = FontWeight.SemiBold)
                    OutlinedButton(
                        onClick = { formatMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Text("फॉर्मेट: $selectedFormat")
                    }
                    DropdownMenu(
                        expanded = formatMenuExpanded,
                        onDismissRequest = { formatMenuExpanded = false }
                    ) {
                        listOf("MP4", "WebM", "MOV", "MKV").forEach { format ->
                            DropdownMenuItem(
                                text = { Text(format) },
                                onClick = {
                                    selectedFormat = format
                                    formatMenuExpanded = false
                                }
                            )
                        }
                    }
                    Text(
                        "नोट: चुना गया फॉर्मेट तभी बनेगा जब संबंधित encoder/export support जोड़ा जाएगा।",
                        color = Color(0xFFBDB5CA),
                        fontSize = 12.sp
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = ConverterPanel)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("3. रिज़ॉल्यूशन", color = Color.White, fontWeight = FontWeight.SemiBold)
                    OutlinedButton(
                        onClick = { resolutionMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Text("रिज़ॉल्यूशन: $selectedResolution")
                    }
                    DropdownMenu(
                        expanded = resolutionMenuExpanded,
                        onDismissRequest = { resolutionMenuExpanded = false }
                    ) {
                        listOf("Original", "480p", "720p", "1080p", "1440p", "4K").forEach { resolution ->
                            DropdownMenuItem(
                                text = { Text(resolution) },
                                onClick = {
                                    selectedResolution = resolution
                                    resolutionMenuExpanded = false
                                }
                            )
                        }
                    }

                    Text(
                        text = "क्वालिटी: ${(quality * 100).toInt()}%",
                        color = Color.White
                    )
                    Slider(
                        value = quality,
                        onValueChange = { quality = it },
                        valueRange = 0.25f..1f
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("ऑडियो रखें", color = Color.White)
                        Switch(checked = keepAudio, onCheckedChange = { keepAudio = it })
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF30213B))
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("चुनी गई सेटिंग्स", color = ConverterGold, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("फॉर्मेट: $selectedFormat", color = Color.White)
                    Text("रिज़ॉल्यूशन: $selectedResolution", color = Color.White)
                    Text("क्वालिटी: ${(quality * 100).toInt()}%", color = Color.White)
                    Text("ऑडियो: ${if (keepAudio) "शामिल" else "हटाएँ"}", color = Color.White)
                }
            }

            Button(
                onClick = { },
                enabled = false,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ConverterPurple,
                    disabledContainerColor = Color(0xFF51465F)
                )
            ) {
                Text("Convert Video — Export Engine जोड़ना बाकी")
            }
            Text(
                text = "स्थिति: स्क्रीन और सेटिंग्स तैयार हैं। वास्तविक फॉर्मेट कन्वर्ज़न अभी Media3/FFmpeg export pipeline से कनेक्ट नहीं है, इसलिए Convert बटन जानबूझकर बंद है।",
                color = Color(0xFFFFD98A),
                fontSize = 12.sp
            )
        }
    }
}
