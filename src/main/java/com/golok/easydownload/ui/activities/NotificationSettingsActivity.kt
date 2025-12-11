package com.golok.easydownload.ui.activities

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.golok.easydownload.databinding.ActivityNotificationSettingsBinding

class NotificationSettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityNotificationSettingsBinding
    private lateinit var prefs: SharedPreferences

    companion object {
        private const val PREFS_NAME = "notification_settings"
        const val KEY_DOWNLOAD_PROGRESS = "download_progress"
        const val KEY_DOWNLOAD_COMPLETED = "download_completed"
        const val KEY_RECOMMENDED_CONTENTS = "recommended_contents"
        const val KEY_TOOL_NOTIFICATIONS = "tool_notifications"
        const val KEY_TOOLS_BAR = "tools_bar"

        fun getSettings(context: Context): NotificationSettings {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return NotificationSettings(
                downloadProgress = prefs.getBoolean(KEY_DOWNLOAD_PROGRESS, true),
                downloadCompleted = prefs.getBoolean(KEY_DOWNLOAD_COMPLETED, true),
                recommendedContents = prefs.getBoolean(KEY_RECOMMENDED_CONTENTS, true),
                toolNotifications = prefs.getBoolean(KEY_TOOL_NOTIFICATIONS, true),
                toolsBar = prefs.getBoolean(KEY_TOOLS_BAR, true)
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNotificationSettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        setupToolbar()
        loadSettings()
        setupListeners()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
            title = "Notifications"
        }

        binding.toolbar.setNavigationOnClickListener {
            onBackPressed()
        }
    }

    private fun loadSettings() {
        binding.downloadProgressSwitch.isChecked = prefs.getBoolean(KEY_DOWNLOAD_PROGRESS, true)
        binding.downloadCompletedSwitch.isChecked = prefs.getBoolean(KEY_DOWNLOAD_COMPLETED, true)
        binding.recommendedContentsSwitch.isChecked = prefs.getBoolean(KEY_RECOMMENDED_CONTENTS, true)
        binding.toolNotificationsSwitch.isChecked = prefs.getBoolean(KEY_TOOL_NOTIFICATIONS, true)
        binding.toolsBarSwitch.isChecked = prefs.getBoolean(KEY_TOOLS_BAR, true)
    }

    private fun setupListeners() {
        binding.downloadProgressSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(KEY_DOWNLOAD_PROGRESS, isChecked).apply()
        }

        binding.downloadCompletedSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(KEY_DOWNLOAD_COMPLETED, isChecked).apply()
        }

        binding.recommendedContentsSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(KEY_RECOMMENDED_CONTENTS, isChecked).apply()
        }

        binding.toolNotificationsSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(KEY_TOOL_NOTIFICATIONS, isChecked).apply()
        }

        binding.toolsBarSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(KEY_TOOLS_BAR, isChecked).apply()
        }
    }
}

data class NotificationSettings(
    val downloadProgress: Boolean,
    val downloadCompleted: Boolean,
    val recommendedContents: Boolean,
    val toolNotifications: Boolean,
    val toolsBar: Boolean
)