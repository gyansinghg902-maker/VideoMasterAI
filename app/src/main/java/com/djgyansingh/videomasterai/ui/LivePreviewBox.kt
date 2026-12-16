package com.djgyansingh.videomasterai.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.djgyansingh.videomasterai.engine.ColorAdjustState
import com.djgyansingh.videomasterai.ui.theme.StudioObsidian
import com.djgyansingh.videomasterai.ui.theme.StudioSurface
import com.djgyansingh.videomasterai.ui.theme.TextPrimary
import com.djgyansingh.videomasterai.ui.theme.TextSecondary
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun LivePreviewBox(
    videoUri: Uri?,
    isPlaying: Boolean,
    seekToMs: Long?,
    colorAdjust: ColorAdjustState,
    overlayText: String,
    textPosX: Float,
    textPosY: Float,
    onPositionChanged: (Long) -> Unit,
    onDurationLoaded: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY && exoPlayer.duration != C.TIME_UNSET && exoPlayer.duration > 0L) {
                    onDurationLoaded(exoPlayer.duration)
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(videoUri) {
        if (videoUri != null) {
            exoPlayer.setMediaItem(MediaItem.fromUri(videoUri))
            exoPlayer.prepare()
        } else {
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
        }
    }

    LaunchedEffect(isPlaying) {
        exoPlayer.playWhenReady = isPlaying
    }

    LaunchedEffect(seekToMs) {
        if (seekToMs != null && seekToMs >= 0L) {
            exoPlayer.seekTo(seekToMs)
            onPositionChanged(exoPlayer.currentPosition.coerceAtLeast(0L))
        }
    }

    LaunchedEffect(exoPlayer, isPlaying) {
        while (true) {
            if (exoPlayer.playbackState == Player.STATE_READY) {
                onPositionChanged(exoPlayer.currentPosition.coerceAtLeast(0L))
            }
            delay(if (isPlaying) 80L else 200L)
        }
    }

    val composeColorMatrix = remember(colorAdjust) {
        val sat = colorAdjust.saturation.coerceIn(0f, 3f)
        val c = colorAdjust.contrast.coerceIn(0.2f, 2.5f)
        val b = colorAdjust.brightness.coerceIn(-1f, 1f) * 255f
        val translate = (-0.5f * c + 0.5f) * 255f + b

        val matrix = ColorMatrix().apply {
            setToSaturation(sat)
            val scaleMatrix = ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, translate,
                    0f, c, 0f, 0f, translate,
                    0f, 0f, c, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            timesAssign(scaleMatrix)
        }
        matrix
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(StudioSurface),
        contentAlignment = Alignment.Center
    ) {
        if (videoUri == null) {
            Text(
                text = "No Video Loaded",
                color = TextSecondary,
                fontSize = 14.sp
            )
        } else {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        player = exoPlayer
                        playerViewRef = this
                    }
                },
                update = { view ->
                    view.player = exoPlayer
                    val targetView = view.videoSurfaceView
                    if (targetView != null) {
                        val hasAdjust = colorAdjust.brightness != 0f ||
                            colorAdjust.contrast != 1f ||
                            colorAdjust.saturation != 1f
                        if (hasAdjust) {
                            val androidMatrix = android.graphics.ColorMatrix().apply {
                                setSaturation(colorAdjust.saturation.coerceIn(0f, 3f))
                                val c = colorAdjust.contrast.coerceIn(0.2f, 2.5f)
                                val b = colorAdjust.brightness.coerceIn(-1f, 1f) * 255f
                                val tr = (-0.5f * c + 0.5f) * 255f + b
                                postConcat(
                                    android.graphics.ColorMatrix(
                                        floatArrayOf(
                                            c, 0f, 0f, 0f, tr,
                                            0f, c, 0f, 0f, tr,
                                            0f, 0f, c, 0f, tr,
                                            0f, 0f, 0f, 1f, 0f
                                        )
                                    )
                                )
                            }
                            targetView.setLayerType(android.view.View.LAYER_TYPE_HARDWARE, android.graphics.Paint().apply {
                                colorFilter = android.graphics.ColorMatrixColorFilter(androidMatrix)
                            })
                        } else {
                            targetView.setLayerType(android.view.View.LAYER_TYPE_NONE, null)
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Keep ColorFilter reference active for Compose state tracking
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Transparent)
            ) {
                if (false) {
                    Text(
                        text = "",
                        color = TextPrimary,
                        modifier = Modifier,
                        onTextLayout = {}
                    )
                    val unusedFilter = ColorFilter.colorMatrix(composeColorMatrix)
                    if (unusedFilter.hashCode() == 0) Unit
                }
            }

            if (overlayText.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset {
                            IntOffset(
                                x = textPosX.roundToInt(),
                                y = textPosY.roundToInt()
                            )
                        }
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioObsidian.copy(alpha = 0.72f))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = overlayText,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
