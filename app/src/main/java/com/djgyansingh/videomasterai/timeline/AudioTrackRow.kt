
package com.djgyansingh.videomasterai.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.djgyansingh.videomasterai.model.AudioTrackItem
import com.djgyansingh.videomasterai.viewmodel.EditorViewModel

private val AudioPurple = Color(0xFF8B5CF6)
private val AudioBackground = Color(0xFF211832)

@Composable
fun AudioTrackRow(
    track: AudioTrackItem,
    vm: EditorViewModel,
    modifier: Modifier = Modifier
) {
    val duration = track.durationMs.coerceAtLeast(600L)
    val maxTrimStart = (duration - 100L).coerceAtLeast(0L)
    val maxFade = (track.trimmedDurationMs / 1000f)
        .coerceAtLeast(0f)
        .coerceAtMost(30f)

    var volume by remember(track.id) {
        mutableFloatStateOf(track.volume.coerceIn(0f, 2f))
    }
    var position by remember(track.id) {
        mutableFloatStateOf(track.positionMs.toFloat())
    }
    var trimStart by remember(track.id) {
        mutableFloatStateOf(track.trimStartMs.toFloat())
    }
    var trimEnd by remember(track.id) {
        mutableFloatStateOf(track.trimEndMs.toFloat())
    }
    var fadeIn by remember(track.id) {
        mutableFloatStateOf(track.fadeInSec.coerceIn(0f, 30f))
    }
    var fadeOut by remember(track.id) {
        mutableFloatStateOf(track.fadeOutSec.coerceIn(0f, 30f))
    }

    LaunchedEffect(
        track.volume,
        track.positionMs,
        track.trimStartMs,
        track.trimEndMs,
        track.fadeInSec,
        track.fadeOutSec
    ) {
        volume = track.volume.coerceIn(0f, 2f)
        position = track.positionMs.toFloat()
        trimStart = track.trimStartMs.toFloat()
        trimEnd = track.trimEndMs.toFloat()
        fadeIn = track.fadeInSec.coerceIn(0f, 30f)
        fadeOut = track.fadeOutSec.coerceIn(0f, 30f)
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                AudioBackground,
                RoundedCornerShape(12.dp)
            )
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = track.type.uppercase(),
                    color = Color.LightGray,
                    style = MaterialTheme.typography.labelSmall
                )
            }

            TextButton(
                onClick = { vm.toggleAudioMute(track.id) }
            ) {
                Text(
                    text = if (track.isMuted) "UNMUTE" else "MUTE",
                    color = Color.White
                )
            }

            TextButton(
                onClick = { vm.removeAudioTrack(track.id) }
            ) {
                Text("DELETE", color = Color.Red)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TextButton(
                onClick = { vm.duplicateAudioTrack(track.id) }
            ) {
                Text("Duplicate")
            }

            TextButton(
                onClick = {
                    val splitOffset =
                        track.trimStartMs +
                            track.trimmedDurationMs / 2L

                    vm.splitAudioTrackAt(
                        track.id,
                        splitOffset
                    )
                }
            ) {
                Text("Split")
            }

            TextButton(
                onClick = { vm.clearBeatMarkers(track.id) }
            ) {
                Text("Clear Beats")
            }

            TextButton(
                onClick = {
                    vm.toggleAudioNoiseReduction(track.id)
                }
            ) {
                Text(
                    if (track.noiseReduction) {
                        "Noise Reduction: ON"
                    } else {
                        "Noise Reduction: OFF"
                    }
                )
            }
        }

        Text(
            text = "Timeline Position: ${position.toLong()} ms",
            color = Color.White
        )

        Slider(
            value = position.coerceIn(0f, 3_600_000f),
            onValueChange = { position = it },
            onValueChangeFinished = {
                vm.moveAudioTrack(
                    track.id,
                    position.toLong()
                )
            },
            valueRange = 0f..3_600_000f
        )

        HorizontalDivider(
            color = Color.White.copy(alpha = 0.15f)
        )

        Text(
            text = "Trim Start: ${trimStart.toLong()} ms",
            color = Color.White
        )

        Slider(
            value = trimStart.coerceIn(0f, maxTrimStart.toFloat()),
            onValueChange = {
                trimStart = it
                if (trimStart > trimEnd - 100f) {
                    trimStart = (trimEnd - 100f)
                        .coerceAtLeast(0f)
                }
            },
            onValueChangeFinished = {
                vm.trimAudioTrack(
                    track.id,
                    trimStart.toLong(),
                    trimEnd.toLong()
                )
            },
            valueRange = 0f..maxTrimStart.toFloat()
        )

        Text(
            text = "Trim End: ${trimEnd.toLong()} ms",
            color = Color.White
        )

        Slider(
            value = trimEnd.coerceIn(
                100f,
                duration.toFloat()
            ),
            onValueChange = {
                trimEnd = it
                if (trimEnd < trimStart + 100f) {
                    trimEnd = (trimStart + 100f)
                        .coerceAtMost(duration.toFloat())
                }
            },
            onValueChangeFinished = {
                vm.trimAudioTrack(
                    track.id,
                    trimStart.toLong(),
                    trimEnd.toLong()
                )
            },
            valueRange = 100f..duration.toFloat()
        )

        HorizontalDivider(
            color = Color.White.copy(alpha = 0.15f)
        )

        Text(
            text = "Volume: ${(volume * 100).toInt()}%",
            color = Color.White
        )

        Slider(
            value = volume,
            onValueChange = {
                volume = it
            },
            onValueChangeFinished = {
                vm.updateAudioVolume(
                    track.id,
                    volume
                )
            },
            valueRange = 0f..2f,
            colors = SliderDefaults.colors(
                thumbColor = AudioPurple,
                activeTrackColor = AudioPurple
            )
        )

        HorizontalDivider(
            color = Color.White.copy(alpha = 0.15f)
        )

        Text(
            text = "Fade In: ${"%.1f".format(fadeIn)} sec",
            color = Color.White
        )

        Slider(
            value = fadeIn.coerceIn(0f, maxFade),
            onValueChange = {
                fadeIn = it
            },
            onValueChangeFinished = {
                vm.updateAudioFades(
                    id = track.id,
                    fadeInSec = fadeIn
                )
            },
            valueRange = 0f..maxFade,
            colors = SliderDefaults.colors(
                thumbColor = AudioPurple,
                activeTrackColor = AudioPurple
            )
        )

        Text(
            text = "Fade Out: ${"%.1f".format(fadeOut)} sec",
            color = Color.White
        )

        Slider(
            value = fadeOut.coerceIn(0f, maxFade),
            onValueChange = {
                fadeOut = it
            },
            onValueChangeFinished = {
                vm.updateAudioFades(
                    id = track.id,
                    fadeOutSec = fadeOut
                )
            },
            valueRange = 0f..maxFade,
            colors = SliderDefaults.colors(
                thumbColor = AudioPurple,
                activeTrackColor = AudioPurple
            )
        )

        HorizontalDivider(
            color = Color.White.copy(alpha = 0.15f)
        )

        TextButton(
            onClick = {
                vm.addBeatMarker(
                    track.id,
                    track.positionMs
                )
            }
        ) {
            Text(
                "＋ Add Beat Marker",
                color = AudioPurple
            )
        }

        Text(
            text = "Beat Markers: ${track.beatMarkersMs.size}",
            color = Color.LightGray,
            style = MaterialTheme.typography.labelSmall
        )
    }
}
