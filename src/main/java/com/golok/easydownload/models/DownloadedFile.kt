package com.golok.easydownload.models

data class DownloadedFile(
    val name: String,
    val path: String,
    val size: Long,
    val timestamp: Long
)