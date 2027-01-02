
package com.djgyansingh.videomasterai.export

import android.content.Context
import android.net.Uri
import android.os.Environment
import com.djgyansingh.videomasterai.media.Media3ExportEngine
import com.djgyansingh.videomasterai.model.ExportConfig
import com.djgyansingh.videomasterai.model.ExportStatus
import com.djgyansingh.videomasterai.model.LayerType
import com.djgyansingh.videomasterai.model.TimelineClip
import com.djgyansingh.videomasterai.model.TimelineState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

data class ExportCoordinatorState(
    val isRunning: Boolean = false,
    val progressPercent: Int = 0,
    val status: ExportStatus = ExportStatus.IDLE,
    val tempOutputFilePath: String? = null,
    val galleryContentUri: Uri? = null,
    val galleryDisplayName: String? = null,
    val errorMessage: String? = null
)

class ExportCoordinator(
    context: Context,
    private val mediaStoreExportSaver: MediaStoreExportSaver =
        MediaStoreExportSaver(context),
    private val cleanupManager: ExportCleanupManager =
        ExportCleanupManager()
) {

    private val appContext = context.applicationContext

    private val _state =
        MutableStateFlow(ExportCoordinatorState())

    val state: StateFlow<ExportCoordinatorState> =
        _state.asStateFlow()

    private var exportJob: Job? = null
    private var progressJob: Job? = null

    private val cancellationRequested =
        AtomicBoolean(false)

    @Volatile
    private var exportGeneration = 0L

    private fun isCurrent(id: Long): Boolean =
        id == exportGeneration &&
            !cancellationRequested.get()

    @Synchronized
    fun beginExport(
        scope: CoroutineScope,
        timeline: TimelineState,
        config: ExportConfig,
        useForegroundService: Boolean = true,
        autoSaveToGallery: Boolean = true,
        customDisplayName: String? = null
    ) {

        cancelExport()

        val id = exportGeneration
        cancellationRequested.set(false)

        if (
            config.fps !in listOf(24, 30, 60) ||
            config.fps != config.frameRate.fps ||
            config.videoBitrateMbps !in 1..100 ||
            config.bitrateMbps != config.videoBitrateMbps ||
            config.audioBitrateKbps !in 64..512 ||
            !config.masterVolume.isFinite() ||
            config.masterVolume !in 0f..2f
        ) {
            fail("Invalid export settings.", useForegroundService)
            return
        }

        val clips = timeline.tracks
            .filter { track ->
                track.layerType == LayerType.VIDEO
            }
            .flatMap { track ->
                track.clips
                    .filter { clip ->
                        clip.isValid &&
                            clip.uri != Uri.EMPTY &&
                            clip.endTimeMs > clip.startTimeMs &&
                            clip.trimStartMs >= 0L &&
                            clip.trimEndMs > clip.trimStartMs &&
                            clip.trimEndMs <= clip.durationMs &&
                            clip.speed.isFinite() &&
                            clip.speed in 0.25f..4f &&
                            clip.volume.isFinite() &&
                            clip.volume in 0f..2f &&
                            clip.rotationDeg.isFinite()
                    }
                    .map { clip ->
                        clip to track.isMuted
                    }
            }
            .map { (clip, trackMuted) ->
                TimelineClip(
                    id = clip.id,
                    uri = clip.uri,
                    title = clip.title,
                    startMs = clip.startTimeMs,
                    endMs = clip.endTimeMs,
                    trimStartMs = clip.trimStartMs,
                    trimEndMs = clip.trimEndMs,
                    durationMs = clip.durationMs,
                    speed = clip.speed,
                    volume = clip.volume,
                    rotation = clip.rotationDeg,
                    isMuted = clip.isMuted || trackMuted
                )
            }

        if (clips.isEmpty()) {
            fail(
                "Export karne ke liye valid video clips nahi mili.",
                useForegroundService
            )
            return
        }

        _state.value = ExportCoordinatorState(
            isRunning = true,
            progressPercent = 0,
            status = ExportStatus.EXPORTING
        )

        try {

            if (useForegroundService) {
                ExportForegroundService.startService(
                    appContext,
                    0
                )
            }

            progressJob = scope.launch {
                while (
                    isActive &&
                    isCurrent(id)
                ) {
                    Media3ExportEngine.updateExportProgress()
                    delay(250L)
                }
            }

            Media3ExportEngine.export(
                context = appContext,
                clips = clips,
                resolution = config.resolution,
                config = config,
                callback = object :
                    Media3ExportEngine.ExportCallback {

                    override fun onProgress(progress: Int) {

                        if (!isCurrent(id)) return

                        val safe = progress.coerceIn(0, 99)

                        _state.value = _state.value.copy(
                            isRunning = true,
                            progressPercent = maxOf(
                                _state.value.progressPercent,
                                safe
                            ),
                            status = ExportStatus.EXPORTING
                        )

                        if (useForegroundService) {
                            runCatching {
                                ExportForegroundService.updateProgress(
                                    appContext,
                                    safe
                                )
                            }
                        }
                    }

                    override fun onCompleted(file: File) {

                        if (!isCurrent(id)) {
                            file.delete()
                            return
                        }

                        progressJob?.cancel()
                        progressJob = null

                        exportJob = scope.launch {
                            try {
                                finishExport(
                                    file = file,
                                    config = config,
                                    useForegroundService =
                                        useForegroundService,
                                    autoSaveToGallery =
                                        autoSaveToGallery,
                                    customDisplayName =
                                        customDisplayName,
                                    generation = id
                                )
                            } catch (
                                error: CancellationException
                            ) {
                                file.delete()
                                throw error
                            } catch (error: Exception) {

                                if (isCurrent(id)) {
                                    fail(
                                        error.localizedMessage
                                            ?: "Export save failed.",
                                        useForegroundService
                                    )
                                }
                            }
                        }
                    }

                    override fun onError(message: String) {

                        if (!isCurrent(id)) return

                        progressJob?.cancel()
                        progressJob = null

                        fail(
                            message,
                            useForegroundService
                        )
                    }
                }
            )

        } catch (error: Exception) {

            progressJob?.cancel()
            progressJob = null

            fail(
                error.localizedMessage
                    ?: "Export start nahi ho paya.",
                useForegroundService
            )
        }
    }

    private suspend fun finishExport(
        file: File,
        config: ExportConfig,
        useForegroundService: Boolean,
        autoSaveToGallery: Boolean,
        customDisplayName: String?,
        generation: Long
    ) {

        if (!isCurrent(generation)) {
            file.delete()
            return
        }

        if (!file.isFile || file.length() <= 0L) {
            throw IllegalStateException(
                "Export output file empty hai."
            )
        }

        var savedUri: Uri? = null
        var displayName = file.name

        if (autoSaveToGallery && config.saveToGallery) {

            val requestedName =
                customDisplayName
                    ?.takeIf { it.isNotBlank() }
                    ?: config.outputFileName

            val result =
                mediaStoreExportSaver.saveVideoToGallery(
                    sourceFilePath = file.absolutePath,
                    displayName = requestedName,
                    mimeType = "video/mp4"
                )

            if (!isCurrent(generation)) {
                file.delete()
                return
            }

            if (!result.success || result.contentUri == null) {
                throw IllegalStateException(
                    result.errorMessage
                        ?: "Gallery save failed."
                )
            }

            savedUri = result.contentUri
            displayName = result.displayName ?: requestedName
        }

        if (!isCurrent(generation)) {
            file.delete()
            return
        }

        _state.value = ExportCoordinatorState(
            isRunning = false,
            progressPercent = 100,
            status = ExportStatus.COMPLETED,
            tempOutputFilePath = file.absolutePath,
            galleryContentUri = savedUri,
            galleryDisplayName = displayName
        )

        if (useForegroundService) {
            runCatching {
                ExportForegroundService.completeExport(
                    appContext,
                    displayName
                )
            }
        }
    }

    private fun fail(
        message: String,
        useForegroundService: Boolean
    ) {

        _state.value = _state.value.copy(
            isRunning = false,
            status = ExportStatus.FAILED,
            errorMessage = message
        )

        progressJob?.cancel()
        progressJob = null

        if (useForegroundService) {
            runCatching {
                ExportForegroundService.failExport(
                    appContext,
                    message
                )
            }
        }
    }

    @Synchronized
    fun cancelExport() {

        exportGeneration++
        cancellationRequested.set(true)

        progressJob?.cancel()
        progressJob = null

        exportJob?.cancel()
        exportJob = null

        Media3ExportEngine.cancelExport()

        if (_state.value.isRunning) {

            _state.value = _state.value.copy(
                isRunning = false,
                status = ExportStatus.CANCELLED
            )

            runCatching {
                ExportForegroundService.cancelExportService(
                    appContext
                )
            }
        }
    }

    suspend fun cleanupOldExports(
        maxAgeMs: Long = 24L * 60L * 60L * 1000L
    ): CleanupSummary {

        val directory = File(
            appContext.getExternalFilesDir(
                Environment.DIRECTORY_MOVIES
            ) ?: appContext.filesDir,
            "VideoMasterAI"
        )

        val keep = setOfNotNull(
            _state.value.tempOutputFilePath
        )

        return cleanupManager.cleanupStaleExports(
            directory,
            maxAgeMs,
            keep
        )
    }
}
