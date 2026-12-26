
package com.djgyansingh.videomasterai.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.djgyansingh.videomasterai.viewmodel.EditorUiState
import com.djgyansingh.videomasterai.viewmodel.EditorViewModel

private val MixerBackground = Color(0xFF16121F)
private val MixerCard = Color(0xFF292333)
private val MixerPurple = Color(0xFF8B5CF6)
private val MixerGold = Color(0xFFFFC857)

@Composable
fun AudioMixerPanel(
    state: EditorUiState,
    vm: EditorViewModel
) {
    val context = LocalContext.current

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                vm.persistUriPermission(context, uri)

                vm.addAudioTrack(
                    context = context,
                    title = "Music ${state.audioTracks.size + 1}",
                    uri = uri
                )
            }.onFailure {
                android.widget.Toast.makeText(
                    context,
                    "Audio import failed: ${it.message}",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MixerBackground,
                RoundedCornerShape(16.dp)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "AUDIO MIXER",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )

                Text(
                    text = "${state.audioTracks.size} Audio Tracks",
                    color = Color.LightGray,
                    fontSize = 11.sp
                )
            }

            Button(
                onClick = {
                    audioPicker.launch(arrayOf("audio/*"))
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MixerPurple
                )
            ) {
                Text(
                    text = "+ Add Music",
                    color = Color.White
                )
            }
        }

        HorizontalDivider(
            color = Color.White.copy(alpha = 0.1f)
        )

        if (state.audioTracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
                    .background(
                        MixerCard,
                        RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "♫\nAdd music, sound effects or voice recordings",
                    color = Color.LightGray,
                    fontSize = 12.sp
                )
            }
        }

        state.audioTracks.forEach { track ->

            AudioTrackCard(
                id = track.id,
                title = track.title,
                type = track.type,
                initialVolume = track.volume,
                initialFadeIn = track.fadeInSec,
                initialFadeOut = track.fadeOutSec,
                isMuted = track.isMuted,
                noiseReduction = track.noiseReduction,
                durationMs = track.durationMs,
                positionMs = track.positionMs,
                vm = vm
            )
        }
    }
}

@Composable
private fun AudioTrackCard(
    id: String,
    title: String,
    type: String,
    initialVolume: Float,
    initialFadeIn: Float,
    initialFadeOut: Float,
    isMuted: Boolean,
    noiseReduction: Boolean,
    durationMs: Long,
    positionMs: Long,
    vm: EditorViewModel
) {

    var volume by remember(id) {
        mutableFloatStateOf(
            initialVolume.coerceIn(0f, 1.5f)
        )
    }

    var fadeIn by remember(id) {
        mutableFloatStateOf(
            initialFadeIn.coerceIn(0f, 10f)
        )
    }

    var fadeOut by remember(id) {
        mutableFloatStateOf(
            initialFadeOut.coerceIn(0f, 10f)
        )
    }

    LaunchedEffect(initialVolume) {
        volume = initialVolume.coerceIn(0f, 1.5f)
    }

    LaunchedEffect(initialFadeIn) {
        fadeIn = initialFadeIn.coerceIn(0f, 10f)
    }

    LaunchedEffect(initialFadeOut) {
        fadeOut = initialFadeOut.coerceIn(0f, 10f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MixerCard,
                RoundedCornerShape(12.dp)
            )
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )

                Text(
                    text = type.uppercase(),
                    color = Color(0xFFB7A6D9),
                    fontSize = 10.sp
                )

                Text(
                    text = "Position: ${formatAudioTime(positionMs)} • Duration: ${formatAudioTime(durationMs)}",
                    color = Color.LightGray,
                    fontSize = 10.sp
                )
            }

            TextButton(
                onClick = {
                    vm.duplicateAudioTrack(id)
                }
            ) {
                Text(
                    text = "COPY",
                    color = MixerGold,
                    fontSize = 11.sp
                )
            }

            TextButton(
                onClick = {
                    vm.removeAudioTrack(id)
                }
            ) {
                Text(
                    text = "DELETE",
                    color = Color(0xFFFF7777),
                    fontSize = 11.sp
                )
            }
        }

        HorizontalDivider(
            color = Color.White.copy(alpha = 0.08f)
        )

        // MUTE CONTROL

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Text(
                text = if (isMuted) {
                    "Audio Muted"
                } else {
                    "Audio Enabled"
                },
                color = Color.White,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )

            Switch(
                checked = isMuted,
                onCheckedChange = {
                    vm.toggleAudioMute(id)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = MixerPurple
                )
            )
        }

        // NOISE REDUCTION

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "Noise Reduction",
                    color = Color.White,
                    fontSize = 12.sp
                )

                Text(
                    text = "Reduce unwanted background noise",
                    color = Color.LightGray,
                    fontSize = 10.sp
                )
            }

            Switch(
                checked = noiseReduction,
                onCheckedChange = {
                    vm.toggleAudioNoiseReduction(id)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = MixerPurple
                )
            )
        }

        HorizontalDivider(
            color = Color.White.copy(alpha = 0.08f)
        )

        // VOLUME

        Text(
            text = "Volume ${(volume * 100).toInt()}%",
            color = Color.White,
            fontSize = 12.sp
        )

        Slider(
            value = volume,
            onValueChange = {
                volume = it
            },
            onValueChangeFinished = {
                vm.updateAudioVolume(
                    id,
                    volume
                )
            },
            valueRange = 0f..1.5f,
            colors = SliderDefaults.colors(
                thumbColor = MixerGold,
                activeTrackColor = MixerPurple
            )
        )

        // FADE IN

        Text(
            text = "Fade In: ${"%.1f".format(fadeIn)} sec",
            color = Color.White,
            fontSize = 12.sp
        )

        Slider(
            value = fadeIn,
            onValueChange = {
                fadeIn = it
            },
            onValueChangeFinished = {
                vm.updateAudioFades(
                    id = id,
                    fadeInSec = fadeIn,
                    fadeOutSec = fadeOut
                )
            },
            valueRange = 0f..10f,
            colors = SliderDefaults.colors(
                thumbColor = MixerGold,
                activeTrackColor = MixerPurple
            )
        )

        // FADE OUT

        Text(
            text = "Fade Out: ${"%.1f".format(fadeOut)} sec",
            color = Color.White,
            fontSize = 12.sp
        )

        Slider(
            value = fadeOut,
            onValueChange = {
                fadeOut = it
            },
            onValueChangeFinished = {
                vm.updateAudioFades(
                    id = id,
                    fadeInSec = fadeIn,
                    fadeOutSec = fadeOut
                )
            },
            valueRange = 0f..10f,
            colors = SliderDefaults.colors(
                thumbColor = MixerGold,
                activeTrackColor = MixerPurple
            )
        )
    }
}

private fun formatAudioTime(ms: Long): String {

    val totalSeconds = ms.coerceAtLeast(0L) / 1000L

    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60

    return "%02d:%02d".format(
        minutes,
        seconds
    )
}
