
package com.djgyansingh.videomasterai.ui.screens.remix

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max

@Composable
fun RemixWaveform(
    samples: FloatArray,
    progress: Float,
    modifier: Modifier = Modifier,
    playedColor: Color = Color(0xFFD6B66A),
    remainingColor: Color = Color(0xFF8B5CF6),
    barCount: Int = 100
) {
    val safeProgress = progress.coerceIn(0f, 1f)
    val safeBarCount = barCount.coerceIn(10, 300)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(72.dp)
    ) {
        if (samples.isEmpty()) {
            val centerY = size.height / 2f
            drawLine(
                color = remainingColor.copy(alpha = 0.35f),
                start = Offset(0f, centerY),
                end = Offset(size.width, centerY),
                strokeWidth = 2.dp.toPx()
            )
            return@Canvas
        }

        val spacing = size.width / safeBarCount
        val barWidth = max(1.dp.toPx(), spacing * 0.55f)
        val centerY = size.height / 2f
        val maxHeight = size.height * 0.42f
        val samplesPerBar = max(1, samples.size / safeBarCount)

        for (index in 0 until safeBarCount) {
            val start = index * samplesPerBar
            val end = minOf(start + samplesPerBar, samples.size)

            var peak = 0f
            for (sampleIndex in start until end) {
                peak = max(peak, abs(samples[sampleIndex]))
            }

            val normalized = peak.coerceIn(0f, 1f)
            val barHeight = max(3.dp.toPx(), normalized * maxHeight)
            val x = index * spacing + spacing / 2f

            val color = if (
                (index + 0.5f) / safeBarCount <= safeProgress
            ) playedColor else remainingColor

            drawLine(
                color = color,
                start = Offset(x, centerY - barHeight),
                end = Offset(x, centerY + barHeight),
                strokeWidth = barWidth,
                cap = StrokeCap.Round
            )
        }
    }
}
