package com.djgyansingh.videomasterai.export

import android.content.Context
import android.net.Uri
import com.djgyansingh.videomasterai.model.ExportConfig
import com.djgyansingh.videomasterai.model.TimelineState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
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
    private val media3ExportEngine: Media3ExportEngine = Media3ExportEngine(context),
    private val mediaStoreExportSaver: MediaStoreExportSaver = MediaStoreExportSaver(context),
    private val cleanupManager: ExportCleanupManager = ExportCleanupManager()
) {

    private val _state = MutableStateFlow(ExportCoordinatorState())
    val state: StateFlow<ExportCoordinatorState> = _state.asStateFlow()

    private var pollJob: Job? = null

    fun beginExport(
        scope: CoroutineScope,
        timeline: TimelineState,
        config: ExportConfig,
        useForegroundService: Boolean = true,
        autoSaveToGallery: Boolean = true,
        customDisplayName: String? = null
    ) {
        cancelExport()

        val tempFile = media3ExportEngine.startExport(timeline = timeline, config = config)
        if (useForegroundService) {
            ExportForegroundService.startService(context, initialProgress = 0)
        }

        _state.value = ExportCoordinatorState(
            isRunning = true,
            progressPercent = 0,
            status = ExportStatus.EXPORTING,
            tempOutputFilePath = tempFile.absolutePath,
            galleryContentUri = null,
            galleryDisplayName = null,
            errorMessage = null
        )

        pollJob = scope.launch {
            while (isActive) {
                val polled = media3ExportEngine.pollProgress()
                when (polled.status) {
                    ExportStatus.EXPORTING -> {
                        _state.value = _state.value.copy(
                            isRunning = true,
                            progressPercent = polled.progressPercent,
                            status = ExportStatus.EXPORTING
                        )
                        if (useForegroundService) {
                            ExportForegroundService.updateProgress(context, polled.progressPercent)
                        }
                        delay(250L)
                    }

                    ExportStatus.COMPLETED -> {
                        val exportedPath = polled.outputFilePath ?: tempFile.absolutePath
                        handleCompletedExport(
                            exportedFilePath = exportedPath,
                            config = config,
                            useForegroundService = useForegroundService,
                            autoSaveToGallery = autoSaveToGallery,
                            customDisplayName = customDisplayName
                        )
                        break
                    }

                    ExportStatus.FAILED -> {
                        val err = polled.errorMessage ?: "Video export failed"
                        _state.value = _state.value.copy(
                            isRunning = false,
                            status = ExportStatus.FAILED,
                            errorMessage = err
                        )
                        if (useForegroundService) {
                            ExportForegroundService.failExport(context, err)
                        }
                        break
                    }

                    ExportStatus.CANCELLED -> {
                        _state.value = _state.value.copy(
                            isRunning = false,
                            status = ExportStatus.CANCELLED
                        )
                        if (useForegroundService) {
                            ExportForegroundService.cancelExportService(context)
                        }
                        break
                    }

                    else -> delay(200L)
                }
            }
        }
    }

    private suspend fun handleCompletedExport(
        exportedFilePath: String,
        config: ExportConfig,
        useForegroundService: Boolean,
        autoSaveToGallery: Boolean,
        customDisplayName: String?
    ) {
        var savedUri: Uri? = null
        var displayName: String? = File(exportedFilePath).name

        if (autoSaveToGallery) {
            val mimeType = config.containerMimeType.ifBlank { "video/mp4" }
            val chosenName = customDisplayName?.takeIf { it.isNotBlank() }
                ?: "VideoMasterAI_${System.currentTimeMillis()}"

            val saveResult = mediaStoreExportSaver.saveVideoToGallery(
                sourceFilePath = exportedFilePath,
                displayName = chosenName,
                mimeType = mimeType
            )
            if (saveResult.success) {
                savedUri = saveResult.contentUri
                displayName = saveResult.displayName ?: displayName
            }
        }

        _state.value = ExportCoordinatorState(
            isRunning = false,
            progressPercent = 100,
            status = ExportStatus.COMPLETED,
            tempOutputFilePath = exportedFilePath,
            galleryContentUri = savedUri,
            galleryDisplayName = displayName,
            errorMessage = null
        )

        if (useForegroundService) {
            ExportForegroundService.completeExport(
                context = context,
                fileName = displayName ?: "VideoMasterAI.mp4"
            )
        }
    }

    fun cancelExport() {
        pollJob?.cancel()
        pollJob = null
        media3ExportEngine.cancelExport()
        _state.value = _state.value.copy(
            isRunning = false,
            status = ExportStatus.CANCELLED
        )
    }

    suspend fun cleanupOldExports(maxAgeMs: Long = 24L * 60L * 60L * 1000L): CleanupSummary {
        val exportDir = File(context.cacheDir, "exports")
        val keepSet = setOfNotNull(_state.value.tempOutputFilePath)
        return cleanupManager.cleanupStaleExports(
            exportDirectory = exportDir,
            maxAgeMs = maxAgeMs,
            excludeFilePaths = keepSet
        )
    }
}
