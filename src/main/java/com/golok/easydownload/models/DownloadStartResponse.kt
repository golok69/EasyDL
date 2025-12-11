package com.golok.easydownload.models

import com.google.gson.annotations.SerializedName

data class DownloadStartResponse(
    @SerializedName("success")
    val success: Boolean,

    @SerializedName("downloadId")
    val downloadId: String?,

    @SerializedName("filename")
    val filename: String?,

    @SerializedName("platform")
    val platform: String?,

    @SerializedName("statusUrl")
    val statusUrl: String?,

    @SerializedName("message")
    val message: String?,

    @SerializedName("videoInfo")
    val videoInfo: VideoInfo? = null,

    @SerializedName("selectedFormats")
    val selectedFormats: SelectedFormats? = null
)

/**
 * Video info returned by server in download response
 */
data class VideoInfo(
    @SerializedName("title")
    val title: String? = null,

    @SerializedName("duration")
    val duration: Double? = null,  // ✅ Changed from Int to Double

    @SerializedName("thumbnail")
    val thumbnail: String? = null,

    @SerializedName("author")
    val author: String? = null,

    @SerializedName("description")
    val description: String? = null,

    @SerializedName("viewCount")
    val viewCount: Long? = null,

    @SerializedName("uploadDate")
    val uploadDate: String? = null
)

/**
 * Selected format IDs echoed back by server
 */
data class SelectedFormats(
    @SerializedName("videoFormatId")
    val videoFormatId: String? = null,

    @SerializedName("audioFormatId")
    val audioFormatId: String? = null
)