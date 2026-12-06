package com.djgyansingh.videomasterai.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.djgyansingh.videomasterai.model.AspectRatio
import com.djgyansingh.videomasterai.ui.theme.*
import com.djgyansingh.videomasterai.viewmodel.EditorUiState
import com.djgyansingh.videomasterai.viewmodel.EditorViewModel

@Composable
fun AIVideoStudioScreen(state: EditorUiState, vm: EditorViewModel, onOpenEditor: () -> Unit) {
    var prompt by remember { mutableStateOf("DJ Gyan Singh live royal purple neon club night with golden bass waves") }
    var selectedStyle by remember { mutableStateOf("Royal Purple Club") }
    var scenes by remember { mutableStateOf<List<String>>(emptyList()) }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("AI Video Studio (Text-to-Video)", style = MaterialTheme.typography.headlineSmall)
        Text("Balance: ${if (state.activePlan == "free") "${state.credits} Credits" else "Unlimited"}", color = DjGyanGold)

        if (!state.isOnline) {
            Card(colors = CardDefaults.cardColors(containerColor = StudioElevated)) {
                Text(
                    "Offline Mode: AI cloud generation requires internet. Offline Timeline Editor, Export, and Meme Studio work without internet.",
                    color = DjGyanGold,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("Describe Your Video Scene") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Royal Purple Club", "Bollywood Cinema", "Cyberpunk Neon").forEach { st ->
                FilterChip(selected = selectedStyle == st, onClick = { selectedStyle = st }, label = { Text(st) })
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AspectRatio.entries.forEach { r ->
                FilterChip(selected = state.ratio == r, onClick = { vm.setRatio(r) }, label = { Text(r.label) })
            }
        }

        Button(
            onClick = {
                if (vm.consumeCreditForAi()) {
                    scenes = listOf(
                        "Scene 1: $selectedStyle Opening Beat — $prompt",
                        "Scene 2: Royal Purple Bass Wave Drop (128 BPM)",
                        "Scene 3: Golden Kinetic Typography & Crowd Glow",
                        "Scene 4: DJ Gyan Singh Finale Outro"
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
        ) {
            Text("Generate AI Video Scenes (1 Credit)")
        }

        scenes.forEach { s ->
            Card(colors = CardDefaults.cardColors(containerColor = StudioSurface), modifier = Modifier.fillMaxWidth()) {
                Text(s, modifier = Modifier.padding(12.dp))
            }
        }

        if (scenes.isNotEmpty()) {
            Button(onClick = onOpenEditor, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = DjGyanGold, contentColor = StudioObsidian)) {
                Text("Open Timeline in VN Editor")
            }
        }
    }
}
