package com.golok.easydownload.models

import android.os.Parcelable
import com.google.gson.annotations.SerializedName
import kotlinx.parcelize.Parcelize

@Parcelize
data class InfoResponse(
    @SerializedName("success")
    val success: Boolean = false,

    @SerializedName("platform")
    val platform: String? = null,

    @SerializedName("title")
    val title: String? = null,

    @SerializedName("duration")
    val duration: Double? = null,  // ⬅️ Changed from Long to Double

    @SerializedName("thumbnail")
    val thumbnail: String? = null,

    @SerializedName("author")
    val author: String? = null,

    @SerializedName("description")
    val description: String? = null,

    @SerializedName("viewCount")
    val viewCount: Long? = null,

    @SerializedName("uploadDate")
    val uploadDate: String? = null,

    @SerializedName("formatsJson")
    val formatsJson: String? = null
) : Parcelable