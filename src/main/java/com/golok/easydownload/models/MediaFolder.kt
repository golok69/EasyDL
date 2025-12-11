package com.golok.easydownload.models

data class MediaFolder(
    val name: String,
    val path: String,
    val itemCount: Int,
    val thumbnailPath: String?
)
