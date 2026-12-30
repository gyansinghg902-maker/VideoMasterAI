package com.djgyansingh.videomasterai.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

private val EditorPurple = Color(0xFF8B5CF6)
private val EditorGold = Color(0xFFD6B66A)
private val EditorBackground = Color(0xFF100B1D)
private val EditorPanel = Color(0xFF211832)

/**
 * Standalone video editor entry screen.
 *
 * This screen currently supports video selection and playback preview.
 * Real trimming, effects, multi-track editing and export must be connected
 * to the app's timeline/export engine before they can be advertised as working.
 */
@Composable
fun VideoEditorFeatureScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var selectedVideo by remember { mutableStateOf<Uri?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var trimStart by remember { mutableFloatStateOf(0f) }
    var trimEnd by remember { mutableFloatStateOf(100f) }
    var status by remember { mutableStateOf("वीडियो चुनकर एडिटिंग शुरू करें।") }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Some document providers do not grant persistable access.
            }
            selectedVideo = uri
            isPlaying = false
            trimStart = 0f
            trimEnd = 100f
            status = "वीडियो preview के लिए तैयार है।"
        }
    }

    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = false
        }
    }

    LaunchedEffect(selectedVideo) {
        player.stop()
        player.clearMediaItems()
        selectedVideo?.let { uri ->
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            status = "वीडियो लोड हो रहा है…"
        }
    }

    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> player.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.release()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EditorBackground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedButton(
                onClick = onBack,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = EditorGold)
            ) {
                Text("‹ वापस")
            }
            Text(
                text = "VIDEO EDITOR",
                color = EditorGold,
                style = MaterialTheme.typography.titleLarge
            )
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Black)
        ) {
            if (selectedVideo != null) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { viewContext ->
                        PlayerView(viewContext).apply {
                            this.player = player
                            useController = true
                        }
                    },
                    update = { it.player = player }
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("🎬", style = MaterialTheme.typography.displayLarge)
                    Text(
                        "अभी कोई वीडियो नहीं चुना गया",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "अपने फोन से वीडियो चुनें।",
                        color = Color.LightGray
                    )
                }
            }
        }

        Button(
            onClick = { videoPicker.launch(arrayOf("video/*")) },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = EditorPurple)
        ) {
            Text(if (selectedVideo == null) "वीडियो चुनें" else "दूसरा वीडियो चुनें")
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = EditorPanel)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("ट्रिम रेंज (Preview सेटिंग)", color = EditorGold)
                Text("शुरुआत: ${trimStart.toInt()}%", color = Color.White)
                Slider(
                    value = trimStart,
                    onValueChange = { value ->
                        trimStart = value.coerceAtMost(trimEnd)
                    },
                    valueRange = 0f..100f,
                    enabled = selectedVideo != null
                )
                Text("अंत: ${trimEnd.toInt()}%", color = Color.White)
                Slider(
                    value = trimEnd,
                    onValueChange = { value ->
                        trimEnd = value.coerceAtLeast(trimStart)
                    },
                    valueRange = 0f..100f,
                    enabled = selectedVideo != null
                )
                Text(
                    "नोट: ये trim handles अभी केवल स्क्रीन पर range दिखाते हैं; मूल वीडियो फ़ाइल नहीं काटते।",
                    color = Color.LightGray,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                modifier = Modifier.weight(1f),
                enabled = selectedVideo != null,
                onClick = {
                    if (player.isPlaying) {
                        player.pause()
                        isPlaying = false
                    } else {
                        player.play()
                        isPlaying = true
                    }
                },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
            ) {
                Text(if (isPlaying) "Pause" else "Play")
            }
            Button(
                modifier = Modifier.weight(1f),
                enabled = selectedVideo != null,
                onClick = {
                    player.pause()
                    isPlaying = false
                    status = "Export engine से जोड़ना बाकी है।"
                },
                colors = ButtonDefaults.buttonColors(containerColor = EditorPurple)
            ) {
                Text("Export")
            }
        }

        Text(
            text = status,
            color = Color.LightGray,
            style = MaterialTheme.typography.bodySmall
        )
    }
}
