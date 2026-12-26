
package com.djgyansingh.videomasterai.export

import android.content.Context
import android.net.Uri
import com.djgyansingh.videomasterai.media.Media3ExportEngine
import com.djgyansingh.videomasterai.model.ExportConfig
import com.djgyansingh.videomasterai.model.TimelineClip
import com.djgyansingh.videomasterai.model.TimelineState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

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
    private val context: Context,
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

    fun beginExport(
        scope: CoroutineScope,
        timeline: TimelineState,
        config: ExportConfig,
        useForegroundService: Boolean = true,
        autoSaveToGallery: Boolean = true,
        customDisplayName: String? = null
    ) {
        cancelExport()

        val clips = timeline.tracks
            .filter { it.layerType.name == "VIDEO" }
            .flatMap { track ->
                track.clips
                    .filter { it.isValid && it.uri != Uri.EMPTY }
                    .map { clip -> clip to track.isMuted }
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
                    durationMs = clip.sourceDurationMs,
                    speed = clip.speed,
                    volume = clip.volume,
                    isMuted = clip.isMuted || trackMuted
                )
            }

        if (clips.isEmpty()) {
            _state.value = ExportCoordinatorState(
                status = ExportStatus.FAILED,
                errorMessage =
                    "Export karne ke liye valid video clip nahi mili."
            )
            return
        }

        _state.value = ExportCoordinatorState(
            isRunning = true,
            status = ExportStatus.EXPORTING
        )

        if (useForegroundService) {
            ExportForegroundService.startService(appContext, 0)
        }

        Media3ExportEngine.export(
            context = appContext,
            clips = clips,
            resolution = config.resolution,
            callback = object : Media3ExportEngine.ExportCallback {

                override fun onProgress(progress: Int) {
                    val safeProgress = progress.coerceIn(0, 100)

                    _state.value = _state.value.copy(
                        isRunning = safeProgress < 100,
                        progressPercent = safeProgress,
                        status = ExportStatus.EXPORTING
                    )

                    if (useForegroundService) {
                        ExportForegroundService.updateProgress(
                            appContext,
                            safeProgress
                        )
                    }
                }

                override fun onCompleted(file: File) {
                    exportJob = scope.launch {
                        finishExport(
                            file = file,
                            config = config,
                            useForegroundService = useForegroundService,
                            autoSaveToGallery = autoSaveToGallery,
                            customDisplayName = customDisplayName
                        )
                    }
                }

                override fun onError(message: String) {
                    _state.value = _state.value.copy(
                        isRunning = false,
                        status = ExportStatus.FAILED,
                        errorMessage = message
                    )

                    if (useForegroundService) {
                        ExportForegroundService.failExport(
                            appContext,
                            message
                        )
                    }
                }
            }
        )
    }

    private suspend fun finishExport(
        file: File,
        config: ExportConfig,
        useForegroundService: Boolean,
        autoSaveToGallery: Boolean,
        customDisplayName: String?
    ) {
        var savedUri: Uri? = null
        var displayName = file.name

        if (autoSaveToGallery) {
            val name = customDisplayName
                ?.takeIf { it.isNotBlank() }
                ?: "VideoMasterAI_${System.currentTimeMillis()}"

            val result = mediaStoreExportSaver.saveVideoToGallery(
                sourceFilePath = file.absolutePath,
                displayName = name,
                mimeType = config.containerMimeType.ifBlank {
                    "video/mp4"
                }
            )

            if (result.success) {
                savedUri = result.contentUri
                displayName = result.displayName ?: displayName
            }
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
            ExportForegroundService.completeExport(
                appContext,
                displayName
            )
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        exportJob = null

        if (_state.value.isRunning) {
            _state.value = _state.value.copy(
                isRunning = false,
                status = ExportStatus.CANCELLED
            )

            ExportForegroundService.cancelExportService(appContext)
        }
    }

    suspend fun cleanupOldExports(
        maxAgeMs: Long = 24L * 60L * 60L * 1000L
    ): CleanupSummary {
        val directory = File(
            appContext.getExternalFilesDir(
                android.os.Environment.DIRECTORY_MOVIES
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
