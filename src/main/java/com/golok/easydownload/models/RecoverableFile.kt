package com.golok.easydownload.models

import android.net.Uri

data class RecoverableFile(
    val id: String,
    val name: String,
    val path: String,
    val size: Long,
    val type: String, // "image" or "video"
    val dateDeleted: Long,
    var isSelected: Boolean = false,
    val contentUri: Uri? = null // Content URI for MediaStore access
) {
    fun getFormattedSize(): String {
        return when {
            size < 1024 -> "$size B"
            size < 1024 * 1024 -> String.format("%.1f KB", size / 1024.0)
            size < 1024 * 1024 * 1024 -> String.format("%.1f MB", size / (1024.0 * 1024.0))
            else -> String.format("%.1f GB", size / (1024.0 * 1024.0 * 1024.0))
        }
    }

    fun getFormattedDate(): String {
        val dateFormat = java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.US)
        return dateFormat.format(java.util.Date(dateDeleted))
    }
}