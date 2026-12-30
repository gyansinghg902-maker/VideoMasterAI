
package com.djgyansingh.videomasterai.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val RemixBackground = Color(0xFF100B1D)
private val RemixCard = Color(0xFF211832)
private val RemixPurple = Color(0xFF8B5CF6)
private val RemixGold = Color(0xFFD6B66A)
private val RemixText = Color(0xFFF5F0FF)

@Composable
fun DJRemixStudioScreen() {
    val context = LocalContext.current

    val deckA = remember(context) {
        ExoPlayer.Builder(context).build()
    }
    val deckB = remember(context) {
        ExoPlayer.Builder(context).build()
    }

    var trackA by remember { mutableStateOf("No track selected") }
    var trackB by remember { mutableStateOf("No track selected") }
    var errorA by remember { mutableStateOf("") }
    var errorB by remember { mutableStateOf("") }

    var readyA by remember { mutableStateOf(false) }
    var readyB by remember { mutableStateOf(false) }

    var positionA by remember { mutableLongStateOf(0L) }
    var positionB by remember { mutableLongStateOf(0L) }
    var durationA by remember { mutableLongStateOf(0L) }
    var durationB by remember { mutableLongStateOf(0L) }

    var volumeA by remember { mutableFloatStateOf(1f) }
    var volumeB by remember { mutableFloatStateOf(1f) }
    var crossfader by remember { mutableFloatStateOf(0f) }

    var masterBpm by remember { mutableStateOf("120") }
    var deckBBpm by remember { mutableStateOf("120") }
    var deckBSpeed by remember { mutableFloatStateOf(1f) }

    fun updateVolumes() {
        val angle = ((crossfader + 1f) / 2f) * (PI / 2.0)
        deckA.volume = (volumeA * cos(angle)).toFloat().coerceIn(0f, 1f)
        deckB.volume = (volumeB * sin(angle)).toFloat().coerceIn(0f, 1f)
    }

    fun loadTrack(player: ExoPlayer, uri: Uri, isDeckA: Boolean) {
        try {
            val name = getRemixFileName(context, uri)

            player.stop()
            player.clearMediaItems()
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            player.playWhenReady = false

            if (isDeckA) {
                trackA = name
                errorA = ""
                readyA = true
                positionA = 0L
                durationA = 0L
            } else {
                trackB = name
                errorB = ""
                readyB = true
                positionB = 0L
                durationB = 0L
            }
        } catch (e: Exception) {
            if (isDeckA) {
                readyA = false
                errorA = e.message ?: "Unable to load audio"
            } else {
                readyB = false
                errorB = e.message ?: "Unable to load audio"
            }
        }
    }

    val pickerA = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            loadTrack(deckA, uri, true)
        }
    }

    val pickerB = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            loadTrack(deckB, uri, false)
        }
    }

    DisposableEffect(deckA, deckB) {
        val listenerA = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    readyA = true
                    durationA = deckA.duration.coerceAtLeast(0L)
                }
                if (playbackState == Player.STATE_ENDED) {
                    positionA = 0L
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                readyA = false
                errorA = error.message ?: "Deck A playback error"
            }
        }

        val listenerB = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    readyB = true
                    durationB = deckB.duration.coerceAtLeast(0L)
                }
                if (playbackState == Player.STATE_ENDED) {
                    positionB = 0L
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                readyB = false
                errorB = error.message ?: "Deck B playback error"
            }
        }

        deckA.addListener(listenerA)
        deckB.addListener(listenerB)

        onDispose {
            deckA.removeListener(listenerA)
            deckB.removeListener(listenerB)
            deckA.release()
            deckB.release()
        }
    }

    LaunchedEffect(deckA, deckB) {
        while (true) {
            if (deckA.isPlaying || deckA.playbackState == Player.STATE_READY) {
                positionA = deckA.currentPosition.coerceAtLeast(0L)
            }
            if (deckB.isPlaying || deckB.playbackState == Player.STATE_READY) {
                positionB = deckB.currentPosition.coerceAtLeast(0L)
            }
            delay(200)
        }
    }

    LaunchedEffect(crossfader, volumeA, volumeB) {
        updateVolumes()
    }

    fun beatMatch() {
        val master = masterBpm.toFloatOrNull()
        val source = deckBBpm.toFloatOrNull()

        if (master == null || source == null ||
            master !in 40f..240f || source !in 40f..240f
        ) {
            Toast.makeText(
                context,
                "Enter valid BPM between 40 and 240",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val speed = (master / source).coerceIn(0.5f, 2f)
        deckB.speed = speed
        deckB.playbackParameters = PlaybackParameters(speed, 1f)
        deckBSpeed = speed

        Toast.makeText(
            context,
            "Deck B tempo adjusted",
            Toast.LENGTH_SHORT
        ).show()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RemixBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "DJ REMIX STUDIO",
            color = RemixGold,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "by DJ Gyan Singh",
            color = RemixText
        )

        Text(
            text = "Dual Deck Mixing • BPM • Crossfader",
            color = Color.LightGray
        )

        RemixDeckCard(
            title = "DECK A",
            trackName = trackA,
            isReady = readyA,
            error = errorA,
            position = positionA,
            duration = durationA,
            volume = volumeA,
            onVolumeChange = { volumeA = it },
            onLoad = { pickerA.launch(arrayOf("audio/*")) },
            onPlay = { if (readyA) deckA.play() },
            onPause = { deckA.pause() },
            onStop = {
                deckA.stop()
                positionA = 0L
            },
            onSeek = {
                deckA.seekTo(it)
                positionA = it
            }
        )

        RemixDeckCard(
            title = "DECK B",
            trackName = trackB,
            isReady = readyB,
            error = errorB,
            position = positionB,
            duration = durationB,
            volume = volumeB,
            onVolumeChange = { volumeB = it },
            onLoad = { pickerB.launch(arrayOf("audio/*")) },
            onPlay = { if (readyB) deckB.play() },
            onPause = { deckB.pause() },
            onStop = {
                deckB.stop()
                positionB = 0L
            },
            onSeek = {
                deckB.seekTo(it)
                positionB = it
            }
        )

        RemixPanelCard(title = "CROSSFADER") {
            Text(
                text = "Deck A  ←     MIX     →  Deck B",
                color = RemixText
            )
            Slider(
                value = crossfader,
                onValueChange = { crossfader = it },
                valueRange = -1f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = RemixGold,
                    activeTrackColor = RemixPurple
                )
            )
            Text(
                text = "Master volume A: ${(volumeA * 100).toInt()}%",
                color = RemixText
            )
            Slider(
                value = volumeA,
                onValueChange = { volumeA = it },
                valueRange = 0f..1f
            )
            Text(
                text = "Master volume B: ${(volumeB * 100).toInt()}%",
                color = RemixText
            )
            Slider(
                value = volumeB,
                onValueChange = { volumeB = it },
                valueRange = 0f..1f
            )
        }

        RemixPanelCard(title = "BPM BEAT MATCH") {
            OutlinedTextField(
                value = masterBpm,
                onValueChange = { masterBpm = it },
                label = { Text("Master BPM") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = deckBBpm,
                onValueChange = { deckBBpm = it },
                label = { Text("Deck B BPM") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = { beatMatch() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = RemixPurple
                )
            ) {
                Text("MATCH BPM")
            }

            Text(
                text = "Deck B speed: ${"%.2f".format(deckBSpeed)}x",
                color = RemixGold
            )
        }

        RemixPanelCard(title = "MASTER CONTROLS") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (readyA && readyB) {
                            deckA.play()
                            deckB.play()
                        } else {
                            Toast.makeText(
                                context,
                                "Load audio in both decks first",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RemixPurple
                    )
                ) {
                    Text("PLAY BOTH")
                }

                Button(
                    onClick = {
                        deckA.pause()
                        deckB.pause()
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RemixCard
                    )
                ) {
                    Text("PAUSE BOTH")
                }
            }

            TextButton(
                onClick = {
                    deckA.stop()
                    deckB.stop()
                    deckA.playbackParameters = PlaybackParameters(1f, 1f)
                    deckB.playbackParameters = PlaybackParameters(1f, 1f)
                    deckBSpeed = 1f
                    positionA = 0L
                    positionB = 0L
                }
            ) {
                Text("RESET PLAYBACK", color = RemixGold)
            }
        }
    }
}

