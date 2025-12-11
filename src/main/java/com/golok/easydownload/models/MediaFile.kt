package com.golok.easydownload.models

enum class MediaFileType {
    ALL,
    VIDEO,
    AUDIO,
    IMAGE,
    DOCUMENT   // add this if you still want DOCUMENT support
}

data class MediaFile(
    val id: String,
    val name: String,
    val path: String,
    val size: Long,
    val type: MediaFileType,
    val lastModified: Long,
    val thumbnailPath: String? = null
)
