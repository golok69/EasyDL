package com.golok.easydownload.download

import android.util.Log
import com.golok.easydownload.network.RetrofitClient
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * Application-level download tracker that survives fragment lifecycle
 * Manages server-side downloads and polls for status updates
 */
object DownloadTracker {
    private const val TAG = "DownloadTracker"
    private const val POLLING_INTERVAL_MS = 1000L
    private const val TIMEOUT_MS = 1000L * 60 * 5 // 5 minutes

    // Use Application scope to survive fragment destruction
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val activeServerDownloads = ConcurrentHashMap<String, Job>()
    private val downloadStatus = ConcurrentHashMap<String, MutableStateFlow<ServerDownloadStatus>>()

    data class ServerDownloadStatus(
        val downloadId: String,
        val status: String,
        val progress: Int,
        val speed: String,
        val error: String? = null,
        val downloadUrl: String? = null,
        val videoInfo: VideoInfo? = null
    )

    data class VideoInfo(
        val title: String?,
        val thumbnail: String?,
        val author: String?
    )

    /**
     * Start tracking a server download
     */
    fun startTracking(
        downloadId: String,
        onCompleted: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        Log.d(TAG, "🎯 Starting to track download: $downloadId")

        // Create status flow
        val statusFlow = MutableStateFlow(
            ServerDownloadStatus(
                downloadId = downloadId,
                status = "queued",
                progress = 0,
                speed = "0 KB/s"
            )
        )
        downloadStatus[downloadId] = statusFlow

        // Start polling job
        val job = scope.launch {
            try {
                pollServerDownload(downloadId, onCompleted, onError)
            } catch (e: CancellationException) {
                Log.d(TAG, "Download tracking cancelled: $downloadId")
            } catch (e: Exception) {
                Log.e(TAG, "Error tracking download: $downloadId", e)
                onError("Tracking error: ${e.message}")
            }
        }

        activeServerDownloads[downloadId] = job
    }

    /**
     * Get status flow for a download
     */
    fun getStatusFlow(downloadId: String): StateFlow<ServerDownloadStatus>? {
        return downloadStatus[downloadId]
    }

    /**
     * Stop tracking a download
     */
    fun stopTracking(downloadId: String) {
        activeServerDownloads[downloadId]?.cancel()
        activeServerDownloads.remove(downloadId)
        downloadStatus.remove(downloadId)
        Log.d(TAG, "🛑 Stopped tracking: $downloadId")
    }

    /**
     * Poll server for download status
     */
    private suspend fun pollServerDownload(
        downloadId: String,
        onCompleted: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val startTime = System.currentTimeMillis()
        var lastProgress = -1
        var failCount = 0
        val maxFailures = 3

        while (System.currentTimeMillis() - startTime < TIMEOUT_MS) {
            try {
                val statusResp = RetrofitClient.apiService.getStatus(downloadId)

                if (!statusResp.isSuccessful) {
                    failCount++
                    if (failCount >= maxFailures) {
                        onError("Connection lost")
                        break
                    }
                    delay(POLLING_INTERVAL_MS)
                    continue
                }

                failCount = 0
                val status = statusResp.body() ?: continue

                val currentProgress = status.progress.toInt()

                // Update status flow
                val videoInfo = status.videoInfo?.let {
                    VideoInfo(
                        title = it.title,
                        thumbnail = it.thumbnail,
                        author = it.author
                    )
                }

                downloadStatus[downloadId]?.value = ServerDownloadStatus(
                    downloadId = downloadId,
                    status = status.status,
                    progress = currentProgress,
                    speed = status.speed ?: "0 KB/s",
                    error = status.error,
                    downloadUrl = status.downloadUrl,
                    videoInfo = videoInfo
                )

                // Log only on progress change
                if (currentProgress != lastProgress) {
                    Log.d(TAG, "[$downloadId] Progress: $currentProgress% - ${status.speed}")
                    lastProgress = currentProgress
                }

                when {
                    status.status.equals("completed", ignoreCase = true) -> {
                        Log.d(TAG, "[$downloadId] ✅ Completed")
                        status.downloadUrl?.let { onCompleted(it) }
                        break
                    }

                    status.status.equals("failed", ignoreCase = true) -> {
                        Log.e(TAG, "[$downloadId] ❌ Failed: ${status.error}")
                        onError("Download failed: ${status.error ?: "Unknown error"}")
                        break
                    }
                }

            } catch (e: CancellationException) {
                throw e // Re-throw to stop polling
            } catch (e: Exception) {
                Log.w(TAG, "Poll error for $downloadId: ${e.message}")
                failCount++
                if (failCount >= maxFailures) {
                    onError("Connection lost")
                    break
                }
            }

            delay(POLLING_INTERVAL_MS)
        }

        // Timeout check
        if (System.currentTimeMillis() - startTime >= TIMEOUT_MS) {
            onError("Download timeout")
        }

        // Cleanup
        activeServerDownloads.remove(downloadId)
    }

    /**
     * Get all active downloads
     */
    fun getActiveDownloads(): Map<String, StateFlow<ServerDownloadStatus>> {
        return downloadStatus
    }

    /**
     * Cleanup all downloads (call on app exit)
     */
    fun cleanup() {
        activeServerDownloads.values.forEach { it.cancel() }
        activeServerDownloads.clear()
        downloadStatus.clear()
    }
}