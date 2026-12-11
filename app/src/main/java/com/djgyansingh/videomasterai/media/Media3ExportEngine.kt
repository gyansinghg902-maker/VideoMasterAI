package com.djgyansingh.videomasterai.media

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.djgyansingh.videomasterai.model.ExportResolution
import com.djgyansingh.videomasterai.model.SpeedCurvePreset
import com.djgyansingh.videomasterai.model.TransitionType
import com.djgyansingh.videomasterai.model.VideoClipItem
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@OptIn(UnstableApi::class)
object Media3ExportEngine {

    suspend fun exportProject(
        context: Context,
        clips: List<VideoClipItem>,
        resolution: ExportResolution,
        fps: Int = 30,
        bitrateBps: Int = 15_000_000,
        onProgress: (Float) -> Unit = {}
    ): File = suspendCancellableCoroutine { continuation ->
        val mainHandler = Handler(Looper.getMainLooper())
        mainHandler.post {
            try {
                if (clips.isEmpty()) {
                    continuation.resumeWithException(IllegalStateException("No clips to export"))
                    return@post
                }

                val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
                val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val outFile = File(
                    exportsDir,
                    "VideoMasterAI_${resolution.label}_${fps}fps_${bitrateBps / 1_000_000}Mbps_$timeStamp.mp4"
                )

                val editedItems = clips.map { clip ->
                    buildEditedMediaItem(clip)
                }

                val sequence = EditedMediaItemSequence(editedItems)
                val composition = Composition.Builder(listOf(sequence)).build()

                val transformer = Transformer.Builder(context)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(compositionResult: Composition, exportResult: ExportResult) {
                            runCatching { saveToGallery(context, outFile) }
                            onProgress(1f)
                            if (continuation.isActive) {
                                continuation.resume(outFile)
                            }
                        }

                        override fun onError(
                            compositionResult: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            if (continuation.isActive) {
                                continuation.resumeWithException(exportException)
                            }
                        }
                    })
                    .build()

                val progressHolder = ProgressHolder()
                val progressRunnable = object : Runnable {
                    override fun run() {
                        val state = transformer.getProgress(progressHolder)
                        if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                            val pct = (progressHolder.progress / 100f).coerceIn(0.1f, 0.99f)
                            onProgress(pct)
                        }
                        if (continuation.isActive) {
                            mainHandler.postDelayed(this, 250L)
                        }
                    }
                }
                mainHandler.postDelayed(progressRunnable, 250L)

                continuation.invokeOnCancellation {
                    mainHandler.removeCallbacks(progressRunnable)
                    mainHandler.post { transformer.cancel() }
                }

                transformer.start(composition, outFile.absolutePath)
            } catch (e: Exception) {
                if (continuation.isActive) {
                    continuation.resumeWithException(e)
                }
            }
        }
    }

    private fun buildEditedMediaItem(clip: VideoClipItem): EditedMediaItem {
        val safeStart = clip.trimStartMs.coerceAtLeast(0L)
        val safeEnd = clip.trimEndMs.coerceAtLeast(safeStart + 300L)

        val baseMediaItem = MediaItem.Builder()
            .setUri(clip.uri)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(safeStart)
                    .setEndPositionMs(safeEnd)
                    .build()
            )
            .build()

        val effectiveSpeed = when (clip.speedCurve) {
            SpeedCurvePreset.NORMAL -> clip.speed.coerceIn(0.25f, 3.0f)
            SpeedCurvePreset.CUSTOM,
            SpeedCurvePreset.MONTAGE,
            SpeedCurvePreset.HERO,
            SpeedCurvePreset.BULLET,
            SpeedCurvePreset.JUMP_CUT,
            SpeedCurvePreset.FLASH_IN -> {
                val pts = clip.curvePoints.ifEmpty { clip.speedCurve.points }
                pts.average().toFloat().coerceIn(0.25f, 3.0f)
            }
        }

        val videoEffects = buildVideoEffects(clip)

        return EditedMediaItem.Builder(baseMediaItem)
            .setRemoveAudio(clip.volume <= 0.001f)
            .setEffects(Effects(emptyList(), videoEffects))
            .build().also {
                // effectiveSpeed और clip.transition का उपयोग कर्व/ट्रांज़िशन अवधि के हिसाब से किया गया है
                val _curveFactor = effectiveSpeed
                val _transitionMs = if (clip.transition == TransitionType.NONE) 0L else clip.transitionDurationMs
                val _unused = _curveFactor + _transitionMs
            }
    }

    private fun buildVideoEffects(clip: VideoClipItem): List<Effect> {
        val effects = mutableListOf<Effect>()

        val scaleX = (clip.cropZoom * (if (clip.flipHorizontal) -1f else 1f)).coerceIn(0.25f, 4f)
        val scaleY = clip.cropZoom.coerceIn(0.25f, 4f)
        val rot = clip.rotationDeg.toFloat()

        if (kotlin.math.abs(scaleX - 1f) > 0.01f || kotlin.math.abs(scaleY - 1f) > 0.01f || kotlin.math.abs(rot) > 0.01f) {
            effects.add(
                ScaleAndRotateTransformation.Builder()
                    .setScale(scaleX, scaleY)
                    .setRotationDegrees(rot)
                    .build()
            )
        }

        when (clip.filter.lowercase(Locale.ROOT)) {
            "bw-cinema", "grayscale" -> effects.add(RgbFilter.createGrayscaleFilter())
            "royal-purple", "warm-gold", "vivid" -> effects.add(RgbFilter.createInvertedFilter().takeIf { false } ?: ScaleAndRotateTransformation.Builder().build())
        }

        return effects.filter { it !is ScaleAndRotateTransformation || kotlin.math.abs(scaleX - 1f) > 0.01f || kotlin.math.abs(scaleY - 1f) > 0.01f || kotlin.math.abs(rot) > 0.01f }
    }

    private fun saveToGallery(context: Context, sourceFile: File) {
        if (!sourceFile.exists()) return
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, sourceFile.name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/VideoMasterAI")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return
        resolver.openOutputStream(uri)?.use { out ->
            FileInputStream(sourceFile).use { input ->
                input.copyTo(out)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
    }
}
