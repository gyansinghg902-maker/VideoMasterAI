package com.djgyansingh.videomasterai.player

import android.content.Context
import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
import androidx.media3.common.VideoSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class VideoSurfaceState(
    val isSurfaceReady: Boolean = false,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val aspectRatioWidth: Int = 9,
    val aspectRatioHeight: Int = 16
)

class VideoSurfaceRenderer(
    private val playerController: PreviewPlayerController
) : TextureView.SurfaceTextureListener {

    private var activeSurface: Surface? = null
    private var attachedTextureView: TextureView? = null

    private val _surfaceState = MutableStateFlow(VideoSurfaceState())
    val surfaceState: StateFlow<VideoSurfaceState> = _surfaceState.asStateFlow()

    fun attachToTextureView(textureView: TextureView) {
        detach()
        attachedTextureView = textureView
        textureView.surfaceTextureListener = this

        if (textureView.isAvailable) {
            val st = textureView.surfaceTexture
            if (st != null) {
                onSurfaceTextureAvailable(st, textureView.width, textureView.height)
            }
        }
    }

    fun updateTargetAspectRatio(widthRatio: Int, heightRatio: Int) {
        val safeW = widthRatio.coerceAtLeast(1)
        val safeH = heightRatio.coerceAtLeast(1)
        _surfaceState.value = _surfaceState.value.copy(
            aspectRatioWidth = safeW,
            aspectRatioHeight = safeH
        )
    }

    fun onVideoSizeChanged(videoSize: VideoSize) {
        _surfaceState.value = _surfaceState.value.copy(
            videoWidth = videoSize.width,
            videoHeight = videoSize.height
        )
    }

    override fun onSurfaceTextureAvailable(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
        activeSurface?.release()
        val surface = Surface(surfaceTexture)
        activeSurface = surface
        playerController.player.setVideoSurface(surface)
        _surfaceState.value = _surfaceState.value.copy(
            isSurfaceReady = true,
            videoWidth = if (width > 0) width else _surfaceState.value.videoWidth,
            videoHeight = if (height > 0) height else _surfaceState.value.videoHeight
        )
    }

    override fun onSurfaceTextureSizeChanged(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
        _surfaceState.value = _surfaceState.value.copy(
            videoWidth = if (width > 0) width else _surfaceState.value.videoWidth,
            videoHeight = if (height > 0) height else _surfaceState.value.videoHeight
        )
    }

    override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
        playerController.player.clearVideoSurface()
        activeSurface?.release()
        activeSurface = null
        _surfaceState.value = _surfaceState.value.copy(isSurfaceReady = false)
        return true
    }

    override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit

    fun createTextureView(context: Context): TextureView {
        return TextureView(context).also { view ->
            attachToTextureView(view)
        }
    }

    fun detach() {
        attachedTextureView?.surfaceTextureListener = null
        attachedTextureView = null
        playerController.player.clearVideoSurface()
        activeSurface?.release()
        activeSurface = null
        _surfaceState.value = _surfaceState.value.copy(isSurfaceReady = false)
    }
}
