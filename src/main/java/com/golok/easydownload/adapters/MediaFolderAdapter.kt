package com.golok.easydownload.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.golok.easydownload.databinding.ItemMediaFolderBinding
import com.golok.easydownload.models.MediaFolder

class MediaFolderAdapter(
    private val onFolderClick: (MediaFolder) -> Unit
) : ListAdapter<MediaFolder, MediaFolderAdapter.FolderViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FolderViewHolder {
        val binding = ItemMediaFolderBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return FolderViewHolder(binding)
    }

    override fun onBindViewHolder(holder: FolderViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class FolderViewHolder(
        private val binding: ItemMediaFolderBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(folder: MediaFolder) {
            binding.folderName.text = folder.name
            binding.folderCount.text = "${folder.itemCount} items"

            Glide.with(itemView.context)
                .load(folder.thumbnailPath)
                .centerCrop()
                .into(binding.folderThumbnail)

            binding.root.setOnClickListener {
                onFolderClick(folder)
            }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<MediaFolder>() {
        override fun areItemsTheSame(oldItem: MediaFolder, newItem: MediaFolder): Boolean {
            return oldItem.path == newItem.path
        }

        override fun areContentsTheSame(oldItem: MediaFolder, newItem: MediaFolder): Boolean {
            return oldItem == newItem
        }
    }
}
