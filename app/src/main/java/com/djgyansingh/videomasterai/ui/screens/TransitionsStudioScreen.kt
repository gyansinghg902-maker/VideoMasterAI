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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val TransitionBg = Color(0xFF100B1D)
private val TransitionPanel = Color(0xFF211832)
private val TransitionPurple = Color(0xFF8B5CF6)
private val TransitionGold = Color(0xFFD6B66A)
private val TransitionText = Color(0xFFF7F2FF)
private val TransitionMuted = Color(0xFFB8AEC9)

private data class TransitionPreset(
    val name: String,
    val description: String
)

@Composable
fun TransitionsStudioScreen(
    onBack: () -> Unit
) {
    val presets = remember {
        listOf(
            TransitionPreset("Fade", "धीरे-धीरे एक क्लिप से दूसरी क्लिप"),
            TransitionPreset("Dissolve", "दोनों क्लिप का smooth blend"),
            TransitionPreset("Slide Left", "अगली क्लिप बाईं ओर से आए"),
            TransitionPreset("Slide Right", "अगली क्लिप दाईं ओर से आए"),
            TransitionPreset("Zoom In", "अगली क्लिप zoom के साथ खुले"),
            TransitionPreset("Zoom Out", "zoom-out transition"),
            TransitionPreset("Wipe", "एक दिशा में साफ़ wipe"),
            TransitionPreset("Flash", "छोटा bright flash transition"),
            TransitionPreset("Blur", "motion blur जैसा बदलाव"),
            TransitionPreset("Spin", "घूमते हुए clip का बदलाव")
        )
    }

    var selectedPreset by remember { mutableStateOf("Fade") }
    var duration by remember { mutableFloatStateOf(0.6f) }
    var firstClip by remember { mutableStateOf<Uri?>(null) }
    var secondClip by remember { mutableStateOf<Uri?>(null) }
    var message by remember { mutableStateOf("दो वीडियो चुनें और transition सेट करें।") }

    val firstPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            firstClip = uri
            message = "पहली क्लिप चुनी गई। अब दूसरी क्लिप चुनें।"
        }
    }
    val secondPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            secondClip = uri
            message = "दोनों क्लिप चुनी गईं। Transition सेटिंग तैयार है।"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TransitionBg)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onBack,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TransitionGold)
            ) {
                Text("← वापस")
            }
            Column(modifier = Modifier.padding(start = 12.dp)) {
                Text(
                    text = "Transitions Studio",
                    color = TransitionText,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "VN-style clip transition controls",
                    color = TransitionMuted,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = TransitionPanel),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("वीडियो क्लिप", color = TransitionGold, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                ClipPickerRow(
                    title = "पहली क्लिप",
                    selected = firstClip != null,
                    onClick = { firstPicker.launch(arrayOf("video/*")) }
                )
                Spacer(Modifier.height(8.dp))
                ClipPickerRow(
                    title = "दूसरी क्लिप",
                    selected = secondClip != null,
                    onClick = { secondPicker.launch(arrayOf("video/*")) }
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Text("Transition चुनें", color = TransitionText, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Spacer(Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(presets) { preset ->
                val isSelected = selectedPreset == preset.name
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedPreset = preset.name },
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) Color(0xFF382653) else TransitionPanel
                    ),
                    shape = RoundedCornerShape(14.dp),
                    border = if (isSelected) androidx.compose.foundation.BorderStroke(1.dp, TransitionGold) else null
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(
                                    if (isSelected) TransitionGold.copy(alpha = 0.18f) else Color(0xFF352A45),
                                    RoundedCornerShape(10.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("✦", color = TransitionGold, fontSize = 17.sp)
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 11.dp)
                        ) {
                            Text(preset.name, color = TransitionText, fontWeight = FontWeight.SemiBold)
                            Text(preset.description, color = TransitionMuted, fontSize = 12.sp)
                        }
                        if (isSelected) Text("✓", color = TransitionGold, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = TransitionPanel),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Duration", color = TransitionText, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text("${"%.1f".format(duration)} sec", color = TransitionGold, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = duration,
                    onValueChange = { duration = it },
                    valueRange = 0.2f..2.0f,
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = TransitionGold,
                        activeTrackColor = TransitionPurple,
                        inactiveTrackColor = Color(0xFF51445F)
                    )
                )
                Text(message, color = TransitionMuted, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        message = if (firstClip != null && secondClip != null) {
                            "$selectedPreset (${String.format("%.1f", duration)} sec) सेट है। इसे timeline/export engine से जोड़ना बाकी है।"
                        } else {
                            "पहले दोनों वीडियो क्लिप चुनें।"
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = TransitionPurple),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Apply Transition Settings", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ClipPickerRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFF51445F), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = TransitionText, fontWeight = FontWeight.SemiBold)
            Text(
                if (selected) "वीडियो चुना गया" else "वीडियो चुनने के लिए टैप करें",
                color = TransitionMuted,
                fontSize = 12.sp
            )
        }
        Text(if (selected) "बदलें" else "चुनें", color = TransitionGold, fontWeight = FontWeight.Bold)
    }
}
