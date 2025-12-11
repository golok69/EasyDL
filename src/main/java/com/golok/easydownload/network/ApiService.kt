package com.golok.easydownload.network

import com.golok.easydownload.models.*
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.*

interface ApiService {

    // Health check
    @GET("api/health")
    suspend fun getHealth(): Response<HealthResponse>

    // Get video info (server expects POST /api/info with { url })
    @POST("api/info")
    suspend fun getVideoInfo(@Body request: InfoRequest): Response<InfoResponse>

    // Get available formats for a URL (fallback)
    // Server: POST /api/formats
    @POST("api/formats")
    suspend fun getFormats(@Body request: InfoRequest): Response<ResponseBody>

    // Start download (server: POST /api/download with { url, format?, recode?, threads? })
    @POST("api/download")
    suspend fun startDownload(@Body request: DownloadRequest): Response<DownloadStartResponse>

    // Poll download status
    @GET("api/status/{downloadId}")
    suspend fun getStatus(@Path("downloadId") downloadId: String): Response<DownloadStatusResponse>

    // Download final file (server serves /api/file/{filename})
    @GET("api/file/{filename}")
    @Streaming
    suspend fun downloadFile(@Path("filename") filename: String): Response<ResponseBody>

    // Optional: clipboard check (if your server implements it)
    @POST("api/clipboard/check")
    suspend fun checkClipboard(@Body request: ClipboardRequest): Response<ClipboardCheckResponse>
}
