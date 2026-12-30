package com.djgyansingh.videomasterai.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val SubtitleBackground = Color(0xFF100B1D)
private val SubtitlePanel = Color(0xFF211832)
private val SubtitlePurple = Color(0xFF8B5CF6)
private val SubtitleGold = Color(0xFFD6B66A)
private val SubtitleWhite = Color(0xFFF7F2FF)
private val SubtitleMuted = Color(0xFFB8AEC9)

private data class SubtitleCue(
    val id: Int,
    val text: String,
    val startSeconds: Float,
    val endSeconds: Float
)

@Composable
fun TextSubtitleEditorScreen(
    onBack: () -> Unit
) {
    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var subtitleText by remember { mutableStateOf("") }
    var fontSize by remember { mutableFloatStateOf(28f) }
    var startTime by remember { mutableFloatStateOf(0f) }
    var endTime by remember { mutableFloatStateOf(4f) }
    var selectedStyle by remember { mutableStateOf("Bold") }
    var selectedPosition by remember { mutableStateOf("Bottom") }
    var status by remember { mutableStateOf("वीडियो चुनें और subtitle लिखना शुरू करें।") }
    val cues = remember { mutableStateListOf<SubtitleCue>() }
    var nextId by remember { mutableStateOf(1) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            videoUri = uri
            status = "वीडियो चुना गया। अब subtitle जोड़ें।"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SubtitleBackground)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onBack,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SubtitleGold)
            ) {
                Text("← वापस")
            }
            Column(Modifier.padding(start = 12.dp)) {
                Text(
                    "Text & Subtitle Editor",
                    color = SubtitleWhite,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text("Text overlays and subtitle timing", color = SubtitleMuted, fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(14.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SubtitlePanel)
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("Video", color = SubtitleGold, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { videoPicker.launch(arrayOf("video/*")) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = SubtitlePurple)
                ) {
                    Text(if (videoUri == null) "वीडियो चुनें" else "दूसरा वीडियो चुनें")
                }
                Text(
                    if (videoUri == null) "अभी कोई वीडियो चयनित नहीं है" else "वीडियो चयनित है",
                    color = SubtitleMuted,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SubtitlePanel)
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("Subtitle / Text", color = SubtitleGold, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                BasicTextField(
                    value = subtitleText,
                    onValueChange = { subtitleText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF171121), RoundedCornerShape(10.dp))
                        .border(1.dp, Color(0xFF51445F), RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = SubtitleWhite),
                    decorationBox = { innerTextField ->
                        Box {
                            if (subtitleText.isEmpty()) {
                                Text("यहाँ अपना टेक्स्ट या subtitle लिखें…", color = SubtitleMuted)
                            }
                            innerTextField()
                        }
                    }
                )
                Spacer(Modifier.height(10.dp))
                Text("Font size: ${fontSize.toInt()} sp", color = SubtitleWhite)
                Slider(
                    value = fontSize,
                    onValueChange = { fontSize = it },
                    valueRange = 14f..64f,
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = SubtitleGold,
                        activeTrackColor = SubtitlePurple
                    )
                )
                Text("Style", color = SubtitleWhite, fontWeight = FontWeight.SemiBold)
                ChoiceRow(
                    options = listOf("Regular", "Bold", "Italic"),
                    selected = selectedStyle,
                    onSelect = { selectedStyle = it }
                )
                Spacer(Modifier.height(8.dp))
                Text("Position", color = SubtitleWhite, fontWeight = FontWeight.SemiBold)
                ChoiceRow(
                    options = listOf("Top", "Center", "Bottom"),
                    selected = selectedPosition,
                    onSelect = { selectedPosition = it }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SubtitlePanel)
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("Subtitle timing", color = SubtitleGold, fontWeight = FontWeight.Bold)
                Text("Start: ${"%.1f".format(startTime)} sec", color = SubtitleWhite, fontSize = 13.sp)
                Slider(
                    value = startTime,
                    onValueChange = {
                        startTime = it
                        if (endTime < it + 0.2f) endTime = it + 0.2f
                    },
                    valueRange = 0f..59.8f,
                    colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = SubtitleGold, activeTrackColor = SubtitlePurple)
                )
                Text("End: ${"%.1f".format(endTime)} sec", color = SubtitleWhite, fontSize = 13.sp)
                Slider(
                    value = endTime,
                    onValueChange = { endTime = it.coerceAtLeast(startTime + 0.2f) },
                    valueRange = 0.2f..60f,
                    colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = SubtitleGold, activeTrackColor = SubtitlePurple)
                )
                Button(
                    onClick = {
                        if (subtitleText.isBlank()) {
                            status = "पहले subtitle text लिखें।"
                        } else {
                            cues.add(
                                SubtitleCue(
                                    id = nextId++,
                                    text = subtitleText.trim(),
                                    startSeconds = startTime,
                                    endSeconds = endTime
                                )
                            )
                            status = "Subtitle cue सूची में जोड़ा गया।"
                            subtitleText = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = SubtitlePurple)
                ) {
                    Text("＋ Add Subtitle")
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("Subtitle list (${cues.size})", color = SubtitleWhite, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(cues, key = { it.id }) { cue ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SubtitlePanel, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(cue.text, color = SubtitleWhite, fontWeight = FontWeight.Medium)
                        Text(
                            "${"%.1f".format(cue.startSeconds)}s – ${"%.1f".format(cue.endSeconds)}s",
                            color = SubtitleMuted,
                            fontSize = 11.sp
                        )
                    }
                    Text(
                        "हटाएँ",
                        color = Color(0xFFFF8A8A),
                        modifier = Modifier.clickable { cues.remove(cue) }.padding(6.dp)
                    )
                }
            }
        }

        Text(status, color = SubtitleMuted, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                status = if (videoUri == null) {
                    "पहले वीडियो चुनें।"
                } else if (cues.isEmpty()) {
                    "Export से पहले कम-से-कम एक subtitle जोड़ें।"
                } else {
                    "Subtitle cues तैयार हैं। वीडियो पर render और export integration अभी बाकी है।"
                }
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = SubtitleGold)
        ) {
            Text("Prepare Subtitle Export")
        }
    }
}

@Composable
private fun ChoiceRow(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        options.forEach { option ->
            val active = option == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(
                        if (active) Color(0xFF382653) else Color(0xFF171121),
                        RoundedCornerShape(9.dp)
                    )
                    .border(
                        1.dp,
                        if (active) SubtitleGold else Color(0xFF51445F),
                        RoundedCornerShape(9.dp)
                    )
                    .clickable { onSelect(option) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    option,
                    color = if (active) SubtitleGold else SubtitleMuted,
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}
