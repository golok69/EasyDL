package com.golok.easydownload.models

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class VideoFormat(
    val formatId: String? = null,
    val videoFormatId: String? = null,  // For video-only format
    val audioFormatId: String? = null,  // For audio-only format (usually null)
    val label: String? = null,           // Display label like "2K (1440p)", "1080p 60fps", "720p"
    val extension: String? = null,       // File extension like "mp4", "webm"
    val height: Int? = null,             // Resolution height: 1440, 1080, 720
    val width: Int? = null,              // Resolution width
    val fps: Int? = null,                // Frames per second
    val bitrate: Double? = null,         // Bitrate in kbps
    val filesize: Long? = null,          // File size in bytes
    val resolvedExtension: String? = null // Final extension after merge (usually "mp4")
) : Parcelable {

    /**
     * Get display text for the format
     */
    fun getDisplayLabel(): String {
        return label ?: when {
            height != null -> "${height}p"
            else -> "Unknown Quality"
        }
    }

    /**
     * Get format description
     */
    fun getDescription(): String {
        val parts = mutableListOf<String>()

        extension?.let { parts.add(it.uppercase()) }

        if (fps != null && fps > 30) {
            parts.add("${fps}fps")
        }

        if (bitrate != null && bitrate > 0) {
            val bitrateKbps = bitrate.toInt()
            if (bitrateKbps > 1000) {
                parts.add("${bitrateKbps / 1000}Mbps")
            } else {
                parts.add("${bitrateKbps}kbps")
            }
        }

        return if (parts.isNotEmpty()) {
            parts.joinToString(" • ")
        } else {
            "Best quality, compatible with all devices"
        }
    }

    /**
     * Check if this is a high quality format
     */
    fun isHighQuality(): Boolean {
        return (height ?: 0) >= 1080
    }

    /**
     * Get a sort priority (higher is better)
     */
    fun getSortPriority(): Int {
        return when (height) {
            1440 -> 3  // 2K
            1080 -> 2  // 1080p
            720 -> 1   // 720p
            else -> 0
        }
    }
}