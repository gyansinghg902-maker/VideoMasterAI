
package com.djgyansingh.videomasterai.export

import android.app.Application
import android.os.Looper
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.djgyansingh.videomasterai.settings.ExportSettings
import com.djgyansingh.videomasterai.settings.SettingsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

@OptIn(UnstableApi::class)
class ExportViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val settingsRepository =
        SettingsRepository(application.applicationContext)

    val exportSettings: StateFlow<ExportSettings> =
        settingsRepository.settingsFlow
            .map { it.export }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = ExportSettings()
            )

    private val _uiState =
        MutableStateFlow<ExportUiState>(ExportUiState.Idle)

    val uiState: StateFlow<ExportUiState> =
        _uiState.asStateFlow()

    private var activeTransformer: Transformer? = null
    private var progressJob: Job? = null
    private var activeOutputFile: File? = null

    private var exportId = 0

    fun startExport(
        inputMediaItem: MediaItem,
        settings: ExportSettings
    ) {
        cancelExport()

        val currentId = ++exportId
        val context = getApplication<Application>().applicationContext

        val outputFile = File(
            context.cacheDir,
            "export_${System.currentTimeMillis()}.mp4"
        )

        try {
            val resolved =
                ExportConfigMapper.toResolvedConfig(settings)

            val effects =
                ExportConfigMapper.buildVideoEffects(resolved)

            val editedItem =
                EditedMediaItem.Builder(inputMediaItem)
                    .setEffects(effects)
                    .build()

            val composition: Composition =
                ExportConfigMapper.buildComposition(
                    editedMediaItems = listOf(editedItem),
                    config = resolved
                )

            _uiState.value = ExportUiState.Exporting(0)
            activeOutputFile = outputFile

            val transformer =
                Transformer.Builder(context)
                    .setLooper(Looper.getMainLooper())
                    .addListener(
                        object : Transformer.Listener {

                            override fun onCompleted(
                                composition: Composition,
                                exportResult: ExportResult
                            ) {
                                if (currentId != exportId) return

                                progressJob?.cancel()
                                progressJob = null
                                activeTransformer = null

                                val savedUri =
                                    MediaStoreExporter.saveVideoToGallery(
                                        context,
                                        outputFile
                                    )

                                outputFile.delete()
                                activeOutputFile = null

                                _uiState.value =
                                    if (savedUri != null) {
                                        ExportUiState.Success(
                                            "वीडियो Gallery में सेव हो गया: $savedUri"
                                        )
                                    } else {
                                        ExportUiState.Error(
                                            "वीडियो Gallery में सेव नहीं हो सका।"
                                        )
                                    }
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exportException: ExportException
                            ) {
                                if (currentId != exportId) return

                                progressJob?.cancel()
                                progressJob = null
                                activeTransformer = null

                                outputFile.delete()
                                activeOutputFile = null

                                _uiState.value =
                                    ExportUiState.Error(
                                        exportException.message
                                            ?: "वीडियो एक्सपोर्ट नहीं हो सका।"
                                    )
                            }
                        }
                    )
                    .build()

            activeTransformer = transformer

            transformer.start(
                composition,
                outputFile.absolutePath
            )

            val progressHolder = ProgressHolder()

            progressJob = viewModelScope.launch {
                while (isActive && currentId == exportId) {

                    val progressState =
                        transformer.getProgress(progressHolder)

                    if (
                        progressState ==
                        Transformer.PROGRESS_STATE_AVAILABLE
                    ) {
                        _uiState.value =
                            ExportUiState.Exporting(
                                progressHolder.progress.coerceIn(0, 100)
                            )
                    }

                    delay(200L)
                }
            }

        } catch (exception: Exception) {
            progressJob?.cancel()
            progressJob = null
            activeTransformer = null

            outputFile.delete()
            activeOutputFile = null

            if (currentId == exportId) {
                _uiState.value = ExportUiState.Error(
                    exception.localizedMessage
                        ?: "एक्सपोर्ट शुरू नहीं हो सका।"
                )
            }
        }
    }

    fun cancelExport() {
        exportId++

        progressJob?.cancel()
        progressJob = null

        activeTransformer?.cancel()
        activeTransformer = null

        activeOutputFile?.delete()
        activeOutputFile = null

        _uiState.value = ExportUiState.Idle
    }

    fun resetState() {
        cancelExport()
    }

    override fun onCleared() {
        cancelExport()
        super.onCleared()
    }
}
