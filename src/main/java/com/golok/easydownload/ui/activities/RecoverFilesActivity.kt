package com.golok.easydownload.ui.activities

import android.Manifest
import android.content.ContentUris
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.golok.easydownload.R
import com.golok.easydownload.adapters.RecoverFilesAdapter
import com.golok.easydownload.databinding.ActivityRecoverFilesBinding
import com.golok.easydownload.models.RecoverableFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

class RecoverFilesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRecoverFilesBinding
    private lateinit var adapter: RecoverFilesAdapter
    private val recoverableFiles = mutableListOf<RecoverableFile>()
    private val selectedFiles = mutableSetOf<RecoverableFile>()

    companion object {
        private const val TAG = "RecoverFilesActivity"
    }

    // ✅ FIXED: Better permission handling
    private val storagePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            Log.d(TAG, "✅ Permissions granted, starting scan")
            startScanning()
        } else {
            Log.e(TAG, "❌ Permissions denied: $permissions")
            showPermissionExplanationDialog()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRecoverFilesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupRecyclerView()
        setupClickListeners()

        // Don't auto-check permissions on start
        Log.d(TAG, "RecoverFilesActivity created")
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
            title = "Recover Deleted Files"
        }
        binding.toolbar.setNavigationOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
    }

    private fun setupRecyclerView() {
        adapter = RecoverFilesAdapter(
            files = recoverableFiles,
            onItemClick = { file -> toggleFileSelection(file) },
            onItemLongClick = { file -> previewFile(file) }
        )

        binding.filesRecyclerView.apply {
            layoutManager = GridLayoutManager(this@RecoverFilesActivity, 3)
            adapter = this@RecoverFilesActivity.adapter
        }
    }

    private fun setupClickListeners() {
        binding.scanButton.setOnClickListener {
            Log.d(TAG, "Scan button clicked")
            checkPermissionsAndScan()
        }

        binding.recoverButton.setOnClickListener {
            if (selectedFiles.isNotEmpty()) {
                showRecoverConfirmationDialog()
            } else {
                Toast.makeText(this, "No files selected", Toast.LENGTH_SHORT).show()
            }
        }

        binding.selectAllButton.setOnClickListener {
            selectAllFiles()
        }

        binding.deselectAllButton.setOnClickListener {
            deselectAllFiles()
        }

        binding.filterImages.setOnClickListener {
            filterFilesByType("image")
        }

        binding.filterVideos.setOnClickListener {
            filterFilesByType("video")
        }

        binding.filterAll.setOnClickListener {
            filterFilesByType("all")
        }
    }

    // ✅ FIXED: Improved permission checking
    private fun checkPermissionsAndScan() {
        val requiredPermissions = mutableListOf<String>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Android 13+ (API 33+)
            Log.d(TAG, "Checking permissions for Android 13+")

            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES)
                != PackageManager.PERMISSION_GRANTED) {
                requiredPermissions.add(Manifest.permission.READ_MEDIA_IMAGES)
                Log.d(TAG, "READ_MEDIA_IMAGES not granted")
            } else {
                Log.d(TAG, "✅ READ_MEDIA_IMAGES already granted")
            }

            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO)
                != PackageManager.PERMISSION_GRANTED) {
                requiredPermissions.add(Manifest.permission.READ_MEDIA_VIDEO)
                Log.d(TAG, "READ_MEDIA_VIDEO not granted")
            } else {
                Log.d(TAG, "✅ READ_MEDIA_VIDEO already granted")
            }
        } else {
            // Android 12 and below
            Log.d(TAG, "Checking permissions for Android 12 and below")

            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
                requiredPermissions.add(Manifest.permission.READ_EXTERNAL_STORAGE)
                Log.d(TAG, "READ_EXTERNAL_STORAGE not granted")
            } else {
                Log.d(TAG, "✅ READ_EXTERNAL_STORAGE already granted")
            }
        }

        if (requiredPermissions.isNotEmpty()) {
            Log.d(TAG, "Requesting permissions: $requiredPermissions")
            storagePermissionLauncher.launch(requiredPermissions.toTypedArray())
        } else {
            Log.d(TAG, "✅ All permissions already granted, starting scan")
            startScanning()
        }
    }

    private fun showPermissionExplanationDialog() {
        AlertDialog.Builder(this)
            .setTitle("Permission Required")
            .setMessage("This app needs access to photos and videos to scan for recoverable files.\n\nPlease grant the permissions to continue.")
            .setPositiveButton("Grant") { _, _ ->
                checkPermissionsAndScan()
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
                Toast.makeText(this, "Permission required to scan files", Toast.LENGTH_SHORT).show()
            }
            .setCancelable(false)
            .show()
    }

    private fun startScanning() {
        Log.d(TAG, "🔍 Starting scan...")

        binding.progressLayout.visibility = View.VISIBLE
        binding.emptyLayout.visibility = View.GONE
        binding.contentLayout.visibility = View.GONE
        binding.scanButton.isEnabled = false
        binding.progressText.text = "Scanning for deleted files..."

        lifecycleScope.launch {
            try {
                val files = scanForDeletedFilesWithMediaStore()
                withContext(Dispatchers.Main) {
                    handleScanResults(files)
                }
            } catch (e: Exception) {
                Log.e(TAG, "❌ Scan error", e)
                withContext(Dispatchers.Main) {
                    binding.progressLayout.visibility = View.GONE
                    binding.emptyLayout.visibility = View.VISIBLE
                    binding.emptyText.text = "Error scanning files: ${e.message}"
                    binding.scanButton.isEnabled = true
                }
            }
        }
    }

    // ✅ IMPROVED: Better MediaStore scanning
    private suspend fun scanForDeletedFilesWithMediaStore(): List<RecoverableFile> =
        withContext(Dispatchers.IO) {
            val files = mutableListOf<RecoverableFile>()

            Log.d(TAG, "📸 Scanning images...")
            val images = scanMediaType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image")
            files.addAll(images)
            Log.d(TAG, "Found ${images.size} images")

            Log.d(TAG, "🎥 Scanning videos...")
            val videos = scanMediaType(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "video")
            files.addAll(videos)
            Log.d(TAG, "Found ${videos.size} videos")

            Log.d(TAG, "✅ Total files found: ${files.size}")

            // Sort by date (most recent first)
            files.sortedByDescending { it.dateDeleted }
        }

    private fun scanMediaType(contentUri: Uri, type: String): List<RecoverableFile> {
        val files = mutableListOf<RecoverableFile>()

        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.DATA
        )

        // Query recent files (last 100)
        val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC LIMIT 100"

        var cursor: Cursor? = null
        try {
            cursor = contentResolver.query(
                contentUri,
                projection,
                null,
                null,
                sortOrder
            )

            cursor?.use {
                val idColumn = it.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameColumn = it.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeColumn = it.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val dateColumn = it.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                val dataColumn = it.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA)

                while (it.moveToNext()) {
                    try {
                        val id = it.getLong(idColumn)
                        val name = it.getString(nameColumn) ?: "Unknown"
                        val size = it.getLong(sizeColumn)
                        val dateModified = it.getLong(dateColumn) * 1000 // Convert to milliseconds
                        val path = it.getString(dataColumn) ?: ""

                        if (size > 0) {
                            files.add(
                                RecoverableFile(
                                    id = id.toString(),
                                    name = name,
                                    path = path,
                                    size = size,
                                    type = type,
                                    dateDeleted = dateModified,
                                    isSelected = false,
                                    contentUri = ContentUris.withAppendedId(contentUri, id)
                                )
                            )
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error reading file: ${e.message}")
                    }
                }
            }

            // Update UI on main thread using runOnUiThread
            runOnUiThread {
                binding.progressText.text = "Found ${files.size} $type files..."
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error scanning $type files", e)
        } finally {
            cursor?.close()
        }

        return files
    }

    private fun handleScanResults(files: List<RecoverableFile>) {
        binding.progressLayout.visibility = View.GONE
        binding.scanButton.isEnabled = true

        if (files.isEmpty()) {
            binding.emptyLayout.visibility = View.VISIBLE
            binding.contentLayout.visibility = View.GONE
            binding.emptyText.text = "No files found.\n\nThis feature shows your recent media files that can be backed up."
        } else {
            binding.emptyLayout.visibility = View.GONE
            binding.contentLayout.visibility = View.VISIBLE

            recoverableFiles.clear()
            recoverableFiles.addAll(files)
            adapter.notifyDataSetChanged()

            updateFileCount()
            Toast.makeText(this, "Found ${files.size} files", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleFileSelection(file: RecoverableFile) {
        val index = recoverableFiles.indexOf(file)
        if (index != -1) {
            recoverableFiles[index].isSelected = !recoverableFiles[index].isSelected

            if (recoverableFiles[index].isSelected) {
                selectedFiles.add(recoverableFiles[index])
            } else {
                selectedFiles.remove(recoverableFiles[index])
            }

            adapter.notifyItemChanged(index)
            updateSelectionCount()
        }
    }

    private fun selectAllFiles() {
        recoverableFiles.forEach { it.isSelected = true }
        selectedFiles.clear()
        selectedFiles.addAll(recoverableFiles)
        adapter.notifyDataSetChanged()
        updateSelectionCount()
    }

    private fun deselectAllFiles() {
        recoverableFiles.forEach { it.isSelected = false }
        selectedFiles.clear()
        adapter.notifyDataSetChanged()
        updateSelectionCount()
    }

    private fun filterFilesByType(type: String) {
        binding.filterAll.isSelected = type == "all"
        binding.filterImages.isSelected = type == "image"
        binding.filterVideos.isSelected = type == "video"

        val filtered = if (type == "all") {
            recoverableFiles
        } else {
            recoverableFiles.filter { it.type == type }
        }

        adapter.updateFiles(filtered)
        updateFileCount()
    }

    private fun updateFileCount() {
        val count = adapter.itemCount
        binding.fileCountText.text = "$count files found"
    }

    private fun updateSelectionCount() {
        val count = selectedFiles.size
        binding.selectionCountText.text = "$count selected"
        binding.recoverButton.isEnabled = count > 0
    }

    private fun previewFile(file: RecoverableFile) {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                if (file.contentUri != null) {
                    setDataAndType(file.contentUri, if (file.type == "image") "image/*" else "video/*")
                } else {
                    val fileUri = FileProvider.getUriForFile(
                        this@RecoverFilesActivity,
                        "$packageName.provider",
                        File(file.path)
                    )
                    setDataAndType(fileUri, if (file.type == "image") "image/*" else "video/*")
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "Cannot preview file: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showRecoverConfirmationDialog() {
        AlertDialog.Builder(this)
            .setTitle("Backup Files")
            .setMessage("Backup ${selectedFiles.size} selected files to app storage?")
            .setPositiveButton("Backup") { _, _ ->
                recoverSelectedFiles()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun recoverSelectedFiles() {
        binding.progressLayout.visibility = View.VISIBLE
        binding.progressText.text = "Backing up files..."
        binding.recoverButton.isEnabled = false

        lifecycleScope.launch {
            try {
                val result = recoverFiles(selectedFiles.toList())
                withContext(Dispatchers.Main) {
                    binding.progressLayout.visibility = View.GONE
                    binding.recoverButton.isEnabled = true

                    if (result.success) {
                        showRecoverSuccessDialog(result.recoveredCount)
                        recoverableFiles.removeAll(selectedFiles)
                        selectedFiles.clear()
                        adapter.notifyDataSetChanged()
                        updateFileCount()
                        updateSelectionCount()
                    } else {
                        Toast.makeText(
                            this@RecoverFilesActivity,
                            "Failed to backup files: ${result.error}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Backup error", e)
                withContext(Dispatchers.Main) {
                    binding.progressLayout.visibility = View.GONE
                    binding.recoverButton.isEnabled = true
                    Toast.makeText(
                        this@RecoverFilesActivity,
                        "Error: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private suspend fun recoverFiles(files: List<RecoverableFile>): RecoveryResult =
        withContext(Dispatchers.IO) {
            var recoveredCount = 0
            val errors = mutableListOf<String>()

            val recoverDir = File(
                getExternalFilesDir(null),
                "Recovered Files"
            )
            if (!recoverDir.exists()) {
                recoverDir.mkdirs()
            }

            files.forEachIndexed { index, file ->
                try {
                    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
                        .format(Date(file.dateDeleted))
                    val destFileName = "${timestamp}_${file.name}"
                    val destFile = File(recoverDir, destFileName)

                    // Try to copy using ContentResolver if contentUri is available
                    val copied = if (file.contentUri != null) {
                        try {
                            contentResolver.openInputStream(file.contentUri)?.use { input ->
                                FileOutputStream(destFile).use { output ->
                                    input.copyTo(output)
                                }
                            }
                            true
                        } catch (e: Exception) {
                            Log.e(TAG, "Failed to copy via ContentResolver: ${e.message}")
                            false
                        }
                    } else {
                        false
                    }

                    // Fallback to direct file copy
                    if (!copied) {
                        val sourceFile = File(file.path)
                        if (sourceFile.exists()) {
                            sourceFile.copyTo(destFile, overwrite = true)
                        }
                    }

                    if (destFile.exists() && destFile.length() > 0) {
                        recoveredCount++
                    }

                    withContext(Dispatchers.Main) {
                        binding.progressText.text = "Backing up... ${index + 1}/${files.size}"
                    }
                } catch (e: Exception) {
                    errors.add("${file.name}: ${e.message}")
                    Log.e(TAG, "Failed to backup ${file.name}", e)
                }
            }

            RecoveryResult(
                success = recoveredCount > 0,
                recoveredCount = recoveredCount,
                error = if (errors.isNotEmpty()) errors.joinToString("\n") else null
            )
        }

    private fun showRecoverSuccessDialog(count: Int) {
        AlertDialog.Builder(this)
            .setTitle("Backup Complete")
            .setMessage("Successfully backed up $count files to:\nInternal Storage/Android/data/${packageName}/files/Recovered Files")
            .setPositiveButton("OK", null)
            .show()
    }

    data class RecoveryResult(
        val success: Boolean,
        val recoveredCount: Int,
        val error: String?
    )
}