package com.golok.easydownload.models

import com.google.gson.annotations.SerializedName

/**
 * Single canonical DownloadRequest used across the app.
 *
 * Fields:
 *  - url: required video URL
 *  - quality: optional (e.g. "best" or "720p")
 *  - format: optional container/format (mp4,mkv,webm,mov,avi)
 *  - videoFormatId: specific video stream format ID (e.g. "137" for 1080p)
 *  - audioFormatId: specific audio stream format ID (e.g. "140" for m4a audio)
 *  - recode: if true server may transcode audio/video to requested container
 *  - threads: optional thread count for direct-url multi-threaded path
 */
data class DownloadRequest(
    @SerializedName("url")
    val url: String,

    @SerializedName("quality")
    val quality: String? = "best",

    @SerializedName("format")
    val format: String? = null,

    @SerializedName("videoFormatId")
    val videoFormatId: String? = null,  // NEW: Specific video stream ID

    @SerializedName("audioFormatId")
    val audioFormatId: String? = null,  // NEW: Specific audio stream ID

    @SerializedName("recode")
    val recode: Boolean? = false,

    @SerializedName("threads")
    val threads: Int? = 8
)