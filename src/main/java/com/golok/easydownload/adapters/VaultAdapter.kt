package com.golok.easydownload.adapters

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.golok.easydownload.R
import com.golok.easydownload.databinding.ItemVaultVideoBinding
import java.io.File
import java.text.DecimalFormat
import kotlin.math.log10
import kotlin.math.pow

class VaultAdapter(
    private val files: List<File>,
    private val onItemClick: (File) -> Unit,
    private val onDeleteClick: (File) -> Unit,
    private val onUnlockClick: (File) -> Unit
) : RecyclerView.Adapter<VaultAdapter.VaultViewHolder>() {

    inner class VaultViewHolder(private val binding: ItemVaultVideoBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(file: File) {
            binding.fileName.text = file.name
            binding.fileSize.text = formatFileSize(file.length())

            // Load thumbnail
            loadVideoThumbnail(file)

            // Get duration
            try {
                val retriever = MediaMetadataRetriever()
                retriever.setDataSource(file.absolutePath)
                val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                val durationMs = duration?.toLongOrNull() ?: 0L
                binding.duration.text = formatDuration(durationMs)
                retriever.release()
            } catch (e: Exception) {
                binding.duration.text = "--:--"
            }

            // Click listeners
            binding.root.setOnClickListener {
                onItemClick(file)
            }

            binding.deleteButton.setOnClickListener {
                onDeleteClick(file)
            }

            binding.unlockButton.setOnClickListener {
                onUnlockClick(file)
            }
        }

        private fun loadVideoThumbnail(file: File) {
            try {
                val retriever = MediaMetadataRetriever()
                retriever.setDataSource(file.absolutePath)
                val bitmap = retriever.getFrameAtTime(1000000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                retriever.release()

                if (bitmap != null) {
                    Glide.with(binding.thumbnail.context)
                        .load(bitmap)
                        .placeholder(R.drawable.ic_video_placeholder)
                        .into(binding.thumbnail)
                } else {
                    binding.thumbnail.setImageResource(R.drawable.ic_video_placeholder)
                }
            } catch (e: Exception) {
                binding.thumbnail.setImageResource(R.drawable.ic_video_placeholder)
            }
        }

        private fun formatDuration(durationMs: Long): String {
            val seconds = (durationMs / 1000) % 60
            val minutes = (durationMs / (1000 * 60)) % 60
            val hours = durationMs / (1000 * 60 * 60)

            return if (hours > 0) {
                String.format("%d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format("%d:%02d", minutes, seconds)
            }
        }

        private fun formatFileSize(size: Long): String {
            if (size <= 0) return "0 B"
            val units = arrayOf("B", "KB", "MB", "GB", "TB")
            val digitGroups = (log10(size.toDouble()) / log10(1024.0)).toInt()
            return DecimalFormat("#,##0.#").format(size / 1024.0.pow(digitGroups.toDouble())) + " " + units[digitGroups]
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VaultViewHolder {
        val binding = ItemVaultVideoBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return VaultViewHolder(binding)
    }

    override fun onBindViewHolder(holder: VaultViewHolder, position: Int) {
        holder.bind(files[position])
    }

    override fun getItemCount() = files.size
}