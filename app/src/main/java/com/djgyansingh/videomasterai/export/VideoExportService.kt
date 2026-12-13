
package com.djgyansingh.videomasterai.export

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(UnstableApi::class)
class VideoExportService : Service() {

    private val serviceScope =
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var transformer: Transformer? = null
    private var progressJob: Job? = null
    private var outputFile: File? = null
    private var isStopping = false
    private var exportGeneration = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (intent?.action == ACTION_CANCEL_EXPORT) {
            stopExportAndService(
                ExportUiState.Error("एक्सपोर्ट रद्द कर दिया गया।"),
                "एक्सपोर्ट रद्द कर दिया गया"
            )
            return START_NOT_STICKY
        }

        val uriString = intent?.getStringExtra(EXTRA_INPUT_URI)

        if (uriString.isNullOrBlank()) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        if (transformer != null) {
            transformer?.cancel()
            progressJob?.cancel()
            outputFile?.delete()
            transformer = null
            progressJob = null
            outputFile = null
        }

        isStopping = false
        val generation = ++exportGeneration

        val width = intent.getIntExtra(EXTRA_WIDTH, 1080)
        val height = intent.getIntExtra(EXTRA_HEIGHT, 1920)
        val fps = intent.getIntExtra(EXTRA_FPS, 30)
        val bitrateMbps =
            intent.getIntExtra(EXTRA_BITRATE_MBPS, 12)
        val hdrEnabled =
            intent.getBooleanExtra(EXTRA_HDR_ENABLED, false)

        try {
            val foregroundType =
                when {
                    Build.VERSION.SDK_INT >= 35 ->
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING

                    Build.VERSION.SDK_INT >= 34 ->
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC

                    else -> 0
                }

            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildProgressNotification(0, true),
                foregroundType
            )

