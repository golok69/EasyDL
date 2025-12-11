package com.golok.easydownload.download

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class DownloadProgress(
    val downloadId: String,
    val fileName: String,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val speed: Long,
    val progress: Int,
    val state: DownloadState,
    val remainingTime: Long? = null,
    val error: String? = null,
    val filePath: String? = null  // Add this to track where file is saved
)

enum class DownloadState {
    PENDING,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED
}

class MultiThreadDownloadManager(private val context: Context) {

    private val downloadsMap = ConcurrentHashMap<String, DownloadJob>()
    private val progressFlows = ConcurrentHashMap<String, MutableStateFlow<DownloadProgress>>()

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    companion object {
        private const val TAG = "DownloadManager"
        private const val THREAD_COUNT = 4
        private const val SPEED_UPDATE_INTERVAL = 500L
    }

    fun startDownload(
        url: String,
        fileName: String,
        downloadId: String = System.currentTimeMillis().toString()
    ): StateFlow<DownloadProgress> {

        Log.d(TAG, "🆕 Starting download - ID: $downloadId")
        Log.d(TAG, "URL: $url")
        Log.d(TAG, "Filename: $fileName")

        val progressFlow = MutableStateFlow(
            DownloadProgress(
                downloadId = downloadId,
                fileName = fileName,
                totalBytes = 0L,
                downloadedBytes = 0L,
                speed = 0L,
                progress = 0,
                state = DownloadState.PENDING,
                filePath = null
            )
        )
        progressFlows[downloadId] = progressFlow

        val job = DownloadJob(
            downloadId = downloadId,
            url = url,
            fileName = fileName,
            progressFlow = progressFlow
        )
        downloadsMap[downloadId] = job

        CoroutineScope(Dispatchers.IO).launch {
            try {
                performDownload(job)
            } catch (e: Exception) {
                Log.e(TAG, "❌ Download failed for $downloadId", e)
                updateProgress(downloadId, state = DownloadState.FAILED, error = e.message)
            }
        }

        return progressFlow
    }

    fun pauseDownload(downloadId: String) {
        downloadsMap[downloadId]?.let { job ->
            job.isPaused = true
            updateProgress(downloadId, state = DownloadState.PAUSED)
            Log.d(TAG, "⏸️ Download paused: $downloadId")
        }
    }

