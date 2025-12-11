package com.golok.easydownload.models

import com.google.gson.annotations.SerializedName

data class DownloadStatusResponse(
    @SerializedName("downloadId")
    val downloadId: String,

    @SerializedName("status")
    val status: String,

    @SerializedName("progress")
    val progress: Double,

    @SerializedName("speed")
    val speed: String?,

    @SerializedName("totalSize")
    val totalSize: String?,

    @SerializedName("downloadedSize")
    val downloadedSize: String?,

    @SerializedName("threads")
    val threads: Int?,

    @SerializedName("downloadUrl")
    val downloadUrl: String?,

    @SerializedName("error")
    val error: String? = null,

    @SerializedName("videoInfo")
    val videoInfo: VideoInfo? = null  // NEW: Video info also in status
)

// ============================================================================
