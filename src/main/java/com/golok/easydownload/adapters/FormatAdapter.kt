package com.golok.easydownload.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.golok.easydownload.databinding.ItemFormatBinding
import com.golok.easydownload.models.VideoFormat

class FormatAdapter(
    private val onFormatSelected: (VideoFormat) -> Unit
) : ListAdapter<VideoFormat, FormatAdapter.VH>(DiffCallback()) {

    private var selectedPosition = RecyclerView.NO_POSITION
    private val animInterpolator = DecelerateInterpolator()

    inner class VH(private val binding: ItemFormatBinding) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: VideoFormat, isSelected: Boolean) {

            binding.formatName.text = item.label
            val desc = item.extension ?: ""
            binding.formatDescription.apply {
                text = desc
                visibility = if (desc.isNotBlank()) View.VISIBLE else View.GONE
            }

            // Radio state
            binding.formatRadio.isChecked = isSelected

            // Selection animation
            if (isSelected) {
                binding.root.animate()
                    .scaleX(1.03f)
                    .scaleY(1.03f)
                    .setDuration(150)
                    .setInterpolator(animInterpolator)
                    .start()
                binding.root.elevation = 6f
            } else {
                binding.root.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(150)
                    .setInterpolator(animInterpolator)
                    .start()
                binding.root.elevation = 1f
            }

            binding.root.setOnClickListener {
                val prev = selectedPosition
                val pos = bindingAdapterPosition
                if (pos == RecyclerView.NO_POSITION) return@setOnClickListener

                if (prev != pos) {
                    selectedPosition = pos
                    if (prev != RecyclerView.NO_POSITION) notifyItemChanged(prev)
                    notifyItemChanged(pos)
                }

                onFormatSelected(item)
            }

            // Radio triggers full item select
            binding.formatRadio.setOnClickListener { binding.root.performClick() }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        return VH(ItemFormatBinding.inflate(LayoutInflater.from(parent.context), parent, false))
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(getItem(position), position == selectedPosition)
    }

    fun selectFirst() {
        if (itemCount > 0) {
            val prev = selectedPosition
            selectedPosition = 0
            if (prev != RecyclerView.NO_POSITION) notifyItemChanged(prev)
            notifyItemChanged(0)
        }
    }

    fun getSelectedFormat(): VideoFormat? =
        if (selectedPosition in 0 until itemCount) getItem(selectedPosition) else null

    class DiffCallback : DiffUtil.ItemCallback<VideoFormat>() {
        override fun areItemsTheSame(old: VideoFormat, new: VideoFormat): Boolean {
            // Prefer formatId or videoFormatId if server provides them
            return when {
                old.formatId != null && new.formatId != null ->
                    old.formatId == new.formatId

                old.videoFormatId != null && new.videoFormatId != null ->
                    old.videoFormatId == new.videoFormatId

                else -> old.label == new.label
            }
        }

        override fun areContentsTheSame(old: VideoFormat, new: VideoFormat): Boolean {
            return old == new
        }
    }
}
