
package com.djgyansingh.videomasterai.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay
import java.util.Locale

private val AudioBg = Color(0xFF100B1D)
private val AudioCard = Color(0xFF211832)
private val AudioPurple = Color(0xFF8B5CF6)
private val AudioGold = Color(0xFFFFC857)
private val AudioMuted = Color(0xFFB8ADC9)

private data class AudioEditorItem(
    val id: String,
    val name: String,
    val uri: Uri
)

@Composable
fun ProAudioEditorScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current

    val player = remember {
        ExoPlayer.Builder(context.applicationContext).build()
    }

    val audioItems = remember {
        mutableStateListOf<AudioEditorItem>()
    }

    var selectedId by remember { mutableStateOf<String?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var currentPosition by remember { mutableIntStateOf(0) }
    var duration by remember { mutableIntStateOf(0) }
    var volume by remember { mutableFloatStateOf(1f) }
    var speed by remember { mutableFloatStateOf(1f) }
    var fadeIn by remember { mutableFloatStateOf(0f) }
    var fadeOut by remember { mutableFloatStateOf(0f) }
    var isMuted by remember { mutableStateOf(false) }
    var playerError by remember { mutableStateOf<String?>(null) }

    val selectedItem = audioItems.firstOrNull { it.id == selectedId }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )

                val name = runCatching {
                    context.contentResolver.query(
                        uri,
                        arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                        null,
                        null,
                        null
                    )?.use { cursor ->
                        val index = cursor.getColumnIndex(
                            android.provider.OpenableColumns.DISPLAY_NAME
                        )
                        if (cursor.moveToFirst() && index >= 0) {
                            cursor.getString(index)
                        } else null
                    }
                }.getOrNull() ?: "Audio ${audioItems.size + 1}"

                val item = AudioEditorItem(
                    id = java.util.UUID.randomUUID().toString(),
                    name = name,
                    uri = uri
                )

                audioItems.add(item)
                selectedId = item.id

                player.stop()
                player.clearMediaItems()
                player.setMediaItem(MediaItem.fromUri(uri))
                player.prepare()

                currentPosition = 0
                duration = 0
                playerError = null

                Toast.makeText(
                    context,
                    "Audio imported successfully",
                    Toast.LENGTH_SHORT
                ).show()
            } catch (error: Exception) {
                Toast.makeText(
                    context,
                    "Audio import failed: ${error.localizedMessage}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                duration = player.duration
                    .takeIf { it > 0L }
                    ?.coerceAtMost(Int.MAX_VALUE.toLong())
                    ?.toInt() ?: 0
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                isPlaying = false
                playerError = error.localizedMessage ?: "Unable to play this audio"
            }
        }

        player.addListener(listener)

        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(player) {
        while (true) {
            if (player.isPlaying) {
                currentPosition = player.currentPosition
                    .coerceAtMost(Int.MAX_VALUE.toLong())
                    .toInt()
            }
            delay(250)
        }
    }

    LaunchedEffect(volume, isMuted) {
        player.volume = if (isMuted) 0f else volume.coerceIn(0f, 1.5f)
    }

    LaunchedEffect(speed) {
        player.setPlaybackSpeed(speed.coerceIn(0.5f, 2f))
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = AudioBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "PRO AUDIO EDITOR",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "DJ GYAN SINGH • AUDIO STUDIO",
                        color = AudioGold,
                        fontSize = 10.sp
                    )
                }

                Icon(
                    Icons.Default.GraphicEq,
                    contentDescription = null,
                    tint = AudioPurple,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = { audioPicker.launch(arrayOf("audio/*")) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AudioPurple
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.MusicNote, contentDescription = null)
                Text(
                    "  IMPORT AUDIO",
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(14.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = AudioCard
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "AUDIO PREVIEW",
                        color = AudioGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )

                    Text(
                        selectedItem?.name ?: "Import an audio file to begin",
                        color = Color.White,
                        fontWeight = FontWeight.Medium
                    )

                    Slider(
                        value = currentPosition.toFloat().coerceIn(
                            0f,
                            duration.coerceAtLeast(1).toFloat()
                        ),
                        onValueChange = {
                            currentPosition = it.toInt()
                        },
                        onValueChangeFinished = {
                            player.seekTo(currentPosition.toLong())
                        },
                        valueRange = 0f..duration.coerceAtLeast(1).toFloat(),
                        enabled = duration > 0
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            formatAudioTime(currentPosition.toLong()),
                            color = AudioMuted,
                            fontSize = 11.sp
                        )
                        Text(
                            formatAudioTime(duration.toLong()),
                            color = AudioMuted,
                            fontSize = 11.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (player.isPlaying) {
                                    player.pause()
                                } else if (selectedItem != null) {
                                    player.play()
                                }
                            },
                            enabled = selectedItem != null,
                            modifier = Modifier
                                .size(58.dp)
                                .background(
                                    AudioPurple,
                                    RoundedCornerShape(50)
                                )
                        ) {
                            Icon(
                                if (isPlaying) Icons.Default.Pause
                                else Icons.Default.PlayArrow,
                                contentDescription = "Play or pause",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    playerError?.let {
                        Text(
                            it,
                            color = Color(0xFFFF7777),
                            fontSize = 12.sp
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Text(
                "AUDIO LIBRARY  (${audioItems.size})",
                color = AudioGold,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )

            Spacer(Modifier.height(8.dp))

            if (audioItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(
                            AudioCard,
                            RoundedCornerShape(14.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No audio imported yet",
                        color = AudioMuted
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = audioItems,
                        key = { it.id }
                    ) { item ->
                        val selected = item.id == selectedId

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) {
                                    AudioPurple.copy(alpha = 0.25f)
                                } else {
                                    AudioCard
                                }
                            ),
                            shape = RoundedCornerShape(12.dp),
                            onClick = {
                                selectedId = item.id
                                player.stop()
                                player.setMediaItem(
                                    MediaItem.fromUri(item.uri)
                                )
                                player.prepare()
                                currentPosition = 0
                                duration = 0
                                playerError = null
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.MusicNote,
                                    contentDescription = null,
                                    tint = AudioGold
                                )

                                Text(
                                    item.name,
                                    color = Color.White,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 10.dp),
                                    maxLines = 1
                                )

                                if (selected) {
                                    Text(
                                        "SELECTED",
                                        color = AudioGold,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        if (selected) {
                                            player.stop()
                                            player.clearMediaItems()
                                            selectedId = null
                                            currentPosition = 0
                                            duration = 0
                                        }
                                        audioItems.remove(item)
                                    }
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Remove audio",
                                        tint = Color(0xFFFF7777)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = AudioCard
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.VolumeUp,
                            contentDescription = null,
                            tint = AudioGold
                        )
                        Text(
                            "  MASTER VOLUME  ${(volume * 100).toInt()}%",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }

                    Slider(
                        value = volume,
                        onValueChange = { volume = it },
                        valueRange = 0f..1.5f
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { isMuted = !isMuted }) {
                            Text(
                                if (isMuted) "UNMUTE" else "MUTE",
                                color = AudioGold
                            )
                        }

                        Text(
                            if (isMuted) "Muted" else "Audio enabled",
                            color = AudioMuted,
                            fontSize = 11.sp
                        )
                    }

                    Divider(color = Color.White.copy(alpha = 0.12f))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Speed,
                            contentDescription = null,
                            tint = AudioGold
                        )
                        Text(
                            "  PLAYBACK SPEED  ${String.format(Locale.US, "%.2fx", speed)}",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }

                    Slider(
                        value = speed,
                        onValueChange = { speed = it },
                        valueRange = 0.5f..2f
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("0.5x", color = AudioMuted, fontSize = 10.sp)
                        Text("1.0x", color = AudioMuted, fontSize = 10.sp)
                        Text("2.0x", color = AudioMuted, fontSize = 10.sp)
                    }

                    Divider(color = Color.White.copy(alpha = 0.12f))

                    Text(
                        "FADE CONTROLS",
                        color = AudioGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )

                    Text(
                        "Fade In  ${fadeIn.toInt()} sec",
                        color = Color.White,
                        fontSize = 12.sp
                    )
                    Slider(
                        value = fadeIn,
                        onValueChange = { fadeIn = it },
                        valueRange = 0f..10f
                    )

                    Text(
                        "Fade Out  ${fadeOut.toInt()} sec",
                        color = Color.White,
                        fontSize = 12.sp
                    )
                    Slider(
                        value = fadeOut,
                        onValueChange = { fadeOut = it },
                        valueRange = 0f..10f
                    )

                    Text(
                        "Fade values are editing controls; they are not yet rendered into an exported audio file.",
                        color = AudioMuted,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

private fun formatAudioTime(milliseconds: Long): String {
    val safeMs = milliseconds.coerceAtLeast(0L)
    val totalSeconds = safeMs / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
