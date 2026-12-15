package com.djgyansingh.videomasterai.export

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

class ExportNotificationController(
    private val context: Context
) {

    companion object {
        const val CHANNEL_ID = "videomasterai_export_channel"
        const val CHANNEL_NAME = "Video Export Progress"
        const val NOTIFICATION_ID = 3901
    }

    private val notificationManager: NotificationManager?
        get() = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    fun ensureChannelCreated() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows progress and completion status of video exports"
                setShowBadge(false)
            }
            notificationManager?.createNotificationChannel(channel)
        }
    }

    fun buildProgressNotification(
        progressPercent: Int,
        title: String = "Exporting Video",
        contentIntent: PendingIntent? = defaultLaunchPendingIntent()
    ): Notification {
        ensureChannelCreated()
        val clamped = progressPercent.coerceIn(0, 100)
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle(title)
            .setContentText("Progress: $clamped%")
            .setProgress(100, clamped, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .apply {
                if (contentIntent != null) setContentIntent(contentIntent)
            }
            .build()
    }

    fun buildCompletedNotification(
        fileName: String,
        title: String = "Export Complete",
        contentIntent: PendingIntent? = defaultLaunchPendingIntent()
    ): Notification {
        ensureChannelCreated()
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload_done)
            .setContentTitle(title)
            .setContentText(fileName)
            .setProgress(0, 0, false)
            .setOngoing(false)
            .setAutoCancel(true)
            .apply {
                if (contentIntent != null) setContentIntent(contentIntent)
            }
            .build()
    }

    fun buildFailedNotification(
        reason: String,
        title: String = "Export Failed",
        contentIntent: PendingIntent? = defaultLaunchPendingIntent()
    ): Notification {
        ensureChannelCreated()
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle(title)
            .setContentText(reason.ifBlank { "Unable to export video" })
            .setProgress(0, 0, false)
            .setOngoing(false)
            .setAutoCancel(true)
            .apply {
                if (contentIntent != null) setContentIntent(contentIntent)
            }
            .build()
    }

    fun showProgress(progressPercent: Int) {
        notificationManager?.notify(NOTIFICATION_ID, buildProgressNotification(progressPercent))
    }

    fun showCompleted(fileName: String) {
        notificationManager?.notify(NOTIFICATION_ID, buildCompletedNotification(fileName))
    }

    fun showFailed(reason: String) {
        notificationManager?.notify(NOTIFICATION_ID, buildFailedNotification(reason))
    }

    fun dismiss() {
        notificationManager?.cancel(NOTIFICATION_ID)
    }

    private fun defaultLaunchPendingIntent(): PendingIntent? {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, NOTIFICATION_ID, launchIntent, flags)
    }
}
