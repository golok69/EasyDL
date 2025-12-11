package com.golok.easydownload.models

import com.google.gson.annotations.SerializedName

/**
 * Models to match server formatsJson payload.
 *
 * Server response structure from /api/formats or formatsJson field:
 * {
 *   "formats": {
 *     "video": [...],
 *     "audio": [...],
 *     "combined": [...]
 *   }
 * }
 *
 * Each format contains:
 * - formatId: unique format identifier (e.g. "137", "140")
 * - ext: file extension (e.g. "mp4", "webm", "m4a")
 * - height: video height in pixels (e.g. 1080, 720) - null for audio
 * - bitrate: audio/video bitrate (can be fractional like 94.757)
 */

data class BackendFormatsResponse(
    @SerializedName("formats")
    val formats: BackendFormats = BackendFormats()
)

data class BackendFormats(
    @SerializedName("video")
    val video: List<BackendFormat> = emptyList(),

    @SerializedName("audio")
    val audio: List<BackendFormat> = emptyList(),

    @SerializedName("combined")
    val combined: List<BackendFormat> = emptyList()
)

data class BackendFormat(
    // Server uses `formatId` in optimized version
    // Use @SerializedName to handle both camelCase and snake_case
    @SerializedName("formatId")
    val formatId: String? = null,

    @SerializedName("format_id")
    val formatIdSnake: String? = null,  // Fallback for snake_case

    @SerializedName("ext")
    val ext: String? = null,

    @SerializedName("height")
    val height: Int? = null,

    @SerializedName("bitrate")
    val bitrate: Double? = null,  // Use Double to accept fractional values like 94.757

    @SerializedName("label")
    val label: String? = null,

    @SerializedName("type")
    val type: String? = null
) {
    /**
     * Helper method to get formatId from either field
     * Renamed to avoid conflict with auto-generated getter
     */
    fun resolveFormatId(): String? = formatId ?: formatIdSnake

    /**
     * Helper method to generate a display label
     * Examples: "1080p (mp4)", "720p (webm)", "128 kbps (m4a)"
     */
    fun getDisplayLabel(): String {
        return when {
            // Video format
            height != null && height > 0 -> {
                val quality = "${height}p"
                val extension = ext?.let { " ($it)" } ?: ""
                quality + extension
            }
            // Audio format
            bitrate != null && bitrate > 0 -> {
                val kbps = bitrate.toInt()
                val extension = ext?.let { " ($it)" } ?: ""
                "$kbps kbps$extension"
            }
            // Fallback
            else -> ext ?: "Unknown"
        }
    }

    /**
     * Helper to check if this is a video format
     */
    fun isVideoFormat(): Boolean = height != null && height > 0

    /**
     * Helper to check if this is an audio format
     */
    fun isAudioFormat(): Boolean = height == null && bitrate != null

    /**
     * Helper to check if this is a combined format
     */
    fun isCombinedFormat(): Boolean = height != null && bitrate != null
}

// ============================================================================
// USAGE EXAMPLES
// ============================================================================

/*
// Example 1: Parse formats from JSON string
val formatsJson = """{
    "formats": {
        "video": [
            {"formatId": "137", "ext": "mp4", "height": 1080, "bitrate": 2735.18},
            {"formatId": "136", "ext": "mp4", "height": 720, "bitrate": 949.442}
        ],
        "audio": [
            {"formatId": "140", "ext": "m4a", "height": null, "bitrate": 129.498},
            {"formatId": "139", "ext": "m4a", "height": null, "bitrate": 48.823}
        ],
        "combined": [
            {"formatId": "18", "ext": "mp4", "height": 360, "bitrate": 698.573}
        ]
    }
}"""

val gson = Gson()
val response = gson.fromJson(formatsJson, BackendFormatsResponse::class.java)

// Example 2: Access video formats
val videoFormats = response.formats.video
videoFormats.forEach { format ->
    Log.d("Format", "ID: ${format.resolveFormatId()}, Label: ${format.getDisplayLabel()}")
    // Output: ID: 137, Label: 1080p (mp4)
    // Output: ID: 136, Label: 720p (mp4)
}

// Example 3: Access audio formats
val audioFormats = response.formats.audio
audioFormats.forEach { format ->
    Log.d("Format", "ID: ${format.resolveFormatId()}, Label: ${format.getDisplayLabel()}")
    // Output: ID: 140, Label: 129 kbps (m4a)
    // Output: ID: 139, Label: 48 kbps (m4a)
}

// Example 4: Filter formats
val hd1080pFormats = response.formats.video.filter { it.height == 1080 }
val bestAudio = response.formats.audio.maxByOrNull { it.bitrate ?: 0.0 }

// Example 5: Check format type
val format = response.formats.video.first()
when {
    format.isVideoFormat() -> Log.d("Format", "This is a video format")
    format.isAudioFormat() -> Log.d("Format", "This is an audio format")
    format.isCombinedFormat() -> Log.d("Format", "This is a combined format")
}

// Example 6: Create download request with selected formats
val selectedVideo = videoFormats.first { it.height == 1080 }
val selectedAudio = audioFormats.first { it.bitrate ?: 0.0 > 100.0 }

val downloadRequest = DownloadRequest(
    url = "https://youtube.com/watch?v=...",
    format = "mp4",
    videoFormatId = selectedVideo.resolveFormatId(),
    audioFormatId = selectedAudio.resolveFormatId()
)
*/