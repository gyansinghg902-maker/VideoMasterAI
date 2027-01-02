
package com.djgyansingh.videomasterai.export

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat

class ExportNotificationController(
    private val context: Context
) {

    companion object {
        const val CHANNEL_ID = "videomasterai_export_channel"
        const val CHANNEL_NAME = "Video Export Progress"
        const val NOTIFICATION_ID = 3901

        private const val MAX_NOTIFICATION_TEXT = 240
    }

    private val notificationManager: NotificationManager?
        get() = context.getSystemService(
            Context.NOTIFICATION_SERVICE
        ) as? NotificationManager

    fun ensureChannelCreated() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows progress and status of video exports"
            setShowBadge(false)
            enableVibration(false)
            enableLights(false)
        }

        notificationManager?.createNotificationChannel(channel)
    }

    fun buildProgressNotification(
        progressPercent: Int,
        title: String = "Exporting Video",
        contentIntent: PendingIntent? = defaultLaunchPendingIntent()
    ): Notification {
        ensureChannelCreated()

        val progress = progressPercent.coerceIn(0, 100)

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle(title)
            .setContentText("Export progress: $progress%")
            .setProgress(100, progress, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .apply {
                contentIntent?.let { setContentIntent(it) }
            }
            .build()
    }

    fun buildCompletedNotification(
        fileName: String,
        title: String = "Export Complete",
        contentIntent: PendingIntent? = defaultLaunchPendingIntent()
    ): Notification {
        ensureChannelCreated()

        val safeFileName = fileName
            .ifBlank { "Your video is ready" }
            .take(MAX_NOTIFICATION_TEXT)

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload_done)
            .setContentTitle(title)
            .setContentText(safeFileName)
            .setProgress(0, 0, false)
            .setOngoing(false)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .apply {
                contentIntent?.let { setContentIntent(it) }
            }
            .build()
    }

    fun buildFailedNotification(
        reason: String,
        title: String = "Export Failed",
        contentIntent: PendingIntent? = defaultLaunchPendingIntent()
    ): Notification {
        ensureChannelCreated()

        val safeReason = reason
            .ifBlank { "Unable to export video. Please try again." }
            .take(MAX_NOTIFICATION_TEXT)

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle(title)
            .setContentText(safeReason)
            .setProgress(0, 0, false)
            .setOngoing(false)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_ERROR)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .apply {
                contentIntent?.let { setContentIntent(it) }
            }
            .build()
    }

    fun showProgress(progressPercent: Int) {
        val notification = buildProgressNotification(progressPercent)
        postNotification(notification)
    }

    fun showCompleted(fileName: String) {
        val notification = buildCompletedNotification(fileName)
        postNotification(notification)
    }

    fun showFailed(reason: String) {
        val notification = buildFailedNotification(reason)
        postNotification(notification)
    }

    fun dismiss() {
        try {
            notificationManager?.cancel(NOTIFICATION_ID)
        } catch (_: SecurityException) {
            // Notification permission may be unavailable.
        }
    }

    private fun postNotification(notification: Notification) {
        if (!canPostNotifications()) return

        try {
            notificationManager?.notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Avoid crashing if notification permission is revoked.
        } catch (_: RuntimeException) {
            // Protect export flow from notification-system failures.
        }
    }

    private fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT < 33) return true

        return context.checkSelfPermission(
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun defaultLaunchPendingIntent(): PendingIntent? {
        val launchIntent = context.packageManager
            .getLaunchIntentForPackage(context.packageName)
            ?: return null

        launchIntent.addFlags(
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        )

        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            PendingIntent.FLAG_IMMUTABLE

        return PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            launchIntent,
            flags
        )
    }
}
