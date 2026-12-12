package com.djgyansingh.videomasterai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AudioMixerPanel(
    selectedAudioName: String?,
    videoVolume: Float,
    musicVolume: Float,
    onPickMusicClick: () -> Unit,
    onRemoveMusicClick: () -> Unit,
    onVideoVolumeChange: (Float) -> Unit,
    onMusicVolumeChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF16161F), RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Audio & Music Mixer", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (selectedAudioName != null) {
                    TextButton(onClick = onRemoveMusicClick) {
                        Text("Remove", color = Color(0xFFF87171), fontSize = 12.sp)
                    }
                }
                Button(
                    onClick = onPickMusicClick,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(if (selectedAudioName == null) "+ Add Music" else "Change", fontSize = 12.sp)
                }
            }
        }

        Text(
            text = selectedAudioName?.let { "Selected BGM: $it" } ?: "No background music selected",
            color = Color.LightGray,
            fontSize = 12.sp
        )

        Text("Original Video Volume (${(videoVolume * 100).toInt()}%)", color = Color.LightGray, fontSize = 12.sp)
        Slider(
            value = videoVolume,
            onValueChange = onVideoVolumeChange,
            valueRange = 0f..1.5f
        )

        Text("Background Music Volume (${(musicVolume * 100).toInt()}%)", color = Color.LightGray, fontSize = 12.sp)
        Slider(
            value = musicVolume,
            onValueChange = onMusicVolumeChange,
            valueRange = 0f..1.5f
        )
    }
}
