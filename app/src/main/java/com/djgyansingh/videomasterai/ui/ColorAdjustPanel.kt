package com.djgyansingh.videomasterai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.djgyansingh.videomasterai.engine.ColorAdjustState
import com.djgyansingh.videomasterai.ui.theme.AmethystBright
import com.djgyansingh.videomasterai.ui.theme.DjGyanGold
import com.djgyansingh.videomasterai.ui.theme.RoyalPurple
import com.djgyansingh.videomasterai.ui.theme.StudioElevated
import com.djgyansingh.videomasterai.ui.theme.StudioSurface
import com.djgyansingh.videomasterai.ui.theme.TextPrimary
import com.djgyansingh.videomasterai.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun ColorAdjustPanel(
    adjustState: ColorAdjustState,
    onChange: (ColorAdjustState) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(StudioSurface)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Color Adjust",
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
            TextButton(onClick = onReset) {
                Text(
                    text = "Reset",
                    color = DjGyanGold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        AdjustSliderRow(
            label = "Brightness",
            value = adjustState.brightness,
            valueRange = -0.5f..0.5f,
            displayText = "${(adjustState.brightness * 100f).roundToInt()}%",
            onValueChange = { onChange(adjustState.copy(brightness = it)) }
        )

        AdjustSliderRow(
            label = "Contrast",
            value = adjustState.contrast,
            valueRange = 0.5f..1.8f,
            displayText = String.format("%.2f", adjustState.contrast),
            onValueChange = { onChange(adjustState.copy(contrast = it)) }
        )

        AdjustSliderRow(
            label = "Saturation",
            value = adjustState.saturation,
            valueRange = 0f..2.2f,
            displayText = String.format("%.2f", adjustState.saturation),
            onValueChange = { onChange(adjustState.copy(saturation = it)) }
        )
    }
}

@Composable
private fun AdjustSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    displayText: String,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            color = TextSecondary,
            fontSize = 12.sp,
            modifier = Modifier.padding(end = 2.dp)
        )
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = AmethystBright,
                activeTrackColor = RoyalPurple,
                inactiveTrackColor = StudioElevated
            )
        )
        Text(
            text = displayText,
            color = TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
