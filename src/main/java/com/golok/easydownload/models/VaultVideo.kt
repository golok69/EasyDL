package com.golok.easydownload.models

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vault_videos")
data class VaultVideo(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val fileName: String,
    val filePath: String,
    val originalPath: String,
    val addedDate: Long,
    val fileSize: Long,
    val thumbnailPath: String? = null
)