package com.golok.easydownload.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.golok.easydownload.MainActivity
import com.golok.easydownload.R
import com.golok.easydownload.ui.activities.NotificationSettingsActivity

object NotificationHelper {

    private const val CHANNEL_ID_DOWNLOAD_PROGRESS = "download_channel"
    private const val CHANNEL_ID_DOWNLOAD_COMPLETE = "download_complete_channel"
    private const val CHANNEL_ID_RECOMMENDATIONS = "recommendations_channel"
    private const val CHANNEL_ID_TOOLS = "tool_notifications_channel"

    /**
     * Check if a specific notification type is enabled
     */
    private fun isNotificationEnabled(context: Context, settingKey: String): Boolean {
        val settings = NotificationSettingsActivity.getSettings(context)
        return when (settingKey) {
            NotificationSettingsActivity.KEY_DOWNLOAD_PROGRESS -> settings.downloadProgress
            NotificationSettingsActivity.KEY_DOWNLOAD_COMPLETED -> settings.downloadCompleted
            NotificationSettingsActivity.KEY_RECOMMENDED_CONTENTS -> settings.recommendedContents
            NotificationSettingsActivity.KEY_TOOL_NOTIFICATIONS -> settings.toolNotifications
            else -> true
        }
    }

    /**
     * Show download progress notification
     * Only shows if user enabled "Download progress" in settings
     */
    fun showDownloadProgressNotification(
        context: Context,
        downloadId: String,
        fileName: String,
        progress: Int,
        speed: String
    ) {
        // ✅ CHECK SETTING - Only show if enabled
        if (!isNotificationEnabled(context, NotificationSettingsActivity.KEY_DOWNLOAD_PROGRESS)) {
            return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_DOWNLOAD_PROGRESS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Downloading")
            .setContentText(fileName)
            .setProgress(100, progress, false)
            .setSubText("$speed • $progress%")
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(downloadId.hashCode(), notification)
        } catch (e: SecurityException) {
            // Permission not granted
        }
    }

    /**
     * Show download completed notification
     * Only shows if user enabled "Download completed" in settings
     */
    fun showDownloadCompletedNotification(
        context: Context,
        downloadId: String,
        fileName: String
    ) {
        // ✅ CHECK SETTING - Only show if enabled
        if (!isNotificationEnabled(context, NotificationSettingsActivity.KEY_DOWNLOAD_COMPLETED)) {
            // Even if disabled, still cancel the progress notification
            cancelNotification(context, downloadId.hashCode())
            return
        }

        // Cancel progress notification
        cancelNotification(context, downloadId.hashCode())

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("open_files", true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_DOWNLOAD_COMPLETE)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Download Complete ✓")
            .setContentText(fileName)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(
                (downloadId + "_complete").hashCode(),
                notification
            )
        } catch (e: SecurityException) {
            // Permission not granted
        }
    }

    /**
     * Show download failed notification
     * Always shows (no setting to disable error notifications)
     */
    fun showDownloadFailedNotification(
        context: Context,
        downloadId: String,
        fileName: String,
        error: String
    ) {
        // Cancel progress notification
        cancelNotification(context, downloadId.hashCode())

        val intent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_DOWNLOAD_COMPLETE)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle("Download Failed")
            .setContentText(fileName)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$fileName\n\nError: $error"))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(
                (downloadId + "_failed").hashCode(),
                notification
            )
        } catch (e: SecurityException) {
            // Permission not granted
        }
    }

    /**
     * Show recommendation notification
     * Only shows if user enabled "Recommended contents" in settings
     */
    fun showRecommendationNotification(
        context: Context,
        title: String,
        message: String
    ) {
        // ✅ CHECK SETTING - Only show if enabled
        if (!isNotificationEnabled(context, NotificationSettingsActivity.KEY_RECOMMENDED_CONTENTS)) {
            return
        }

        val intent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_RECOMMENDATIONS)
            .setSmallIcon(R.drawable.ic_notifications)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(
                System.currentTimeMillis().toInt(),
                notification
            )
        } catch (e: SecurityException) {
            // Permission not granted
        }
    }

    /**
     * Show tool update notification
     * Only shows if user enabled "Tool notifications" in settings
     */
    fun showToolUpdateNotification(
        context: Context,
        toolName: String,
        description: String
    ) {
        // ✅ CHECK SETTING - Only show if enabled
        if (!isNotificationEnabled(context, NotificationSettingsActivity.KEY_TOOL_NOTIFICATIONS)) {
            return
        }

        val intent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_TOOLS)
            .setSmallIcon(R.drawable.ic_notifications)
            .setContentTitle("New Tool Available 🎉")
            .setContentText("$toolName - $description")
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(
                System.currentTimeMillis().toInt(),
                notification
            )
        } catch (e: SecurityException) {
            // Permission not granted
        }
    }

    /**
     * Cancel a specific notification
     */
    fun cancelNotification(context: Context, notificationId: Int) {
        try {
            NotificationManagerCompat.from(context).cancel(notificationId)
        } catch (e: SecurityException) {
            // Permission not granted
        }
    }

    /**
     * Cancel all notifications
     */
    fun cancelAllNotifications(context: Context) {
        try {
            NotificationManagerCompat.from(context).cancelAll()
        } catch (e: SecurityException) {
            // Permission not granted
        }
    }
}