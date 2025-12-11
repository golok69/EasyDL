package com.golok.easydownload.models

import java.io.File

data class JunkCategory(
    val name: String,
    val description: String,
    val icon: Int,
    val totalSize: Long,
    val files: List<File>,
    var isSelected: Boolean = true
)