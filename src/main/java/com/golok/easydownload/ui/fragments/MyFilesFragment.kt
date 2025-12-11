package com.golok.easydownload.ui.fragments

import android.Manifest
import android.content.ContentUris
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.golok.easydownload.VideoPlayerActivity
import com.golok.easydownload.adapters.FileAdapter
import com.golok.easydownload.databinding.FragmentMyFilesBinding
import com.golok.easydownload.models.DownloadedFile
import com.golok.easydownload.ui.activities.VaultSetupActivity
import com.golok.easydownload.vault.VaultManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MyFilesFragment : Fragment() {

    private var _binding: FragmentMyFilesBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: FileAdapter
    private lateinit var vaultManager: VaultManager
    private val selectedFiles = mutableSetOf<DownloadedFile>()
    private var isSelectionMode = false

    companion object {
        private const val TAG = "MyFilesFragment"
        private var hasAutoRefreshed = false
    }

    // Permission launcher for Android 11+
    private val manageStoragePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (Environment.isExternalStorageManager()) {
                Toast.makeText(requireContext(), "Storage permission granted", Toast.LENGTH_SHORT).show()
                loadFiles()
            } else {
                Toast.makeText(requireContext(), "Storage permission denied. Some features may not work.", Toast.LENGTH_LONG).show()
            }
        }
    }

    // Permission launcher for Android 6-10
    private val storagePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.entries.all { it.value }
        if (allGranted) {
            Toast.makeText(requireContext(), "Permissions granted", Toast.LENGTH_SHORT).show()
            loadFiles()
        } else {
            Toast.makeText(requireContext(), "Permissions denied. Some features may not work.", Toast.LENGTH_LONG).show()
            // Still load files - some operations might work
            loadFiles()
        }
    }

    // Permission launcher for Android 13+ (Media permissions)
    private val mediaPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.entries.all { it.value }
        if (allGranted) {
            loadFiles()
        } else {
            // Continue even if not all granted - load what we can
            loadFiles()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMyFilesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        vaultManager = VaultManager.getInstance(requireContext())

        setupRecyclerView()
        setupSwipeRefresh()
        setupSelectionControls()

        // Check and request permissions
        checkAndRequestPermissions()

        if (!hasAutoRefreshed) {
            loadFiles()
            hasAutoRefreshed = true
        }
    }

    private fun checkAndRequestPermissions() {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                // Android 13+ (API 33+)
                checkAndroid13Permissions()
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                // Android 11+ (API 30+)
                checkAndroid11Permissions()
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> {
                // Android 6-10 (API 23-29)
                checkLegacyPermissions()
            }
            else -> {
                // Android 5 and below - no runtime permissions needed
                loadFiles()
            }
        }
    }

    private fun checkAndroid13Permissions() {
        val permissionsToRequest = mutableListOf<String>()

        if (ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.READ_MEDIA_VIDEO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionsToRequest.add(Manifest.permission.READ_MEDIA_VIDEO)
        }

        if (ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.READ_MEDIA_IMAGES
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionsToRequest.add(Manifest.permission.READ_MEDIA_IMAGES)
        }

        if (ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.READ_MEDIA_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionsToRequest.add(Manifest.permission.READ_MEDIA_AUDIO)
        }

        if (permissionsToRequest.isNotEmpty()) {
            mediaPermissionLauncher.launch(permissionsToRequest.toTypedArray())
        } else {
            checkAndroid11Permissions()
        }
    }

    private fun checkAndroid11Permissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                showStoragePermissionDialog()
            } else {
                loadFiles()
            }
        } else {
            loadFiles()
        }
    }

    private fun checkLegacyPermissions() {
        val permissionsToRequest = mutableListOf<String>()

        if (ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionsToRequest.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }

        if (ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionsToRequest.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

        if (permissionsToRequest.isNotEmpty()) {
            storagePermissionLauncher.launch(permissionsToRequest.toTypedArray())
        } else {
            loadFiles()
        }
    }

    private fun showStoragePermissionDialog() {
        AlertDialog.Builder(requireContext())
            .setTitle("Storage Permission Required")
            .setMessage("This app needs storage access to manage your downloaded files. Please grant 'Allow management of all files' permission.")
            .setPositiveButton("Grant Permission") { _, _ ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    try {
                        val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                        intent.data = Uri.parse("package:${requireContext().packageName}")
                        manageStoragePermissionLauncher.launch(intent)
                    } catch (e: Exception) {
                        val intent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                        manageStoragePermissionLauncher.launch(intent)
                    }
                }
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
                Toast.makeText(requireContext(), "Limited features without storage permission", Toast.LENGTH_SHORT).show()
                // Still load files
                loadFiles()
            }
            .show()
    }

    private fun setupRecyclerView() {
        adapter = FileAdapter(
            onItemClick = { file -> handleFileClick(file) },
            onItemLongClick = { file -> handleFileLongClick(file) },
            onLockToVault = { file -> lockToVault(file) }
        )

        binding.filesRecyclerView.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@MyFilesFragment.adapter
            setHasFixedSize(true)
            setItemViewCacheSize(20)
        }
    }

    private fun setupSwipeRefresh() {
        binding.swipeRefresh.setOnRefreshListener {
            loadFiles()
        }
    }

    private fun setupSelectionControls() {
        binding.btnSelectAll.setOnClickListener {
            selectAllFiles()
        }

        binding.btnShareSelected.setOnClickListener {
            shareSelectedFiles()
        }

        binding.btnCancelSelection.setOnClickListener {
            exitSelectionMode()
        }
    }

    private fun handleFileClick(file: DownloadedFile) {
        if (isSelectionMode) {
            toggleFileSelection(file)
        } else {
            showFileOptionsDialog(file)
        }
    }

    private fun handleFileLongClick(file: DownloadedFile) {
        if (!isSelectionMode) {
            enterSelectionMode()
            toggleFileSelection(file)
        }
    }

    private fun showFileOptionsDialog(file: DownloadedFile) {
        val options = arrayOf(
            "Play",
            "Share",
            "Lock to Vault",
            "Delete"
        )

        AlertDialog.Builder(requireContext())
            .setTitle(file.name)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> openFile(file)
                    1 -> shareFile(file)
                    2 -> lockToVault(file)
                    3 -> confirmDeleteFile(file)
                }
            }
            .show()
    }

    private fun lockToVault(file: DownloadedFile) {
        if (!vaultManager.isVaultSetup()) {
            AlertDialog.Builder(requireContext())
                .setTitle("Setup Vault")
                .setMessage("You need to setup a vault password first. Do you want to set it up now?")
                .setPositiveButton("Setup") { _, _ ->
                    startActivity(Intent(requireContext(), VaultSetupActivity::class.java))
                }
                .setNegativeButton("Cancel", null)
                .show()
            return
        }

        AlertDialog.Builder(requireContext())
            .setTitle("Lock to Vault")
            .setMessage("Move '${file.name}' to vault?\n\nThe file will be hidden and password protected.")
            .setPositiveButton("Lock") { _, _ ->
                performLockToVault(file)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun performLockToVault(file: DownloadedFile) {
        lifecycleScope.launch {
            val sourceFile = File(file.path)

            if (!sourceFile.exists()) {
                Toast.makeText(requireContext(), "File not found", Toast.LENGTH_SHORT).show()
                return@launch
            }

            val movedFile = withContext(Dispatchers.IO) {
                vaultManager.moveToVault(sourceFile)
            }

            if (movedFile != null) {
                Toast.makeText(requireContext(), "File locked to vault successfully", Toast.LENGTH_SHORT).show()
                loadFiles()
            } else {
                Toast.makeText(requireContext(), "Failed to lock file to vault", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun shareFile(file: DownloadedFile) {
        try {
            val fileToShare = File(file.path)

            if (!fileToShare.exists()) {
                Toast.makeText(requireContext(), "File not found: ${file.name}", Toast.LENGTH_SHORT).show()
                Log.e(TAG, "File does not exist: ${file.path}")
                return
            }

            // Get file URI using FileProvider
            val uri = try {
                FileProvider.getUriForFile(
                    requireContext(),
                    "${requireContext().packageName}.provider",
                    fileToShare
                )
            } catch (e: Exception) {
                Log.e(TAG, "Error getting URI for file", e)
                Toast.makeText(requireContext(), "Error accessing file: ${e.message}", Toast.LENGTH_SHORT).show()
                return
            }

            // Determine MIME type
            val mimeType = getMimeType(file.name)

            Log.d(TAG, "Sharing file: ${file.name}")
            Log.d(TAG, "URI: $uri")
            Log.d(TAG, "MIME type: $mimeType")

            // Create share intent
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            // Verify that there are apps that can handle this intent
            val chooser = Intent.createChooser(shareIntent, "Share ${file.name}")

            if (shareIntent.resolveActivity(requireContext().packageManager) != null) {
                startActivity(chooser)
            } else {
                Toast.makeText(requireContext(), "No app available to share this file", Toast.LENGTH_SHORT).show()
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error sharing file", e)
            Toast.makeText(requireContext(), "Error sharing file: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun getMimeType(fileName: String): String {
        val extension = fileName.substringAfterLast('.', "").lowercase()
        return when (extension) {
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "avi" -> "video/x-msvideo"
            "mov" -> "video/quicktime"
            "webm" -> "video/webm"
            "3gp" -> "video/3gpp"
            "flv" -> "video/x-flv"
            "wmv" -> "video/x-ms-wmv"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "wav" -> "audio/wav"
            "flac" -> "audio/flac"
            "aac" -> "audio/aac"
            "ogg" -> "audio/ogg"
            "wma" -> "audio/x-ms-wma"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "bmp" -> "image/bmp"
            else -> "*/*"
        }
    }

    private fun confirmDeleteFile(file: DownloadedFile) {
        AlertDialog.Builder(requireContext())
            .setTitle("Delete File")
            .setMessage("Are you sure you want to delete '${file.name}'?")
            .setPositiveButton("Delete") { _, _ ->
                deleteFile(file)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun deleteFile(file: DownloadedFile) {
        lifecycleScope.launch {
            val success = withContext(Dispatchers.IO) {
                try {
                    val fileToDelete = File(file.path)

                    if (!fileToDelete.exists()) {
                        Log.e(TAG, "File doesn't exist: ${file.path}")
                        return@withContext false
                    }

                    // Try direct deletion first (works on most Android versions)
                    val deleted = fileToDelete.delete()

                    if (deleted) {
                        Log.d(TAG, "File deleted successfully: ${file.name}")
                        return@withContext true
                    }

                    // If direct deletion fails and we're on Android 10+, try MediaStore
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Log.d(TAG, "Direct deletion failed, trying MediaStore")
                        deleteFileUsingMediaStore(file)
                    } else {
                        Log.e(TAG, "Failed to delete file: ${file.name}")
                        false
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error deleting file: ${file.name}", e)
                    false
                }
            }

            if (success) {
                Toast.makeText(requireContext(), "File deleted successfully", Toast.LENGTH_SHORT).show()
                loadFiles()
            } else {
                Toast.makeText(requireContext(), "Failed to delete file. Check permissions.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun deleteFileUsingMediaStore(file: DownloadedFile): Boolean {
        return try {
            val resolver = requireContext().contentResolver

            // Try video collection
            var deleted = deleteFromCollection(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                file.name
            )

            // Try audio collection if not found
            if (!deleted) {
                deleted = deleteFromCollection(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    file.name
                )
            }

            // Try images collection if not found
            if (!deleted) {
                deleted = deleteFromCollection(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    file.name
                )
            }

            // Try Downloads collection for Android 10+
            if (!deleted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                deleted = deleteFromCollection(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    file.name
                )
            }

            deleted
        } catch (e: Exception) {
            Log.e(TAG, "MediaStore delete failed", e)
            false
        }
    }

    private fun deleteFromCollection(uri: Uri, fileName: String): Boolean {
        return try {
            val resolver = requireContext().contentResolver
            val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ?"
            val selectionArgs = arrayOf(fileName)

            val deletedRows = resolver.delete(uri, selection, selectionArgs)
            if (deletedRows > 0) {
                Log.d(TAG, "Deleted $deletedRows rows from MediaStore")
            }
            deletedRows > 0
        } catch (e: Exception) {
            Log.e(TAG, "Delete from collection failed: $uri", e)
            false
        }
    }

    private fun openFile(file: DownloadedFile) {
        val fileExtension = file.name.substringAfterLast('.', "").lowercase()

        when (fileExtension) {
            "mp4", "mkv", "avi", "mov", "webm", "3gp" -> {
                openVideoPlayer(file)
            }
            "mp3", "m4a", "wav", "flac", "aac" -> {
                openAudioPlayer(file)
            }
            "jpg", "jpeg", "png", "gif", "webp" -> {
                openImageViewer(file)
            }
            else -> {
                Toast.makeText(requireContext(), "Cannot open this file type", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun openVideoPlayer(file: DownloadedFile) {
        val intent = Intent(requireContext(), VideoPlayerActivity::class.java).apply {
            putExtra(VideoPlayerActivity.EXTRA_VIDEO_PATH, file.path)
            putExtra(VideoPlayerActivity.EXTRA_VIDEO_TITLE, file.name)
        }
        startActivity(intent)
    }

    private fun openAudioPlayer(file: DownloadedFile) {
        try {
            val intent = Intent(Intent.ACTION_VIEW)
            val uri = FileProvider.getUriForFile(
                requireContext(),
                "${requireContext().packageName}.provider",
                File(file.path)
            )
            intent.setDataAndType(uri, getMimeType(file.name))
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "No audio player found", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openImageViewer(file: DownloadedFile) {
        try {
            val intent = Intent(Intent.ACTION_VIEW)
            val uri = FileProvider.getUriForFile(
                requireContext(),
                "${requireContext().packageName}.provider",
                File(file.path)
            )
            intent.setDataAndType(uri, "image/*")
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Cannot open image: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun enterSelectionMode() {
        isSelectionMode = true
        binding.selectionBar.visibility = View.VISIBLE
        adapter.setSelectionMode(true)
        updateSelectionCount()
    }

    private fun exitSelectionMode() {
        isSelectionMode = false
        binding.selectionBar.visibility = View.GONE
        adapter.setSelectionMode(false)
        selectedFiles.clear()
        adapter.clearSelection()
    }

    private fun toggleFileSelection(file: DownloadedFile) {
        if (selectedFiles.contains(file)) {
            selectedFiles.remove(file)
            adapter.deselectFile(file)
        } else {
            selectedFiles.add(file)
            adapter.selectFile(file)
        }
        updateSelectionCount()

        if (selectedFiles.isEmpty()) {
            exitSelectionMode()
        }
    }

    private fun selectAllFiles() {
        adapter.getAllFiles().forEach { file ->
            selectedFiles.add(file)
            adapter.selectFile(file)
        }
        updateSelectionCount()
    }

    private fun updateSelectionCount() {
        binding.selectedCount.text = "${selectedFiles.size} selected"
    }

    private fun shareSelectedFiles() {
        if (selectedFiles.isEmpty()) {
            Toast.makeText(requireContext(), "No files selected", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val uris = ArrayList<Uri>()

            for (file in selectedFiles) {
                val fileToShare = File(file.path)
                if (fileToShare.exists()) {
                    try {
                        val uri = FileProvider.getUriForFile(
                            requireContext(),
                            "${requireContext().packageName}.provider",
                            fileToShare
                        )
                        uris.add(uri)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error getting URI for file: ${file.name}", e)
                    }
                }
            }

            if (uris.isEmpty()) {
                Toast.makeText(requireContext(), "No files available to share", Toast.LENGTH_SHORT).show()
                return
            }

            val shareIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(shareIntent, "Share ${uris.size} files")

            if (shareIntent.resolveActivity(requireContext().packageManager) != null) {
                startActivity(chooser)
            } else {
                Toast.makeText(requireContext(), "No app available to share files", Toast.LENGTH_SHORT).show()
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error sharing files", e)
            Toast.makeText(requireContext(), "Error sharing files: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun loadFiles() {
        lifecycleScope.launch {
            binding.progressBar.visibility = View.VISIBLE
            binding.emptyState.visibility = View.GONE

            val files = withContext(Dispatchers.IO) {
                val downloadDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "EasyDownload"
                )

                if (!downloadDir.exists()) {
                    Log.w(TAG, "Download directory doesn't exist: ${downloadDir.absolutePath}")
                    return@withContext emptyList<DownloadedFile>()
                }

                val fileList = downloadDir.listFiles()
                if (fileList == null) {
                    Log.w(TAG, "Cannot list files in directory (permission issue?)")
                    return@withContext emptyList<DownloadedFile>()
                }

                fileList
                    .filter { it.isFile && isMediaFile(it) }
                    .map {
                        DownloadedFile(
                            name = it.name,
                            path = it.absolutePath,
                            size = it.length(),
                            timestamp = it.lastModified()
                        )
                    }
                    .sortedByDescending { it.timestamp }
            }

            if (_binding != null) {
                adapter.submitList(files)
                binding.progressBar.visibility = View.GONE
                binding.swipeRefresh.isRefreshing = false

                if (files.isEmpty()) {
                    binding.emptyState.visibility = View.VISIBLE
                } else {
                    binding.emptyState.visibility = View.GONE
                }

                Log.d(TAG, "Loaded ${files.size} files")
            }
        }
    }

    private fun isMediaFile(file: File): Boolean {
        val extension = file.extension.lowercase()
        return extension in listOf(
            // Video
            "mp4", "mkv", "avi", "mov", "webm", "3gp", "flv", "wmv",
            // Audio
            "mp3", "m4a", "wav", "flac", "aac", "ogg", "wma",
            // Images
            "jpg", "jpeg", "png", "gif", "webp", "bmp"
        )
    }

    override fun onResume() {
        super.onResume()
        loadFiles()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}