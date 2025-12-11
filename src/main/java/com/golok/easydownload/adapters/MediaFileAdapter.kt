package com.golok.easydownload.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.golok.easydownload.R
import com.golok.easydownload.databinding.ItemMediaFileBinding
import com.golok.easydownload.models.MediaFile
import com.golok.easydownload.models.MediaFileType
import java.text.SimpleDateFormat
import java.util.*

class MediaFileAdapter(
    private val onFileClick: (MediaFile) -> Unit,
    private val onFileLongClick: (MediaFile) -> Unit,
    private val onShareClick: (MediaFile) -> Unit,
    private val onSelectionChanged: (Int) -> Unit
) : ListAdapter<MediaFile, MediaFileAdapter.MediaFileViewHolder>(MediaFileDiffCallback()) {

    // selection state
    private val selectedIds = mutableSetOf<String>()

    var selectionMode: Boolean = false
        set(value) {
            if (field == value) return       // avoid re-entering
            field = value
            if (!value) {
                // leaving selection mode: clear selection and notify once
                selectedIds.clear()
                onSelectionChanged(0)
            }
            notifyDataSetChanged()
        }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MediaFileViewHolder {
        val binding = ItemMediaFileBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return MediaFileViewHolder(binding)
    }

    override fun onBindViewHolder(holder: MediaFileViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    fun toggleSelection(file: MediaFile) {
        val id = file.id
        if (selectedIds.contains(id)) {
            selectedIds.remove(id)
        } else {
            selectedIds.add(id)
        }

        val index = currentList.indexOfFirst { it.id == id }
        if (index != -1) {
            notifyItemChanged(index)
        }
        onSelectionChanged(selectedIds.size)
    }

    fun clearSelection() {
        if (selectedIds.isEmpty()) return
        selectedIds.clear()
        notifyDataSetChanged()
        onSelectionChanged(0)
    }

    fun selectAll() {
        selectedIds.clear()
        selectedIds.addAll(currentList.map { it.id })
        notifyDataSetChanged()
        onSelectionChanged(selectedIds.size)
    }

    fun getSelectedItems(): List<MediaFile> {
        return currentList.filter { selectedIds.contains(it.id) }
    }

    fun getSelectedCount(): Int = selectedIds.size

    inner class MediaFileViewHolder(
        private val binding: ItemMediaFileBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(file: MediaFile) {
            val isSelected = selectedIds.contains(file.id)

            binding.apply {
                // name / size / date
                fileName.text = file.name
                fileSize.text = formatFileSize(file.size)
                fileDate.text = formatDate(file.lastModified)

                // thumbnail / icons
                when (file.type) {
                    MediaFileType.IMAGE -> {
                        Glide.with(itemView.context)
                            .load(file.thumbnailPath)
                            .centerCrop()
                            .placeholder(R.drawable.ic_image)
                            .error(R.drawable.ic_image)
                            .into(fileThumbnail)
                        fileTypeIcon.visibility = View.GONE
                    }
                    MediaFileType.VIDEO -> {
                        Glide.with(itemView.context)
                            .load(file.thumbnailPath)
                            .centerCrop()
                            .placeholder(R.drawable.ic_play)
                            .error(R.drawable.ic_play)
                            .into(fileThumbnail)
                        fileTypeIcon.setImageResource(R.drawable.ic_play)
                        fileTypeIcon.visibility = View.VISIBLE
                    }
                    MediaFileType.AUDIO -> {
                        fileThumbnail.setImageResource(R.drawable.ic_music)
                        fileTypeIcon.setImageResource(R.drawable.ic_music)
                        fileTypeIcon.visibility = View.VISIBLE
                    }
                    else -> {
                        fileThumbnail.setImageResource(R.drawable.ic_file)
                        fileTypeIcon.visibility = View.GONE
                    }
                }

                // selection checkbox
                selectionCheck.visibility = if (selectionMode) View.VISIBLE else View.GONE
                selectionCheck.isChecked = isSelected
                root.isActivated = isSelected

                // item click
                root.setOnClickListener {
                    if (selectionMode) {
                        toggleSelection(file)
                        selectionCheck.isChecked = selectedIds.contains(file.id)
                    } else {
                        onFileClick(file)
                    }
                }

                // long-click -> start selection mode in fragment
                root.setOnLongClickListener {
                    onFileLongClick(file)
                    true
                }

                // tapping checkbox just toggles selection
                selectionCheck.setOnClickListener {
                    toggleSelection(file)
                }

                // Share button
                shareButton.setOnClickListener {
                    if (selectionMode) {
                        toggleSelection(file)
                    } else {
                        onShareClick(file)
                    }
                }

                // Options button (3 dots)
                optionsButton.setOnClickListener {
                    onFileLongClick(file)
                }
            }
        }

        private fun formatFileSize(bytes: Long): String {
            return when {
                bytes < 1024 -> "$bytes B"
                bytes < 1024 * 1024 -> "${bytes / 1024} KB"
                bytes < 1024 * 1024 * 1024 -> String.format("%.2f MB", bytes / (1024.0 * 1024.0))
                else -> String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
            }
        }

        private fun formatDate(timestamp: Long): String {
            val sdf = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
            return sdf.format(Date(timestamp))
        }
    }

    class MediaFileDiffCallback : DiffUtil.ItemCallback<MediaFile>() {
        override fun areItemsTheSame(oldItem: MediaFile, newItem: MediaFile): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: MediaFile, newItem: MediaFile): Boolean {
            return oldItem == newItem
        }
    }
}
