
package com.djgyansingh.videomasterai.ui

import android.net.Uri
import android.graphics.ColorMatrix as AndroidColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.view.View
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import kotlin.math.abs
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

    val positionCallback by rememberUpdatedState(onPositionChanged)
    val durationCallback by rememberUpdatedState(onDurationLoaded)

    var playerViewRef by remember {
        mutableStateOf<PlayerView?>(null)
    }

    val exoPlayer = remember(context.applicationContext) {
        ExoPlayer.Builder(context.applicationContext)
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_ALL
            }
    }

    // Player listener
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val duration = exoPlayer.duration

                    if (duration != C.TIME_UNSET && duration > 0L) {
                        durationCallback(duration)
                    }
                }

                if (playbackState == Player.STATE_ENDED) {
                    positionCallback(
                        exoPlayer.duration.coerceAtLeast(0L)
                    )
                }
            }

            override fun onIsPlayingChanged(isPlayingNow: Boolean) {
                if (!isPlayingNow) {
                    positionCallback(
                        exoPlayer.currentPosition.coerceAtLeast(0L)
                    )
                }
            }
        }

        exoPlayer.addListener(listener)

        onDispose {
            exoPlayer.removeListener(listener)
            playerViewRef?.player = null
            playerViewRef = null
            exoPlayer.release()
        }
    }

    // Load selected video
    LaunchedEffect(videoUri) {
        exoPlayer.stop()
        exoPlayer.clearMediaItems()

        if (videoUri != null) {
            exoPlayer.setMediaItem(
                MediaItem.fromUri(videoUri)
            )
            exoPlayer.prepare()
        } else {
            positionCallback(0L)
            durationCallback(0L)
        }
    }

    // Play / Pause
    LaunchedEffect(isPlaying, videoUri) {
        exoPlayer.playWhenReady =
            videoUri != null && isPlaying
    }

    // External timeline seek
    LaunchedEffect(seekToMs, videoUri) {
        val target = seekToMs ?: return@LaunchedEffect

        if (videoUri != null && target >= 0L) {
            val current = exoPlayer.currentPosition

            // Avoid repeated seeks during normal playback updates.
            if (abs(current - target) > 250L) {
                exoPlayer.seekTo(target)
            }
        }
    }

    // Playback position updates
    LaunchedEffect(exoPlayer, videoUri, isPlaying) {
        while (true) {
            if (
                videoUri != null &&
                exoPlayer.playbackState == Player.STATE_READY
            ) {
                val position =
                    exoPlayer.currentPosition.coerceAtLeast(0L)

                positionCallback(position)

                val duration = exoPlayer.duration
                if (duration != C.TIME_UNSET && duration > 0L) {
                    durationCallback(duration)
                }
            }

            delay(if (isPlaying) 80L else 200L)
        }
    }

    // Android color adjustment matrix
    val androidColorMatrix = remember(colorAdjust) {
        val saturation =
            colorAdjust.saturation.coerceIn(0f, 3f)

        val contrast =
            colorAdjust.contrast.coerceIn(0.2f, 2.5f)

        val brightness =
            colorAdjust.brightness.coerceIn(-1f, 1f) * 255f

        val translate =
            (0.5f - 0.5f * contrast) * 255f + brightness

        AndroidColorMatrix().apply {
            setSaturation(saturation)

            postConcat(
                AndroidColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate,
                        0f, contrast, 0f, 0f, translate,
                        0f, 0f, contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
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
                    playerViewRef = view

                    val targetView = view.videoSurfaceView

                    if (targetView != null) {
                        val hasAdjust =
                            colorAdjust.brightness != 0f ||
                            colorAdjust.contrast != 1f ||
                            colorAdjust.saturation != 1f

                        if (hasAdjust) {
                            val paint = Paint().apply {
                                colorFilter =
                                    ColorMatrixColorFilter(
                                        androidColorMatrix
                                    )
                            }

                            targetView.setLayerType(
                                View.LAYER_TYPE_HARDWARE,
                                paint
                            )

                            targetView.setLayerPaint(paint)
                        } else {
                            targetView.setLayerType(
                                View.LAYER_TYPE_NONE,
                                null
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Text overlay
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
                        .background(
                            StudioObsidian.copy(alpha = 0.72f)
                        )
                        .padding(
                            horizontal = 12.dp,
                            vertical = 6.dp
                        )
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
