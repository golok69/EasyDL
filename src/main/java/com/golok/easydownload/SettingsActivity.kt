package com.golok.easydownload

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.golok.easydownload.databinding.ActivitySettingsBinding

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupSettings()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Settings"
    }

    private fun setupSettings() {
        // Auto-paste toggle
        binding.autoPasteSwitch.isChecked = true

        // Default quality
        binding.qualityGroup.check(R.id.qualityHd)

        // Version info
        binding.versionText.text = "v${BuildConfig.VERSION_NAME}"
        binding.authorText.text = "Developed by ${BuildConfig.APP_AUTHOR}"
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
}