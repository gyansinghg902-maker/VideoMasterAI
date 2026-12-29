
package com.djgyansingh.videomasterai.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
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

    var deckAError by remember {
        mutableStateOf("")
    }

    var deckBError by remember {
        mutableStateOf("")
    }

    var deckADuration by remember {
        mutableStateOf(0L)
    }

    var deckBDuration by remember {
        mutableStateOf(0L)
    }

    var deckAPosition by remember {
        mutableStateOf(0L)
    }

    var deckBPosition by remember {
        mutableStateOf(0L)
    }

    var volumeA by remember {
        mutableFloatStateOf(1f)
    }

    var volumeB by remember {
        mutableFloatStateOf(1f)
    }

    var crossfader by remember {
        mutableFloatStateOf(0f)
    }

    var masterBpm by remember {
        mutableStateOf("120")
    }

    var deckBBpm by remember {
        mutableStateOf("120")
    }

    var deckASpeed by remember {
        mutableFloatStateOf(1f)
    }

    var deckBSpeed by remember {
        mutableFloatStateOf(1f)
    }

    var isDeckAReady by remember {
        mutableStateOf(false)
    }

    var isDeckBReady by remember {
        mutableStateOf(false)
    }

    fun updateDeckVolumes() {
        val normalized = ((crossfader + 1f) / 2f)
            .coerceIn(0f, 1f)

        val angle = normalized * (PI.toFloat() / 2f)

        val gainA = cos(angle).coerceAtLeast(0f)
        val gainB = sin(angle).coerceAtLeast(0f)

        deckA.volume = (volumeA * gainA).coerceIn(0f, 1f)
        deckB.volume = (volumeB * gainB).coerceIn(0f, 1f)
    }

    fun loadAudio(
        player: ExoPlayer,
        uri: Uri,
        isDeckA: Boolean
    ) {
        try {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }

            val name = getRemixFileName(context, uri)

            player.stop()
            player.clearMediaItems()
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            player.playWhenReady = false

            if (isDeckA) {
                deckAName = name
                deckAError = ""
                deckAPosition = 0L
                deckADuration = 0L
                isDeckAReady = true
            } else {
                deckBName = name
                deckBError = ""
                deckBPosition = 0L
                deckBDuration = 0L
                isDeckBReady = true
            }

            Toast.makeText(
                context,
                "$name loaded",
                Toast.LENGTH_SHORT
            ).show()
        } catch (exception: Exception) {
            val message = exception.message
                ?: "Audio file load नहीं हुई।"

            if (isDeckA) {
                deckAError = message
            } else {
                deckBError = message
            }
        }
    }

    val pickerA = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            loadAudio(deckA, uri, true)
        }
    }

    val pickerB = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            loadAudio(deckB, uri, false)
        }
    }

    DisposableEffect(deckA, deckB) {

        val listenerA = object : Player.Listener {
            override fun onPlaybackStateChanged(
                playbackState: Int
            ) {
                if (playbackState == Player.STATE_READY) {
                    deckADuration = deckA.duration
                        .takeIf { it > 0L } ?: 0L
                }

                if (playbackState == Player.STATE_ENDED) {
                    deckAPosition = 0L
                }
            }

            override fun onPlayerError(
                error: androidx.media3.common.PlaybackException
            ) {
                deckAError = error.message
                    ?: "Deck A playback error"
            }
        }

        val listenerB = object : Player.Listener {
            override fun onPlaybackStateChanged(
                playbackState: Int
            ) {
                if (playbackState == Player.STATE_READY) {
                    deckBDuration = deckB.duration
                        .takeIf { it > 0L } ?: 0L
                }

                if (playbackState == Player.STATE_ENDED) {
                    deckBPosition = 0L
                }
            }

            override fun onPlayerError(
                error: androidx.media3.common.PlaybackException
            ) {
                deckBError = error.message
                    ?: "Deck B playback error"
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
        updateDeckVolumes()
    }

    LaunchedEffect(deckA, deckB) {
        while (true) {
            deckAPosition = if (deckA.isPlaying ||
                deckA.playbackState == Player.STATE_READY
            ) {
                deckA.currentPosition.coerceAtLeast(0L)
            } else {
                deckAPosition
            }

            deckBPosition = if (deckB.isPlaying ||
                deckB.playbackState == Player.STATE_READY
            ) {
                deckB.currentPosition.coerceAtLeast(0L)
            } else {
                deckBPosition
            }

            delay(300)
        }
    }

    fun applyBeatMatch() {
        val targetBpm = masterBpm.toFloatOrNull()
        val sourceBpm = deckBBpm.toFloatOrNull()

        if (
            targetBpm == null ||
            sourceBpm == null ||
            targetBpm !in 40f..240f ||
            sourceBpm !in 40f..240f
        ) {
            Toast.makeText(
                context,
                "BPM 40 से 240 के बीच डालें।",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val speed = (targetBpm / sourceBpm)
            .coerceIn(0.5f, 2f)

        deckBSpeed = speed

        deckB.playbackParameters = PlaybackParameters(
            speed,
            1f
        )

        Toast.makeText(
            context,
            "Deck B speed: ${"%.2f".format(speed)}x",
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
            TextButton(
                onClick = onBack
            ) {
                Text(
                    "‹ Home",
                    color = RemixPurple
                )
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
            color = RemixGold,
            style = MaterialTheme.typography.labelMedium
        )

        RemixDeckCard(
            title = "DECK A",
            fileName = deckAName,
            isReady = isDeckAReady,
            isPlaying = deckA.isPlaying,
            position = deckAPosition,
            duration = deckADuration,
            volume = volumeA,
            error = deckAError,
            onPick = {
                pickerA.launch(arrayOf("audio/*"))
            },
            onPlay = {
                if (isDeckAReady) deckA.play()
            },
            onPause = {
                deckA.pause()
            },
            onStop = {
                deckA.pause()
                deckA.seekTo(0L)
                deckAPosition = 0L
            },
            onSeek = {
                deckA.seekTo(it)
                deckAPosition = it
            },
            onVolumeChange = {
                volumeA = it
            }
        )

        RemixDeckCard(
            title = "DECK B",
            fileName = deckBName,
            isReady = isDeckBReady,
            isPlaying = deckB.isPlaying,
            position = deckBPosition,
            duration = deckBDuration,
            volume = volumeB,
            error = deckBError,
            onPick = {
                pickerB.launch(arrayOf("audio/*"))
            },
            onPlay = {
                if (isDeckBReady) deckB.play()
            },
            onPause = {
                deckB.pause()
            },
            onStop = {
                deckB.pause()
                deckB.seekTo(0L)
                deckBPosition = 0L
            },
            onSeek = {
                deckB.seekTo(it)
                deckBPosition = it
            },
            onVolumeChange = {
                volumeB = it
            }
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = RemixPanel
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                Text(
                    "CROSSFADER",
                    color = RemixGold,
                    fontWeight = FontWeight.Bold
                )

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
                    onValueChange = {
                        crossfader = it
                    },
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
                    Text("CENTER", color = Color.LightGray)
                    Text("B", color = RemixGold)
                }

                Text(
                    "Master output दोनों decks के crossfade और volume से नियंत्रित होता है।",
                    color = Color.LightGray,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = RemixPanel
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                Text(
                    "BPM / BEAT MATCH",
                    color = RemixGold,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = masterBpm,
                    onValueChange = {
                        masterBpm = it.filter(Char::isDigit).take(3)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text("Deck A / Master BPM")
                    },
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
                    label = {
                        Text("Deck B Original BPM")
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    singleLine = true
                )

                Button(
                    onClick = ::applyBeatMatch,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RemixPurple
                    )
                ) {
                    Text("Match Deck B to Master BPM")
                }

                Text(
                    "Deck B speed: ${"%.2f".format(deckBSpeed)}x",
                    color = Color.White
                )

                Text(
                    "Deck A speed: ${"%.2f".format(deckASpeed)}x",
                    color = Color.White
                )

                Text(
                    "Beat matching के लिए BPM manually डालें। Playback speed बदलने पर pitch भी बदल सकती है।",
                    color = Color.LightGray,
                    style = MaterialTheme.typography.bodySmall
                )

                TextButton(
                    onClick = {
                        deckASpeed = 1f
                        deckBSpeed = 1f

                        deckA.playbackParameters =
                            PlaybackParameters(1f, 1f)

                        deckB.playbackParameters =
                            PlaybackParameters(1f, 1f)
                    }
                ) {
                    Text(
                        "Reset Both Deck Speeds",
                        color = RemixGold
                    )
                }

package com.djgyansingh.videomasterai.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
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

    var deckAError by remember {
        mutableStateOf("")
    }

    var deckBError by remember {
        mutableStateOf("")
    }

    var deckADuration by remember {
        mutableStateOf(0L)
    }

    var deckBDuration by remember {
        mutableStateOf(0L)
    }

    var deckAPosition by remember {
        mutableStateOf(0L)
    }

    var deckBPosition by remember {
        mutableStateOf(0L)
    }

    var volumeA by remember {
        mutableFloatStateOf(1f)
    }

    var volumeB by remember {
        mutableFloatStateOf(1f)
    }

    var crossfader by remember {
        mutableFloatStateOf(0f)
    }

    var masterBpm by remember {
        mutableStateOf("120")
    }

    var deckBBpm by remember {
        mutableStateOf("120")
    }

    var deckASpeed by remember {
        mutableFloatStateOf(1f)
    }

    var deckBSpeed by remember {
        mutableFloatStateOf(1f)
    }

    var isDeckAReady by remember {
        mutableStateOf(false)
    }

    var isDeckBReady by remember {
        mutableStateOf(false)
    }

    fun updateDeckVolumes() {
        val normalized = ((crossfader + 1f) / 2f)
            .coerceIn(0f, 1f)

        val angle = normalized * (PI.toFloat() / 2f)

        val gainA = cos(angle).coerceAtLeast(0f)
        val gainB = sin(angle).coerceAtLeast(0f)

        deckA.volume = (volumeA * gainA).coerceIn(0f, 1f)
        deckB.volume = (volumeB * gainB).coerceIn(0f, 1f)
    }

    fun loadAudio(
        player: ExoPlayer,
        uri: Uri,
        isDeckA: Boolean
    ) {
        try {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }

            val name = getRemixFileName(context, uri)

            player.stop()
            player.clearMediaItems()
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            player.playWhenReady = false

            if (isDeckA) {
                deckAName = name
                deckAError = ""
                deckAPosition = 0L
                deckADuration = 0L
                isDeckAReady = true
            } else {
                deckBName = name
                deckBError = ""
                deckBPosition = 0L
                deckBDuration = 0L
                isDeckBReady = true
            }

            Toast.makeText(
                context,
                "$name loaded",
                Toast.LENGTH_SHORT
            ).show()
        } catch (exception: Exception) {
            val message = exception.message
                ?: "Audio file load नहीं हुई।"

            if (isDeckA) {
                deckAError = message
            } else {
                deckBError = message
            }
        }
    }

    val pickerA = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            loadAudio(deckA, uri, true)
        }
    }

    val pickerB = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            loadAudio(deckB, uri, false)
        }
    }

    DisposableEffect(deckA, deckB) {

        val listenerA = object : Player.Listener {
            override fun onPlaybackStateChanged(
                playbackState: Int
            ) {
                if (playbackState == Player.STATE_READY) {
                    deckADuration = deckA.duration
                        .takeIf { it > 0L } ?: 0L
                }

                if (playbackState == Player.STATE_ENDED) {
                    deckAPosition = 0L
                }
            }

            override fun onPlayerError(
                error: androidx.media3.common.PlaybackException
            ) {
                deckAError = error.message
                    ?: "Deck A playback error"
            }
        }

        val listenerB = object : Player.Listener {
            override fun onPlaybackStateChanged(
                playbackState: Int
            ) {
                if (playbackState == Player.STATE_READY) {
                    deckBDuration = deckB.duration
                        .takeIf { it > 0L } ?: 0L
                }

                if (playbackState == Player.STATE_ENDED) {
                    deckBPosition = 0L
                }
            }

            override fun onPlayerError(
                error: androidx.media3.common.PlaybackException
            ) {
                deckBError = error.message
                    ?: "Deck B playback error"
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
        updateDeckVolumes()
    }

    LaunchedEffect(deckA, deckB) {
        while (true) {
            deckAPosition = if (deckA.isPlaying ||
                deckA.playbackState == Player.STATE_READY
            ) {
                deckA.currentPosition.coerceAtLeast(0L)
            } else {
                deckAPosition
            }

            deckBPosition = if (deckB.isPlaying ||
                deckB.playbackState == Player.STATE_READY
            ) {
                deckB.currentPosition.coerceAtLeast(0L)
            } else {
                deckBPosition
            }

            delay(300)
        }
    }

    fun applyBeatMatch() {
        val targetBpm = masterBpm.toFloatOrNull()
        val sourceBpm = deckBBpm.toFloatOrNull()

        if (
            targetBpm == null ||
            sourceBpm == null ||
            targetBpm !in 40f..240f ||
            sourceBpm !in 40f..240f
        ) {
            Toast.makeText(
                context,
                "BPM 40 से 240 के बीच डालें।",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val speed = (targetBpm / sourceBpm)
            .coerceIn(0.5f, 2f)

        deckBSpeed = speed

        deckB.playbackParameters = PlaybackParameters(
            speed,
            1f
        )

        Toast.makeText(
            context,
            "Deck B speed: ${"%.2f".format(speed)}x",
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
            TextButton(
                onClick = onBack
            ) {
                Text(
                    "‹ Home",
                    color = RemixPurple
                )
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
            color = RemixGold,
            style = MaterialTheme.typography.labelMedium
        )

        RemixDeckCard(
            title = "DECK A",
            fileName = deckAName,
            isReady = isDeckAReady,
            isPlaying = deckA.isPlaying,
            position = deckAPosition,
            duration = deckADuration,
            volume = volumeA,
            error = deckAError,
            onPick = {
                pickerA.launch(arrayOf("audio/*"))
            },
            onPlay = {
                if (isDeckAReady) deckA.play()
            },
            onPause = {
                deckA.pause()
            },
            onStop = {
                deckA.pause()
                deckA.seekTo(0L)
                deckAPosition = 0L
            },
            onSeek = {
                deckA.seekTo(it)
                deckAPosition = it
            },
            onVolumeChange = {
                volumeA = it
            }
        )

        RemixDeckCard(
            title = "DECK B",
            fileName = deckBName,
            isReady = isDeckBReady,
            isPlaying = deckB.isPlaying,
            position = deckBPosition,
            duration = deckBDuration,
            volume = volumeB,
            error = deckBError,
            onPick = {
                pickerB.launch(arrayOf("audio/*"))
            },
            onPlay = {
                if (isDeckBReady) deckB.play()
            },
            onPause = {
                deckB.pause()
            },
            onStop = {
                deckB.pause()
                deckB.seekTo(0L)
                deckBPosition = 0L
            },
            onSeek = {
                deckB.seekTo(it)
                deckBPosition = it
            },
            onVolumeChange = {
                volumeB = it
            }
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = RemixPanel
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                Text(
                    "CROSSFADER",
                    color = RemixGold,
                    fontWeight = FontWeight.Bold
                )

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
                    onValueChange = {
                        crossfader = it
                    },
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
                    Text("CENTER", color = Color.LightGray)
                    Text("B", color = RemixGold)
                }

                Text(
                    "Master output दोनों decks के crossfade और volume से नियंत्रित होता है।",
                    color = Color.LightGray,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = RemixPanel
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                Text(
                    "BPM / BEAT MATCH",
                    color = RemixGold,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = masterBpm,
                    onValueChange = {
                        masterBpm = it.filter(Char::isDigit).take(3)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text("Deck A / Master BPM")
                    },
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
                    label = {
                        Text("Deck B Original BPM")
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    singleLine = true
                )

                Button(
                    onClick = ::applyBeatMatch,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RemixPurple
                    )
                ) {
                    Text("Match Deck B to Master BPM")
                }

                Text(
                    "Deck B speed: ${"%.2f".format(deckBSpeed)}x",
                    color = Color.White
                )

                Text(
                    "Deck A speed: ${"%.2f".format(deckASpeed)}x",
                    color = Color.White
                )

                Text(
                    "Beat matching के लिए BPM manually डालें। Playback speed बदलने पर pitch भी बदल सकती है।",
                    color = Color.LightGray,
                    style = MaterialTheme.typography.bodySmall
                )

                TextButton(
                    onClick = {
                        deckASpeed = 1f
                        deckBSpeed = 1f

                        deckA.playbackParameters =
                            PlaybackParameters(1f, 1f)

                        deckB.playbackParameters =
                            PlaybackParameters(1f, 1f)
                    }
                ) {
                    Text(
                        "Reset Both Deck Speeds",
                        color = RemixGold
                    )
                }
            }
        }

        Button(
            onClick = {
                if (isDeckAReady && isDeckBReady) {
                    deckA.play()
                    deckB.play()
                } else {
                    Toast.makeText(
                        context,
                        "पहले दोनों decks में audio load करें।",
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = RemixPanel
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {

            Text(
                title,
                color = RemixGold,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Text(
                fileName,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium
            )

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
                Text(
                    error,
                    color = Color(0xFFFF7777)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onPlay,
                    enabled = isReady && !isPlaying,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RemixPurple
                    )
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
                    Text(
                        "PAUSE",
                        color = Color.Black
                    )
                }

                Button(
                    onClick = onStop,
                    enabled = isReady,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF493A59)
                    )
                ) {
                    Text("STOP")
                }
            }

            Text(
                "${formatRemixTime(position)} / ${formatRemixTime(duration)}",
                color = Color.LightGray
            )

            Slider(
                value = position.toFloat().coerceIn(
                    0f,
                    duration.coerceAtLeast(1L).toFloat()
                ),
                onValueChange = {
                    // Seek is committed when the user releases the slider.
                },
                onValueChangeFinished = {},
                valueRange = 0f..duration.coerceAtLeast(1L).toFloat(),
                enabled = false,
                colors = SliderDefaults.colors(
                    disabledThumbColor = RemixGold,
                    disabledActiveTrackColor = RemixPurple
                )
            )

            Text(
                "Volume ${(volume * 100).toInt()}%",
                color = Color.White
            )

            Slider(
                value = volume,
                onValueChange = onVolumeChange,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = RemixGold,
                    activeTrackColor = RemixPurple
                )
            )
        }
    }
}

private fun getRemixFileName(
    context: Context,
    uri: Uri
): String {
    var result = "Selected audio"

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
                    result = cursor.getString(index)
                        ?: result
                }
            }
        }
    }

    return result
}

private fun formatRemixTime(
    milliseconds: Long
): String {
    val totalSeconds = (milliseconds / 1000L)
        .coerceAtLeast(0L)

    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L

    return "%02d:%02d".format(minutes, seconds)
}
￼Enter            }
        }

        Button(
            onClick = {
                if (isDeckAReady && isDeckBReady) {
                    deckA.play()
                    deckB.play()
                } else {
                    Toast.makeText(
                        context,
                        "पहले दोनों decks में audio load करें।",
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = RemixPanel
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {

            Text(
                title,
                color = RemixGold,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Text(
                fileName,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium
            )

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
                Text(
                    error,
                    color = Color(0xFFFF7777)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onPlay,
                    enabled = isReady && !isPlaying,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RemixPurple
                    )
                ) {
                    Text("PLAY")
                }

                Button(
                    onClick = onPause,
                    enabled = isReady && isPlaying,
                    modifier = Modifier.weight(1f),
