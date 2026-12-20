
package com.djgyansingh.videomasterai.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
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

    val duration = track.durationMs.coerceAtLeast(600L)
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(AudioBackground, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    track.title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    track.type.uppercase(),
                    color = Color.LightGray,
                    style = MaterialTheme.typography.labelSmall
                )
            }

            TextButton(onClick = {
                vm.toggleAudioMute(track.id)
            }) {
                Text(
                    if (track.isMuted) "UNMUTE" else "MUTE",
                    color = Color.White
                )
            }

            TextButton(onClick = {
                vm.removeAudioTrack(track.id)
            }) {
                Text("DELETE", color = Color.Red)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TextButton(onClick = {
                vm.duplicateAudioTrack(track.id)
            }) {
                Text("Duplicate")
            }

            TextButton(onClick = {
                vm.splitAudioTrackAt(
                    track.id,
                    (trimEnd - trimStart).toLong() / 2L
                )
            }) {
                Text("Split")
            }

            TextButton(onClick = {
                vm.clearBeatMarkers(track.id)
            }) {
                Text("Clear Beats")
            }

            TextButton(onClick = {
                vm.toggleAudioNoiseReduction(track.id)
            }) {
                Text("Noise Reduction")
            }
        }

        Text(
            "Timeline Position: ${position.toLong()} ms",
            color = Color.White
        )

        Slider(
            value = position,
            onValueChange = {
                position = it
            },
            onValueChangeFinished = {
                vm.moveAudioTrack(
                    track.id,
                    position.toLong()
                )
            },
            valueRange = 0f..3_600_000f
        )

        Text(
            "Trim Start: ${trimStart.toLong()} ms",
            color = Color.White
        )

        Slider(
            value = trimStart.coerceIn(
                0f,
                (duration - 300L).toFloat()
            ),
            onValueChange = {
                trimStart = it
            },
            onValueChangeFinished = {
                vm.trimAudioTrack(
                    track.id,
                    trimStart.toLong(),
                    trimEnd.toLong()
                )
            },
            valueRange = 0f..(duration - 300L).toFloat()
        )

        Text(
            "Trim End: ${trimEnd.toLong()} ms",
            color = Color.White
        )

        Slider(
            value = trimEnd.coerceIn(
                300f,
                duration.toFloat()
            ),
            onValueChange = {
                trimEnd = it
            },
            onValueChangeFinished = {
                vm.trimAudioTrack(
                    track.id,
                    trimStart.toLong(),
                    trimEnd.toLong()
                )
            },
            valueRange = 300f..duration.toFloat()
        )

        HorizontalDivider(
            color = Color.White.copy(alpha = 0.15f)
        )

        Text(
            "Volume: ${(volume * 100).toInt()}%",
            color = Color.White
        )

        Slider(
            value = volume,
            onValueChange = {
                volume = it
                vm.updateAudioVolume(
                    track.id,
                    it,
                    commitUndo = false
                )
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

        Text(
            "Fade In: ${track.fadeInSec} sec | Fade Out: ${track.fadeOutSec} sec",
            color = Color.LightGray,
            style = MaterialTheme.typography.labelSmall
        )

        TextButton(onClick = {
            vm.addBeatMarker(
                track.id,
                track.positionMs
            )
        }) {
            Text("＋ Add Beat Marker", color = AudioPurple)
        }

        Text(
            "Beat Markers: ${track.beatMarkersMs.size}",
            color = Color.LightGray,
            style = MaterialTheme.typography.labelSmall
        )
    }
}
