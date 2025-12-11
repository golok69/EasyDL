package com.golok.easydownload.network

import com.google.gson.annotations.SerializedName

data class ClipboardCheckResponse(
    @SerializedName("has_url")
    val hasUrl: Boolean = false,

    @SerializedName("is_supported")
    val isSupported: Boolean = false,

    @SerializedName("url")
    val url: String? = null,

    @SerializedName("platform")
    val platform: String? = null,

    @SerializedName("message")
    val message: String? = null
)