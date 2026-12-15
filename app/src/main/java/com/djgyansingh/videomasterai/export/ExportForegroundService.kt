package com.djgyansingh.videomasterai.export

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

class ExportForegroundService : Service() {

    companion object {
        const val ACTION_START_EXPORT = "com.djgyansingh.videomasterai.export.action.START_EXPORT"
        const val ACTION_UPDATE_PROGRESS = "com.djgyansingh.videomasterai.export.action.UPDATE_PROGRESS"
        const val ACTION_COMPLETE_EXPORT = "com.djgyansingh.videomasterai.export.action.COMPLETE_EXPORT"
        const val ACTION_FAIL_EXPORT = "com.djgyansingh.videomasterai.export.action.FAIL_EXPORT"
        const val ACTION_CANCEL_EXPORT = "com.djgyansingh.videomasterai.export.action.CANCEL_EXPORT"

        const val EXTRA_PROGRESS_PERCENT = "extra_progress_percent"
        const val EXTRA_OUTPUT_FILE_NAME = "extra_output_file_name"
        const val EXTRA_ERROR_REASON = "extra_error_reason"

        fun startService(context: Context, initialProgress: Int = 0) {
            val intent = Intent(context, ExportForegroundService::class.java).apply {
                action = ACTION_START_EXPORT
                putExtra(EXTRA_PROGRESS_PERCENT, initialProgress.coerceIn(0, 100))
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun updateProgress(context: Context, progressPercent: Int) {
            val intent = Intent(context, ExportForegroundService::class.java).apply {
                action = ACTION_UPDATE_PROGRESS
                putExtra(EXTRA_PROGRESS_PERCENT, progressPercent.coerceIn(0, 100))
            }
            context.startService(intent)
        }

        fun completeExport(context: Context, fileName: String) {
            val intent = Intent(context, ExportForegroundService::class.java).apply {
                action = ACTION_COMPLETE_EXPORT
                putExtra(EXTRA_OUTPUT_FILE_NAME, fileName)
            }
            context.startService(intent)
        }

        fun failExport(context: Context, reason: String) {
            val intent = Intent(context, ExportForegroundService::class.java).apply {
                action = ACTION_FAIL_EXPORT
                putExtra(EXTRA_ERROR_REASON, reason)
            }
            context.startService(intent)
        }

        fun cancelExportService(context: Context) {
            val intent = Intent(context, ExportForegroundService::class.java).apply {
                action = ACTION_CANCEL_EXPORT
            }
            context.startService(intent)
        }
    }

    private lateinit var notificationController: ExportNotificationController
    private var isForegroundStarted = false

    override fun onCreate() {
        super.onCreate()
        notificationController = ExportNotificationController(applicationContext)
        notificationController.ensureChannelCreated()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START_EXPORT
        when (action) {
            ACTION_START_EXPORT -> {
                val percent = intent?.getIntExtra(EXTRA_PROGRESS_PERCENT, 0) ?: 0
                enterForeground(percent)
            }

            ACTION_UPDATE_PROGRESS -> {
                val percent = intent?.getIntExtra(EXTRA_PROGRESS_PERCENT, 0) ?: 0
                if (!isForegroundStarted) {
                    enterForeground(percent)
                } else {
                    notificationController.showProgress(percent)
                }
            }

            ACTION_COMPLETE_EXPORT -> {
                val fileName = intent?.getStringExtra(EXTRA_OUTPUT_FILE_NAME) ?: "VideoMasterAI.mp4"
                if (!isForegroundStarted) {
                    enterForeground(100)
                }
                notificationController.showCompleted(fileName)
                stopForegroundAndService()
            }

            ACTION_FAIL_EXPORT -> {
                val reason = intent?.getStringExtra(EXTRA_ERROR_REASON) ?: "Export failed"
                if (!isForegroundStarted) {
                    enterForeground(0)
                }
                notificationController.showFailed(reason)
                stopForegroundAndService()
            }

            ACTION_CANCEL_EXPORT -> {
                notificationController.dismiss()
                stopForegroundAndService()
            }
        }
        return START_NOT_STICKY
    }

    private fun enterForeground(progressPercent: Int) {
        val notification = notificationController.buildProgressNotification(progressPercent)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                ExportNotificationController.NOTIFICATION_ID,
                notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING
            )
        } else {
            startForeground(ExportNotificationController.NOTIFICATION_ID, notification)
        }
        isForegroundStarted = true
    }

    private fun stopForegroundAndService() {
        isForegroundStarted = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
        stopSelf()
    }

    override fun onDestroy() {
        isForegroundStarted = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
