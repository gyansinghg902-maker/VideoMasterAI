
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
import java.util.Locale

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
                    uri = uri,
                    type = "music"
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MixerBackground,
                RoundedCornerShape(14.dp)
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
                    "AUDIO MIXER",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )

                Text(
                    "${state.audioTracks.size} audio tracks",
                    color = Color.LightGray,
                    fontSize = 10.sp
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
                Text("+ Add Music")
            }
        }

        if (state.audioTracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(65.dp)
                    .background(
                        MixerCard,
                        RoundedCornerShape(9.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "No audio added. Tap + Add Music.",
                    color = Color.LightGray,
                    fontSize = 12.sp
                )
            }
        }

        state.audioTracks.forEach { track ->

            key(track.id) {
                AudioTrackCard(
                    track = track,
                    onDelete = {
                        vm.removeAudioTrack(track.id)
                    },
                    onVolumeChange = { value, commit ->
                        vm.updateAudioVolume(
                            id = track.id,
                            volume = value,
                            commitUndo = commit
                        )
                    },
                    onFadeChange = { fadeIn, fadeOut, commit ->
                        vm.updateAudioFades(
                            id = track.id,
                            fadeInSec = fadeIn,
                            fadeOutSec = fadeOut,
                            commitUndo = commit
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun AudioTrackCard(
    track: com.djgyansingh.videomasterai.model.AudioTrackItem,
    onDelete: () -> Unit,
    onVolumeChange: (Float, Boolean) -> Unit,
    onFadeChange: (Float, Float, Boolean) -> Unit
) {
    var volume by remember(track.id) {
        mutableFloatStateOf(track.volume.coerceIn(0f, 1.5f))
    }

    var fadeIn by remember(track.id) {
        mutableFloatStateOf(track.fadeInSec.coerceIn(0f, 10f))
    }

    var fadeOut by remember(track.id) {
        mutableFloatStateOf(track.fadeOutSec.coerceIn(0f, 10f))
    }

    LaunchedEffect(track.volume) {
        volume = track.volume.coerceIn(0f, 1.5f)
    }

    LaunchedEffect(track.fadeInSec) {
        fadeIn = track.fadeInSec.coerceIn(0f, 10f)
    }

    LaunchedEffect(track.fadeOutSec) {
        fadeOut = track.fadeOutSec.coerceIn(0f, 10f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MixerCard,
                RoundedCornerShape(10.dp)
            )
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    track.title,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )

                Text(
                    track.type.uppercase(Locale.ROOT),
                    color = Color(0xFFB7A6D9),
                    fontSize = 9.sp
                )
            }

            TextButton(onClick = onDelete) {
                Text(
                    "Delete",
                    color = Color(0xFFFF7777)
                )
            }
        }

        Text(
            "Volume ${(volume * 100).toInt()}%",
            color = Color.LightGray,
            fontSize = 11.sp
        )

        Slider(
            value = volume,
            onValueChange = { value ->
                volume = value
                onVolumeChange(value, false)
            },
            onValueChangeFinished = {
                onVolumeChange(volume, true)
            },
            valueRange = 0f..1.5f,
            colors = SliderDefaults.colors(
                thumbColor = MixerGold,
                activeTrackColor = MixerPurple
            )
        )

        Text(
            "Fade In: ${String.format(Locale.US, "%.1f", fadeIn)} sec",
            color = Color.LightGray,
            fontSize = 11.sp
        )

        Slider(
            value = fadeIn,
            onValueChange = { value ->
                fadeIn = value
                onFadeChange(value, fadeOut, false)
            },
            onValueChangeFinished = {
                onFadeChange(fadeIn, fadeOut, true)
            },
            valueRange = 0f..10f,
            colors = SliderDefaults.colors(
                thumbColor = MixerGold,
                activeTrackColor = MixerPurple
            )
        )

        Text(
            "Fade Out: ${String.format(Locale.US, "%.1f", fadeOut)} sec",
            color = Color.LightGray,
            fontSize = 11.sp
        )

        Slider(
            value = fadeOut,
            onValueChange = { value ->
                fadeOut = value
                onFadeChange(fadeIn, value, false)
            },
            onValueChangeFinished = {
                onFadeChange(fadeIn, fadeOut, true)
            },
            valueRange = 0f..10f,
            colors = SliderDefaults.colors(
                thumbColor = MixerGold,
                activeTrackColor = MixerPurple
            )
        )
    }
}
