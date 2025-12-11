package com.golok.easydownload.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.golok.easydownload.EasyDownloadApp
import com.golok.easydownload.MainActivity
import com.golok.easydownload.R
import com.golok.easydownload.download.DownloadRepository
import com.golok.easydownload.download.DownloadState
import com.golok.easydownload.utils.NotificationHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

class DownloadService : Service() {

    private val binder = LocalBinder()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val activeDownloads = mutableMapOf<String, Job>()

    companion object {
        private const val TAG = "DownloadService"
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "download_service_channel"
        private const val AUTO_REMOVE_DELAY = 3000L // 3 seconds

        const val ACTION_START_DOWNLOAD = "START_DOWNLOAD"
        const val ACTION_STOP_DOWNLOAD = "STOP_DOWNLOAD"
        const val ACTION_CANCEL_ALL = "CANCEL_ALL"

        const val EXTRA_DOWNLOAD_URL = "download_url"
        const val EXTRA_FILENAME = "filename"
        const val EXTRA_DOWNLOAD_ID = "download_id"

        fun startDownload(
            context: Context,
            downloadUrl: String,
            filename: String,
            downloadId: String
        ) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_START_DOWNLOAD
                putExtra(EXTRA_DOWNLOAD_URL, downloadUrl)
                putExtra(EXTRA_FILENAME, filename)
                putExtra(EXTRA_DOWNLOAD_ID, downloadId)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopDownload(context: Context, downloadId: String) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_STOP_DOWNLOAD
                putExtra(EXTRA_DOWNLOAD_ID, downloadId)
            }
            context.startService(intent)
        }

        fun cancelAll(context: Context) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_CANCEL_ALL
            }
            context.startService(intent)
        }
    }

    inner class LocalBinder : Binder() {
        fun getService(): DownloadService = this@DownloadService
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "✅ DownloadService created")
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_DOWNLOAD -> {
                val url = intent.getStringExtra(EXTRA_DOWNLOAD_URL) ?: return START_NOT_STICKY
                val filename = intent.getStringExtra(EXTRA_FILENAME) ?: return START_NOT_STICKY
                val downloadId = intent.getStringExtra(EXTRA_DOWNLOAD_ID) ?: return START_NOT_STICKY

                startForeground(NOTIFICATION_ID, createServiceNotification())
                handleDownload(url, filename, downloadId)
            }
            ACTION_STOP_DOWNLOAD -> {
                val downloadId = intent.getStringExtra(EXTRA_DOWNLOAD_ID)
                downloadId?.let { cancelDownload(it) }
            }
            ACTION_CANCEL_ALL -> {
                cancelAllDownloads()
            }
        }

        return START_STICKY
    }

    private fun handleDownload(url: String, filename: String, downloadId: String) {
        if (activeDownloads.containsKey(downloadId)) {
            Log.w(TAG, "⚠️ Download already in progress: $downloadId")
            return
        }

        val job = serviceScope.launch {
            try {
                Log.d(TAG, "🚀 Starting background download: $filename")

                val downloadManager = (application as EasyDownloadApp).downloadManager
                val progressFlow = downloadManager.startDownload(url, filename, downloadId)

                DownloadRepository.addDownload(downloadId, progressFlow)

                progressFlow.collect { progress ->
                    when (progress.state) {
                        DownloadState.DOWNLOADING -> {
                            updateServiceNotification(progress.fileName, progress.progress)

                            NotificationHelper.showDownloadProgressNotification(
                                context = this@DownloadService,
                                downloadId = downloadId,
                                fileName = progress.fileName,
                                progress = progress.progress,
                                speed = formatSpeed(progress.speed)
                            )
                        }

                        DownloadState.COMPLETED -> {
                            Log.d(TAG, "✅ Download completed: ${progress.fileName}")

                            NotificationHelper.showDownloadCompletedNotification(
                                context = this@DownloadService,
                                downloadId = downloadId,
                                fileName = progress.fileName
                            )

                            activeDownloads.remove(downloadId)

                            // ✅ AUTO-REMOVE completed download after delay
                            serviceScope.launch {
                                delay(AUTO_REMOVE_DELAY)
                                DownloadRepository.removeDownload(downloadId)
                                Log.d(TAG, "🗑️ Auto-removed completed download: $downloadId")
                            }

                            checkAndStopService()
                        }

                        DownloadState.FAILED -> {
                            Log.e(TAG, "❌ Download failed: ${progress.error}")

                            NotificationHelper.showDownloadFailedNotification(
                                context = this@DownloadService,
                                downloadId = downloadId,
                                fileName = progress.fileName,
                                error = progress.error ?: "Unknown error"
                            )

                            activeDownloads.remove(downloadId)

                            // ✅ AUTO-REMOVE failed download after delay
                            serviceScope.launch {
                                delay(AUTO_REMOVE_DELAY)
                                DownloadRepository.removeDownload(downloadId)
                                Log.d(TAG, "🗑️ Auto-removed failed download: $downloadId")
                            }

                            checkAndStopService()
                        }

                        DownloadState.PAUSED -> {
                            Log.d(TAG, "⏸️ Download paused: ${progress.fileName}")
                            updateServiceNotification(progress.fileName, progress.progress, isPaused = true)
                        }

                        DownloadState.CANCELLED -> {
                            Log.d(TAG, "🛑 Download cancelled: ${progress.fileName}")
                            activeDownloads.remove(downloadId)

                            // Remove immediately when cancelled
                            DownloadRepository.removeDownload(downloadId)

                            checkAndStopService()
                        }

                        DownloadState.PENDING -> {
                            Log.d(TAG, "⏳ Download pending: ${progress.fileName}")
                        }
                    }
                }

            } catch (e: CancellationException) {
                Log.d(TAG, "🛑 Download cancelled: $filename")
                activeDownloads.remove(downloadId)
                DownloadRepository.removeDownload(downloadId)
                checkAndStopService()
            } catch (e: Exception) {
                Log.e(TAG, "❌ Download error: ${e.message}", e)
                activeDownloads.remove(downloadId)
                checkAndStopService()
            }
        }

        activeDownloads[downloadId] = job
    }

    private fun cancelDownload(downloadId: String) {
        Log.d(TAG, "🛑 Cancelling download: $downloadId")
        activeDownloads[downloadId]?.cancel()
        activeDownloads.remove(downloadId)
        DownloadRepository.removeDownload(downloadId)
        checkAndStopService()
    }

    private fun cancelAllDownloads() {
        Log.d(TAG, "🛑 Cancelling all downloads")
        activeDownloads.values.forEach { it.cancel() }
        activeDownloads.clear()

        // Clear all downloads from repository
        DownloadRepository.clearAll()

        stopForeground(true)
        stopSelf()
    }

    private fun checkAndStopService() {
        if (activeDownloads.isEmpty()) {
            Log.d(TAG, "✅ No more downloads, stopping service")
            stopForeground(true)
            stopSelf()
        } else {
            Log.d(TAG, "📊 ${activeDownloads.size} download(s) still active")
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Download Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps downloads running in background"
                setShowBadge(false)
            }

            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun createServiceNotification() =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Easy Download")
            .setContentText("Download service is running")
            .setSmallIcon(R.drawable.ic_download)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setContentIntent(createPendingIntent())
            .build()

    private fun updateServiceNotification(filename: String, progress: Int, isPaused: Boolean = false) {
        val text = if (isPaused) {
            "$filename - Paused at $progress%"
        } else {
            "$filename - $progress%"
        }

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(if (isPaused) "Download Paused" else "Downloading")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_download)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(100, progress, false)
            .setOngoing(!isPaused)
            .setContentIntent(createPendingIntent())
            .build()

        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun createPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return PendingIntent.getActivity(this, 0, intent, flags)
    }

    private fun formatSpeed(bytesPerSecond: Long): String {
        return when {
            bytesPerSecond < 1024 -> "$bytesPerSecond B/s"
            bytesPerSecond < 1024 * 1024 -> String.format(
                Locale.getDefault(),
                "%.1f KB/s",
                bytesPerSecond / 1024.0
            )
            else -> String.format(
                Locale.getDefault(),
                "%.1f MB/s",
                bytesPerSecond / (1024.0 * 1024.0)
            )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "🛑 DownloadService destroyed")
        serviceScope.cancel()
        activeDownloads.clear()
    }
}