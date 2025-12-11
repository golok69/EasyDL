package com.golok.easydownload.models

import com.google.gson.annotations.SerializedName

data class FormatsResponse(
    @SerializedName("success")
    val success: Boolean,

    @SerializedName("platform")
    val platform: String?,

    @SerializedName("formats")
    val formats: Formats?
)

data class Formats(
    @SerializedName("video")
    val video: List<VideoFormat>? = null,

    @SerializedName("audio")
    val audio: List<VideoFormat>? = null,

    @SerializedName("combined")
    val combined: List<VideoFormat>? = null
)