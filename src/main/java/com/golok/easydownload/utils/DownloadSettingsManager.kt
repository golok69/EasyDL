package com.golok.easydownload.utils

import android.content.Context
import android.os.Environment

/**
 * Singleton to easily access download settings throughout the app
 */
object DownloadSettingsManager {

    private const val PREFS_NAME = "download_settings"
    private const val KEY_DOWNLOAD_PATH = "download_path"
    private const val KEY_WIFI_TASKS = "wifi_tasks"
    private const val KEY_MOBILE_TASKS = "mobile_tasks"
    private const val KEY_SPEED_LIMIT = "speed_limit"
    private const val KEY_DOWNLOAD_VIA_MOBILE = "download_via_mobile"

    private const val DEFAULT_WIFI_TASKS = 4
    private const val DEFAULT_MOBILE_TASKS = 2

    /**
     * Get download path
     */
    fun getDownloadPath(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_DOWNLOAD_PATH, getDefaultDownloadPath())
            ?: getDefaultDownloadPath()
    }

    /**
     * Get max WiFi tasks
     */
    fun getMaxWifiTasks(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_WIFI_TASKS, DEFAULT_WIFI_TASKS)
    }

    /**
     * Get max mobile tasks
     */
    fun getMaxMobileTasks(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_MOBILE_TASKS, DEFAULT_MOBILE_TASKS)
    }

    /**
     * Get speed limit as string (e.g. "Unlimited", "5 MB/s")
     */
    fun getSpeedLimit(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_SPEED_LIMIT, "Unlimited") ?: "Unlimited"
    }

    /**
     * Get speed limit in bytes per second (0 = unlimited)
     */
    fun getSpeedLimitBytes(context: Context): Long {
        val limitStr = getSpeedLimit(context)
        return when {
            limitStr == "Unlimited" -> 0L
            limitStr.endsWith("MB/s") -> {
                val mbps = limitStr.replace(" MB/s", "").toDoubleOrNull() ?: 0.0
                (mbps * 1024 * 1024).toLong()
            }
            limitStr.endsWith("KB/s") -> {
                val kbps = limitStr.replace(" KB/s", "").toDoubleOrNull() ?: 0.0
                (kbps * 1024).toLong()
            }
            else -> 0L
        }
    }

    /**
     * Check if downloads via mobile data are allowed
     */
    fun canDownloadViaMobile(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_DOWNLOAD_VIA_MOBILE, true)
    }

    /**
     * Get all settings as a data class
     */
    fun getSettings(context: Context): DownloadSettings {
        return DownloadSettings(
            downloadPath = getDownloadPath(context),
            wifiTasks = getMaxWifiTasks(context),
            mobileTasks = getMaxMobileTasks(context),
            speedLimit = getSpeedLimit(context),
            speedLimitBytes = getSpeedLimitBytes(context),
            downloadViaMobile = canDownloadViaMobile(context)
        )
    }

    /**
     * Check if currently on mobile data (not WiFi)
     */
    fun isOnMobileData(context: Context): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE)
                as? android.net.ConnectivityManager

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            val network = connectivityManager?.activeNetwork
            val capabilities = connectivityManager?.getNetworkCapabilities(network)
            return capabilities?.hasTransport(
                android.net.NetworkCapabilities.TRANSPORT_CELLULAR
            ) == true
        } else {
            @Suppress("DEPRECATION")
            val networkInfo = connectivityManager?.activeNetworkInfo
            @Suppress("DEPRECATION")
            return networkInfo?.type == android.net.ConnectivityManager.TYPE_MOBILE
        }
    }

    /**
     * Get max concurrent downloads based on current connection
     */
    fun getMaxConcurrentDownloads(context: Context): Int {
        return if (isOnMobileData(context)) {
            getMaxMobileTasks(context)
        } else {
            getMaxWifiTasks(context)
        }
    }

    /**
     * Check if download should proceed based on settings
     */
    fun shouldAllowDownload(context: Context): Boolean {
        return if (isOnMobileData(context)) {
            canDownloadViaMobile(context)
        } else {
            true // Always allow on WiFi
        }
    }

    private fun getDefaultDownloadPath(): String {
        val externalDir = Environment.getExternalStorageDirectory()
        return "$externalDir/EasyDownload/download"
    }
}

data class DownloadSettings(
    val downloadPath: String,
    val wifiTasks: Int,
    val mobileTasks: Int,
    val speedLimit: String,
    val speedLimitBytes: Long,
    val downloadViaMobile: Boolean
)