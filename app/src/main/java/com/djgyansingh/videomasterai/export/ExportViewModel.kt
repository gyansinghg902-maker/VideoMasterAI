
package com.djgyansingh.videomasterai.export

import android.app.Application
import android.os.Looper
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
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

    private val repository =
        SettingsRepository(application.applicationContext)

    val exportSettings: StateFlow<ExportSettings> =
        repository.settingsFlow
            .map { it.export }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000),
                ExportSettings()
            )

    private val _uiState =
        MutableStateFlow<ExportUiState>(ExportUiState.Idle)

    val uiState: StateFlow<ExportUiState> =
        _uiState.asStateFlow()

    private var transformer: Transformer? = null
    private var progressJob: Job? = null
    private var outputFile: File? = null
    private var exportId = 0

    fun startExport(
        inputMediaItem: MediaItem,
        settings: ExportSettings
    ) {
        cancelExport()

        val currentId = exportId
        val context = getApplication<Application>().applicationContext

        val file = File(
            context.cacheDir,
            "export_${System.currentTimeMillis()}.mp4"
        )

        try {
            val config =
                ExportConfigMapper.toResolvedConfig(settings)

            val editedItem =
                EditedMediaItem.Builder(inputMediaItem)
                    .setEffects(
                        ExportConfigMapper.buildVideoEffects(config)
                    )
                    .build()

            val composition: Composition =
                ExportConfigMapper.buildComposition(
                    listOf(editedItem),
                    config
                )

            val videoEncoderSettings =
                VideoEncoderSettings.Builder()
                    .setBitrate(config.bitrateBps)
                    .build()

            val encoderFactory =
                DefaultEncoderFactory.Builder(context)
                    .setRequestedVideoEncoderSettings(
                        videoEncoderSettings
                    )
                    .build()

            outputFile = file
            _uiState.value = ExportUiState.Exporting(0)

            val newTransformer =
                Transformer.Builder(context)
                    .setLooper(Looper.getMainLooper())
                    .setEncoderFactory(encoderFactory)
                    .addListener(
                        object : Transformer.Listener {

                            override fun onCompleted(
                                composition: Composition,
                                exportResult: ExportResult
                            ) {
                                if (currentId != exportId) return

                                progressJob?.cancel()
                                progressJob = null
                                transformer = null

                                val uri =
                                    MediaStoreExporter.saveVideoToGallery(
                                        context,
                                        file
                                    )

                                file.delete()
                                outputFile = null

                                _uiState.value =
                                    if (uri != null) {
                                        ExportUiState.Success(
                                            "वीडियो Gallery में सेव हो गया: $uri"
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
                                transformer = null

                                file.delete()
                                outputFile = null

                                _uiState.value =
                                    ExportUiState.Error(
                                        exportException.message
                                            ?: "वीडियो एक्सपोर्ट विफल हुआ।"
                                    )
                            }
                        }
                    )
                    .build()

            transformer = newTransformer

            newTransformer.start(
                composition,
                file.absolutePath
            )

            val holder = ProgressHolder()

            progressJob = viewModelScope.launch {
                while (isActive && currentId == exportId) {

                    val state =
                        newTransformer.getProgress(holder)

                    if (
                        state == Transformer.PROGRESS_STATE_AVAILABLE
                    ) {
                        _uiState.value =
                            ExportUiState.Exporting(
                                holder.progress.coerceIn(0, 100)
                            )
                    }

                    delay(200L)
                }
            }

        } catch (e: Exception) {
            file.delete()
            outputFile = null
            transformer = null

            progressJob?.cancel()
            progressJob = null

            if (currentId == exportId) {
                _uiState.value = ExportUiState.Error(
                    e.localizedMessage
                        ?: "Export शुरू नहीं हो सका।"
                )
            }
        }
    }

    fun cancelExport() {
        exportId++

        progressJob?.cancel()
        progressJob = null

        transformer?.cancel()
        transformer = null

        outputFile?.delete()
        outputFile = null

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
