package com.golok.easydownload.models

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "downloads")
data class Download(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val url: String,
    val thumbnailUrl: String,
    val filePath: String,
    val fileSize: Long,
    val duration: Int?,
    val platform: String,
    val timestamp: Long = System.currentTimeMillis()
)
