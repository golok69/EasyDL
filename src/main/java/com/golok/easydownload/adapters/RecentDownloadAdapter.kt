package com.golok.easydownload.adapters


import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.golok.easydownload.R
import com.golok.easydownload.databinding.ItemDownloadBinding
import com.golok.easydownload.models.Download



class RecentDownloadAdapter(
    private val onDownloadClick: (Download) -> Unit
) : ListAdapter<Download, RecentDownloadAdapter.DownloadViewHolder>(DownloadDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DownloadViewHolder {
        val binding = ItemDownloadBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return DownloadViewHolder(binding)
    }

    override fun onBindViewHolder(holder: DownloadViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class DownloadViewHolder(
        private val binding: ItemDownloadBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(download: Download) {
            binding.videoTitle.text = download.title
            binding.platform.text = download.platform
            binding.timestamp.text = DateUtils.getRelativeTimeSpanString(
                download.timestamp,
                System.currentTimeMillis(),
                DateUtils.MINUTE_IN_MILLIS
            )

            Glide.with(binding.thumbnail)
                .load(download.thumbnailUrl)
                .placeholder(R.drawable.ic_app_logo)
                .into(binding.thumbnail)

            binding.root.setOnClickListener {
                onDownloadClick(download)
            }
        }
    }

    class DownloadDiffCallback : DiffUtil.ItemCallback<Download>() {
        override fun areItemsTheSame(oldItem: Download, newItem: Download) =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: Download, newItem: Download) =
            oldItem == newItem
    }
}