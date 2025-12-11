package com.golok.easydownload.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.golok.easydownload.databinding.ItemJunkCategoryBinding
import com.golok.easydownload.models.JunkCategory
import java.util.Locale

class JunkItemAdapter(
    private val categories: List<JunkCategory>,
    private val onItemClick: (JunkCategory) -> Unit
) : RecyclerView.Adapter<JunkItemAdapter.JunkViewHolder>() {

    inner class JunkViewHolder(private val binding: ItemJunkCategoryBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(category: JunkCategory) {
            binding.categoryIcon.setImageResource(category.icon)
            binding.categoryName.text = category.name
            binding.categoryDescription.text = category.description
            binding.categorySize.text = formatSize(category.totalSize)
            binding.checkbox.isChecked = category.isSelected

            binding.root.setOnClickListener {
                onItemClick(category)
            }

            binding.checkbox.setOnClickListener {
                onItemClick(category)
            }
        }

        private fun formatSize(bytes: Long): String {
            return when {
                bytes < 1024 -> "$bytes B"
                bytes < 1024 * 1024 -> String.format(
                    Locale.getDefault(),
                    "%.1f KB",
                    bytes / 1024.0
                )
                bytes < 1024 * 1024 * 1024 -> String.format(
                    Locale.getDefault(),
                    "%.1f MB",
                    bytes / (1024.0 * 1024.0)
                )
                else -> String.format(
                    Locale.getDefault(),
                    "%.2f GB",
                    bytes / (1024.0 * 1024.0 * 1024.0)
                )
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): JunkViewHolder {
        val binding = ItemJunkCategoryBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return JunkViewHolder(binding)
    }

    override fun onBindViewHolder(holder: JunkViewHolder, position: Int) {
        holder.bind(categories[position])
    }

    override fun getItemCount(): Int = categories.size
}