package com.golok.easydownload.adapters

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.golok.easydownload.R
import com.golok.easydownload.databinding.ItemPlatformBinding
import com.golok.easydownload.models.Platform

class PlatformAdapter(
    private val platforms: List<Platform>,
    private val onPlatformClick: (Platform) -> Unit
) : RecyclerView.Adapter<PlatformAdapter.PlatformViewHolder>() {

    private var selectedPosition = -1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PlatformViewHolder {
        val binding = ItemPlatformBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return PlatformViewHolder(binding)
    }

    override fun onBindViewHolder(holder: PlatformViewHolder, position: Int) {
        holder.bind(platforms[position], position == selectedPosition)
    }

    override fun getItemCount() = platforms.size

    inner class PlatformViewHolder(
        private val binding: ItemPlatformBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(platform: Platform, isSelected: Boolean) {
            binding.platformIcon.setImageResource(platform.icon)
            binding.platformName.text = platform.name

            // Set background color with transparency
            try {
                val color = Color.parseColor(platform.color)
                val alphaColor = Color.argb(30, Color.red(color), Color.green(color), Color.blue(color))
                binding.iconContainer.setBackgroundColor(alphaColor)
                binding.platformIcon.setColorFilter(color)
            } catch (e: Exception) {
                // Use default color if parsing fails
                val defaultColor = ContextCompat.getColor(binding.root.context, R.color.primary_blue)
                binding.iconContainer.setBackgroundColor(
                    Color.argb(30, Color.red(defaultColor), Color.green(defaultColor), Color.blue(defaultColor))
                )
                binding.platformIcon.setColorFilter(defaultColor)
            }

            // Show/hide selection indicator
            if (isSelected) {
                binding.selectionIndicator.visibility = android.view.View.VISIBLE
                binding.platformCard.strokeWidth = 3
                binding.platformCard.strokeColor = try {
                    Color.parseColor(platform.color)
                } catch (e: Exception) {
                    ContextCompat.getColor(binding.root.context, R.color.primary_blue)
                }
            } else {
                binding.selectionIndicator.visibility = android.view.View.GONE
                binding.platformCard.strokeWidth = 0
            }

            // Click handler
            binding.root.setOnClickListener {
                val previousPosition = selectedPosition
                selectedPosition = adapterPosition

                // Notify changes for animation
                if (previousPosition != -1) {
                    notifyItemChanged(previousPosition)
                }
                notifyItemChanged(selectedPosition)

                onPlatformClick(platform)
            }

            // Add scale animation on click
            binding.root.setOnTouchListener { v, event ->
                when (event.action) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(100).start()
                    }
                    android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
                    }
                }
                false
            }
        }
    }
}