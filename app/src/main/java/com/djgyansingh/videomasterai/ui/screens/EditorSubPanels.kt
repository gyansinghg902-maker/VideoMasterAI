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
fun ColorAdjustPanel(
    adjustState: ColorAdjustState,
    onChange: (ColorAdjustState) -> Unit,
    onReset: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF16161F), RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Adjust Color", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            TextButton(onClick = onReset) {
                Text("Reset", color = Color(0xFF8B5CF6), fontSize = 12.sp)
            }
        }

        Text("Brightness (${adjustState.brightness.toInt()})", color = Color.LightGray, fontSize = 12.sp)
        Slider(
            value = adjustState.brightness,
            onValueChange = { onChange(adjustState.copy(brightness = it)) },
            valueRange = -80f..80f
        )

        Text("Contrast (${String.format("%.1f", adjustState.contrast)}x)", color = Color.LightGray, fontSize = 12.sp)
        Slider(
            value = adjustState.contrast,
            onValueChange = { onChange(adjustState.copy(contrast = it)) },
            valueRange = 0.5f..1.8f
        )

        Text("Saturation (${String.format("%.1f", adjustState.saturation)}x)", color = Color.LightGray, fontSize = 12.sp)
        Slider(
            value = adjustState.saturation,
            onValueChange = { onChange(adjustState.copy(saturation = it)) },
            valueRange = 0f..2.0f
        )
    }
}

@Composable
fun TextOverlayPanel(
    currentText: String,
    onTextChange: (String) -> Unit,
    onPickAudioClick: () -> Unit,
    selectedAudioName: String?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF16161F), RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Text & Music Layer", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)

        OutlinedTextField(
            value = currentText,
            onValueChange = onTextChange,
            placeholder = { Text("Type text to place on video...", color = Color.Gray) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Color(0xFF8B5CF6),
                unfocusedBorderColor = Color.DarkGray
            )
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = selectedAudioName?.let { "Audio: $it" } ?: "No music attached",
                color = Color.LightGray,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = onPickAudioClick,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6))
            ) {
                Text("Add Music", fontSize = 12.sp)
            }
        }
    }
}
