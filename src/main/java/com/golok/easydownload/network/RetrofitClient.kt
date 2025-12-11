// RetrofitClient.kt
package com.golok.easydownload.network

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    // <- PUT YOUR current ngrok URL here (ensure trailing slash)
    private const val BASE_URL = "https://api.easydownload.site/"

    // Logging (keep for debug)
    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)   // increase read timeout for downloads/status
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    // single Retrofit instance
    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    // Expose both names so older code using apiService keeps working
    val apiService: ApiService by lazy { retrofit.create(ApiService::class.java) }
    val api: ApiService get() = apiService

    // helper used by HomeFragment to build absolute file URL
    fun baseUrl(): String = BASE_URL
}
