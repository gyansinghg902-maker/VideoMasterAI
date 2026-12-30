
package com.djgyansingh.videomasterai.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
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

private val RemixPurple = Color(0xFF8B5CF6)
private val RemixGold = Color(0xFFD6B66A)
private val RemixBackground = Color(0xFF100B1D)
private val RemixPanel = Color(0xFF211832)

@Composable
fun DJRemixStudioScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current

    val deckA = remember(context) {
        ExoPlayer.Builder(context).build()
    }

    val deckB = remember(context) {
        ExoPlayer.Builder(context).build()
    }

    var deckAName by remember {
        mutableStateOf("No audio selected")
    }
    var deckBName by remember {
        mutableStateOf("No audio selected")
    }

    var deckAError by remember { mutableStateOf("") }
    var deckBError by remember { mutableStateOf("") }

    var deckAReady by remember { mutableStateOf(false) }
    var deckBReady by remember { mutableStateOf(false) }

    var deckAPosition by remember { mutableLongStateOf(0L) }
    var deckBPosition by remember { mutableLongStateOf(0L) }

    var deckADuration by remember { mutableLongStateOf(0L) }
    var deckBDuration by remember { mutableLongStateOf(0L) }

    var volumeA by remember { mutableFloatStateOf(1f) }
    var volumeB by remember { mutableFloatStateOf(1f) }

    var crossfader by remember { mutableFloatStateOf(0f) }

    var masterBpm by remember { mutableStateOf("120") }
    var deckBBpm by remember { mutableStateOf("120") }

    var deckASpeed by remember { mutableFloatStateOf(1f) }
    var deckBSpeed by remember { mutableFloatStateOf(1f) }

    var seekA by remember { mutableFloatStateOf(0f) }
    var seekB by remember { mutableFloatStateOf(0f) }

    var seekingA by remember { mutableStateOf(false) }
    var seekingB by remember { mutableStateOf(false) }

    fun updateVolumes() {
        val normalized = ((crossfader + 1f) / 2f)
            .coerceIn(0f, 1f)

        val angle = normalized * (PI / 2f).toFloat()

        val gainA = cos(angle).coerceAtLeast(0f)
        val gainB = sin(angle).coerceAtLeast(0f)

        deckA.volume = (volumeA * gainA).coerceIn(0f, 1f)
        deckB.volume = (volumeB * gainB).coerceIn(0f, 1f)
    }

    fun getFileName(uri: Uri): String {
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

    fun loadAudio(
        player: ExoPlayer,
        uri: Uri,
        isDeckA: Boolean
    ) {
        try {
            val name = getFileName(uri)

            player.stop()
            player.clearMediaItems()
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            player.playWhenReady = false

            if (isDeckA) {
                deckAName = name
                deckAError = ""
                deckAReady = true
                deckAPosition = 0L
                deckADuration = 0L
                seekA = 0f
            } else {
                deckBName = name
                deckBError = ""
                deckBReady = true
                deckBPosition = 0L
                deckBDuration = 0L
                seekB = 0f
            }

            Toast.makeText(
                context,
                "$name loaded",
                Toast.LENGTH_SHORT
            ).show()

        } catch (e: Exception) {
            val message = e.message ?: "Audio load failed"

            if (isDeckA) {
                deckAError = message
                deckAReady = false
            } else {
                deckBError = message
                deckBReady = false
            }
        }
    }

    val pickerA = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            loadAudio(deckA, uri, true)
        }
    }

    val pickerB = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            loadAudio(deckB, uri, false)
        }
    }

    DisposableEffect(deckA, deckB) {

        val listenerA = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    deckADuration = deckA.duration
                        .takeIf { it > 0 } ?: 0L
                }
                if (state == Player.STATE_ENDED) {
                    deckAPosition = 0L
                }
            }

            override fun onPlayerError(
                error: androidx.media3.common.PlaybackException
            ) {
                deckAError = error.message ?: "Deck A error"
                deckAReady = false
            }
        }

        val listenerB = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    deckBDuration = deckB.duration
                        .takeIf { it > 0 } ?: 0L
                }
                if (state == Player.STATE_ENDED) {
                    deckBPosition = 0L
                }
            }

            override fun onPlayerError(
                error: androidx.media3.common.PlaybackException
            ) {
                deckBError = error.message ?: "Deck B error"
                deckBReady = false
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

    LaunchedEffect(crossfader, volumeA, volumeB) {
        updateVolumes()
    }

    LaunchedEffect(deckA, deckB) {
        while (true) {
            if (!seekingA) {
                deckAPosition = deckA.currentPosition
                    .coerceAtLeast(0L)
                seekA = deckAPosition.toFloat()
            }

            if (!seekingB) {
                deckBPosition = deckB.currentPosition
                    .coerceAtLeast(0L)
                seekB = deckBPosition.toFloat()
            }

            delay(200)
        }
    }

    fun beatMatch() {
        val target = masterBpm.toFloatOrNull()
        val source = deckBBpm.toFloatOrNull()

        if (target == null || source == null ||
            target !in 40f..240f ||
            source !in 40f..240f
        ) {
            Toast.makeText(
                context,
                "BPM 40 से 240 के बीच डालें",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val speed = (target / source).coerceIn(0.5f, 2f)

        deckBSpeed = speed
        deckB.playbackParameters = PlaybackParameters(speed, 1f)

        Toast.makeText(
            context,
            "Deck B: ${"%.2f".format(speed)}x",
            Toast.LENGTH_SHORT
        ).show()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RemixBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = onBack) {
                Text("‹ Home", color = RemixPurple)
            }

            Text(
                "DJ GYAN SINGH",
                color = RemixGold,
                fontWeight = FontWeight.Bold
            )
        }

        Text(
            "DJ REMIX STUDIO",
            color = Color.White,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold
        )

        Text(
            "DUAL DECK • MIXER • BEAT MATCH",
            color = RemixGold
        )

        RemixDeckCard(
            title = "DECK A",
            fileName = deckAName,
            isReady = deckAReady,
            isPlaying = deckA.isPlaying,
            position = deckAPosition,
            duration = deckADuration,
            volume = volumeA,
            error = deckAError,
            onPick = { pickerA.launch(arrayOf("audio/*")) },
            onPlay = { deckA.play() },
            onPause = { deckA.pause() },
            onStop = {
                deckA.pause()
                deckA.seekTo(0L)
                deckAPosition = 0L
            },
            onSeek = {
                deckA.seekTo(it)
                deckAPosition = it
            },
            onVolumeChange = { volumeA = it }
        )

        RemixDeckCard(
            title = "DECK B",
            fileName = deckBName,
            isReady = deckBReady,
            isPlaying = deckB.isPlaying,
            position = deckBPosition,
            duration = deckBDuration,
            volume = volumeB,
            error = deckBError,
            onPick = { pickerB.launch(arrayOf("audio/*")) },
            onPlay = { deckB.play() },
            onPause = { deckB.pause() },
            onStop = {
                deckB.pause()
                deckB.seekTo(0L)
                deckBPosition = 0L
            },
            onSeek = {
                deckB.seekTo(it)
                deckBPosition = it
            },
            onVolumeChange = { volumeB = it }
        )

        RemixPanelCard("CROSSFADER") {

            Text(
                when {
                    crossfader < -0.5f -> "DECK A"
                    crossfader > 0.5f -> "DECK B"
                    else -> "CENTER MIX"
                },
                color = Color.White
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("A", color = RemixGold)
                Text("CENTER", color = Color.White)
                Text("B", color = RemixGold)
            }
        }

        RemixPanelCard("BPM / BEAT MATCH") {

            OutlinedTextField(
                value = masterBpm,
                onValueChange = {
                    masterBpm = it.filter(Char::isDigit).take(3)
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Master BPM") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number
                ),
                singleLine = true
            )

            OutlinedTextField(
                value = deckBBpm,
                onValueChange = {
                    deckBBpm = it.filter(Char::isDigit).take(3)
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Deck B BPM") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number
                ),
                singleLine = true
            )

            Button(
                onClick = ::beatMatch,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RemixPurple
                )
            ) {
                Text("MATCH BPM")
            }

            Text(
                "Deck A Speed: ${"%.2f".format(deckASpeed)}x",
                color = Color.White
            )

            Text(
                "Deck B Speed: ${"%.2f".format(deckBSpeed)}x",
                color = Color.White
            )

            TextButton(
                onClick = {
                    deckASpeed = 1f
                    deckBSpeed = 1f
                    deckA.playbackParameters = PlaybackParameters(1f, 1f)
                    deckB.playbackParameters = PlaybackParameters(1f, 1f)
                }
            ) {
                Text("RESET BOTH SPEEDS", color = RemixGold)
            }
        }

        Button(
            onClick = {
                if (deckAReady && deckBReady) {
                    deckA.play()
                    deckB.play()
                } else {
                    Toast.makeText(
                        context,
                        "पहले दोनों decks में audio load करें",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = RemixGold
            )
        ) {
            Text(
                "PLAY BOTH DECKS",
                color = Color.Black,
                fontWeight = FontWeight.Bold
            )
        }

        Button(
            onClick = {
                deckA.pause()
                deckB.pause()
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = RemixPurple
            )
        ) {
            Text("PAUSE BOTH DECKS")
        }

        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun RemixPanelCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = RemixPanel
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        ) {
            Text(
                title,
                color = RemixGold,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun RemixDeckCard(
    title: String,
    fileName: String,
    isReady: Boolean,
    isPlaying: Boolean,
    position: Long,
    duration: Long,
    volume: Float,
    error: String,
    onPick: () -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit
) {
    var sliderPosition by remember(title) {
        mutableFloatStateOf(0f)
    }
    var isSeeking by remember(title) {
        mutableStateOf(false)
    }

    LaunchedEffect(position, isSeeking) {
        if (!isSeeking) sliderPosition = position.toFloat()
    }

    RemixPanelCard(title) {

        Text(fileName, color = Color.White)

        Button(
            onClick = onPick,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = RemixPurple
            )
        ) {
            Text("SELECT AUDIO FILE")
        }

        if (error.isNotBlank()) {
            Text(error, color = Color(0xFFFF7777))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Button(
                onClick = onPlay,
                enabled = isReady && !isPlaying,
                modifier = Modifier.weight(1f)
            ) {
                Text("PLAY")
            }

            Button(
                onClick = onPause,
                enabled = isReady && isPlaying,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RemixGold
                )
            ) {
                Text("PAUSE", color = Color.Black)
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
            "${formatRemixTime(position)} / ${formatRemixTime(duration)}",
            color = Color.LightGray
        )

        Slider(
            value = sliderPosition.coerceIn(
                0f,
                duration.coerceAtLeast(1L).toFloat()
            ),
            onValueChange = {
                isSeeking = true
                sliderPosition = it
            },
            onValueChangeFinished = {
                onSeek(sliderPosition.toLong())
                isSeeking = false
            },
            valueRange = 0f..duration.coerceAtLeast(1L).toFloat(),
            enabled = isReady && duration > 0L,
            colors = SliderDefaults.colors(
                thumbColor = RemixGold,
                activeTrackColor = RemixPurple
            )
        )

        Text(
            "VOLUME ${(volume * 100).toInt()}%",
            color = Color.White
        )

        Slider(
            value = volume,
            onValueChange = onVolumeChange,
            valueRange = 0f..1f,
            enabled = isReady,
            colors = SliderDefaults.colors(
                thumbColor = RemixGold,
                activeTrackColor = RemixPurple
            )
        )
    }
}

private fun formatRemixTime(milliseconds: Long): String {
    val seconds = (milliseconds / 1000L).coerceAtLeast(0L)
    return "%02d:%02d".format(seconds / 60L, seconds % 60L)
}
