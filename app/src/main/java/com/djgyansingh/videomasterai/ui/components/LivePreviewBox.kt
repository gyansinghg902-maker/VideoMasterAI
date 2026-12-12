package com.djgyansingh.videomasterai.ui

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.net.Uri
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

data class ColorAdjustState(
    val brightness: Float = 0f,   // -100f .. +100f
    val contrast: Float = 1f,     // 0.5f .. 2.0f
    val saturation: Float = 1f    // 0f .. 2.0f
)

@Composable
fun LivePreviewBox(
    videoUri: Uri?,
    isPlaying: Boolean,
    seekToMs: Long?,
    colorAdjust: ColorAdjustState,
    overlayText: String,
    overlayTextColor: Color = Color.White,
    onPositionChanged: (Long) -> Unit,
    onDurationLoaded: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // टेक्स्ट को उंगली से खिसकाने (Drag) की पोज़िशन
    var textOffsetX by remember { mutableStateOf(0f) }
    var textOffsetY by remember { mutableStateOf(0f) }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
        }
    }

    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }

    // वीडियो URI बदलने पर प्लेयर लोड करना
    LaunchedEffect(videoUri) {
        if (videoUri != null) {
            exoPlayer.setMediaItem(MediaItem.fromUri(videoUri))
            exoPlayer.prepare()
        } else {
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
        }
    }

    // Play / Pause सिंक
    LaunchedEffect(isPlaying, videoUri) {
        if (videoUri != null) {
            exoPlayer.playWhenReady = isPlaying
        }
    }

    // टाइमलाइन स्क्रब करने पर प्लेयर को उसी मिलीसेकंड पर ले जाना
    LaunchedEffect(seekToMs) {
        if (seekToMs != null && videoUri != null) {
            exoPlayer.seekTo(seekToMs)
        }
    }

    // प्लेबैक के दौरान मौजूदा समय और कुल अवधि अपडेट करना
    LaunchedEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY && exoPlayer.duration > 0) {
                    onDurationLoaded(exoPlayer.duration)
                }
            }
        }
        exoPlayer.addListener(listener)

        while (true) {
            if (exoPlayer.duration > 0) {
                onDurationLoaded(exoPlayer.duration)
                onPositionChanged(exoPlayer.currentPosition.coerceAtLeast(0L))
            }
            delay(50L)
        }
    }

    // Brightness, Contrast और Saturation का ColorMatrix बनाना
    LaunchedEffect(colorAdjust, textureViewRef) {
        val tv = textureViewRef ?: return@LaunchedEffect
        val b = colorAdjust.brightness
        val c = colorAdjust.contrast
        val s = colorAdjust.saturation

        val invSat = 1f - s
        val lumR = 0.213f * invSat
        val lumG = 0.715f * invSat
        val lumB = 0.072f * invSat

        val satMatrix = ColorMatrix(
            floatArrayOf(
                lumR + s, lumG, lumB, 0f, 0f,
                lumR, lumG + s, lumB, 0f, 0f,
                lumR, lumG, lumB + s, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )

        val translate = (-0.5f * c + 0.5f) * 255f + b
        val contrastBrightnessMatrix = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, translate,
                0f, c, 0f, 0f, translate,
                0f, 0f, c, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        contrastBrightnessMatrix.postConcat(satMatrix)
        tv.setLayerPaint(android.graphics.Paint().apply {
            colorFilter = ColorMatrixColorFilter(contrastBrightnessMatrix)
        })
    }

    DisposableEffect(Unit) {
        onDispose {
            exoPlayer.release()
        }
    }

    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        if (videoUri != null) {
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).also { tv ->
                        textureViewRef = tv
                        exoPlayer.setVideoTextureView(tv)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // ड्रैग करने योग्य Text Layer (VN की तरह)
        if (overlayText.isNotBlank()) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(textOffsetX.roundToInt(), textOffsetY.roundToInt()) }
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            textOffsetX += dragAmount.x
                            textOffsetY += dragAmount.y
                        }
                    }
                    .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = overlayText,
                    color = overlayTextColor,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
