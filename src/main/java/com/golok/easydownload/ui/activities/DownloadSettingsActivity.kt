package com.golok.easydownload.ui.activities

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Environment
import android.widget.RadioGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.golok.easydownload.R
import com.golok.easydownload.databinding.ActivityDownloadSettingsBinding
import com.golok.easydownload.ui.dialogs.FileBrowserDialog
import java.io.File

class DownloadSettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDownloadSettingsBinding
    private lateinit var prefs: SharedPreferences

    companion object {
        private const val PREFS_NAME = "download_settings"
        private const val KEY_DOWNLOAD_PATH = "download_path"
        private const val KEY_WIFI_TASKS = "wifi_tasks"
        private const val KEY_MOBILE_TASKS = "mobile_tasks"
        private const val KEY_SPEED_LIMIT = "speed_limit"
        private const val KEY_DOWNLOAD_VIA_MOBILE = "download_via_mobile"

        private const val DEFAULT_WIFI_TASKS = 4
        private const val DEFAULT_MOBILE_TASKS = 2

        // Public method to get settings from any context
        fun getSettings(context: Context): DownloadSettings {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

            val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val defaultPath = "${downloadDir.absolutePath}/EasyDownload"

            val downloadPath = prefs.getString(
                KEY_DOWNLOAD_PATH,
                defaultPath
            ) ?: defaultPath

            return DownloadSettings(
                downloadPath = downloadPath,
                wifiTasks = prefs.getInt(KEY_WIFI_TASKS, DEFAULT_WIFI_TASKS),
                mobileTasks = prefs.getInt(KEY_MOBILE_TASKS, DEFAULT_MOBILE_TASKS),
                speedLimit = prefs.getString(KEY_SPEED_LIMIT, "Unlimited") ?: "Unlimited",
                downloadViaMobile = prefs.getBoolean(KEY_DOWNLOAD_VIA_MOBILE, true)
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDownloadSettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        setupToolbar()
        loadSettings()
        setupClickListeners()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
            title = "Download settings"
        }

        binding.toolbar.setNavigationOnClickListener {
            onBackPressed()
        }
    }

    private fun loadSettings() {
        // Load download path
        val downloadPath = prefs.getString(
            KEY_DOWNLOAD_PATH,
            getDefaultDownloadPath()
        ) ?: getDefaultDownloadPath()
        binding.downloadPathText.text = downloadPath

        // Load max download tasks
        val wifiTasks = prefs.getInt(KEY_WIFI_TASKS, DEFAULT_WIFI_TASKS)
        val mobileTasks = prefs.getInt(KEY_MOBILE_TASKS, DEFAULT_MOBILE_TASKS)
        binding.maxTasksText.text = "WIFI: $wifiTasks tasks | Mobile data: $mobileTasks tasks"

        // Load speed limit
        val speedLimit = prefs.getString(KEY_SPEED_LIMIT, "Unlimited") ?: "Unlimited"
        binding.speedLimitText.text = speedLimit

        // Load mobile data setting
        val downloadViaMobile = prefs.getBoolean(KEY_DOWNLOAD_VIA_MOBILE, true)
        binding.mobileDataSwitch.isChecked = downloadViaMobile
    }

    private fun setupClickListeners() {
        // Download path
        binding.downloadPathItem.setOnClickListener {
            showDownloadPathDialog()
        }

        // Max download tasks
        binding.maxTasksItem.setOnClickListener {
            showMaxTasksDialog()
        }

        // Download speed limit
        binding.speedLimitItem.setOnClickListener {
            showSpeedLimitDialog()
        }

        // Mobile data switch
        binding.mobileDataSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(KEY_DOWNLOAD_VIA_MOBILE, isChecked).apply()
        }
    }

    private fun getDefaultDownloadPath(): String {
        val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        return "${downloadDir.absolutePath}/EasyDownload"
    }

    private fun showDownloadPathDialog() {
        val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val paths = listOf(
            "${downloadDir.absolutePath}/EasyDownload",
            downloadDir.absolutePath,
            "${Environment.getExternalStorageDirectory()}/Movies",
            "${Environment.getExternalStorageDirectory()}/DCIM/EasyDownload",
            "Browse folders..."
        )

        val currentPath = prefs.getString(KEY_DOWNLOAD_PATH, getDefaultDownloadPath())

        AlertDialog.Builder(this)
            .setTitle("Select Download Path")
            .setSingleChoiceItems(
                paths.toTypedArray(),
                paths.indexOf(currentPath)
            ) { dialog, which ->
                if (which == paths.size - 1) {
                    // Browse folders option - use FileBrowserDialog
                    dialog.dismiss()
                    showFileBrowser()
                } else {
                    val selectedPath = paths[which]
                    prefs.edit().putString(KEY_DOWNLOAD_PATH, selectedPath).apply()
                    binding.downloadPathText.text = selectedPath

                    // Create directory if it doesn't exist
                    File(selectedPath).mkdirs()

                    Toast.makeText(this, "Download path updated", Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showFileBrowser() {
        FileBrowserDialog(
            context = this,
            initialPath = prefs.getString(KEY_DOWNLOAD_PATH, getDefaultDownloadPath())
        ) { selectedPath ->
            prefs.edit().putString(KEY_DOWNLOAD_PATH, selectedPath).apply()
            binding.downloadPathText.text = selectedPath

            // Create directory if it doesn't exist
            try {
                File(selectedPath).mkdirs()
                Toast.makeText(this, "Download path updated to:\n$selectedPath", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Failed to create directory", Toast.LENGTH_SHORT).show()
            }
        }.show()
    }

    private fun showMaxTasksDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_max_tasks, null)

        val wifiTasksGroup = dialogView.findViewById<RadioGroup>(R.id.wifiTasksGroup)
        val mobileTasksGroup = dialogView.findViewById<RadioGroup>(R.id.mobileTasksGroup)

        // Set current values
        val currentWifi = prefs.getInt(KEY_WIFI_TASKS, DEFAULT_WIFI_TASKS)
        val currentMobile = prefs.getInt(KEY_MOBILE_TASKS, DEFAULT_MOBILE_TASKS)

        // Check current selections
        when (currentWifi) {
            1 -> wifiTasksGroup.check(R.id.wifi1)
            2 -> wifiTasksGroup.check(R.id.wifi2)
            3 -> wifiTasksGroup.check(R.id.wifi3)
            4 -> wifiTasksGroup.check(R.id.wifi4)
            5 -> wifiTasksGroup.check(R.id.wifi5)
        }

        when (currentMobile) {
            1 -> mobileTasksGroup.check(R.id.mobile1)
            2 -> mobileTasksGroup.check(R.id.mobile2)
            3 -> mobileTasksGroup.check(R.id.mobile3)
        }

        AlertDialog.Builder(this)
            .setTitle("Max Download Tasks")
            .setView(dialogView)
            .setPositiveButton("OK") { _, _ ->
                val wifiTasks = when (wifiTasksGroup.checkedRadioButtonId) {
                    R.id.wifi1 -> 1
                    R.id.wifi2 -> 2
                    R.id.wifi3 -> 3
                    R.id.wifi4 -> 4
                    R.id.wifi5 -> 5
                    else -> 4
                }

                val mobileTasks = when (mobileTasksGroup.checkedRadioButtonId) {
                    R.id.mobile1 -> 1
                    R.id.mobile2 -> 2
                    R.id.mobile3 -> 3
                    else -> 2
                }

                prefs.edit()
                    .putInt(KEY_WIFI_TASKS, wifiTasks)
                    .putInt(KEY_MOBILE_TASKS, mobileTasks)
                    .apply()

                binding.maxTasksText.text = "WIFI: $wifiTasks tasks | Mobile data: $mobileTasks tasks"
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showSpeedLimitDialog() {
        val limits = arrayOf(
            "Unlimited",
            "10 MB/s",
            "5 MB/s",
            "2 MB/s",
            "1 MB/s",
            "512 KB/s",
            "256 KB/s"
        )

        val currentLimit = prefs.getString(KEY_SPEED_LIMIT, "Unlimited")

        AlertDialog.Builder(this)
            .setTitle("Download Speed Limit")
            .setSingleChoiceItems(
                limits,
                limits.indexOf(currentLimit)
            ) { dialog, which ->
                val selectedLimit = limits[which]
                prefs.edit().putString(KEY_SPEED_LIMIT, selectedLimit).apply()
                binding.speedLimitText.text = selectedLimit
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // Public methods to get settings
    fun getDownloadPath(): String {
        return prefs.getString(KEY_DOWNLOAD_PATH, getDefaultDownloadPath()) ?: getDefaultDownloadPath()
    }

    fun getMaxWifiTasks(): Int {
        return prefs.getInt(KEY_WIFI_TASKS, DEFAULT_WIFI_TASKS)
    }

    fun getMaxMobileTasks(): Int {
        return prefs.getInt(KEY_MOBILE_TASKS, DEFAULT_MOBILE_TASKS)
    }

    fun getSpeedLimit(): String {
        return prefs.getString(KEY_SPEED_LIMIT, "Unlimited") ?: "Unlimited"
    }

    fun canDownloadViaMobile(): Boolean {
        return prefs.getBoolean(KEY_DOWNLOAD_VIA_MOBILE, true)
    }
}

// Data class to hold download settings
data class DownloadSettings(
    val downloadPath: String,
    val wifiTasks: Int,
    val mobileTasks: Int,
    val speedLimit: String,
    val downloadViaMobile: Boolean
)