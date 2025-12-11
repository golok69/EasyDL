package com.golok.easydownload

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.GravityCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.golok.easydownload.databinding.ActivityMainBinding
import com.golok.easydownload.download.DownloadRepository
import com.golok.easydownload.download.DownloadState
import com.golok.easydownload.ui.HomeFragment
import com.golok.easydownload.ui.activities.DownloadSettingsActivity
import com.golok.easydownload.ui.activities.NotificationSettingsActivity
import com.golok.easydownload.ui.fragments.DownloadsFragment
import com.golok.easydownload.ui.fragments.MyFilesFragment
import com.golok.easydownload.ui.fragments.SettingsFragment
import com.golok.easydownload.utils.CustomToast
import com.golok.easydownload.utils.ThemeManager
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var drawerToggle: ActionBarDrawerToggle

    // Store shared URL to pass to HomeFragment
    private var sharedUrl: String? = null

    companion object {
        private const val TAG = "MainActivity"
        const val EXTRA_SHARED_URL = "extra_shared_url"
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            CustomToast.success(this, "Notifications enabled")
        } else {
            CustomToast.warning(
                this,
                "Enable notifications in settings to get download updates",
                Toast.LENGTH_LONG
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager.applyTheme(this)
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbarAndDrawer()
        setupBottomNavigation()
        setupDrawerNavigation()
        setupDownloadIcon()
        observeDownloads()

        // Handle incoming shared link
        handleIncomingIntent(intent)

        // Default fragment
        if (savedInstanceState == null) {
            if (sharedUrl != null) {
                // If we have a shared URL, go to home with it
                navigateToHomeWithUrl(sharedUrl!!)
                binding.bottomNavigation.selectedItemId = R.id.nav_home
            } else {
                // Normal app launch
                navigateTo(R.id.nav_home)
                binding.bottomNavigation.selectedItemId = R.id.nav_home
            }
            setDrawerCheckedItem(R.id.nav_home)
        }

        binding.root.postDelayed({
            checkNotificationPermission()
        }, 500)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent) {
        Log.d(TAG, "Handling intent - Action: ${intent.action}, Type: ${intent.type}")

        when (intent.action) {
            Intent.ACTION_SEND -> {
                // Handle shared text/URL from share sheet
                if (intent.type == "text/plain") {
                    val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                    Log.d(TAG, "Received shared text: $sharedText")

                    if (!sharedText.isNullOrEmpty()) {
                        val url = extractUrl(sharedText)
                        if (url != null) {
                            sharedUrl = url
                            Log.d(TAG, "Extracted URL: $url")

                            // If app is already running, navigate immediately
                            if (!isTaskRoot) {
                                navigateToHomeWithUrl(url)
                            }

                            CustomToast.success(this, "Link detected: Ready to download")
                        }
                    }
                }
            }

            Intent.ACTION_VIEW -> {
                // Handle direct URL opening
                val url = intent.dataString
                Log.d(TAG, "Received VIEW intent with URL: $url")

                if (!url.isNullOrEmpty()) {
                    sharedUrl = url

                    // If app is already running, navigate immediately
                    if (!isTaskRoot) {
                        navigateToHomeWithUrl(url)
                    }

                    CustomToast.success(this, "Link opened in Easy Download")
                }
            }
        }
    }

    private fun extractUrl(text: String): String? {
        // Try to extract URL from text
        val urlPattern = Regex(
            "(https?://(?:www\\.)?(?:youtube\\.com|youtu\\.be|facebook\\.com|fb\\.watch|instagram\\.com|tiktok\\.com|vm\\.tiktok\\.com|twitter\\.com|x\\.com|reddit\\.com)[^\\s]*)",
            RegexOption.IGNORE_CASE
        )

        val match = urlPattern.find(text)
        return match?.value ?: run {
            // If no match, check if the entire text looks like a URL
            if (text.startsWith("http://", ignoreCase = true) ||
                text.startsWith("https://", ignoreCase = true)) {
                text.trim()
            } else {
                null
            }
        }
    }

    private fun navigateToHomeWithUrl(url: String) {
        Log.d(TAG, "Navigating to home with URL: $url")

        val homeFragment = HomeFragment().apply {
            arguments = Bundle().apply {
                putString(EXTRA_SHARED_URL, url)
            }
        }

        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, homeFragment)
            .commit()

        binding.bottomNavigation.selectedItemId = R.id.nav_home
        setDrawerCheckedItem(R.id.nav_home)
    }

    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            when {
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED -> {
                    // Permission already granted
                }
                shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) -> {
                    showNotificationPermissionDialog()
                }
                else -> {
                    requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }

    private fun showNotificationPermissionDialog() {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Enable Notifications")
            .setMessage("Easy Download needs notification permission to show you download progress and completion alerts.")
            .setPositiveButton("Allow") { dialog, _ ->
                dialog.dismiss()
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            .setNegativeButton("Not now") { dialog, _ ->
                dialog.dismiss()
            }
            .setCancelable(true)
            .create()
            .show()
    }

    private fun setupToolbarAndDrawer() {
        setSupportActionBar(binding.toolbar)

        drawerToggle = ActionBarDrawerToggle(
            this,
            binding.drawerLayout,
            binding.toolbar,
            R.string.app_name,
            R.string.app_name
        )
        binding.drawerLayout.addDrawerListener(drawerToggle)
        drawerToggle.syncState()
    }

    private fun setupBottomNavigation() {
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            navigateTo(item.itemId)
            setDrawerCheckedItem(item.itemId)
            true
        }
    }

    private fun setupDrawerNavigation() {
        binding.navView.setNavigationItemSelectedListener { menuItem ->
            binding.drawerLayout.closeDrawer(GravityCompat.START)

            when (menuItem.itemId) {
                R.id.nav_home,
                R.id.nav_files,
                R.id.nav_settings -> {
                    binding.bottomNavigation.selectedItemId = menuItem.itemId
                    navigateTo(menuItem.itemId)
                    true
                }
                R.id.nav_download_settings -> {
                    startActivity(Intent(this, DownloadSettingsActivity::class.java))
                    true
                }
                R.id.nav_notifications -> {
                    startActivity(Intent(this, NotificationSettingsActivity::class.java))
                    true
                }
                R.id.nav_rate_app -> {
                    rateApp()
                    true
                }
                R.id.nav_share_app -> {
                    shareApp()
                    true
                }
                R.id.nav_about -> {
                    showAboutDialog()
                    true
                }
                else -> false
            }
        }
    }

    private fun rateApp() {
        try {
            val uri = Uri.parse("market://details?id=$packageName")
            val intent = Intent(Intent.ACTION_VIEW, uri)
            startActivity(intent)
        } catch (e: Exception) {
            val uri = Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
            val intent = Intent(Intent.ACTION_VIEW, uri)
            startActivity(intent)
        }
    }

    private fun shareApp() {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Easy Download")
            putExtra(Intent.EXTRA_TEXT, "Check out this amazing video downloader app!\nhttps://play.google.com/store/apps/details?id=$packageName")
        }
        startActivity(Intent.createChooser(shareIntent, "Share via"))
    }

    private fun showAboutDialog() {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("About Easy Download")
            .setMessage("Easy Download - Video Downloader\n\nVersion: 1.0.0\n\nDeveloped by Team Easy Download\n\nA powerful and easy-to-use video downloader supporting multiple platforms.")
            .setPositiveButton("OK") { dialog, _ ->
                dialog.dismiss()
            }
            .create()
            .show()
    }

    private fun setupDownloadIcon() {
        binding.downloadIconContainer.setOnClickListener {
            openDownloadsScreen()
        }
    }

    private fun observeDownloads() {
        lifecycleScope.launch {
            DownloadRepository.downloadsListFlow.collect { downloads ->
                val activeDownloads = downloads.filter {
                    it.state == DownloadState.DOWNLOADING || it.state == DownloadState.PENDING
                }

                val activeCount = activeDownloads.size

                if (activeCount > 0) {
                    binding.downloadBadge.visibility = View.VISIBLE
                    binding.downloadBadge.text = if (activeCount > 9) "9+" else activeCount.toString()
                } else {
                    binding.downloadBadge.visibility = View.GONE
                }

                if (activeCount > 0) {
                    val totalSpeed = activeDownloads.sumOf { it.speed }
                    binding.speedMeterContainer.visibility = View.VISIBLE
                    binding.speedText.text = formatSpeed(totalSpeed)
                } else {
                    binding.speedMeterContainer.visibility = View.GONE
                }
            }
        }
    }

    private fun formatSpeed(bytesPerSecond: Long): String {
        return when {
            bytesPerSecond < 1024 -> "$bytesPerSecond B/s"
            bytesPerSecond < 1024 * 1024 -> String.format(
                Locale.getDefault(),
                "%.1f KB/s",
                bytesPerSecond / 1024.0
            )
            else -> String.format(
                Locale.getDefault(),
                "%.1f MB/s",
                bytesPerSecond / (1024.0 * 1024.0)
            )
        }
    }

    private fun openDownloadsScreen() {
        val fragment = DownloadsFragment()
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .addToBackStack(null)
            .commit()
    }

    private fun setDrawerCheckedItem(itemId: Int) {
        binding.navView.setCheckedItem(itemId)
    }

    private fun navigateTo(menuId: Int) {
        val fragment: Fragment = when (menuId) {
            R.id.nav_home -> HomeFragment()
            R.id.nav_status -> {
                return
            }
            R.id.nav_files -> MyFilesFragment()
            R.id.nav_settings -> SettingsFragment()
            else -> HomeFragment()
        }

        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }

    override fun onResume() {
        super.onResume()
        ThemeManager.applyTheme(this)
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        if (binding.drawerLayout.isDrawerOpen(GravityCompat.START)) {
            binding.drawerLayout.closeDrawer(GravityCompat.START)
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }
}