    fun resumeDownload(downloadId: String) {
        downloadsMap[downloadId]?.let { job ->
            job.isPaused = false
            updateProgress(downloadId, state = DownloadState.DOWNLOADING)
            Log.d(TAG, "▶️ Download resumed: $downloadId")

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    performDownload(job)
                } catch (e: Exception) {
                    Log.e(TAG, "Resume failed for $downloadId", e)
                    updateProgress(downloadId, state = DownloadState.FAILED, error = e.message)
                }
            }
        }
    }

    fun cancelDownload(downloadId: String) {
        downloadsMap[downloadId]?.let { job ->
            job.isCancelled = true
            job.outputFile?.delete()
            updateProgress(downloadId, state = DownloadState.CANCELLED)
            downloadsMap.remove(downloadId)
            Log.d(TAG, "❌ Download cancelled: $downloadId")
        }
    }

    fun getProgressFlow(downloadId: String): StateFlow<DownloadProgress>? {
        return progressFlows[downloadId]
    }

    private suspend fun performDownload(job: DownloadJob) = withContext(Dispatchers.IO) {
        Log.d(TAG, "🔍 Testing URL: ${job.url}")

        val supportsRange = testRangeSupport(job.url)

        if (supportsRange) {
            Log.d(TAG, "✅ Server supports range requests - using multi-threaded download")
            performMultiThreadDownload(job)
        } else {
            Log.d(TAG, "⚠️ Server doesn't support range requests - using single-threaded download")
            performSingleThreadDownload(job)
        }
    }

    private suspend fun testRangeSupport(url: String): Boolean = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "🔍 Testing range support for: $url")

            val request = Request.Builder()
                .url(url)
                .head()
                .addHeader("User-Agent", "Mozilla/5.0")
                .build()

            client.newCall(request).execute().use { response ->
                Log.d(TAG, "Response code: ${response.code}")

                if (!response.isSuccessful) {
                    Log.e(TAG, "❌ HEAD request failed: ${response.code} - ${response.message}")
                    return@withContext false
                }

                val acceptsRanges = response.header("Accept-Ranges")
                val contentLength = response.header("Content-Length")
                val hasContentLength = contentLength != null

                Log.d(TAG, "Accept-Ranges: $acceptsRanges")
                Log.d(TAG, "Content-Length: $contentLength")

                val supports = acceptsRanges == "bytes" && hasContentLength
                Log.d(TAG, "Range support: $supports")

                return@withContext supports
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error testing range support", e)
            return@withContext false
        }
    }

    // FIXED: Proper file saving for Android 11+
    private fun createOutputFile(fileName: String): Pair<File?, OutputStream?> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Android 10+ (API 29+) - Use MediaStore
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/EasyDownload")
            }

            val uri = context.contentResolver.insert(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                contentValues
            )

            if (uri != null) {
                val outputStream = context.contentResolver.openOutputStream(uri)
                Log.d(TAG, "✅ Created file via MediaStore: $uri")
                Pair(null, outputStream)  // Return null for file, outputStream for MediaStore
            } else {
                Log.e(TAG, "❌ Failed to create file via MediaStore")
                Pair(null, null)
            }
        } else {
            // Android 9 and below - Use traditional File API
            val downloadDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "EasyDownload"
            )

            if (!downloadDir.exists()) {
                val created = downloadDir.mkdirs()
                Log.d(TAG, "Download directory created: $created - ${downloadDir.absolutePath}")
            }

            val outputFile = File(downloadDir, fileName)
            Log.d(TAG, "✅ Created file: ${outputFile.absolutePath}")
            Pair(outputFile, FileOutputStream(outputFile))
        }
    }

    private suspend fun performSingleThreadDownload(job: DownloadJob) = withContext(Dispatchers.IO) {
        Log.d(TAG, "⬇️ Starting single-thread download for: ${job.fileName}")

        val (outputFile, outputStream) = createOutputFile(job.fileName)

        if (outputStream == null) {
            throw Exception("Failed to create output file")
        }

        job.outputFile = outputFile
        updateProgress(job.downloadId, state = DownloadState.DOWNLOADING)

        val request = Request.Builder()
            .url(job.url)
            .addHeader("User-Agent", "Mozilla/5.0")
            .build()

        var lastUpdateTime = System.currentTimeMillis()
        var lastDownloadedBytes = 0L

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errorMsg = "Server returned ${response.code}: ${response.message}"
                    Log.e(TAG, "❌ $errorMsg")
                    throw Exception(errorMsg)
                }

                val totalBytes = response.header("Content-Length")?.toLongOrNull() ?: 0L
                Log.d(TAG, "Total file size: $totalBytes bytes")
                updateProgress(job.downloadId, totalBytes = totalBytes)

                response.body?.let { body ->
                    val inputStream = body.byteStream()

                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    var totalRead = 0L

                    while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                        while (job.isPaused && !job.isCancelled) {
                            delay(100)
                        }

                        if (job.isCancelled) {
                            outputStream.close()
                            inputStream.close()
                            Log.d(TAG, "Download cancelled by user")
                            return@withContext
                        }

                        outputStream.write(buffer, 0, bytesRead)
                        totalRead += bytesRead
                        job.downloadedBytes = totalRead

                        val currentTime = System.currentTimeMillis()
                        if (currentTime - lastUpdateTime >= SPEED_UPDATE_INTERVAL) {
                            val timeDiff = currentTime - lastUpdateTime
                            val bytesDiff = totalRead - lastDownloadedBytes
                            val speed = (bytesDiff * 1000) / timeDiff
                            val progress = if (totalBytes > 0) ((totalRead * 100) / totalBytes).toInt() else 0
                            val remainingBytes = totalBytes - totalRead
                            val remainingTime = if (speed > 0) remainingBytes / speed else null

                            updateProgress(
                                downloadId = job.downloadId,
                                downloadedBytes = totalRead,
                                speed = speed,
                                progress = progress,
                                remainingTime = remainingTime
                            )

                            lastUpdateTime = currentTime
                            lastDownloadedBytes = totalRead
                        }
                    }

                    outputStream.flush()
                    outputStream.close()
                    inputStream.close()

                    if (!job.isCancelled && !job.isPaused) {
                        val savedPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            "Downloads/EasyDownload/${job.fileName}"
                        } else {
                            outputFile?.absolutePath ?: "Unknown"
                        }

                        updateProgress(
                            downloadId = job.downloadId,
                            downloadedBytes = totalBytes,
                            progress = 100,
                            state = DownloadState.COMPLETED,
                            filePath = savedPath
                        )
                        Log.d(TAG, "✅ Download completed: ${job.fileName}")
                        Log.d(TAG, "✅ Saved to: $savedPath")
                    }
                } ?: run {
                    throw Exception("Response body is null")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Single-thread download error", e)
            outputStream.close()
            updateProgress(job.downloadId, state = DownloadState.FAILED, error = e.message)
            throw e
        }
    }

    private suspend fun performMultiThreadDownload(job: DownloadJob) = withContext(Dispatchers.IO) {
        Log.d(TAG, "⚡ Starting multi-thread download for: ${job.fileName}")

        val fileSize = getFileSize(job.url) ?: run {
            Log.e(TAG, "❌ Cannot get file size for: ${job.url}")
            updateProgress(job.downloadId, state = DownloadState.FAILED, error = "Cannot get file size")
            return@withContext
        }

        Log.d(TAG, "File size: $fileSize bytes")

        // For multi-threaded, we need to use traditional File API (temp file then move to MediaStore)
        val tempDir = File(context.cacheDir, "downloads")
        if (!tempDir.exists()) tempDir.mkdirs()

        val tempFile = File(tempDir, job.fileName)
        job.outputFile = tempFile

        Log.d(TAG, "Temp file: ${tempFile.absolutePath}")

        try {
            RandomAccessFile(tempFile, "rw").use { raf ->
                raf.setLength(fileSize)
            }
            Log.d(TAG, "Pre-allocated file: $fileSize bytes")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to pre-allocate file", e)
            throw e
        }

        updateProgress(job.downloadId, totalBytes = fileSize, state = DownloadState.DOWNLOADING)

        val chunkSize = fileSize / THREAD_COUNT
        Log.d(TAG, "Chunk size: $chunkSize bytes ($THREAD_COUNT threads)")

        val downloadJobs = mutableListOf<Deferred<Unit>>()

        var lastUpdateTime = System.currentTimeMillis()
        var lastDownloadedBytes = 0L

        for (i in 0 until THREAD_COUNT) {
            val start = i * chunkSize
            val end = if (i == THREAD_COUNT - 1) fileSize - 1 else (i + 1) * chunkSize - 1

            Log.d(TAG, "Thread $i: $start-$end")

            val downloadJob = async {
                downloadChunk(job, start, end, i)
            }
            downloadJobs.add(downloadJob as Deferred<Unit>)
        }

        val monitorJob = launch {
            while (job.downloadedBytes < fileSize && !job.isCancelled && !job.isPaused) {
                delay(SPEED_UPDATE_INTERVAL)

                val currentTime = System.currentTimeMillis()
                val timeDiff = currentTime - lastUpdateTime
                val bytesDiff = job.downloadedBytes - lastDownloadedBytes

                if (timeDiff > 0) {
                    val speed = (bytesDiff * 1000) / timeDiff
                    val progress = ((job.downloadedBytes * 100) / fileSize).toInt()
                    val remainingBytes = fileSize - job.downloadedBytes
                    val remainingTime = if (speed > 0) remainingBytes / speed else null

                    updateProgress(
                        downloadId = job.downloadId,
                        downloadedBytes = job.downloadedBytes,
                        speed = speed,
                        progress = progress,
                        remainingTime = remainingTime
                    )

                    lastUpdateTime = currentTime
                    lastDownloadedBytes = job.downloadedBytes
                }
            }
        }

        try {
            downloadJobs.awaitAll()
            monitorJob.cancel()

            if (!job.isCancelled && !job.isPaused) {
                // Move temp file to proper location
                val finalPath = moveToDownloads(tempFile, job.fileName)

                updateProgress(
                    downloadId = job.downloadId,
                    downloadedBytes = fileSize,
                    progress = 100,
                    state = DownloadState.COMPLETED,
                    filePath = finalPath
                )
                Log.d(TAG, "✅ Multi-thread download completed: ${job.fileName}")
                Log.d(TAG, "✅ Saved to: $finalPath")
            }
        } catch (e: Exception) {
            monitorJob.cancel()
            Log.e(TAG, "❌ Multi-thread download error", e)
            updateProgress(job.downloadId, state = DownloadState.FAILED, error = e.message)
            throw e
        }
    }

    private fun moveToDownloads(tempFile: File, fileName: String): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/EasyDownload")
                }

                val uri = context.contentResolver.insert(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    contentValues
                )

                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                        tempFile.inputStream().use { inputStream ->
                            inputStream.copyTo(outputStream)
                        }
                    }
                    tempFile.delete()
                    "Downloads/EasyDownload/$fileName"
                } else {
                    tempFile.absolutePath
                }
            } else {
                val downloadDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "EasyDownload"
                )
                if (!downloadDir.exists()) downloadDir.mkdirs()

                val finalFile = File(downloadDir, fileName)
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
                finalFile.absolutePath
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to move file to downloads", e)
            tempFile.absolutePath
        }
    }

    private suspend fun downloadChunk(job: DownloadJob, start: Long, end: Long, threadNum: Int) = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "Thread $threadNum: Downloading bytes $start-$end")

            val request = Request.Builder()
                .url(job.url)
                .addHeader("Range", "bytes=$start-$end")
                .addHeader("User-Agent", "Mozilla/5.0")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful && response.code != 206) {
                    val errorMsg = "Failed to download chunk $threadNum: ${response.code}"
                    Log.e(TAG, "❌ $errorMsg")
                    throw Exception(errorMsg)
                }

                response.body?.let { body ->
                    val inputStream = body.byteStream()
                    RandomAccessFile(job.outputFile, "rw").use { raf ->
                        raf.seek(start)

                        val buffer = ByteArray(8192)
                        var bytesRead: Int
                        var chunkDownloaded = 0L

                        while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                            while (job.isPaused && !job.isCancelled) {
                                delay(100)
                            }

                            if (job.isCancelled) {
                                Log.d(TAG, "Thread $threadNum cancelled")
                                return@withContext
                            }

                            raf.write(buffer, 0, bytesRead)
                            synchronized(job) {
                                job.downloadedBytes += bytesRead
                            }
                            chunkDownloaded += bytesRead
                        }

                        Log.d(TAG, "Thread $threadNum completed: $chunkDownloaded bytes")
                    }
                } ?: run {
                    throw Exception("Response body is null for thread $threadNum")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Thread $threadNum error", e)
            throw e
        }
    }

    private suspend fun getFileSize(url: String): Long? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(url)
                .head()
                .addHeader("User-Agent", "Mozilla/5.0")
                .build()

            client.newCall(request).execute().use { response ->
                val size = response.header("Content-Length")?.toLongOrNull()
                Log.d(TAG, "File size from HEAD: $size")
                size
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error getting file size", e)
            null
        }
    }

    private fun updateProgress(
        downloadId: String,
        totalBytes: Long? = null,
        downloadedBytes: Long? = null,
        speed: Long? = null,
        progress: Int? = null,
        state: DownloadState? = null,
        remainingTime: Long? = null,
        error: String? = null,
        filePath: String? = null
    ) {
        progressFlows[downloadId]?.let { flow ->
            val current = flow.value
            flow.value = current.copy(
                totalBytes = totalBytes ?: current.totalBytes,
                downloadedBytes = downloadedBytes ?: current.downloadedBytes,
                speed = speed ?: current.speed,
                progress = progress ?: current.progress,
                state = state ?: current.state,
                remainingTime = remainingTime,
                error = error,
                filePath = filePath ?: current.filePath
            )
        }
    }

    private data class DownloadJob(
        val downloadId: String,
        val url: String,
        val fileName: String,
        val progressFlow: MutableStateFlow<DownloadProgress>,
        @Volatile var downloadedBytes: Long = 0L,
        @Volatile var isPaused: Boolean = false,
        @Volatile var isCancelled: Boolean = false,
        var outputFile: File? = null
    )
}