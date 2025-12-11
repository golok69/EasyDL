package com.golok.easydownload.models

import com.google.gson.annotations.SerializedName

data class HealthResponse(

    @SerializedName("status")
    val status: String? = null,

    @SerializedName("tools")
    val tools: ToolsInfo? = null,

    @SerializedName("threads")
    val threads: Int? = null,

    @SerializedName("supportedFormats")
    val supportedFormats: List<String>? = null,

    @SerializedName("supportedPlatforms")
    val supportedPlatforms: List<String>? = null
)

data class ToolsInfo(
    @SerializedName("yt")
    val yt: Boolean? = null,

    @SerializedName("ff")
    val ff: Boolean? = null,

    @SerializedName("ytVersion")
    val ytVersion: String? = null,

    @SerializedName("ffVersion")
    val ffVersion: String? = null
)
