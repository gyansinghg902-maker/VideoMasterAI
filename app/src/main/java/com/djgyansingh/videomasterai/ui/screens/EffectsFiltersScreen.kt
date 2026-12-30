package com.djgyansingh.videomasterai.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

private val EffectsPurple = Color(0xFF8B5CF6)
private val EffectsGold = Color(0xFFD6B66A)
private val EffectsBackground = Color(0xFF100B1D)
private val EffectsPanel = Color(0xFF211832)

private data class VideoFilterPreset(
    val name: String,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float
)

private val videoFilterPresets = listOf(
    VideoFilterPreset("Original", 0f, 1f, 1f),
    VideoFilterPreset("Bright", 0.12f, 1.08f, 1.08f),
    VideoFilterPreset("Warm", 0.04f, 1.05f, 1.18f),
    VideoFilterPreset("Cinema", -0.04f, 1.22f, 0.82f),
    VideoFilterPreset("Vintage", 0.03f, 0.92f, 0.72f),
    VideoFilterPreset("Vivid", 0.06f, 1.18f, 1.35f),
    VideoFilterPreset("Mono", 0f, 1.12f, 0f)
)

/**
 * Effects & Filters screen.
 *
 * This screen provides video selection, playback preview, preset selection,
 * and editable effect values. These values are UI controls only; rendering
 * them into an exported video requires connecting the project's Media3
 * Transformer export pipeline.
 */
@Composable
fun EffectsFiltersScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current

    var selectedVideo by remember { mutableStateOf<Uri?>(null) }
    var selectedVideoName by remember { mutableStateOf("कोई वीडियो नहीं चुना गया") }
    var selectedPreset by remember { mutableStateOf(videoFilterPresets.first()) }

    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var saturation by remember { mutableFloatStateOf(1f) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            selectedVideo = uri
            selectedVideoName = uri.lastPathSegment
                ?.substringAfterLast('/')
                ?.takeIf { it.isNotBlank() }
                ?: "Selected video"
            selectedPreset = videoFilterPresets.first()
            brightness = 0f
            contrast = 1f
            saturation = 1f
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EffectsBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        TextButton(onClick = onBack) {
            Text("‹ Home", color = EffectsPurple)
        }

        Text(
            text = "Effects & Filters",
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            style = androidx.compose.material3.MaterialTheme.typography.headlineMedium
        )
        Text(
            text = "वीडियो चुनें और अपने look के controls सेट करें",
            color = Color.LightGray
        )

        Spacer(Modifier.height(16.dp))

        Button(
            onClick = { videoPicker.launch(arrayOf("video/*")) },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = EffectsPurple)
        ) {
            Text("वीडियो चुनें")
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = selectedVideoName,
            color = EffectsGold,
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium
        )

        Spacer(Modifier.height(14.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = EffectsPanel)
        ) {
            val uri = selectedVideo
            if (uri == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("वीडियो preview यहाँ दिखाई देगा", color = Color.LightGray)
                }
            } else {
                VideoPreview(uri = uri)
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            "Filter Presets",
            color = EffectsGold,
            fontWeight = FontWeight.Bold,
            style = androidx.compose.material3.MaterialTheme.typography.titleLarge
        )
        Spacer(Modifier.height(8.dp))

        videoFilterPresets.chunked(2).forEach { rowPresets ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowPresets.forEach { preset ->
                    val isSelected = selectedPreset.name == preset.name
                    OutlinedButton(
                        onClick = {
                            selectedPreset = preset
                            brightness = preset.brightness
                            contrast = preset.contrast
                            saturation = preset.saturation
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (isSelected) EffectsGold else Color.White
                        ),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isSelected) EffectsGold else Color.Gray
                        )
                    ) {
                        Text(preset.name)
                    }
                }
                if (rowPresets.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        Spacer(Modifier.height(12.dp))
        Text(
            "Manual Adjustments",
            color = EffectsGold,
            fontWeight = FontWeight.Bold,
            style = androidx.compose.material3.MaterialTheme.typography.titleLarge
        )

        AdjustmentControl(
            title = "Brightness",
            valueText = String.format("%.2f", brightness),
            value = brightness,
            valueRange = -0.5f..0.5f,
            onValueChange = {
                brightness = it
                selectedPreset = videoFilterPresets.first()
            }
        )
        AdjustmentControl(
            title = "Contrast",
            valueText = String.format("%.2f", contrast),
            value = contrast,
            valueRange = 0.5f..1.8f,
            onValueChange = {
                contrast = it
                selectedPreset = videoFilterPresets.first()
            }
        )
        AdjustmentControl(
            title = "Saturation",
            valueText = String.format("%.2f", saturation),
            value = saturation,
            valueRange = 0f..2f,
            onValueChange = {
                saturation = it
                selectedPreset = videoFilterPresets.first()
            }
        )

        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = {
                selectedPreset = videoFilterPresets.first()
                brightness = 0f
                contrast = 1f
                saturation = 1f
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
        ) {
            Text("Reset adjustments")
        }

        Spacer(Modifier.height(12.dp))
        Text(
            "नोट: इस स्क्रीन में वीडियो चयन और playback preview काम करते हैं। " +
                "Preset और sliders अभी adjustment values सेट करते हैं; " +
                "वीडियो में effect स्थायी रूप से लगाने और export करने के लिए " +
                "इन्हें आपके Media3 Transformer export engine से जोड़ना बाकी है।",
            color = Color(0xFFFFD58A),
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun AdjustmentControl(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, color = Color.White, fontWeight = FontWeight.Medium)
            Text(valueText, color = EffectsGold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange
        )
    }
}

@Composable
private fun VideoPreview(uri: Uri) {
    val context = LocalContext.current
    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
            playWhenReady = false
        }
    }

    DisposableEffect(player) {
        onDispose { player.release() }
    }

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
}
