package com.golok.easydownload.viewmodels

import android.app.Application
import android.net.Uri
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.golok.easydownload.network.RetrofitClient
import com.golok.easydownload.models.DownloadRequest
import com.golok.easydownload.models.DownloadStartResponse
import com.golok.easydownload.models.DownloadStatusResponse
import com.google.gson.Gson
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import retrofit2.Response
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.text.DecimalFormat
import java.util.concurrent.TimeUnit

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val api = RetrofitClient.apiService

    // Observables for UI
    private val _message = MutableLiveData<String?>()
    val message: LiveData<String?> = _message

    private val _isLoading = MutableLiveData<Boolean>(false)
    val isLoading: LiveData<Boolean> = _isLoading

    private val _downloadId = MutableLiveData<String?>()
    val downloadId: LiveData<String?> = _downloadId

    private val _status = MutableLiveData<String?>()
    val status: LiveData<String?> = _status

    private val _progress = MutableLiveData<Double>(0.0)
    val progress: LiveData<Double> = _progress

    private val _speed = MutableLiveData<String?>()
    val speed: LiveData<String?> = _speed

    private val _localFile = MutableLiveData<Uri?>()
    val localFile: LiveData<Uri?> = _localFile

    private var pollJob: Job? = null

    private val df = DecimalFormat("#.##")

    /**
     * Start a server download: calls /api/download then polls /api/status/{id}
     * @param url remote video url (yt, tiktok, fb, insta, etc)
     * @param format optional ("mp4","mkv","webm"...). If null server chooses default.
     * @param pollTimeoutMinutes timeout for polling (default 10 minutes)
     */
    fun startDownloadAndAutoFetchFile(url: String, format: String? = null, pollTimeoutMinutes: Int = 10) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _message.value = "Requesting download..."
                // send start download request
                val req = DownloadRequest(url = url, format = format)
                val startResp: Response<DownloadStartResponse> = api.startDownload(req)

                if (!startResp.isSuccessful) {
                    _message.value = "Start download failed: ${startResp.code()} ${startResp.message()}"
                    _isLoading.value = false
                    return@launch
                }

                val body = startResp.body()
                if (body == null) {
                    _message.value = "Start download returned empty body"
                    _isLoading.value = false
                    return@launch
                }

                // robustly extract download id from start response (handles downloadId / download_id / id)
                val gson = Gson()
                val json = gson.toJson(body) // convert response body object to JSON
                val jsonObj = JsonParser.parseString(json).asJsonObject

                val id = when {
                    jsonObj.has("downloadId") && !jsonObj.get("downloadId").isJsonNull -> jsonObj.get("downloadId").asString
                    jsonObj.has("download_id") && !jsonObj.get("download_id").isJsonNull -> jsonObj.get("download_id").asString
                    jsonObj.has("id") && !jsonObj.get("id").isJsonNull -> jsonObj.get("id").asString
                    else -> {
                        // last-resort: try any field named like *download* or fallback to timestamp
                        val fallback = jsonObj.entrySet().firstOrNull { it.key.contains("download", ignoreCase = true) }?.value
                        fallback?.asString ?: System.currentTimeMillis().toString()
                    }
                }

                _downloadId.value = id
                _status.value = "downloading"
                _message.value = "Download started (id=$id)"

                // Poll for status until completed or failed or timeout
                pollJob?.cancel()
                pollJob = viewModelScope.launch {
                    val timeoutMillis = TimeUnit.MINUTES.toMillis(pollTimeoutMinutes.toLong())
                    val startTime = System.currentTimeMillis()

                    while (isActive) {
                        // Stop if exceeded timeout
                        if (System.currentTimeMillis() - startTime > timeoutMillis) {
                            _message.postValue("Download timed out")
                            _isLoading.postValue(false)
                            break
                        }

                        try {
                            val stResp = api.getStatus(id)
                            if (!stResp.isSuccessful) {
                                _message.postValue("Status check failed: ${stResp.code()}")
                                delay(2000)
                                continue
                            }

                            val stBody = stResp.body()
                            if (stBody == null) {
                                _message.postValue("Empty status response")
                                delay(2000)
                                continue
                            }

                            // Update UI
                            _status.postValue(stBody.status)
                            _progress.postValue(stBody.progress)
                            _speed.postValue(stBody.speed)

                            if (stBody.status.equals("completed", true)) {
                                _message.postValue("Server completed - fetching file...")
                                // server sends downloadUrl like /api/file/video_<id>.mp4
                                val filePathOnServer = stBody.downloadUrl ?: stBody.downloadUrl // support either name
                                // extract filename portion
                                val filename = filePathOnServer?.split("/")?.last() ?: run {
                                    _message.postValue("No file name in status response")
                                    _isLoading.postValue(false)
                                    return@launch
                                }

                                // download file from server and save locally
                                fetchFileFromServerAndSave(filename)
                                break
                            } else if (stBody.status.equals("failed", true)) {
                                _message.postValue("Server download failed")
                                _isLoading.postValue(false)
                                break
                            }

                        } catch (e: Exception) {
                            _message.postValue("Status poll error: ${e.message}")
                        }

                        delay(2000) // poll every 2 seconds (adjust as needed)
                    }
                }

            } catch (e: Exception) {
                _message.value = "Start download error: ${e.message}"
                _isLoading.value = false
            }
        }
    }

    /**
     * Download file directly from server endpoint /api/file/{filename} and save to app downloads folder.
     * Uses Retrofit downloadFile() that returns Response<ResponseBody>.
     */
    private suspend fun fetchFileFromServerAndSave(filename: String) {
        withContext(Dispatchers.IO) {
            try {
                _message.postValue("Downloading file $filename ...")
                // call API to stream file
                val resp = api.downloadFile(filename)
                if (!resp.isSuccessful) {
                    _message.postValue("Download file failed: ${resp.code()} ${resp.message()}")
                    _isLoading.postValue(false)
                    return@withContext
                }

                val body: ResponseBody? = resp.body()
                if (body == null) {
                    _message.postValue("Download file returned empty body")
                    _isLoading.postValue(false)
                    return@withContext
                }

                // Save to app external files downloads (no special permission required)
                val saved = saveResponseBodyToDisk(body, filename)
                if (saved != null) {
                    _localFile.postValue(Uri.fromFile(saved))
                    _message.postValue("Saved to: ${saved.absolutePath}")
                    _isLoading.postValue(false)
                    _status.postValue("local_saved")
                } else {
                    _message.postValue("Failed to save file")
                    _isLoading.postValue(false)
                }

            } catch (e: Exception) {
                _message.postValue("Error saving file: ${e.message}")
                _isLoading.postValue(false)
            }
        }
    }

    /**
     * Streams ResponseBody to disk.
     * Returns resulting File on success or null on failure.
     */
    private fun saveResponseBodyToDisk(body: ResponseBody, filename: String): File? {
        return try {
            val downloadsDir = getApplication<Application>().getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: getApplication<Application>().filesDir

            if (!downloadsDir.exists()) downloadsDir.mkdirs()

            // make sure filename is safe
            val safeName = filename.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val outFile = File(downloadsDir, safeName)

            var input: InputStream? = null
            var output: FileOutputStream? = null

            try {
                input = body.byteStream()
                output = FileOutputStream(outFile)
                val buffer = ByteArray(8 * 1024)
                var bytesRead: Int
                var totalRead: Long = 0
                val contentLength = body.contentLength()

                while (input.read(buffer).also { bytesRead = it } != -1) {
                    output.write(buffer, 0, bytesRead)
                    totalRead += bytesRead
                    // update progress
                    if (contentLength > 0) {
                        val percent = (totalRead.toDouble() / contentLength.toDouble()) * 100.0
                        _progress.postValue(df.format(percent).toDoubleOrNull() ?: percent)
                    }
                }
                output.flush()
                outFile
            } finally {
                try { input?.close() } catch (ignored: Exception) {}
                try { output?.close() } catch (ignored: Exception) {}
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Cancel any ongoing polling / download
     */
    fun cancel() {
        pollJob?.cancel()
        _isLoading.value = false
        _message.value = "Cancelled"
    }

    override fun onCleared() {
        super.onCleared()
        pollJob?.cancel()
    }
}
