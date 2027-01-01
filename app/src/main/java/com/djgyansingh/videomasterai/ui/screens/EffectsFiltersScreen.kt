
@file:Suppress("DEPRECATION")

package com.djgyansingh.videomasterai.ui.screens

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

private val Purple = Color(0xFF8B5CF6)
private val Gold = Color(0xFFD6B66A)
private val Background = Color(0xFF100B1D)
private val Panel = Color(0xFF211832)

private data class FilterPreset(
    val name: String,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float
)

private val filters = listOf(
    FilterPreset("Original", 0f, 1f, 1f),
    FilterPreset("Bright", 0.12f, 1.08f, 1.08f),
    FilterPreset("Warm", 0.04f, 1.05f, 1.18f),
    FilterPreset("Cinema", -0.04f, 1.22f, 0.82f),
    FilterPreset("Vintage", 0.03f, 0.92f, 0.72f),
    FilterPreset("Vivid", 0.06f, 1.18f, 1.35f),
    FilterPreset("Mono", 0f, 1.12f, 0f)
)

@Composable
fun EffectsFiltersScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current

    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var videoName by remember { mutableStateOf("कोई वीडियो नहीं चुना गया") }

    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var saturation by remember { mutableFloatStateOf(1f) }
    var selectedFilter by remember { mutableStateOf("Original") }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }

            videoUri = uri
            videoName = uri.lastPathSegment
                ?.substringAfterLast('/')
                ?: "Selected video"

            brightness = 0f
            contrast = 1f
            saturation = 1f
            selectedFilter = "Original"
        }
    }

    fun reset() {
        brightness = 0f
        contrast = 1f
        saturation = 1f
        selectedFilter = "Original"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack) {
            Text("‹ Home", color = Purple)
        }

        Text(
            "Effects & Filters Studio",
            color = Color.White,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Button(
            onClick = {
                picker.launch(arrayOf("video/*"))
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Purple
            )
        ) {
            Text("वीडियो चुनें")
        }

        Text(videoName, color = Gold)

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp),
            colors = CardDefaults.cardColors(
                containerColor = Panel
            )
        ) {
            if (videoUri == null) {
                Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "वीडियो Preview",
                        color = Color.LightGray
                    )
                }
            } else {
                FilteredVideoPreview(
                    uri = videoUri!!,
                    brightness = brightness,
                    contrast = contrast,
                    saturation = saturation
                )
            }
        }

        Text(
            "FILTER PRESETS",
            color = Gold,
            fontWeight = FontWeight.Bold
        )

        filters.chunked(2).forEach { group ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                group.forEach { filter ->
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            brightness = filter.brightness
                            contrast = filter.contrast
                            saturation = filter.saturation
                            selectedFilter = filter.name
                        },
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (selectedFilter == filter.name) Gold
                            else Color.Gray
                        )
                    ) {
                        Text(
                            filter.name,
                            color = if (selectedFilter == filter.name)
                                Gold else Color.White
                        )
                    }
                }

                if (group.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        Text(
            "MANUAL COLOR ADJUSTMENTS",
            color = Gold,
            fontWeight = FontWeight.Bold
        )

        Adjustment(
            "Brightness",
            brightness,
            -0.5f..0.5f
        ) {
            brightness = it
            selectedFilter = "Custom"
        }

        Adjustment(
            "Contrast",
            contrast,
            0.5f..1.8f
        ) {
            contrast = it
            selectedFilter = "Custom"
        }

        Adjustment(
            "Saturation",
            saturation,
            0f..2f
        ) {
            saturation = it
            selectedFilter = "Custom"
        }

        OutlinedButton(
            onClick = { reset() },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Reset All Adjustments", color = Gold)
        }

        Card(
            colors = CardDefaults.cardColors(
                containerColor = Panel
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp)) {
                Text("Current Filter: $selectedFilter", color = Gold)
                Text(
                    "Brightness: ${"%.2f".format(brightness)}",
                    color = Color.White
                )
                Text(
                    "Contrast: ${"%.2f".format(contrast)}",
                    color = Color.White
                )
                Text(
                    "Saturation: ${"%.2f".format(saturation)}",
                    color = Color.White
                )
            }
        }

        Text(
            "Preview adjustments are applied to the video display. " +
                "Permanent export requires passing these values " +
                "to the Media3 export pipeline.",
            color = Color.LightGray,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun Adjustment(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, color = Color.White)
            Text(
                "%.2f".format(value),
                color = Gold
            )
        }

        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range
        )
    }
}

@Composable
private fun FilteredVideoPreview(
    uri: Uri,
    brightness: Float,
    contrast: Float,
    saturation: Float
) {
    val context = LocalContext.current

    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
            playWhenReady = false
        }
    }

    val renderEffect = remember(
        brightness,
        contrast,
        saturation
    ) {
        val b = brightness * 255f
        val c = contrast
        val offset = (0.5f - 0.5f * c) * 255f + b

        val matrix = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, offset,
                0f, c, 0f, 0f, offset,
                0f, 0f, c, 0f, offset,
                0f, 0f, 0f, 1f, 0f
            )
        )

        matrix.postConcat(
            ColorMatrix().apply {
                setSaturation(saturation)
            }
        )

        RenderEffect.createColorFilterEffect(
            ColorMatrixColorFilter(matrix)
        ).asComposeRenderEffect()
    }

    DisposableEffect(player) {
        onDispose {
            player.release()
        }
    }

    AndroidView(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                this.renderEffect = renderEffect
            },
        factory = { viewContext ->
            PlayerView(viewContext).apply {
                this.player = player
                useController = true
            }
        },
        update = {
            it.player = player
        }
    )
}
