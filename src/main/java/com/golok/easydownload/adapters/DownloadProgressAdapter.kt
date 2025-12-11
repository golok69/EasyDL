package com.golok.easydownload.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.golok.easydownload.R
import com.golok.easydownload.databinding.ItemDownloadProgressBinding
import com.golok.easydownload.download.DownloadProgress
import com.golok.easydownload.download.DownloadState
import java.util.Locale

class DownloadProgressAdapter(
    private val onPause: (String) -> Unit,
    private val onResume: (String) -> Unit,
    private val onCancel: (String) -> Unit
) : ListAdapter<DownloadProgress, DownloadProgressAdapter.ViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemDownloadProgressBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding, onPause, onResume, onCancel)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int, payloads: MutableList<Any>) {
        if (payloads.isEmpty()) {
            super.onBindViewHolder(holder, position, payloads)
        } else {
            holder.updateProgress(getItem(position))
        }
    }

    class ViewHolder(
        private val binding: ItemDownloadProgressBinding,
        private val onPause: (String) -> Unit,
        private val onResume: (String) -> Unit,
        private val onCancel: (String) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var currentDownloadId: String? = null

        fun bind(progress: DownloadProgress) {
            currentDownloadId = progress.downloadId

            binding.apply {
                fileName.text = progress.fileName
                updateProgress(progress)

                pauseButton.setOnClickListener {
                    currentDownloadId?.let { onPause(it) }
                }

                resumeButton.setOnClickListener {
                    currentDownloadId?.let { onResume(it) }
                }

                cancelButton.setOnClickListener {
                    currentDownloadId?.let { onCancel(it) }
                }
            }
        }

        fun updateProgress(progress: DownloadProgress) {
            binding.apply {
                progressBar.progress = progress.progress
                progressText.text = "${progress.progress}%"

                val downloadedMB = progress.downloadedBytes / (1024.0 * 1024.0)
                val totalMB = progress.totalBytes / (1024.0 * 1024.0)
                downloadedSize.text = if (totalMB > 0) {
                    String.format(Locale.getDefault(), "%.1f MB / %.1f MB", downloadedMB, totalMB)
                } else {
                    String.format(Locale.getDefault(), "%.1f MB", downloadedMB)
                }

                speed.text = formatSpeed(progress.speed)
                remainingTime.text = progress.remainingTime?.let { formatTime(it) } ?: "Calculating..."

                updateStateUI(progress.state, progress.error)
            }
        }

        private fun updateStateUI(state: DownloadState, error: String?) {
            binding.apply {
                when (state) {
                    DownloadState.PENDING -> {
                        stateText.text = "Pending..."
                        stateText.setTextColor(root.context.getColor(R.color.status_pending))
                        progressBar.isIndeterminate = true
                        pauseButton.visibility = View.GONE
                        resumeButton.visibility = View.GONE
                        cancelButton.visibility = View.VISIBLE
                        // Change cancel button to remove icon for finished states
                        cancelButton.setImageResource(R.drawable.ic_clear)
                        speed.text = "Waiting..."
                        remainingTime.text = "--"
                    }

                    DownloadState.DOWNLOADING -> {
                        stateText.text = "Downloading..."
                        stateText.setTextColor(root.context.getColor(R.color.status_downloading))
                        progressBar.isIndeterminate = false
                        pauseButton.visibility = View.VISIBLE
                        resumeButton.visibility = View.GONE
                        cancelButton.visibility = View.VISIBLE
                        cancelButton.setImageResource(R.drawable.ic_clear)
                    }

                    DownloadState.PAUSED -> {
                        stateText.text = "Paused"
                        stateText.setTextColor(root.context.getColor(R.color.status_paused))
                        progressBar.isIndeterminate = false
                        pauseButton.visibility = View.GONE
                        resumeButton.visibility = View.VISIBLE
                        cancelButton.visibility = View.VISIBLE
                        cancelButton.setImageResource(R.drawable.ic_clear)
                        speed.text = "Paused"
                        remainingTime.text = "--"
                    }

                    DownloadState.COMPLETED -> {
                        stateText.text = "Completed ✓"
                        stateText.setTextColor(root.context.getColor(R.color.status_completed))
                        progressBar.isIndeterminate = false
                        progressBar.progress = 100
                        progressText.text = "100%"
                        pauseButton.visibility = View.GONE
                        resumeButton.visibility = View.GONE
                        cancelButton.visibility = View.VISIBLE
                        // Change to delete/remove icon
                        cancelButton.setImageResource(R.drawable.ic_delete)
                        cancelButton.contentDescription = "Remove"
                        speed.text = "Done"
                        remainingTime.text = "Complete"
                    }

                    DownloadState.FAILED -> {
                        stateText.text = "Failed: ${error ?: "Unknown error"}"
                        stateText.setTextColor(root.context.getColor(R.color.status_failed))
                        progressBar.isIndeterminate = false
                        pauseButton.visibility = View.GONE
                        resumeButton.visibility = View.GONE
                        cancelButton.visibility = View.VISIBLE
                        cancelButton.setImageResource(R.drawable.ic_delete)
                        cancelButton.contentDescription = "Remove"
                        speed.text = "Failed"
                        remainingTime.text = "--"
                    }

                    DownloadState.CANCELLED -> {
                        stateText.text = "Cancelled"
                        stateText.setTextColor(root.context.getColor(R.color.text_secondary))
                        progressBar.isIndeterminate = false
                        pauseButton.visibility = View.GONE
                        resumeButton.visibility = View.GONE
                        cancelButton.visibility = View.VISIBLE
                        cancelButton.setImageResource(R.drawable.ic_delete)
                        cancelButton.contentDescription = "Remove"
                        speed.text = "Cancelled"
                        remainingTime.text = "--"
                    }
                }
            }
        }

        private fun formatSpeed(bytesPerSecond: Long): String {
            return when {
                bytesPerSecond == 0L -> "0 B/s"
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

        private fun formatTime(seconds: Long): String {
            return when {
                seconds < 60 -> "${seconds}s"
                seconds < 3600 -> {
                    val minutes = seconds / 60
                    val secs = seconds % 60
                    "${minutes}m ${secs}s"
                }
                else -> {
                    val hours = seconds / 3600
                    val minutes = (seconds % 3600) / 60
                    "${hours}h ${minutes}m"
                }
            }
        }
    }

    private class DiffCallback : DiffUtil.ItemCallback<DownloadProgress>() {
        override fun areItemsTheSame(oldItem: DownloadProgress, newItem: DownloadProgress): Boolean {
            return oldItem.downloadId == newItem.downloadId
        }

        override fun areContentsTheSame(oldItem: DownloadProgress, newItem: DownloadProgress): Boolean {
            return oldItem.progress == newItem.progress &&
                    oldItem.state == newItem.state &&
                    oldItem.speed == newItem.speed &&
                    oldItem.downloadedBytes == newItem.downloadedBytes &&
                    oldItem.fileName == newItem.fileName
        }

        override fun getChangePayload(oldItem: DownloadProgress, newItem: DownloadProgress): Any? {
            return if (oldItem.progress != newItem.progress ||
                oldItem.speed != newItem.speed ||
                oldItem.state != newItem.state ||
                oldItem.downloadedBytes != newItem.downloadedBytes) {
                PAYLOAD_PROGRESS_UPDATE
            } else {
                null
            }
        }
    }

    companion object {
        private const val PAYLOAD_PROGRESS_UPDATE = 1
    }
}