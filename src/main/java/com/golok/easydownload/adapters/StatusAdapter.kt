package com.golok.easydownload.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.golok.easydownload.R
import com.golok.easydownload.databinding.ItemStatusBinding
import com.golok.easydownload.models.MediaType
import com.golok.easydownload.models.StatusItem

class StatusAdapter(
    private val onStatusClick: (StatusItem) -> Unit
) : ListAdapter<StatusItem, StatusAdapter.StatusViewHolder>(StatusDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): StatusViewHolder {
        val binding = ItemStatusBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return StatusViewHolder(binding)
    }

    override fun onBindViewHolder(holder: StatusViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class StatusViewHolder(
        private val binding: ItemStatusBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(status: StatusItem) {
            Glide.with(binding.statusThumbnail)
                .load(status.thumbnail)
                .placeholder(R.drawable.ic_app_logo)
                .into(binding.statusThumbnail)

            binding.videoIndicator.visibility = if (status.type == MediaType.VIDEO) {
                android.view.View.VISIBLE
            } else {
                android.view.View.GONE
            }

            binding.root.setOnClickListener {
                onStatusClick(status)
            }
        }
    }

    class StatusDiffCallback : DiffUtil.ItemCallback<StatusItem>() {
        override fun areItemsTheSame(oldItem: StatusItem, newItem: StatusItem) =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: StatusItem, newItem: StatusItem) =
            oldItem == newItem
    }
}