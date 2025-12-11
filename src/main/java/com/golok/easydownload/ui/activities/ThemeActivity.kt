package com.golok.easydownload.ui.activities

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import com.golok.easydownload.MainActivity
import com.golok.easydownload.databinding.ActivityThemeBinding
import com.golok.easydownload.utils.ThemeManager

class ThemeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityThemeBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityThemeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        loadCurrentTheme()
        setupThemeOptions()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
            title = "Theme"
        }
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }

    private fun loadCurrentTheme() {
        val currentTheme = ThemeManager.getCurrentTheme(this)

        // Update checkmarks visibility
        binding.checkSystemTheme.visibility = if (currentTheme == ThemeManager.THEME_SYSTEM) {
            View.VISIBLE
        } else {
            View.INVISIBLE
        }

        binding.checkLightTheme.visibility = if (currentTheme == ThemeManager.THEME_LIGHT) {
            View.VISIBLE
        } else {
            View.INVISIBLE
        }

        binding.checkDarkTheme.visibility = if (currentTheme == ThemeManager.THEME_DARK) {
            View.VISIBLE
        } else {
            View.INVISIBLE
        }
    }

    private fun setupThemeOptions() {
        // System Theme
        binding.systemThemeOption.setOnClickListener {
            applyTheme(ThemeManager.THEME_SYSTEM)
        }

        // Light Theme
        binding.lightThemeOption.setOnClickListener {
            applyTheme(ThemeManager.THEME_LIGHT)
        }

        // Dark Theme
        binding.darkThemeOption.setOnClickListener {
            applyTheme(ThemeManager.THEME_DARK)
        }
    }

    private fun applyTheme(theme: String) {
        // Save the selected theme
        ThemeManager.setTheme(this, theme)

        // Update checkmarks visibility immediately
        binding.checkSystemTheme.visibility = if (theme == ThemeManager.THEME_SYSTEM) {
            View.VISIBLE
        } else {
            View.INVISIBLE
        }

        binding.checkLightTheme.visibility = if (theme == ThemeManager.THEME_LIGHT) {
            View.VISIBLE
        } else {
            View.INVISIBLE
        }

        binding.checkDarkTheme.visibility = if (theme == ThemeManager.THEME_DARK) {
            View.VISIBLE
        } else {
            View.INVISIBLE
        }

        // Apply theme immediately
        when (theme) {
            ThemeManager.THEME_LIGHT -> {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            }
            ThemeManager.THEME_DARK -> {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            }
            else -> {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
            }
        }

        // ✅ FIXED: Send result back to MainActivity to trigger recreation
        setResult(Activity.RESULT_OK)
        finish()
    }
}