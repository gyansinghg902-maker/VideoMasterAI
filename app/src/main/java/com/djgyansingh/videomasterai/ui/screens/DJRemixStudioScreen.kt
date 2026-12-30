
package com.djgyansingh.videomasterai.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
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
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.djgyansingh.videomasterai.ui.screens.remix.RemixAudioRecorder
import com.djgyansingh.videomasterai.ui.screens.remix.RemixLiveFxEngine
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val RemixBackground = Color(0xFF100B1D)
private val RemixCard = Color(0xFF211832)
private val RemixPurple = Color(0xFF8B5CF6)
private val RemixGold = Color(0xFFD6B66A)
private val RemixText = Color(0xFFF5F0FF)

@Composable
fun DJRemixStudioScreen(onBack: () -> Unit = {}) {

    val context = LocalContext.current
    val appContext = context.applicationContext

    val deckA = remember(appContext) {
        ExoPlayer.Builder(appContext).build()
    }

    val deckB = remember(appContext) {
        ExoPlayer.Builder(appContext).build()
    }

    val deckAFx = remember(deckA) {
        RemixLiveFxEngine(deckA.audioSessionId)
    }

    val deckBFx = remember(deckB) {
        RemixLiveFxEngine(deckB.audioSessionId)
    }

    var trackA by remember { mutableStateOf("No track selected") }
    var trackB by remember { mutableStateOf("No track selected") }

    var errorA by remember { mutableStateOf("") }
    var errorB by remember { mutableStateOf("") }

    var readyA by remember { mutableStateOf(false) }
    var readyB by remember { mutableStateOf(false) }

    var isPlayingA by remember { mutableStateOf(false) }
    var isPlayingB by remember { mutableStateOf(false) }

    var positionA by remember { mutableLongStateOf(0L) }
    var positionB by remember { mutableLongStateOf(0L) }

    var durationA by remember { mutableLongStateOf(0L) }
    var durationB by remember { mutableLongStateOf(0L) }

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

    // Deck A FX states
    var fxEnabledA by remember { mutableStateOf(true) }
    var bassA by remember { mutableFloatStateOf(0f) }
    var trebleA by remember { mutableFloatStateOf(50f) }
    var loudnessA by remember { mutableFloatStateOf(0f) }
    var reverbA by remember { mutableFloatStateOf(0f) }
    var virtualizerA by remember { mutableFloatStateOf(0f) }

    // Deck B FX states
    var fxEnabledB by remember { mutableStateOf(true) }
    var bassB by remember { mutableFloatStateOf(0f) }
    var trebleB by remember { mutableFloatStateOf(50f) }
    var loudnessB by remember { mutableFloatStateOf(0f) }
    var reverbB by remember { mutableFloatStateOf(0f) }
    var virtualizerB by remember { mutableFloatStateOf(0f) }

    fun updateVolumes() {
        val normalized =
            ((crossfader + 1f) / 2f).coerceIn(0f, 1f)

        val angle = normalized * (PI.toFloat() / 2f)

        deckA.volume =
            (volumeA * cos(angle)).coerceIn(0f, 1f)

        deckB.volume =
            (volumeB * sin(angle)).coerceIn(0f, 1f)
    }

    fun loadTrack(
        player: ExoPlayer,
        uri: Uri,
        isA: Boolean
    ) {
        try {
            val name = getRemixFileName(context, uri)

            if (isA) {
                readyA = false
                isPlayingA = false
                errorA = ""
                trackA = name
                positionA = 0L
                durationA = 0L
                seekA = 0f
            } else {
                readyB = false
                isPlayingB = false
                errorB = ""
                trackB = name
                positionB = 0L
                durationB = 0L
                seekB = 0f
            }

            player.pause()
            player.stop()
            player.clearMediaItems()
            player.setMediaItem(MediaItem.fromUri(uri))
            player.playWhenReady = false
            player.prepare()

        } catch (e: Exception) {
            if (isA) {
                errorA = e.message ?: "Deck A load failed"
            } else {
                errorB = e.message ?: "Deck B load failed"
            }
        }
    }

    val pickerA = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            loadTrack(deckA, it, true)
        }
    }

    val pickerB = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            loadTrack(deckB, it, false)
        }
    }

    DisposableEffect(deckA, deckB) {

        val listenerA = object : Player.Listener {

            override fun onPlaybackStateChanged(state: Int) {
                readyA = state == Player.STATE_READY

                if (readyA) {
                    durationA = deckA.duration.coerceAtLeast(0L)
                }

                if (state == Player.STATE_ENDED) {
                    positionA = 0L
                    seekA = 0f
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                isPlayingA = isPlaying
            }

            override fun onPlayerError(
                error: androidx.media3.common.PlaybackException
            ) {
                readyA = false
                errorA = error.message ?: "Deck A playback error"
            }
        }

        val listenerB = object : Player.Listener {

            override fun onPlaybackStateChanged(state: Int) {
                readyB = state == Player.STATE_READY

                if (readyB) {
                    durationB = deckB.duration.coerceAtLeast(0L)
                }

                if (state == Player.STATE_ENDED) {
                    positionB = 0L
                    seekB = 0f
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                isPlayingB = isPlaying
            }

            override fun onPlayerError(
                error: androidx.media3.common.PlaybackException
            ) {
                readyB = false
                errorB = error.message ?: "Deck B playback error"
            }
        }

        deckA.addListener(listenerA)
        deckB.addListener(listenerB)

        onDispose {
            deckA.removeListener(listenerA)
            deckB.removeListener(listenerB)

            runCatching { deckAFx.release() }
            runCatching { deckBFx.release() }

            runCatching { deckA.release() }
            runCatching { deckB.release() }
        }
    }

    LaunchedEffect(deckA, deckB) {
        while (true) {
            if (!seekingA && readyA) {
                positionA = deckA.currentPosition.coerceAtLeast(0L)
                seekA = positionA.toFloat()
            }

            if (!seekingB && readyB) {
                positionB = deckB.currentPosition.coerceAtLeast(0L)
                seekB = positionB.toFloat()
            }

            delay(200)
        }
    }

    LaunchedEffect(crossfader, volumeA, volumeB) {
        updateVolumes()
    }

    // Apply Deck A FX
    LaunchedEffect(
        fxEnabledA, bassA, trebleA,
        loudnessA, reverbA, virtualizerA
    ) {
        deckAFx.setEnabled(fxEnabledA)
        if (fxEnabledA) {
            deckAFx.setBass(bassA.toInt())
            deckAFx.setTreble(trebleA.toInt())
            deckAFx.setLoudness(loudnessA.toInt())
            deckAFx.setReverb(reverbA.toInt())
            deckAFx.setVirtualizer(virtualizerA.toInt())
        }
    }

    // Apply Deck B FX
    LaunchedEffect(
        fxEnabledB, bassB, trebleB,
        loudnessB, reverbB, virtualizerB
    ) {
        deckBFx.setEnabled(fxEnabledB)
        if (fxEnabledB) {
            deckBFx.setBass(bassB.toInt())
            deckBFx.setTreble(trebleB.toInt())
            deckBFx.setLoudness(loudnessB.toInt())
            deckBFx.setReverb(reverbB.toInt())
            deckBFx.setVirtualizer(virtualizerB.toInt())
        }
    }

    fun playDeck(player: ExoPlayer, ready: Boolean) {
        if (!ready) return

        if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0L)
        }

        player.play()
    }

    fun beatMatch() {
        val master = masterBpm.toFloatOrNull()
        val source = deckBBpm.toFloatOrNull()

        if (
            master == null ||
            source == null ||
            master !in 40f..240f ||
            source !in 40f..240f
        ) {
            Toast.makeText(
                context,
                "BPM 40 से 240 के बीच डालें",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (!readyB) {
            Toast.makeText(
                context,
                "पहले Deck B में audio load करें",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val speed = (master / source).coerceIn(0.5f, 2f)

        deckB.playbackParameters =
            PlaybackParameters(speed, 1f)

        deckBSpeed = speed
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RemixBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = onBack) {
                Text("‹ HOME", color = RemixPurple)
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
            "DUAL DECK • MIXER • BPM • LIVE FX",
            color = RemixGold
        )

        RemixDeckCard(
            title = "DECK A",
            trackName = trackA,
            isReady = readyA,
            isPlaying = isPlayingA,
            error = errorA,
            position = positionA,
            duration = durationA,
            seekPosition = seekA,
            volume = volumeA,
            onSeeking = { seekingA = it },
            onSeekPosition = { seekA = it },
            onVolumeChange = { volumeA = it },
            onLoad = { pickerA.launch(arrayOf("audio/*")) },
            onPlay = { playDeck(deckA, readyA) },
            onPause = { deckA.pause() },
            onStop = {
                deckA.pause()
                deckA.seekTo(0L)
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
            isPlaying = isPlayingB,
            error = errorB,
            position = positionB,
            duration = durationB,
            seekPosition = seekB,
            volume = volumeB,
            onSeeking = { seekingB = it },
            onSeekPosition = { seekB = it },
            onVolumeChange = { volumeB = it },
            onLoad = { pickerB.launch(arrayOf("audio/*")) },
            onPlay = { playDeck(deckB, readyB) },
            onPause = { deckB.pause() },
            onStop = {
                deckB.pause()
                deckB.seekTo(0L)
            },
            onSeek = {
                deckB.seekTo(it)
                positionB = it
            }
        )

        RemixPanelCard("CROSSFADER") {

            Text(
                when {
                    crossfader < -0.5f -> "DECK A"
                    crossfader > 0.5f -> "DECK B"
                    else -> "CENTER MIX"
                },
                color = RemixText
            )

            Slider(
                value = crossfader,
                onValueChange = { crossfader = it },
                valueRange = -1f..1f
            )

            Text("MASTER VOLUME A", color = RemixText)

            Slider(
                value = volumeA,
                onValueChange = { volumeA = it },
                valueRange = 0f..1f
            )

            Text("MASTER VOLUME B", color = RemixText)

            Slider(
                value = volumeB,
                onValueChange = { volumeB = it },
                valueRange = 0f..1f
            )
        }

        RemixPanelCard("BPM / BEAT MATCH") {

            OutlinedTextField(
                value = masterBpm,
                onValueChange = {
                    masterBpm = it.filter(Char::isDigit).take(3)
                },
                label = { Text("Master BPM") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = deckBBpm,
                onValueChange = {
                    deckBBpm = it.filter(Char::isDigit).take(3)
                },
                label = { Text("Deck B BPM") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = ::beatMatch,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("MATCH BPM")
            }

            Text(
                "Deck A Speed: ${"%.2f".format(deckASpeed)}x",
                color = RemixText
            )

            Text(
                "Deck B Speed: ${"%.2f".format(deckBSpeed)}x",
                color = RemixGold
            )

            TextButton(
                onClick = {
                    deckA.playbackParameters =
                        PlaybackParameters(1f, 1f)

                    deckB.playbackParameters =
                        PlaybackParameters(1f, 1f)

                    deckASpeed = 1f
                    deckBSpeed = 1f
                }
            ) {
                Text("RESET BOTH SPEEDS", color = RemixGold)
            }
        }

        // REAL LIVE FX CONTROLS
        RemixPanelCard("LIVE FX • DECK A") {

            FxControls(
                enabled = fxEnabledA,
                onEnabledChange = { fxEnabledA = it },
                bass = bassA,
                onBassChange = { bassA = it },
                treble = trebleA,
                onTrebleChange = { trebleA = it },
                loudness = loudnessA,
                onLoudnessChange = { loudnessA = it },
                reverb = reverbA,
                onReverbChange = { reverbA = it },
                virtualizer = virtualizerA,
                onVirtualizerChange = { virtualizerA = it }
            )
        }

        RemixPanelCard("LIVE FX • DECK B") {

            FxControls(
                enabled = fxEnabledB,
                onEnabledChange = { fxEnabledB = it },
                bass = bassB,
                onBassChange = { bassB = it },
                treble = trebleB,
                onTrebleChange = { trebleB = it },
                loudness = loudnessB,
                onLoudnessChange = { loudnessB = it },
                reverb = reverbB,
                onReverbChange = { reverbB = it },
                virtualizer = virtualizerB,
                onVirtualizerChange = { virtualizerB = it }
            )
        }

        RemixRecordingControls()

        RemixPanelCard("MASTER CONTROLS") {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {

                Button(
                    onClick = {
                        if (readyA && readyB) {
                            playDeck(deckA, true)
                            playDeck(deckB, true)
                        } else {
                            Toast.makeText(
                                context,
                                "पहले दोनों decks में audio load करें",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("PLAY BOTH")
                }

                Button(
                    onClick = {
                        deckA.pause()
                        deckB.pause()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("PAUSE BOTH")
                }
            }

            Button(
                onClick = {
                    deckA.pause()
                    deckB.pause()

                    deckA.seekTo(0L)
                    deckB.seekTo(0L)

                    positionA = 0L
                    positionB = 0L
                    seekA = 0f
                    seekB = 0f

                    deckA.playbackParameters =
                        PlaybackParameters(1f, 1f)

                    deckB.playbackParameters =
                        PlaybackParameters(1f, 1f)

                    deckASpeed = 1f
                    deckBSpeed = 1f
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("RESET PLAYBACK")
            }
        }
    }
}

@Composable
private fun FxControls(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    bass: Float,
    onBassChange: (Float) -> Unit,
    treble: Float,
    onTrebleChange: (Float) -> Unit,
    loudness: Float,
    onLoudnessChange: (Float) -> Unit,
    reverb: Float,
    onReverbChange: (Float) -> Unit,
    virtualizer: Float,
    onVirtualizerChange: (Float) -> Unit
) {

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("EFFECTS", color = RemixText)

        Switch(
            checked = enabled,
            onCheckedChange = onEnabledChange
        )
    }

    FxSlider("BASS BOOST", bass, onBassChange, enabled)
    FxSlider("TREBLE", treble, onTrebleChange, enabled)
    FxSlider("LOUDNESS", loudness, onLoudnessChange, enabled)
    FxSlider("REVERB", reverb, onReverbChange, enabled)
    FxSlider("STEREO WIDTH", virtualizer, onVirtualizerChange, enabled)
}

@Composable
private fun FxSlider(
    title: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    enabled: Boolean
) {
    Text(
        "$title • ${value.toInt()}%",
        color = RemixText
    )

    Slider(
        value = value.coerceIn(0f, 100f),
        onValueChange = onValueChange,
        valueRange = 0f..100f,
        enabled = enabled
    )
}

@Composable
private fun RemixDeckCard(
    title: String,
    trackName: String,
    isReady: Boolean,
    isPlaying: Boolean,
    error: String,
    position: Long,
    duration: Long,
    seekPosition: Float,
    volume: Float,
    onSeeking: (Boolean) -> Unit,
    onSeekPosition: (Float) -> Unit,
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

    LaunchedEffect(seekPosition) {
        sliderPosition = seekPosition
    }

    RemixPanelCard(title) {

        Text(trackName, color = RemixText)

        Text(
            if (isReady) "READY" else "NOT READY",
            color = if (isReady) RemixGold else Color.LightGray
        )

        if (error.isNotBlank()) {
            Text(error, color = Color(0xFFFF7777))
        }

        Button(
            onClick = onLoad,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("SELECT AUDIO FILE")
        }

        Text(
            "${formatRemixTime(position)} / ${formatRemixTime(duration)}",
            color = RemixText
        )

        val safeDuration = duration.coerceAtLeast(1L).toFloat()

        Slider(
            value = sliderPosition.coerceIn(0f, safeDuration),
            onValueChange = {
                onSeeking(true)
                sliderPosition = it
                onSeekPosition(it)
            },
            onValueChangeFinished = {
                onSeek(
                    sliderPosition.toLong().coerceIn(
                        0L,
                        duration.coerceAtLeast(0L)
                    )
                )
                onSeeking(false)
            },
            valueRange = 0f..safeDuration,
            enabled = isReady && duration > 0L
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
            "VOLUME ${(volume * 100).toInt()}%",
            color = RemixText
        )

        Slider(
            value = volume,
            onValueChange = onVolumeChange,
            valueRange = 0f..1f,
            enabled = isReady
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
                title,
                color = RemixGold,
                fontWeight = FontWeight.Bold
            )

            content()
        }
    }
}

@Composable
private fun RemixRecordingControls() {

    val context = LocalContext.current

    var recorder by remember {
        mutableStateOf<RemixAudioRecorder?>(null)
    }

    var isRecording by remember {
        mutableStateOf(false)
    }

    var recordingPath by remember {
        mutableStateOf("")
    }

    val currentRecorder by rememberUpdatedState(recorder)

    fun startRecording() {
        try {
            val baseDir =
                context.getExternalFilesDir(Environment.DIRECTORY_MUSIC)
                    ?: context.filesDir

            val musicDir = File(baseDir, "DJRemixRecordings")

            if (!musicDir.exists() && !musicDir.mkdirs()) {
                error("Recording folder could not be created")
            }

            val output = File(
                musicDir,
                "DJ_Remix_${System.currentTimeMillis()}.wav"
            )

            val newRecorder = RemixAudioRecorder(output)
            newRecorder.start()

            recorder = newRecorder
            isRecording = true
            recordingPath = output.absolutePath

            Toast.makeText(
                context,
                "Recording started",
                Toast.LENGTH_SHORT
            ).show()

        } catch (e: Exception) {
            recorder?.release()
            recorder = null
            isRecording = false

            Toast.makeText(
                context,
                "Recording failed: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->

        if (granted) {
            startRecording()
        } else {
            Toast.makeText(
                context,
                "Microphone permission required",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            currentRecorder?.release()
        }
    }

    RemixPanelCard("AUDIO RECORDING") {

        Text(
            if (isRecording) "● RECORDING" else "READY TO RECORD",
            color = if (isRecording) {
                Color(0xFFFF5555)
            } else {
                RemixGold
            },
            fontWeight = FontWeight.Bold
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            Button(
                onClick = {
                    val granted =
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED

                    if (granted) {
                        startRecording()
                    } else {
                        permissionLauncher.launch(
                            Manifest.permission.RECORD_AUDIO
                        )
                    }
                },
                enabled = !isRecording,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFB32645)
                )
            ) {
                Text("● RECORD")
            }

            Button(
                onClick = {
                    try {
                        val savedFile = recorder?.stop()

                        recorder?.release()
                        recorder = null
                        isRecording = false

                        if (savedFile != null) {
                            recordingPath = savedFile.absolutePath

                            Toast.makeText(
                                context,
                                "Saved: ${savedFile.name}",
                                Toast.LENGTH_LONG
                            ).show()
                        } else {
                            Toast.makeText(
                                context,
                                "No recording file saved",
                                Toast.LENGTH_LONG
                            ).show()
                        }

                    } catch (e: Exception) {
                        recorder?.release()
                        recorder = null
                        isRecording = false

                        Toast.makeText(
                            context,
                            "Save failed: ${e.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                },
                enabled = isRecording,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RemixPurple
                )
            ) {
                Text("■ STOP & SAVE")
            }
        }

        if (recordingPath.isNotBlank()) {
            Text(
                "Saved file: ${File(recordingPath).name}",
                color = RemixGold
            )
        }

        Text(
            "WAV • 44.1 kHz • Microphone recording",
            color = Color.LightGray,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

private fun getRemixFileName(
    context: Context,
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
                val index =
                    cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)

                if (index >= 0) {
                    name = cursor.getString(index) ?: name
                }
            }
        }
    }

    return name
}

private fun formatRemixTime(milliseconds: Long): String {

    val totalSeconds =
        milliseconds.coerceAtLeast(0L) / 1000L

    return "%02d:%02d".format(
        totalSeconds / 60L,
        totalSeconds % 60L
    )
}
