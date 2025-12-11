package com.golok.easydownload.models

enum class MediaType {
    VIDEO, AUDIO, IMAGE
}

data class StatusItem(
    val id: String,
    val type: MediaType,
    val thumbnail: String,
    val filePath: String,
    val timestamp: Long,
    val contactName: String? = null
)
