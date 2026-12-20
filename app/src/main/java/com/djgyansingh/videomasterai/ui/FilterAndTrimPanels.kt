
package com.djgyansingh.videomasterai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.djgyansingh.videomasterai.ui.components.ColorAdjustState

private enum class QuickFilterPreset(
    val label: String,
    val state: ColorAdjustState
) {
    NORMAL("Original", ColorAdjustState(0f, 1f, 1f)),
    WARM("Warm", ColorAdjustState(12f, 1.1f, 1.25f)),
    COOL("Cool", ColorAdjustState(-5f, 1.1f, 1.2f)),
    VINTAGE("Vintage", ColorAdjustState(8f, 0.9f, 0.75f)),
    CINEMATIC("Cinematic", ColorAdjustState(-8f, 1.25f, 0.85f)),
    VIVID("Vivid", ColorAdjustState(10f, 1.2f, 1.45f)),
    BLACK_AND_WHITE("Black & White", ColorAdjustState(0f, 1.15f, 0f))
}

@Composable
fun FilterPresetBar(
    currentAdjust: ColorAdjustState,
    onSelectPreset: (ColorAdjustState) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF16161F))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Quick Filter Presets",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(QuickFilterPreset.entries) { preset ->
                val isSelected = currentAdjust == preset.state

                Box(
                    modifier = Modifier
                        .background(
                            color = if (isSelected) {
                                Color(0xFF8B5CF6)
                            } else {
                                Color(0xFF232330)
                            },
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable {
                            onSelectPreset(preset.state)
                        }
                        .padding(
                            horizontal = 12.dp,
                            vertical = 6.dp
                        )
                ) {
                    Text(
                        text = preset.label,
                        color = Color.White,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ClipTrimPanel(
    startMs: Long,
    endMs: Long,
    maxDurationMs: Long,
    onTrimChange: (Long, Long) -> Unit
) {
    val safeMax = maxDurationMs
        .coerceAtLeast(1000L)
        .toFloat()

    val startFraction = (
        startMs.toFloat() / safeMax
    ).coerceIn(0f, 0.9f)

    val endFraction = (
        endMs.toFloat() / safeMax
    ).coerceIn(startFraction + 0.05f, 1f)

    var sVal by remember(startMs, maxDurationMs) {
        mutableFloatStateOf(startFraction)
    }

    var eVal by remember(endMs, maxDurationMs) {
        mutableFloatStateOf(endFraction)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Color(0xFF16161F),
                RoundedCornerShape(
                    topStart = 14.dp,
                    topEnd = 14.dp
                )
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Trim Selected Clip",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )

        Text(
            text = "Start: ${
                String.format("%.1f", (sVal * safeMax) / 1000f)
            }s",
            color = Color.LightGray,
            fontSize = 12.sp
        )

        Slider(
            value = sVal,
            onValueChange = { newStart ->
                val clamped = newStart.coerceIn(
                    0f,
                    (eVal - 0.05f).coerceAtLeast(0f)
                )

                sVal = clamped

                onTrimChange(
                    (clamped * safeMax).toLong(),
                    (eVal * safeMax).toLong()
                )
            }
        )

        Text(
            text = "End: ${
                String.format("%.1f", (eVal * safeMax) / 1000f)
            }s",
            color = Color.LightGray,
            fontSize = 12.sp
        )

        Slider(
            value = eVal,
            onValueChange = { newEnd ->
                val clamped = newEnd.coerceIn(
                    (sVal + 0.05f).coerceAtMost(1f),
                    1f
                )

                eVal = clamped

                onTrimChange(
                    (sVal * safeMax).toLong(),
                    (clamped * safeMax).toLong()
                )
            }
        )
    }
}
