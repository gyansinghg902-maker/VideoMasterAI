
package com.djgyansingh.videomasterai.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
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
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val RemixBackground = Color(0xFF16121F)
private val RemixCard = Color(0xFF292333)
private val RemixPurple = Color(0xFF8B5CF6)
private val RemixGold = Color(0xFFD6B66A)
private val RemixText = Color(0xFFF5F1FA)
private val RemixMuted = Color(0xFFB8AFC5)

@Composable
fun DJRemixStudioScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current

    val playerA = remember(context) {
        ExoPlayer.Builder(context).build()
    }
    val playerB = remember(context) {
        ExoPlayer.Builder(context).build()
    }

    var trackA by remember { mutableStateOf("Deck A: कोई audio नहीं") }
    var trackB by remember { mutableStateOf("Deck B: कोई audio नहीं") }

    var readyA by remember { mutableStateOf(false) }
    var readyB by remember { mutableStateOf(false) }

    var playingA by remember { mutableStateOf(false) }
    var playingB by remember { mutableStateOf(false) }

    var positionA by remember { mutableLongStateOf(0L) }
    var positionB by remember { mutableLongStateOf(0L) }

    var durationA by remember { mutableLongStateOf(0L) }
    var durationB by remember { mutableLongStateOf(0L) }

    var errorA by remember { mutableStateOf<String?>(null) }
    var errorB by remember { mutableStateOf<String?>(null) }

    var volumeA by remember { mutableFloatStateOf(1f) }
    var volumeB by remember { mutableFloatStateOf(1f) }
    var crossfader by remember { mutableFloatStateOf(0f) }

    var bpmA by remember { mutableStateOf("120") }
    var bpmB by remember { mutableStateOf("120") }
    var beatmatchEnabled by remember { mutableStateOf(false) }

    fun loadTrack(uri: Uri, deck: String) {
        try {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }

            val name = getRemixFileName(context, uri)

            if (deck == "A") {
                readyA = false
                playingA = false
                positionA = 0L
                durationA = 0L
                errorA = null
                trackA = name
                playerA.stop()
                playerA.clearMediaItems()
                playerA.setMediaItem(MediaItem.fromUri(uri))
                playerA.prepare()
            } else {
                readyB = false
                playingB = false
                positionB = 0L
                durationB = 0L
                errorB = null
                trackB = name
                playerB.stop()
                playerB.clearMediaItems()
                playerB.setMediaItem(MediaItem.fromUri(uri))
                playerB.prepare()
            }
        } catch (exception: Exception) {
            if (deck == "A") {
                errorA = exception.message ?: "Audio load नहीं हुआ"
            } else {
                errorB = exception.message ?: "Audio load नहीं हुआ"
            }
        }
    }

    val pickerA = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { loadTrack(it, "A") }
    }

    val pickerB = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { loadTrack(it, "B") }
    }

    DisposableEffect(playerA) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                readyA = state == Player.STATE_READY
                if (state == Player.STATE_READY) {
                    durationA = playerA.duration
                        .takeIf { it > 0L } ?: 0L
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playingA = isPlaying
            }

            override fun onPlayerError(error: PlaybackException) {
                errorA = error.message ?: "Deck A playback error"
                readyA = false
                playingA = false
            }
        }

        playerA.addListener(listener)

        onDispose {
            playerA.removeListener(listener)
            playerA.release()
        }
    }

    DisposableEffect(playerB) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                readyB = state == Player.STATE_READY
                if (state == Player.STATE_READY) {
                    durationB = playerB.duration
                        .takeIf { it > 0L } ?: 0L
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playingB = isPlaying
            }

            override fun onPlayerError(error: PlaybackException) {
                errorB = error.message ?: "Deck B playback error"
                readyB = false
                playingB = false
            }
        }

        playerB.addListener(listener)

        onDispose {
            playerB.removeListener(listener)
            playerB.release()
        }
    }

    LaunchedEffect(playerA, playerB) {
        while (true) {
            if (readyA) {
                positionA = playerA.currentPosition.coerceAtLeast(0L)
                durationA = playerA.duration.takeIf { it > 0L } ?: durationA
            }

            if (readyB) {
                positionB = playerB.currentPosition.coerceAtLeast(0L)
                durationB = playerB.duration.takeIf { it > 0L } ?: durationB
            }

            delay(250L)
        }
    }

    LaunchedEffect(volumeA, volumeB, crossfader) {
        val angle = ((crossfader + 1f) / 2f) * (PI / 2.0)
        val gainA = cos(angle).toFloat()
        val gainB = sin(angle).toFloat()

        playerA.volume = (volumeA * gainA).coerceIn(0f, 1f)
        playerB.volume = (volumeB * gainB).coerceIn(0f, 1f)
    }

    LaunchedEffect(beatmatchEnabled, bpmA, bpmB) {
        val masterBpm = bpmA.toFloatOrNull()
        val deckBBpm = bpmB.toFloatOrNull()

        if (beatmatchEnabled &&
            masterBpm != null &&
            deckBBpm != null &&
            masterBpm > 0f &&
            deckBBpm > 0f
        ) {
            val speed = (masterBpm / deckBBpm).coerceIn(0.5f, 2f)
            playerB.playbackParameters = PlaybackParameters(speed)
        } else {
            playerB.playbackParameters = PlaybackParameters(1f)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "DJ Remix Studio",
                    color = RemixGold,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "by DJ Gyan Singh",
                    color = RemixMuted,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            OutlinedButton(onClick = onBack) {
                Text("Back")
            }
        }

        RemixDeckCard(
            title = "DECK A",
            trackName = trackA,
            isReady = readyA,
            isPlaying = playingA,
            position = positionA,
            duration = durationA,
            volume = volumeA,
            error = errorA,
            onChoose = { pickerA.launch(arrayOf("audio/*")) },
            onPlay = {
                if (readyA) playerA.play()
            },
            onPause = { playerA.pause() },
            onStop = {
                playerA.pause()
                playerA.seekTo(0L)
                positionA = 0L
            },
            onSeek = { value ->
                if (readyA) playerA.seekTo(value)
            },
            onVolumeChange = { volumeA = it }
        )

        RemixDeckCard(
            title = "DECK B",
            trackName = trackB,
            isReady = readyB,
            isPlaying = playingB,
            position = positionB,
            duration = durationB,
            volume = volumeB,
            error = errorB,
            onChoose = { pickerB.launch(arrayOf("audio/*")) },
            onPlay = {
                if (readyB) playerB.play()
            },
            onPause = { playerB.pause() },
            onStop = {
                playerB.pause()
                playerB.seekTo(0L)
                positionB = 0L
            },
            onSeek = { value ->
                if (readyB) playerB.seekTo(value)
            },
            onVolumeChange = { volumeB = it }
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = RemixCard)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "CROSSFADER",
                    color = RemixGold,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Deck A", color = RemixText)
                    Text("Center", color = RemixMuted)
                    Text("Deck B", color = RemixText)
                }

                Slider(
                    value = crossfader,
                    onValueChange = { crossfader = it },
                    valueRange = -1f..1f
                )

                Text(
                    text = "A: ${((1f - crossfader) * 50f).toInt()}%     " +
                        "B: ${((1f + crossfader) * 50f).toInt()}%",
                    color = RemixMuted
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = RemixCard)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "BPM BEATMATCH",
                    color = RemixGold,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = bpmA,
                        onValueChange = { bpmA = it.filter(Char::isDigit).take(3) },
                        label = { Text("Deck A BPM") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number
                        ),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedTextField(
                        value = bpmB,
                        onValueChange = { bpmB = it.filter(Char::isDigit).take(3) },
                        label = { Text("Deck B BPM") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number
                        ),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (beatmatchEnabled) {
                            "Beatmatch ON"
                        } else {
                            "Beatmatch OFF"
                        },
                        color = RemixText
                    )

                    Button(
                        onClick = { beatmatchEnabled = !beatmatchEnabled }
                    ) {
                        Text(if (beatmatchEnabled) "Turn OFF" else "Turn ON")
                    }
                }

                Text(
                    text = "Deck A master BPM रहेगा। Beatmatch ON करने पर Deck B की speed adjust होगी।",
                    color = RemixMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = RemixCard)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "MASTER CONTROLS",
                    color = RemixGold,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (readyA) playerA.play()
                            if (readyB) playerB.play()
                        },
                        enabled = readyA || readyB
                    ) {
                        Text("PLAY BOTH")
                    }

                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            playerA.pause()
                            playerB.pause()
                        }
                    ) {
                        Text("PAUSE BOTH")
                    }
                }

                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        playerA.pause()
                        playerB.pause()
                        playerA.seekTo(0L)
                        playerB.seekTo(0L)
                        positionA = 0L
                        positionB = 0L
                    }
                ) {
                    Text("STOP BOTH")
                }
            }
        }

        Text(
            text = "Audio files आपके device से load होते हैं। दोनों decks का playback अलग-अलग control किया जा सकता है।",
            color = RemixMuted,
            style = MaterialTheme.typography.bodySmall
        )

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun RemixDeckCard(
    title: String,
    trackName: String,
    isReady: Boolean,
    isPlaying: Boolean,
    position: Long,
    duration: Long,
    volume: Float,
    error: String?,
    onChoose: () -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit
) {
    var sliderPosition by remember(title) { mutableFloatStateOf(0f) }

    LaunchedEffect(position, duration) {
        if (duration > 0L) {
            sliderPosition = position
                .toFloat()
                .div(duration.toFloat())
                .coerceIn(0f, 1f)
        } else {
            sliderPosition = 0f
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = RemixCard)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                color = RemixGold,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = trackName,
                color = RemixText,
                style = MaterialTheme.typography.bodyMedium
            )

            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = onChoose
            ) {
                Text("CHOOSE AUDIO FILE")
            }

            if (error != null) {
                Text(
                    text = error,
                    color = Color(0xFFFF7777)
                )
            }

            Text(
                text = if (isReady) {
                    if (isPlaying) "Playing" else "Ready"
                } else {
                    "Audio load करें"
                },
                color = if (isReady) RemixGold else RemixMuted
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = onPlay,
                    enabled = isReady
                ) {
                    Text("PLAY")
                }

                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = onPause,
                    enabled = isReady
                ) {
                    Text("PAUSE")
                }

                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = onStop,
                    enabled = isReady
                ) {
                    Text("STOP")
                }
            }

            Text(
                text = "${formatRemixTime(position)} / ${formatRemixTime(duration)}",
                color = RemixMuted
            )

            Slider(
                value = sliderPosition,
                onValueChange = { sliderPosition = it },
                onValueChangeFinished = {
                    if (duration > 0L) {
                        onSeek((sliderPosition * duration).toLong())
                    }
                },
                enabled = isReady && duration > 0L,
                valueRange = 0f..1f
            )

            Text(
                text = "Volume: ${(volume * 100).toInt()}%",
                color = RemixText
            )

            Slider(
                value = volume,
                onValueChange = onVolumeChange,
                valueRange = 0f..1f
            )
        }
    }
}

private fun getRemixFileName(
    context: android.content.Context,
    uri: Uri
): String {
    var fileName = "Selected audio"

    runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) {
                    fileName = cursor.getString(index) ?: fileName
                }
            }
        }
    }

    return fileName
}

private fun formatRemixTime(milliseconds: Long): String {
    if (milliseconds <= 0L) return "00:00"

    val totalSeconds = milliseconds / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L

    return "%02d:%02d".format(minutes, seconds)
}
