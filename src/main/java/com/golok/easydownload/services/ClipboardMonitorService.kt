package com.golok.easydownload.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.golok.easydownload.MainActivity
import com.golok.easydownload.R
import com.golok.easydownload.network.ClipboardCheckResponse
import com.golok.easydownload.network.ClipboardRequest
import com.golok.easydownload.network.RetrofitClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ClipboardMonitorService : Service() {

    private lateinit var clipboardManager: ClipboardManager
    private var lastClipText = ""
    private val apiService by lazy { RetrofitClient.api }

    companion object {
        private const val NOTIFICATION_CHANNEL_ID = "download_channel"
        private const val NOTIFICATION_CHANNEL_NAME = "Download Notifications"
        private const val NOTIFICATION_ID = 1001
    }

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        val clip = clipboardManager.primaryClip
        if (clip != null && clip.itemCount > 0) {
            val text = clip.getItemAt(0).text?.toString() ?: return@OnPrimaryClipChangedListener

            // Avoid duplicate checks
            if (text == lastClipText) return@OnPrimaryClipChangedListener
            lastClipText = text

            // Check if it's a supported URL
            checkUrlInBackground(text)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboardManager.addPrimaryClipChangedListener(clipListener)
        return START_STICKY
    }

    private fun checkUrlInBackground(text: String) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val apiResponse = apiService.checkClipboard(ClipboardRequest(text))

                // Check if the API call was successful
                if (!apiResponse.isSuccessful) {
                    Log.w("ClipboardService", "API call failed: ${apiResponse.code()}")
                    return@launch
                }

                val response = apiResponse.body()

                // Check if response body is not null and has valid data
                if (response != null && response.hasUrl && response.isSupported) {
                    val url = response.url
                    val platform = response.platform

                    if (!url.isNullOrEmpty() && !platform.isNullOrEmpty()) {
                        withContext(Dispatchers.Main) {
                            showDownloadDialog(url, platform)
                        }
                    } else {
                        Log.w("ClipboardService", "checkClipboard returned supported=true but url/platform missing")
                    }
                } else {
                    Log.d("ClipboardService", "URL not supported or no URL detected")
                }
            } catch (e: Exception) {
                Log.e("ClipboardService", "Error checking URL: ${e.message}", e)
            }
        }
    }

    private fun showDownloadDialog(url: String, platform: String) {
        // Show a floating bubble or notification
        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra("AUTO_URL", url)
            putExtra("PLATFORM", platform)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            pendingIntentFlags
        )

        // Create notification with action buttons
        val notification = NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_download)
            .setContentTitle("Video Detected! 🎥")
            .setContentText("$platform video ready to download")
            .setContentIntent(pendingIntent)
            .addAction(
                R.drawable.ic_download,
                "Download Now",
                pendingIntent
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                NOTIFICATION_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for video download alerts"
                enableVibration(true)
            }

            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        clipboardManager.removePrimaryClipChangedListener(clipListener)
    }
}