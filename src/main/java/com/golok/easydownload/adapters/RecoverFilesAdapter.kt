package com.golok.easydownload.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.golok.easydownload.R
import com.golok.easydownload.databinding.ItemRecoverFileBinding
import com.golok.easydownload.models.RecoverableFile
import java.io.File

class RecoverFilesAdapter(
    private var files: List<RecoverableFile>,
    private val onItemClick: (RecoverableFile) -> Unit,
    private val onItemLongClick: (RecoverableFile) -> Unit
) : RecyclerView.Adapter<RecoverFilesAdapter.FileViewHolder>() {

    private var filteredFiles = files.toList()

    inner class FileViewHolder(private val binding: ItemRecoverFileBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(file: RecoverableFile) {
            // Load thumbnail - using contentUri if available, otherwise file path
            try {
                when {
                    file.contentUri != null -> {
                        Glide.with(binding.root.context)
                            .load(file.contentUri)
                            .centerCrop()
                            .into(binding.thumbnail)
                    }
                    file.path.isNotEmpty() -> {
                        Glide.with(binding.root.context)
                            .load(File(file.path))
                            .centerCrop()
                            .into(binding.thumbnail)
                    }
                    else -> {
                        binding.thumbnail.setImageResource(R.drawable.ic_video_placeholder)
                    }
                }
            } catch (e: Exception) {
                binding.thumbnail.setImageResource(R.drawable.ic_video_placeholder)
            }

            // Set file info
            binding.fileName.text = file.name
            binding.fileSize.text = file.getFormattedSize()
            binding.fileDate.text = file.getFormattedDate()

            // Show/hide video indicator (only if view exists)
            try {
                binding.videoIndicator.visibility = if (file.type == "video") View.VISIBLE else View.GONE
            } catch (e: Exception) {
                // View doesn't exist in layout, skip
            }

            // Show/hide selection state (only if views exist)
            try {
                binding.selectionOverlay.visibility = if (file.isSelected) View.VISIBLE else View.GONE
                binding.checkIcon.visibility = if (file.isSelected) View.VISIBLE else View.GONE
            } catch (e: Exception) {
                // Views don't exist in layout, skip
            }

            // Click listeners
            binding.root.setOnClickListener {
                onItemClick(file)
            }

            binding.root.setOnLongClickListener {
                onItemLongClick(file)
                true
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FileViewHolder {
        val binding = ItemRecoverFileBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return FileViewHolder(binding)
    }

    override fun onBindViewHolder(holder: FileViewHolder, position: Int) {
        holder.bind(filteredFiles[position])
    }

    override fun getItemCount(): Int = filteredFiles.size

    fun updateFiles(newFiles: List<RecoverableFile>) {
        filteredFiles = newFiles
        notifyDataSetChanged()
    }
}