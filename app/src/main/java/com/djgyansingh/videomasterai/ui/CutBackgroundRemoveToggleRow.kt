
package com.djgyansingh.videomasterai.ui

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.djgyansingh.videomasterai.engine.CutBackgroundMode
import com.djgyansingh.videomasterai.ui.theme.DjGyanGold
import com.djgyansingh.videomasterai.ui.theme.PurpleLight
import com.djgyansingh.videomasterai.ui.theme.RoyalPurple
import com.djgyansingh.videomasterai.ui.theme.StudioElevated
import com.djgyansingh.videomasterai.ui.theme.StudioSurface
import com.djgyansingh.videomasterai.ui.theme.TextPrimary
import com.djgyansingh.videomasterai.ui.theme.TextSecondary

private val PresetSolidColors = listOf(
    AndroidColor.rgb(18, 10, 32),
    AndroidColor.rgb(0, 0, 0),
    AndroidColor.rgb(255, 255, 255),
    AndroidColor.rgb(106, 27, 154),
    AndroidColor.rgb(212, 175, 55),
    AndroidColor.rgb(16, 185, 129)
)

@Composable
fun CutBackgroundRemoveToggleRow(
    enabledOnCut: Boolean,
    onToggleChange: (Boolean) -> Unit,
    selectedMode: CutBackgroundMode = CutBackgroundMode.TRANSPARENT,
    onModeChange: (CutBackgroundMode) -> Unit = {},
    selectedSolidColorArgb: Int = AndroidColor.rgb(18, 10, 32),
    onSolidColorChange: (Int) -> Unit = {},
    selectedBackgroundImageLabel: String? = null,
    onPickBackgroundImageClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(StudioSurface, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Cut + Remove BG",
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "कट लगाते ही कटे हिस्से का बैकग्राउंड हटाएँ",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }

            Switch(
                checked = enabledOnCut,
                onCheckedChange = onToggleChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = RoyalPurple,
                    uncheckedThumbColor = PurpleLight,
                    uncheckedTrackColor = StudioElevated
                )
            )
        }

        if (enabledOnCut) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CutBackgroundMode.entries.forEach { mode ->
                    val label = when (mode) {
                        CutBackgroundMode.TRANSPARENT -> "Transparent"
                        CutBackgroundMode.SOLID_COLOR -> "Solid Color"
                        CutBackgroundMode.REPLACE_IMAGE -> "BG Image"
                    }

                    FilterChip(
                        selected = selectedMode == mode,
                        onClick = { onModeChange(mode) },
                        label = {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = StudioElevated,
                            labelColor = TextSecondary,
                            selectedContainerColor = RoyalPurple,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            when (selectedMode) {
                CutBackgroundMode.TRANSPARENT -> Unit

                CutBackgroundMode.SOLID_COLOR -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PresetSolidColors.forEach { colorInt ->
                            val isSelected =
                                selectedSolidColorArgb == colorInt

                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(colorInt))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) {
                                            DjGyanGold
                                        } else {
                                            TextSecondary.copy(alpha = 0.4f)
                                        },
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        onSolidColorChange(colorInt)
                                    }
                            )
                        }
                    }
                }

                CutBackgroundMode.REPLACE_IMAGE -> {
                    Spacer(modifier = Modifier.height(2.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedBackgroundImageLabel
                                ?: "कोई बैकग्राउंड इमेज नहीं चुनी गई",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        OutlinedButton(
                            onClick = onPickBackgroundImageClick,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = null,
                                tint = PurpleLight,
                                modifier = Modifier.size(16.dp)
                            )

                            Spacer(modifier = Modifier.width(6.dp))

                            Text(
                                text = "Pick Image",
                                color = TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