@Composable
private fun RemixDeckCard(
    title: String,
    trackName: String,
    isReady: Boolean,
    error: String,
    position: Long,
    duration: Long,
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    onLoad: () -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onSeek: (Long) -> Unit
) {
    var sliderPosition by remember(title) {
        mutableFloatStateOf(0f)
    }
    var isSeeking by remember(title) {
        mutableStateOf(false)
    }

    LaunchedEffect(position, isSeeking) {
        if (!isSeeking) {
            sliderPosition = position.toFloat()
        }
    }

    RemixPanelCard(title = title) {
        Text(
            text = trackName,
            color = RemixText
        )

        if (error.isNotBlank()) {
            Text(
                text = error,
                color = Color(0xFFFF7777)
            )
        }

        Button(
            onClick = onLoad,
            colors = ButtonDefaults.buttonColors(
                containerColor = RemixPurple
            )
        ) {
            Text("SELECT AUDIO")
        }

        Text(
            text = "${formatRemixTime(position)} / ${formatRemixTime(duration)}",
            color = RemixText
        )

        val safeDuration = duration.coerceAtLeast(1L).toFloat()

        Slider(
            value = sliderPosition.coerceIn(0f, safeDuration),
            onValueChange = {
                isSeeking = true
                sliderPosition = it
            },
            onValueChangeFinished = {
                onSeek(
                    sliderPosition.toLong().coerceIn(
                        0L,
                        duration.coerceAtLeast(0L)
                    )
                )
                isSeeking = false
            },
            valueRange = 0f..safeDuration,
            enabled = isReady && duration > 0L
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onPlay,
                enabled = isReady,
                modifier = Modifier.weight(1f)
            ) {
                Text("PLAY")
            }

            Button(
                onClick = onPause,
                enabled = isReady,
                modifier = Modifier.weight(1f)
            ) {
                Text("PAUSE")
            }

            Button(
                onClick = onStop,
                enabled = isReady,
                modifier = Modifier.weight(1f)
            ) {
                Text("STOP")
            }
        }

        Text(
            text = "Deck volume: ${(volume * 100).toInt()}%",
            color = RemixText
        )

        Slider(
            value = volume,
            onValueChange = onVolumeChange,
            valueRange = 0f..1f
        )
    }
}

@Composable
private fun RemixPanelCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = RemixCard
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                color = RemixGold,
                fontWeight = FontWeight.Bold
            )
            content()
        }
    }
}

private fun getRemixFileName(
    context: android.content.Context,
    uri: Uri
): String {
    var name = "Selected audio"

    runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(
                    OpenableColumns.DISPLAY_NAME
                )
                if (index >= 0) {
                    name = cursor.getString(index) ?: name
                }
            }
        }
    }

    return name
}

private fun formatRemixTime(milliseconds: Long): String {
    val totalSeconds = (milliseconds.coerceAtLeast(0L) / 1000L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%02d:%02d".format(minutes, seconds)
}
