package com.golok.easydownload.adapters

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.golok.easydownload.R
import com.golok.easydownload.databinding.ItemFileBinding
import com.golok.easydownload.models.DownloadedFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.log10
import kotlin.math.pow

class FileAdapter(
    private val onItemClick: (DownloadedFile) -> Unit,
    private val onItemLongClick: (DownloadedFile) -> Unit,
    private val onLockToVault: ((DownloadedFile) -> Unit)? = null
) : ListAdapter<DownloadedFile, FileAdapter.FileViewHolder>(FileDiffCallback()) {

    private var isSelectionMode = false
    private val selectedFiles = mutableSetOf<DownloadedFile>()

    inner class FileViewHolder(private val binding: ItemFileBinding) :
        RecyclerView.ViewHolder(binding.root) {

        // ✅ Job to cancel thumbnail loading when recycled
        private var thumbnailJob: Job? = null

        fun bind(file: DownloadedFile) {
            // ✅ Cancel previous thumbnail job
            thumbnailJob?.cancel()

            binding.fileName.text = file.name
            binding.fileSize.text = formatFileSize(file.size)
            binding.fileDate.text = formatDate(file.timestamp)

            // ✅ Load thumbnail asynchronously
            loadThumbnail(file)

            // Selection mode
            if (isSelectionMode) {
                binding.selectionCheckbox.visibility = View.VISIBLE
                binding.selectionCheckbox.isChecked = selectedFiles.contains(file)
            } else {
                binding.selectionCheckbox.visibility = View.GONE
            }

            // Click listeners
            binding.root.setOnClickListener {
                onItemClick(file)
            }

            binding.root.setOnLongClickListener {
                onItemLongClick(file)
                true
            }

            // Lock to vault button
            if (onLockToVault != null) {
                binding.lockButton?.visibility = View.VISIBLE
                binding.lockButton?.setOnClickListener {
                    onLockToVault.invoke(file)
                }
            } else {
                binding.lockButton?.visibility = View.GONE
            }
        }

        private fun loadThumbnail(file: DownloadedFile) {
            val extension = file.name.substringAfterLast('.', "").lowercase()

            when (extension) {
                "mp4", "mkv", "avi", "mov", "webm", "3gp" -> {
                    // ✅ Show placeholder immediately
                    binding.fileThumbnail.setImageResource(R.drawable.ic_video_placeholder)
                    // ✅ Load video thumbnail in background
                    loadVideoThumbnailAsync(file)
                }
                "mp3", "m4a", "wav", "flac", "aac" -> {
                    binding.fileThumbnail.setImageResource(R.drawable.ic_music_note)
                }
                "jpg", "jpeg", "png", "gif", "webp" -> {
                    Glide.with(binding.root.context)
                        .load(file.path)
                        .placeholder(R.drawable.ic_image_placeholder)
                        .into(binding.fileThumbnail)
                }
                else -> {
                    binding.fileThumbnail.setImageResource(R.drawable.ic_file)
                }
            }
        }

        // ✅ CRITICAL FIX: Load video thumbnail on background thread
        private fun loadVideoThumbnailAsync(file: DownloadedFile) {
            thumbnailJob = CoroutineScope(Dispatchers.Main).launch {
                try {
                    val bitmap = withContext(Dispatchers.IO) {
                        try {
                            val retriever = MediaMetadataRetriever()
                            retriever.setDataSource(file.path)
                            val frame = retriever.getFrameAtTime(
                                1000000,
                                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                            )
                            retriever.release()
                            frame
                        } catch (e: Exception) {
                            null
                        }
                    }

                    // ✅ Only update if not recycled and bitmap is valid
                    if (bitmap != null) {
                        Glide.with(binding.root.context)
                            .load(bitmap)
                            .placeholder(R.drawable.ic_video_placeholder)
                            .into(binding.fileThumbnail)
                    }
                } catch (e: Exception) {
                    // Ignore if cancelled or view recycled
                }
            }
        }

        private fun formatFileSize(size: Long): String {
            if (size <= 0) return "0 B"
            val units = arrayOf("B", "KB", "MB", "GB", "TB")
            val digitGroups = (log10(size.toDouble()) / log10(1024.0)).toInt()
            return DecimalFormat("#,##0.#").format(
                size / 1024.0.pow(digitGroups.toDouble())
            ) + " " + units[digitGroups]
        }

        private fun formatDate(timestamp: Long): String {
            val sdf = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
            return sdf.format(Date(timestamp))
        }

        // ✅ Clean up when view is recycled
        fun onRecycled() {
            thumbnailJob?.cancel()
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FileViewHolder {
        val binding = ItemFileBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return FileViewHolder(binding)
    }

    override fun onBindViewHolder(holder: FileViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    // ✅ Cancel thumbnail loading when view is recycled
    override fun onViewRecycled(holder: FileViewHolder) {
        super.onViewRecycled(holder)
        holder.onRecycled()
    }

    fun setSelectionMode(enabled: Boolean) {
        isSelectionMode = enabled
        if (!enabled) {
            selectedFiles.clear()
        }
        notifyDataSetChanged()
    }

    fun selectFile(file: DownloadedFile) {
        selectedFiles.add(file)
        notifyItemChanged(currentList.indexOf(file))
    }

    fun deselectFile(file: DownloadedFile) {
        selectedFiles.remove(file)
        notifyItemChanged(currentList.indexOf(file))
    }

    fun clearSelection() {
        selectedFiles.clear()
        notifyDataSetChanged()
    }

    fun getAllFiles(): List<DownloadedFile> = currentList

    class FileDiffCallback : DiffUtil.ItemCallback<DownloadedFile>() {
        override fun areItemsTheSame(oldItem: DownloadedFile, newItem: DownloadedFile): Boolean {
            return oldItem.path == newItem.path
        }

        override fun areContentsTheSame(oldItem: DownloadedFile, newItem: DownloadedFile): Boolean {
            return oldItem == newItem
        }
    }
}