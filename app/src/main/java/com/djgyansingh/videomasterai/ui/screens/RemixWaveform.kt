
package com.djgyansingh.videomasterai.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import kotlin.math.max

@Composable
fun RemixWaveform(
    samples: List<Float>,
    modifier: Modifier = Modifier,
    progress: Float = 0f,
    waveformColor: Color = Color(0xFF8B5CF6),
    playedColor: Color = Color(0xFFFFD700)
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(76.dp)
    ) {
        if (samples.isEmpty()) return@Canvas

        val centerY = size.height / 2f
        val count = samples.size
        val step = size.width / count.coerceAtLeast(1)
        val barWidth = max(1f, step * 0.65f)
        val safeProgress = progress.coerceIn(0f, 1f)
        val playedUntil = (count * safeProgress).toInt()

        samples.forEachIndexed { index, value ->
            val amplitude = value.coerceIn(0f, 1f)
            val barHeight = max(2f, amplitude * size.height * 0.9f)
            val x = index * step + step / 2f

            drawLine(
                color = if (index <= playedUntil) playedColor else waveformColor,
                start = Offset(x, centerY - barHeight / 2f),
                end = Offset(x, centerY + barHeight / 2f),
                strokeWidth = barWidth
            )
        }
    }
}
