package com.djgyansingh.videomasterai.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.djgyansingh.videomasterai.engine.ClipMotionMeta
import com.djgyansingh.videomasterai.engine.SpeedCurvePreset
import com.djgyansingh.videomasterai.engine.TransitionType

@Composable
fun SpeedCurvePanel(
    motionMeta: ClipMotionMeta,
    onSelectCurve: (SpeedCurvePreset) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF16161F), RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Speed Curve", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)

        // VN जैसा स्पीड कर्व ग्राफ़
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(90.dp)
                .background(Color(0xFF0E0E14), RoundedCornerShape(8.dp))
                .padding(10.dp)
        ) {
            val pts = motionMeta.speedCurve.points
            if (pts.size >= 2) {
                val path = Path()
                val stepX = size.width / (pts.size - 1)
                val maxSpeed = 3.0f
                pts.forEachIndexed { index, speedVal ->
                    val x = index * stepX
                    val normalizedY = (speedVal / maxSpeed).coerceIn(0.05f, 1.0f)
                    val y = size.height * (1f - normalizedY)
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = Color(0xFF8B5CF6),
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )
                // मिड-स्पीड रेफरेंस लाइन
                val midY = size.height * (1f - (1.0f / maxSpeed))
                drawLine(
                    color = Color.Gray.copy(alpha = 0.35f),
                    start = Offset(0f, midY),
                    end = Offset(size.width, midY),
                    strokeWidth = 2f
                )
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SpeedCurvePreset.entries) { preset ->
                val active = motionMeta.speedCurve == preset
                FilterChip(
                    selected = active,
                    onClick = { onSelectCurve(preset) },
                    label = { Text(preset.label, fontSize = 12.sp) }
                )
            }
        }
    }
}

@Composable
fun TransitionAndKeyframePanel(
    motionMeta: ClipMotionMeta,
    currentFraction: Float,
    onSelectTransition: (TransitionType) -> Unit,
    onAddKeyframe: (Float, Float) -> Unit
) {
    var scaleValue by remember { mutableStateOf(1.0f) }
    var rotationValue by remember { mutableStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF16161F), RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Transition Out", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TransitionType.entries.forEach { tr ->
                val selected = motionMeta.transitionOut == tr
                Box(
                    modifier = Modifier
                        .background(
                            if (selected) Color(0xFF8B5CF6) else Color(0xFF232330),
                            RoundedCornerShape(8.dp)
                        )
                        .clickable { onSelectTransition(tr) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(tr.label, color = Color.White, fontSize = 12.sp)
                }
            }
        }

        HorizontalDivider(color = Color.DarkGray)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Keyframe (${motionMeta.keyframes.size} pts)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Button(
                onClick = { onAddKeyframe(scaleValue, rotationValue) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text("+ Add at ${(currentFraction * 100).toInt()}%", fontSize = 12.sp)
            }
        }

        Text("Scale (${String.format("%.1f", scaleValue)}x)", color = Color.LightGray, fontSize = 12.sp)
        Slider(value = scaleValue, onValueChange = { scaleValue = it }, valueRange = 0.5f..2.0f)

        Text("Rotation (${rotationValue.toInt()}°)", color = Color.LightGray, fontSize = 12.sp)
        Slider(value = rotationValue, onValueChange = { rotationValue = it }, valueRange = -180f..180f)
    }
}
