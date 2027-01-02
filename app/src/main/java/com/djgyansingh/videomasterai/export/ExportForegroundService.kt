
package com.djgyansingh.videomasterai.export

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

class ExportForegroundService : Service() {

    companion object {

        const val ACTION_START_EXPORT =
            "com.djgyansingh.videomasterai.export.action.START_EXPORT"

        const val ACTION_UPDATE_PROGRESS =
            "com.djgyansingh.videomasterai.export.action.UPDATE_PROGRESS"

        const val ACTION_COMPLETE_EXPORT =
            "com.djgyansingh.videomasterai.export.action.COMPLETE_EXPORT"

        const val ACTION_FAIL_EXPORT =
            "com.djgyansingh.videomasterai.export.action.FAIL_EXPORT"

        const val ACTION_CANCEL_EXPORT =
            "com.djgyansingh.videomasterai.export.action.CANCEL_EXPORT"

        const val EXTRA_PROGRESS_PERCENT = "extra_progress_percent"
        const val EXTRA_OUTPUT_FILE_NAME = "extra_output_file_name"
        const val EXTRA_ERROR_REASON = "extra_error_reason"

        fun startService(
            context: Context,
            initialProgress: Int = 0
        ) {
            val intent = Intent(
                context,
                ExportForegroundService::class.java
            ).apply {
                action = ACTION_START_EXPORT
                putExtra(
                    EXTRA_PROGRESS_PERCENT,
                    initialProgress.coerceIn(0, 100)
                )
            }

            ContextCompat.startForegroundService(context, intent)
        }

        private fun sendAction(
            context: Context,
            action: String,
            key: String? = null,
            value: String? = null
        ) {
            val intent = Intent(
                context,
                ExportForegroundService::class.java
            ).apply {
                this.action = action

                if (key != null && value != null) {
                    putExtra(key, value)
                }
            }

            runCatching {
                context.startService(intent)
            }
        }

        fun updateProgress(
            context: Context,
            progressPercent: Int
        ) {
            val intent = Intent(
                context,
                ExportForegroundService::class.java
            ).apply {
                action = ACTION_UPDATE_PROGRESS
                putExtra(
                    EXTRA_PROGRESS_PERCENT,
                    progressPercent.coerceIn(0, 100)
                )
            }

            runCatching {
                context.startService(intent)
            }
        }

        fun completeExport(
            context: Context,
            fileName: String
        ) {
            sendAction(
                context,
                ACTION_COMPLETE_EXPORT,
                EXTRA_OUTPUT_FILE_NAME,
                fileName
            )
        }

        fun failExport(
            context: Context,
            reason: String
        ) {
            sendAction(
                context,
                ACTION_FAIL_EXPORT,
                EXTRA_ERROR_REASON,
                reason
            )
        }

        fun cancelExportService(context: Context) {
            sendAction(context, ACTION_CANCEL_EXPORT)
        }
    }

    private lateinit var notificationController:
        ExportNotificationController

    private var isForegroundStarted = false

    override fun onCreate() {
        super.onCreate()

        notificationController =
            ExportNotificationController(applicationContext)

        notificationController.ensureChannelCreated()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        when (intent?.action ?: ACTION_START_EXPORT) {

            ACTION_START_EXPORT -> {
                val progress = intent?.getIntExtra(
                    EXTRA_PROGRESS_PERCENT,
                    0
                ) ?: 0

                enterForeground(progress)
            }

            ACTION_UPDATE_PROGRESS -> {
                val progress = intent?.getIntExtra(
                    EXTRA_PROGRESS_PERCENT,
                    0
                ) ?: 0

                if (!isForegroundStarted) {
                    enterForeground(progress)
                } else {
                    notificationController.showProgress(progress)
                }
            }

            ACTION_COMPLETE_EXPORT -> {
                val fileName = intent?.getStringExtra(
                    EXTRA_OUTPUT_FILE_NAME
                ) ?: "VideoMasterAI.mp4"

                notificationController.showCompleted(fileName)
                stopForegroundAndService()
            }

            ACTION_FAIL_EXPORT -> {
                val reason = intent?.getStringExtra(
                    EXTRA_ERROR_REASON
                ) ?: "Export failed"

                notificationController.showFailed(reason)
                stopForegroundAndService()
            }

            ACTION_CANCEL_EXPORT -> {
                notificationController.dismiss()
                stopForegroundAndService()
            }

            else -> {
                stopForegroundAndService()
            }
        }

        return START_NOT_STICKY
    }

    private fun enterForeground(progressPercent: Int) {

        val notification =
            notificationController.buildProgressNotification(
                progressPercent.coerceIn(0, 100)
            )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {

                ServiceCompat.startForeground(
                    this,
                    ExportNotificationController.NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING
                )

            } else {

                startForeground(
                    ExportNotificationController.NOTIFICATION_ID,
                    notification
                )
            }

            isForegroundStarted = true

        } catch (error: Exception) {
            isForegroundStarted = false
            stopSelf()
        }
    }

    private fun stopForegroundAndService() {

        if (isForegroundStarted) {
            ServiceCompat.stopForeground(
                this,
                ServiceCompat.STOP_FOREGROUND_DETACH
            )
        }

        isForegroundStarted = false
        stopSelf()
    }

    override fun onDestroy() {
        isForegroundStarted = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
