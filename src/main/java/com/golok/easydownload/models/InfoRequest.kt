// InfoRequest.kt
// ============================================================================
package com.golok.easydownload.models

import com.google.gson.annotations.SerializedName

data class InfoRequest(
    @SerializedName("url")
    val url: String
)