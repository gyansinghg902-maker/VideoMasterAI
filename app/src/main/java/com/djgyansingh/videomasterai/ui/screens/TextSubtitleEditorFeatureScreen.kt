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
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext

private val TextStudioBg = Color(0xFF100B1D)
private val TextStudioCard = Color(0xFF211832)
private val TextStudioPurple = Color(0xFF8B5CF6)
private val TextStudioGold = Color(0xFFD6B66A)
private val TextStudioWhite = Color(0xFFF7F2FF)
private val TextStudioMuted = Color(0xFFB8AEC9)

private data class TextStudioCue(
    val id: Int,
    val value: String,
    val startMs: Long,
    val endMs: Long
)

@Composable
fun TextSubtitleEditorFeatureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var text by remember { mutableStateOf("") }
    var startSeconds by remember { mutableFloatStateOf(0f) }
    var endSeconds by remember { mutableFloatStateOf(4f) }
    var fontSize by remember { mutableFloatStateOf(28f) }
    var bold by remember { mutableStateOf(true) }
    var position by remember { mutableStateOf("Bottom") }
    var nextId by remember { mutableIntStateOf(1) }
    var status by remember { mutableStateOf("वीडियो चुनें, subtitle लिखें और SRT फाइल export करें।") }
    val cues = remember { mutableStateListOf<TextStudioCue>() }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            videoUri = uri
            status = "वीडियो चुना गया।"
        }
    }
    val srtSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-subrip")) { uri ->
        if (uri != null) {
            val content = cues.sortedBy { it.startMs }.mapIndexed { index, cue ->
                "${index + 1}\n${formatSrtTime(cue.startMs)} --> ${formatSrtTime(cue.endMs)}\n${cue.value.replace("\n", "\\N")}\n"
            }.joinToString("\n")
            val result = runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(content) }
                    ?: error("फाइल नहीं लिखी जा सकी")
            }
            status = if (result.isSuccess) "SRT subtitle फाइल सेव हो गई। वीडियो में burn-in करने के लिए export engine integration आवश्यक है।" else "SRT सेव नहीं हुई: ${result.exceptionOrNull()?.localizedMessage ?: "अज्ञात त्रुटि"}"
        }
    }

    Column(Modifier.fillMaxSize().background(TextStudioBg).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = onBack, colors = ButtonDefaults.outlinedButtonColors(contentColor = TextStudioGold)) { Text("← वापस") }
            Column(Modifier.padding(start = 12.dp)) {
                Text("Text & Subtitle Editor", color = TextStudioWhite, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("Subtitle cues और SRT export", color = TextStudioMuted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        Card(colors = CardDefaults.cardColors(containerColor = TextStudioCard), shape = RoundedCornerShape(14.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text("Source video", color = TextStudioGold, fontWeight = FontWeight.Bold)
                Button(onClick = { videoPicker.launch(arrayOf("video/*")) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = TextStudioPurple)) {
                    Text(if (videoUri == null) "वीडियो चुनें" else "दूसरा वीडियो चुनें")
                }
                Text(if (videoUri == null) "कोई वीडियो चयनित नहीं" else "वीडियो URI चयनित है", color = TextStudioMuted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Card(colors = CardDefaults.cardColors(containerColor = TextStudioCard), shape = RoundedCornerShape(14.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text("Text content", color = TextStudioGold, fontWeight = FontWeight.Bold)
                BasicTextField(value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).background(Color(0xFF171121), RoundedCornerShape(8.dp)).border(1.dp, Color(0xFF51445F), RoundedCornerShape(8.dp)).padding(11.dp), textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextStudioWhite), decorationBox = { inner -> Box { if (text.isEmpty()) Text("यहाँ subtitle लिखें…", color = TextStudioMuted); inner() } })
                Spacer(Modifier.height(8.dp))
                Text("Font size: ${fontSize.toInt()} sp", color = TextStudioWhite)
                Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 14f..64f, colors = SliderDefaults.colors(thumbColor = TextStudioGold, activeTrackColor = TextStudioPurple))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip("Regular", !bold) { bold = false }
                    ChoiceChip("Bold", bold) { bold = true }
                }
                Text("Position", color = TextStudioWhite, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Top", "Center", "Bottom").forEach { item -> ChoiceChip(item, position == item) { position = item } }
                }
                Text("Preview: ${position} · ${fontSize.toInt()}sp", color = TextStudioMuted, fontSize = 12.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
            }
        }
        Spacer(Modifier.height(10.dp))
        Card(colors = CardDefaults.cardColors(containerColor = TextStudioCard), shape = RoundedCornerShape(14.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text("Timing: ${"%.1f".format(startSeconds)}s – ${"%.1f".format(endSeconds)}s", color = TextStudioWhite, fontWeight = FontWeight.Bold)
                Text("Start", color = TextStudioMuted, fontSize = 12.sp)
                Slider(value = startSeconds, onValueChange = { startSeconds = it; if (endSeconds < it + 0.2f) endSeconds = it + 0.2f }, valueRange = 0f..599f, colors = SliderDefaults.colors(thumbColor = TextStudioGold, activeTrackColor = TextStudioPurple))
                Text("End", color = TextStudioMuted, fontSize = 12.sp)
                Slider(value = endSeconds, onValueChange = { endSeconds = it.coerceAtLeast(startSeconds + 0.2f) }, valueRange = 0.2f..600f, colors = SliderDefaults.colors(thumbColor = TextStudioGold, activeTrackColor = TextStudioPurple))
                Button(onClick = {
                    if (text.isBlank()) status = "पहले subtitle text लिखें।"
                    else {
                        cues.add(TextStudioCue(nextId++, text.trim(), (startSeconds * 1000).toLong(), (endSeconds * 1000).toLong()))
                        text = ""
                        status = "Subtitle cue जोड़ा गया।"
                    }
                }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = TextStudioPurple)) { Text("＋ Add subtitle cue") }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Subtitle list (${cues.size})", color = TextStudioGold, fontWeight = FontWeight.Bold)
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(cues, key = { it.id }) { cue ->
                Row(Modifier.fillMaxWidth().background(TextStudioCard, RoundedCornerShape(9.dp)).padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(cue.value, color = TextStudioWhite, fontWeight = FontWeight.Medium)
                        Text("${formatSrtTime(cue.startMs)} – ${formatSrtTime(cue.endMs)}", color = TextStudioMuted, fontSize = 11.sp)
                    }
                    Text("हटाएँ", color = Color(0xFFFF8A8A), modifier = Modifier.clickable { cues.remove(cue) }.padding(7.dp))
                }
            }
        }
        Text(status, color = TextStudioMuted, fontSize = 11.sp)
        Spacer(Modifier.height(6.dp))
        Button(onClick = {
            if (videoUri == null) status = "पहले वीडियो चुनें।"
            else if (cues.isEmpty()) status = "Export से पहले subtitle cue जोड़ें।"
            else srtSaver.launch("VideoMasterAI_Subtitles.srt")
        }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = TextStudioPurple)) { Text("Export SRT subtitles") }
    }
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(Modifier.weightlessChoiceModifier(selected).clickable(onClick = onClick).padding(horizontal = 11.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        Text(label, color = if (selected) TextStudioGold else TextStudioMuted, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

private fun Modifier.weightlessChoiceModifier(selected: Boolean): Modifier = this
    .background(if (selected) Color(0xFF382653) else Color(0xFF171121), RoundedCornerShape(8.dp))
    .border(1.dp, if (selected) TextStudioGold else Color(0xFF51445F), RoundedCornerShape(8.dp))

private fun formatSrtTime(milliseconds: Long): String {
    val safe = milliseconds.coerceAtLeast(0L)
    val hours = safe / 3_600_000
    val minutes = (safe / 60_000) % 60
    val seconds = (safe / 1_000) % 60
    val millis = safe % 1_000
    return "%02d:%02d:%02d,%03d".format(hours, minutes, seconds, millis)
}
