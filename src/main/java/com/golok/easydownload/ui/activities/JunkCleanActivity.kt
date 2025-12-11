package com.golok.easydownload.ui.activities

import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.golok.easydownload.R
import com.golok.easydownload.adapters.JunkItemAdapter
import com.golok.easydownload.databinding.ActivityJunkCleanBinding
import com.golok.easydownload.models.JunkCategory
import com.golok.easydownload.utils.JunkScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class JunkCleanActivity : AppCompatActivity() {

    private lateinit var binding: ActivityJunkCleanBinding
    private lateinit var junkAdapter: JunkItemAdapter
    private val junkCategories = mutableListOf<JunkCategory>()
    private var isScanning = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityJunkCleanBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupRecyclerView()
        setupClickListeners()
        updateStorageInfo()
        startScan()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
            title = getString(R.string.junk_clean_title)
        }
        binding.toolbar.setNavigationOnClickListener { onBackPressed() }
    }

    private fun setupRecyclerView() {
        junkAdapter = JunkItemAdapter(junkCategories) { category ->
            // Toggle selection
            category.isSelected = !category.isSelected
            junkAdapter.notifyDataSetChanged()
            updateCleanButton()
        }

        binding.junkRecyclerView.apply {
            layoutManager = LinearLayoutManager(this@JunkCleanActivity)
            adapter = junkAdapter
        }
    }

    private fun setupClickListeners() {
        binding.scanAgainButton.setOnClickListener {
            if (!isScanning) {
                startScan()
            }
        }

        binding.cleanButton.setOnClickListener {
            showCleanConfirmDialog()
        }
    }

    private fun startScan() {
        if (isScanning) return

        isScanning = true
        junkCategories.clear()
        junkAdapter.notifyDataSetChanged()

        // Show scanning UI
        binding.scanningLayout.visibility = View.VISIBLE
        binding.resultLayout.visibility = View.GONE
        binding.emptyLayout.visibility = View.GONE
        binding.scanAgainButton.isEnabled = false

        lifecycleScope.launch {
            try {
                // Scan for junk files
                val scanner = JunkScanner(this@JunkCleanActivity)

                // App Cache
                updateScanProgress(getString(R.string.scanning_app_cache))
                val appCache = scanner.scanAppCache()
                if (appCache.totalSize > 0) {
                    junkCategories.add(appCache)
                }

                // Temp Files
                updateScanProgress(getString(R.string.scanning_temp_files))
                val tempFiles = scanner.scanTempFiles()
                if (tempFiles.totalSize > 0) {
                    junkCategories.add(tempFiles)
                }

                // APK Files
                updateScanProgress(getString(R.string.scanning_apk_files))
                val apkFiles = scanner.scanApkFiles()
                if (apkFiles.totalSize > 0) {
                    junkCategories.add(apkFiles)
                }

                // Empty Folders
                updateScanProgress(getString(R.string.scanning_empty_folders))
                val emptyFolders = scanner.scanEmptyFolders()
                if (emptyFolders.totalSize > 0) {
                    junkCategories.add(emptyFolders)
                }

                // Thumbnails
                updateScanProgress(getString(R.string.scanning_thumbnails))
                val thumbnails = scanner.scanThumbnails()
                if (thumbnails.totalSize > 0) {
                    junkCategories.add(thumbnails)
                }

                updateScanProgress(getString(R.string.calculating_total))

                withContext(Dispatchers.Main) {
                    showResults()
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@JunkCleanActivity,
                        getString(R.string.scan_failed, e.message),
                        Toast.LENGTH_LONG
                    ).show()
                    showResults()
                }
            } finally {
                isScanning = false
                binding.scanAgainButton.isEnabled = true
            }
        }
    }

    private fun updateScanProgress(message: String) {
        lifecycleScope.launch(Dispatchers.Main) {
            binding.scanningText.text = message
        }
    }

    private fun showResults() {
        binding.scanningLayout.visibility = View.GONE

        if (junkCategories.isEmpty()) {
            // No junk found
            binding.emptyLayout.visibility = View.VISIBLE
            binding.resultLayout.visibility = View.GONE
        } else {
            // Show results
            binding.emptyLayout.visibility = View.GONE
            binding.resultLayout.visibility = View.VISIBLE

            val totalSize = junkCategories.sumOf { it.totalSize }
            binding.totalJunkSize.text = formatSize(totalSize)

            junkAdapter.notifyDataSetChanged()
            updateCleanButton()
        }
    }

    private fun updateCleanButton() {
        val selectedCategories = junkCategories.filter { it.isSelected }
        val selectedSize = selectedCategories.sumOf { it.totalSize }

        binding.cleanButton.isEnabled = selectedCategories.isNotEmpty()
        binding.cleanButton.text = if (selectedCategories.isEmpty()) {
            getString(R.string.clean_junk)
        } else {
            "Clean ${formatSize(selectedSize)}"
        }
    }

    private fun showCleanConfirmDialog() {
        val selectedCategories = junkCategories.filter { it.isSelected }
        if (selectedCategories.isEmpty()) return

        val totalSize = selectedCategories.sumOf { it.totalSize }

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.clean_confirm_title))
            .setMessage(getString(R.string.clean_confirm_message, formatSize(totalSize)))
            .setPositiveButton(getString(R.string.clean_junk)) { _, _ ->
                cleanJunk(selectedCategories)
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }

    private fun cleanJunk(categories: List<JunkCategory>) {
        binding.cleanButton.isEnabled = false
        binding.cleanButton.text = getString(R.string.cleaning)

        lifecycleScope.launch {
            try {
                var totalDeleted = 0L
                var totalFiles = 0

                for (category in categories) {
                    val (deleted, count) = withContext(Dispatchers.IO) {
                        deleteJunkFiles(category)
                    }
                    totalDeleted += deleted
                    totalFiles += count
                }

                withContext(Dispatchers.Main) {
                    showCleanCompleteDialog(totalDeleted, totalFiles)
                    updateStorageInfo()
                    startScan() // Rescan after cleaning
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@JunkCleanActivity,
                        getString(R.string.clean_failed, e.message),
                        Toast.LENGTH_LONG
                    ).show()
                    binding.cleanButton.isEnabled = true
                    binding.cleanButton.text = getString(R.string.clean_junk)
                }
            }
        }
    }

    private fun deleteJunkFiles(category: JunkCategory): Pair<Long, Int> {
        var deletedSize = 0L
        var deletedCount = 0

        for (file in category.files) {
            try {
                if (file.exists()) {
                    val size = file.length()
                    if (file.isDirectory) {
                        if (file.deleteRecursively()) {
                            deletedSize += size
                            deletedCount++
                        }
                    } else {
                        if (file.delete()) {
                            deletedSize += size
                            deletedCount++
                        }
                    }
                }
            } catch (e: Exception) {
                // Skip files that can't be deleted
            }
        }

        return Pair(deletedSize, deletedCount)
    }

    private fun showCleanCompleteDialog(totalSize: Long, totalFiles: Int) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.clean_complete_title))
            .setMessage(getString(R.string.clean_complete_message, formatSize(totalSize), totalFiles))
            .setPositiveButton(getString(R.string.ok)) { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun updateStorageInfo() {
        try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val totalBytes = stat.blockCountLong * stat.blockSizeLong
            val availableBytes = stat.availableBlocksLong * stat.blockSizeLong
            val usedBytes = totalBytes - availableBytes

            binding.storageUsedText.text = formatSize(usedBytes)
            binding.storageTotalText.text = getString(R.string.storage_of, formatSize(totalBytes))

            val usedPercent = (usedBytes.toFloat() / totalBytes.toFloat() * 100).toInt()
            binding.storageProgressBar.progress = usedPercent

        } catch (e: Exception) {
            // Handle error silently
        }
    }

    private fun formatSize(bytes: Long): String {
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> String.format(Locale.getDefault(), "%.1f KB", bytes / 1024.0)
            bytes < 1024 * 1024 * 1024 -> String.format(
                Locale.getDefault(),
                "%.1f MB",
                bytes / (1024.0 * 1024.0)
            )
            else -> String.format(
                Locale.getDefault(),
                "%.2f GB",
                bytes / (1024.0 * 1024.0 * 1024.0)
            )
        }
    }
}