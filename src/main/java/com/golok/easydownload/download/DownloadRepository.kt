package com.golok.easydownload.download

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.ConcurrentHashMap

object DownloadRepository {
    private val activeDownloads = ConcurrentHashMap<String, StateFlow<DownloadProgress>>()
    private val observerJobs = ConcurrentHashMap<String, Job>()

    private val _downloadsListFlow = MutableStateFlow<List<DownloadProgress>>(emptyList())
    val downloadsListFlow: StateFlow<List<DownloadProgress>> = _downloadsListFlow

    // Use application scope to survive fragment destruction
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    fun addDownload(downloadId: String, progressFlow: StateFlow<DownloadProgress>) {
        activeDownloads[downloadId] = progressFlow

        // Start observing this download's progress
        val job = scope.launch {
            progressFlow.collect { progress ->
                // Update the list whenever this download's progress changes
                updateDownloadsList()
            }
        }
        observerJobs[downloadId] = job

        updateDownloadsList()
    }

    fun removeDownload(downloadId: String) {
        // Cancel the observer job
        observerJobs[downloadId]?.cancel()
        observerJobs.remove(downloadId)

        activeDownloads.remove(downloadId)
        updateDownloadsList()
    }

    fun getDownload(downloadId: String): StateFlow<DownloadProgress>? {
        return activeDownloads[downloadId]
    }

    fun getAllDownloads(): Map<String, StateFlow<DownloadProgress>> {
        return activeDownloads
    }

    private fun updateDownloadsList() {
        val list = activeDownloads.values.map { it.value }
        _downloadsListFlow.value = list
    }

    /**
     * Clear all downloads (call on app exit if needed)
     */
    fun clearAll() {
        observerJobs.values.forEach { it.cancel() }
        observerJobs.clear()
        activeDownloads.clear()
        _downloadsListFlow.value = emptyList()
    }
}