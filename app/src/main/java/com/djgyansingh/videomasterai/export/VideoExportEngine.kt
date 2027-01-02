
package com.djgyansingh.videomasterai.export

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.djgyansingh.videomasterai.billing.BillingActionResult
import com.djgyansingh.videomasterai.billing.BillingManager
import com.djgyansingh.videomasterai.model.Clip
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ExportResolution(val label: String, val width: Int, val height: Int) {
    HD_720P("720p HD", 1280, 720),
    FHD_1080P("1080p FHD", 1920, 1080),
    UHD_4K("4K UHD", 3840, 2160)
}

enum class ExportStatus {
    IDLE,
    EXPORTING,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class ExportConfig(
    val resolution: ExportResolution = ExportResolution.FHD_1080P,
    val fps: Int = 30,
    val removeAudio: Boolean = false,
    val creditCost: Int = 1
)

data class ExportProgressState(
    val status: ExportStatus = ExportStatus.IDLE,
    val progressPercent: Int = 0,
    val outputFilePath: String? = null,
    val creditsUsed: Int = 0,
    val errorMessage: String? = null
)

class VideoExportEngine(
    context: Context,
    private val billingManager: BillingManager = BillingManager()
) {
    private val appContext = context.applicationContext
    private val engineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _exportState = MutableStateFlow(ExportProgressState())
    val exportState: StateFlow<ExportProgressState> =
        _exportState.asStateFlow()

    private var activeTransformer: Transformer? = null
    private var progressPollJob: Job? = null

    fun buildVideoEffects(config: ExportConfig): List<Effect> {
        return listOf(
            Presentation.createForWidthAndHeight(
                config.resolution.width,
                config.resolution.height,
                Presentation.LAYOUT_SCALE_TO_FIT
            )
        )
    }

    fun startExport(
        clips: List<Clip>,
        outputFile: File,
        config: ExportConfig = ExportConfig(),
        onCompleted: ((File) -> Unit)? = null,
        onError: ((String) -> Unit)? = null
    ) {
        if (_exportState.value.status == ExportStatus.EXPORTING) {
            return
        }

        val validClips = clips.filter { clip ->
            clip.isValid &&
                clip.uri != Uri.EMPTY &&
                clip.uri.toString().isNotBlank()
        }

        if (validClips.isEmpty()) {
            val message = "एक्सपोर्ट करने के लिए कोई वैध वीडियो क्लिप नहीं मिली।"
            _exportState.value = ExportProgressState(
                status = ExportStatus.FAILED,
                errorMessage = message
            )
            onError?.invoke(message)
            return
        }

        val safeCost = config.creditCost.coerceAtLeast(0)

        val actualCreditsUsed = when (
            val result = billingManager.consumeCredits(safeCost)
        ) {
            is BillingActionResult.InsufficientCredits -> {
                val message =
                    "पर्याप्त क्रेडिट नहीं हैं (आवश्यक: ${result.requiredCredits}, उपलब्ध: ${result.currentCredits})।"

                _exportState.value = ExportProgressState(
                    status = ExportStatus.FAILED,
                    errorMessage = message
                )
                onError?.invoke(message)
                return
            }

            is BillingActionResult.Failure -> {
                _exportState.value = ExportProgressState(
                    status = ExportStatus.FAILED,
                    errorMessage = result.message
                )
                onError?.invoke(result.message)
                return
            }

            is BillingActionResult.Granted ->
                if (result.isUnlimited) 0 else safeCost

            is BillingActionResult.PurchaseSuccess -> safeCost
        }

        outputFile.parentFile?.mkdirs()

        val videoEffects = buildVideoEffects(config)

        val editedItems = validClips.map { clip ->
            val mediaItemBuilder = MediaItem.Builder()
                .setUri(clip.uri)

            if (clip.endTimeMs > clip.startTimeMs) {
                mediaItemBuilder.setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.startTimeMs)
                        .setEndPositionMs(clip.endTimeMs)
                        .build()
                )
            }

            EditedMediaItem.Builder(mediaItemBuilder.build())
                .setRemoveAudio(config.removeAudio || clip.isMuted)
                .setEffects(
                    Effects(
                        emptyList(),
                        videoEffects
                    )
                )
                .build()
        }

        val sequence = EditedMediaItemSequence.Builder(editedItems).build()
        val composition = Composition.Builder(listOf(sequence)).build()

        _exportState.value = ExportProgressState(
            status = ExportStatus.EXPORTING,
            progressPercent = 0,
            creditsUsed = actualCreditsUsed
        )

        val transformer = Transformer.Builder(appContext)
            .setLooper(Looper.getMainLooper())
            .addListener(object : Transformer.Listener {

                override fun onCompleted(
                    compositionResult: Composition,
                    exportResult: ExportResult
                ) {
                    stopProgressPolling()
                    activeTransformer = null

                    _exportState.update {
                        it.copy(
                            status = ExportStatus.COMPLETED,
                            progressPercent = 100,
                            outputFilePath = outputFile.absolutePath,
                            errorMessage = null
                        )
                    }

                    onCompleted?.invoke(outputFile)
                }

                override fun onError(
                    compositionResult: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    stopProgressPolling()
                    activeTransformer = null

                    val message = exportException.message
                        ?: "Media3 वीडियो एक्सपोर्ट विफल रहा।"

                    _exportState.update {
                        it.copy(
                            status = ExportStatus.FAILED,
                            errorMessage = message
                        )
                    }

                    onError?.invoke(message)
                }
            })
            .build()

        activeTransformer = transformer

        try {
            transformer.start(composition, outputFile.absolutePath)
            startProgressPolling(transformer)
        } catch (exception: Exception) {
            activeTransformer = null

            val message = exception.message
                ?: "वीडियो एक्सपोर्ट शुरू नहीं हो पाया।"

            _exportState.update {
                it.copy(
                    status = ExportStatus.FAILED,
                    errorMessage = message
                )
            }

            onError?.invoke(message)
        }
    }

    fun cancelExport() {
        stopProgressPolling()
        activeTransformer?.cancel()
        activeTransformer = null

        _exportState.update {
            it.copy(
                status = ExportStatus.CANCELLED,
                errorMessage = "एक्सपोर्ट रद्द कर दिया गया।"
            )
        }
    }

    fun resetState() {
        stopProgressPolling()
        _exportState.value = ExportProgressState()
    }

    fun release() {
        stopProgressPolling()
        activeTransformer?.cancel()
        activeTransformer = null
        engineScope.cancel()
    }

    private fun startProgressPolling(transformer: Transformer) {
        stopProgressPolling()

        val holder = ProgressHolder()

        progressPollJob = engineScope.launch {
            while (_exportState.value.status == ExportStatus.EXPORTING) {
                val state = transformer.getProgress(holder)

                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    _exportState.update { current ->
                        current.copy(
                            progressPercent =
                                holder.progress.coerceIn(0, 100)
                        )
                    }
                }

                delay(150L)
            }
        }
    }

    private fun stopProgressPolling() {
        progressPollJob?.cancel()
        progressPollJob = null
    }
}
