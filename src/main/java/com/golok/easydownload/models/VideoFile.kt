package com.golok.easydownload.models

data class VideoFile(
    val id: Long,
    val name: String,
    val path: String,
    val size: Long,
    val duration: Long
)