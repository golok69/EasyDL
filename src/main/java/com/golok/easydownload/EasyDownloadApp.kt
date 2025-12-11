package com.golok.easydownload

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.golok.easydownload.download.MultiThreadDownloadManager

class EasyDownloadApp : Application() {

    lateinit var downloadManager: MultiThreadDownloadManager
        private set

    override fun onCreate() {
        super.onCreate()

        // Initialize download manager
        downloadManager = MultiThreadDownloadManager(this)

        // Create notification channels
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)

            // Download Progress Channel (existing)
            val downloadChannel = NotificationChannel(
                "download_channel",
                "Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Download progress notifications"
                setShowBadge(false)
            }

            // Download Complete Channel (new)
            val completeChannel = NotificationChannel(
                "download_complete_channel",
                "Download Complete",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifies when downloads are completed"
                setShowBadge(true)
            }

            // Clipboard Detection Channel (existing)
            val clipboardChannel = NotificationChannel(
                "clipboard_channel",
                "Clipboard Detection",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Video link detection alerts"
            }

            // Recommended Content Channel (new)
            val recommendationsChannel = NotificationChannel(
                "recommendations_channel",
                "Recommended Content",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Recommendations for videos and music you might like"
                setShowBadge(false)
            }

            // Tool Updates Channel (new)
            val toolsChannel = NotificationChannel(
                "tool_notifications_channel",
                "Tool Updates",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Notifications about new tools and features"
                setShowBadge(false)
            }

            manager.createNotificationChannels(listOf(
                downloadChannel,
                completeChannel,
                clipboardChannel,
                recommendationsChannel,
                toolsChannel
            ))
        }
    }
}