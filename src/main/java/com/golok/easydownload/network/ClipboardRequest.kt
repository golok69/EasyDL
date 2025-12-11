package com.golok.easydownload.network

import com.google.gson.annotations.SerializedName

data class ClipboardRequest(
    @SerializedName("text")
    val text: String
)