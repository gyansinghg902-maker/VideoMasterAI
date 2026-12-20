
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
            vm.persistUriPermission(context, uri)
            vm.addAudioTrack(
                context = context,
                title = "Music ${state.audioTracks.size + 1}",
                uri = uri,
                type = "music"
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Color(0xFF16121F),
                RoundedCornerShape(14.dp)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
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
                    containerColor = Color(0xFF8B5CF6)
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
                        Color(0xFF292333),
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Color(0xFF292333),
                        RoundedCornerShape(10.dp)
                    )
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            track.title,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )

                        Text(
                            track.type.uppercase(),
                            color = Color(0xFFB7A6D9),
                            fontSize = 9.sp
                        )
                    }

                    TextButton(
                        onClick = {
                            vm.removeAudioTrack(track.id)
                        }
                    ) {
                        Text(
                            "Delete",
                            color = Color(0xFFFF7777)
                        )
                    }
                }

                Text(
                    "Volume ${(track.volume * 100).toInt()}%",
                    color = Color.LightGray,
                    fontSize = 11.sp
                )

                Slider(
                    value = track.volume.coerceIn(0f, 1.5f),
                    onValueChange = { value ->
                        vm.updateAudioVolume(
                            id = track.id,
                            volume = value,
                            commitUndo = false
                        )
                    },
                    onValueChangeFinished = {
                        vm.updateAudioVolume(
                            id = track.id,
                            volume = track.volume
                        )
                    },
                    valueRange = 0f..1.5f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color(0xFFFFC857),
                        activeTrackColor = Color(0xFF8B5CF6)
                    )
                )

                Text(
                    "Fade In: ${"%.1f".format(track.fadeInSec)} sec",
                    color = Color.LightGray,
                    fontSize = 11.sp
                )

                Slider(
                    value = track.fadeInSec.coerceIn(0f, 10f),
                    onValueChange = { value ->
                        vm.updateAudioFades(
                            id = track.id,
                            fadeInSec = value,
                            fadeOutSec = track.fadeOutSec,
                            commitUndo = false
                        )
                    },
                    onValueChangeFinished = {
                        vm.updateAudioFades(
                            id = track.id,
                            fadeInSec = track.fadeInSec,
                            fadeOutSec = track.fadeOutSec
                        )
                    },
                    valueRange = 0f..10f
                )

                Text(
                    "Fade Out: ${"%.1f".format(track.fadeOutSec)} sec",
                    color = Color.LightGray,
                    fontSize = 11.sp
                )

                Slider(
                    value = track.fadeOutSec.coerceIn(0f, 10f),
                    onValueChange = { value ->
                        vm.updateAudioFades(
                            id = track.id,
                            fadeInSec = track.fadeInSec,
                            fadeOutSec = value,
                            commitUndo = false
                        )
                    },
                    onValueChangeFinished = {
                        vm.updateAudioFades(
                            id = track.id,
                            fadeInSec = track.fadeInSec,
                            fadeOutSec = track.fadeOutSec
                        )
                    },
                    valueRange = 0f..10f
                )
            }
        }
    }
}