            startTransformerExport(
                inputUri = Uri.parse(uriString),
                width = width,
                height = height,
                fps = fps,
                bitrateMbps = bitrateMbps,
                hdrEnabled = hdrEnabled,
                generation = generation
            )

        } catch (e: Exception) {
            stopExportAndService(
                ExportUiState.Error(
                    e.localizedMessage ?: "Export शुरू नहीं हो सका।"
                ),
                "एक्सपोर्ट शुरू नहीं हो सका"
            )
        }

        return START_NOT_STICKY
    }

    private fun startTransformerExport(
        inputUri: Uri,
        width: Int,
        height: Int,
        fps: Int,
        bitrateMbps: Int,
        hdrEnabled: Boolean,
        generation: Int
    ) {

        val config = ResolvedExportConfig(
            width = width.coerceIn(360, 7680),
            height = height.coerceIn(360, 7680),
            fps = fps.coerceIn(15, 60),
            bitrateBps = bitrateMbps.coerceIn(1, 120) * 1_000_000,
            hdrEnabled = hdrEnabled,
            audioSampleRateHz = 48000,
            audioBitrateBps = 192000
        )

        val file = File(
            cacheDir,
            "export_${System.currentTimeMillis()}.mp4"
        )

        outputFile = file

        try {
            val mediaItem = MediaItem.fromUri(inputUri)

            val editedItem =
                EditedMediaItem.Builder(mediaItem)
                    .setEffects(
                        ExportConfigMapper.buildVideoEffects(config)
                    )
                    .build()

            val composition =
                ExportConfigMapper.buildComposition(
                    listOf(editedItem),
                    config
                )

            val encoderFactory =
                ExportConfigMapper.buildEncoderFactory(
                    applicationContext,
                    config
                )

            _exportState.value =
                ExportUiState.Exporting(0)

            val newTransformer =
                Transformer.Builder(applicationContext)
                    .setLooper(Looper.getMainLooper())
                    .setEncoderFactory(encoderFactory)
                    .addListener(
                        object : Transformer.Listener {

                            override fun onCompleted(
                                composition: Composition,
                                exportResult: ExportResult
                            ) {
                                if (isStopping || generation != exportGeneration) return

                                progressJob?.cancel()
                                progressJob = null
                                transformer = null

                                serviceScope.launch {
                                    val savedUri =
                                        withContext(Dispatchers.IO) {
                                            MediaStoreExporter.saveVideoToGallery(
                                                applicationContext,
                                                file
                                            )
                                        }

                                    if (generation != exportGeneration) return@launch

                                    file.delete()
                                    outputFile = null

                                    if (savedUri != null) {
                                        stopExportAndService(
                                            ExportUiState.Success(
                                                "वीडियो Gallery में सेव हो गया: $savedUri"
                                            ),
                                            "वीडियो Gallery में सेव हो गया"
                                        )
                                    } else {
                                        stopExportAndService(
                                            ExportUiState.Error(
                                                "वीडियो Gallery में सेव नहीं हो सका।"
                                            ),
                                            "वीडियो सेव करने में समस्या आई"
                                        )
                                    }
                                }
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exportException: ExportException
                            ) {
                                if (isStopping || generation != exportGeneration) return

                                progressJob?.cancel()
                                progressJob = null
                                transformer = null

                                file.delete()
                                outputFile = null

                                stopExportAndService(
                                    ExportUiState.Error(
                                        exportException.message
                                            ?: "वीडियो एक्सपोर्ट विफल हुआ।"
                                    ),
                                    "वीडियो एक्सपोर्ट विफल रहा"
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

            progressJob = serviceScope.launch {
                while (isActive &&
                    !isStopping &&
                    generation == exportGeneration
                ) {
                    val state =
                        newTransformer.getProgress(holder)

                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        val percent =
                            holder.progress.coerceIn(0, 100)

                        _exportState.value =
                            ExportUiState.Exporting(percent)

                        updateProgressNotification(percent)
                    }

                    delay(250L)
                }
            }

        } catch (e: Exception) {
            file.delete()
            outputFile = null

            if (generation == exportGeneration) {
                stopExportAndService(
                    ExportUiState.Error(
                        e.localizedMessage ?: "Export में त्रुटि हुई।"
                    ),
                    "वीडियो एक्सपोर्ट विफल रहा"
                )
            }
        }
    }

    @androidx.annotation.RequiresApi(35)
    override fun onTimeout(
        startId: Int,
        fgsType: Int
    ) {
        stopExportAndService(
            ExportUiState.Error(
                "बैकग्राउंड एक्सपोर्ट की समय-सीमा समाप्त हुई।"
            ),
            "एक्सपोर्ट की समय-सीमा समाप्त हुई"
        )
    }

    private fun stopExportAndService(
        finalState: ExportUiState,
        notificationMessage: String?
    ) {
        if (isStopping) return

        isStopping = true
        exportGeneration++

        progressJob?.cancel()
        progressJob = null

        transformer?.cancel()
        transformer = null

        outputFile?.delete()
        outputFile = null

        _exportState.value = finalState

        notificationMessage?.let {
            showCompletionNotification(it)
        }

        ServiceCompat.stopForeground(
            this,
            ServiceCompat.STOP_FOREGROUND_REMOVE
        )

        stopSelf()
    }

    override fun onDestroy() {
        isStopping = true
        exportGeneration++

        progressJob?.cancel()
        transformer?.cancel()
        transformer = null

        outputFile?.delete()
        outputFile = null

        serviceScope.cancel()

        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Video Master AI Export",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "वीडियो एक्सपोर्ट की प्रगति"
            }

            val manager =
                getSystemService(Context.NOTIFICATION_SERVICE)
                    as NotificationManager

            manager.createNotificationChannel(channel)
        }
    }

    private fun buildProgressNotification(
        progress: Int,
        indeterminate: Boolean
    ): Notification {

        val cancelIntent =
            Intent(this, VideoExportService::class.java).apply {
                action = ACTION_CANCEL_EXPORT
            }

        val cancelPendingIntent =
            PendingIntent.getService(
                this,
                CANCEL_REQUEST_CODE,
                cancelIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
            )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Video Master AI")
            .setContentText(
                if (indeterminate) {
                    "वीडियो एक्सपोर्ट तैयार हो रहा है..."
                } else {
                    "वीडियो एक्सपोर्ट हो रहा है: $progress%"
                }
            )
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setProgress(100, progress, indeterminate)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "रद्द करें",
                cancelPendingIntent
            )
            .build()
    }

    private fun updateProgressNotification(progress: Int) {
        val manager =
            getSystemService(Context.NOTIFICATION_SERVICE)
                as NotificationManager

        manager.notify(
            NOTIFICATION_ID,
            buildProgressNotification(progress, false)
        )
    }

    private fun showCompletionNotification(message: String) {
        val manager =
            getSystemService(Context.NOTIFICATION_SERVICE)
                as NotificationManager

        val notification =
            NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Video Master AI")
                .setContentText(message)
                .setSmallIcon(android.R.drawable.stat_sys_upload_done)
                .setAutoCancel(true)
                .build()

        manager.notify(NOTIFICATION_ID + 1, notification)
    }

    companion object {

        private const val CHANNEL_ID =
            "video_master_ai_export_channel"

        private const val NOTIFICATION_ID = 1001
        private const val CANCEL_REQUEST_CODE = 1002

        const val ACTION_CANCEL_EXPORT =
            "com.djgyansingh.videomasterai.action.CANCEL_EXPORT"

        const val EXTRA_INPUT_URI = "extra_input_uri"
        const val EXTRA_WIDTH = "extra_width"
        const val EXTRA_HEIGHT = "extra_height"
        const val EXTRA_FPS = "extra_fps"
        const val EXTRA_BITRATE_MBPS = "extra_bitrate_mbps"
        const val EXTRA_HDR_ENABLED = "extra_hdr_enabled"

        private val _exportState =
            MutableStateFlow<ExportUiState>(ExportUiState.Idle)

        val exportState: StateFlow<ExportUiState> =
            _exportState.asStateFlow()

        fun startService(
            context: Context,
            inputUri: Uri,
            width: Int,
            height: Int,
            fps: Int,
            bitrateMbps: Int,
            hdrEnabled: Boolean
        ) {
            val intent =
                Intent(context, VideoExportService::class.java).apply {
                    putExtra(EXTRA_INPUT_URI, inputUri.toString())
                    putExtra(EXTRA_WIDTH, width)
                    putExtra(EXTRA_HEIGHT, height)
                    putExtra(EXTRA_FPS, fps)
                    putExtra(EXTRA_BITRATE_MBPS, bitrateMbps)
                    putExtra(EXTRA_HDR_ENABLED, hdrEnabled)
                }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun cancelService(context: Context) {
            val intent =
                Intent(context, VideoExportService::class.java).apply {
                    action = ACTION_CANCEL_EXPORT
                }

            context.startService(intent)
        }
    }
}
