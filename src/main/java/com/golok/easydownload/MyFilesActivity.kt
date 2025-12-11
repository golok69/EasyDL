package com.golok.easydownload

import android.content.Intent
import android.os.Bundle
import android.os.Environment
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.golok.easydownload.adapters.FileAdapter
import com.golok.easydownload.databinding.ActivityMyFilesBinding
import com.golok.easydownload.models.DownloadedFile
import java.io.File

class MyFilesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMyFilesBinding
    private lateinit var adapter: FileAdapter

    companion object {
        // Only auto-refresh once after app process starts
        private var hasAutoRefreshed = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMyFilesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerView()

        if (!hasAutoRefreshed) {
            loadFiles()
            hasAutoRefreshed = true
        }
    }

    private fun setupRecyclerView() {
        adapter = FileAdapter(
            onItemClick = { file ->
                // Handle file click - open the file
                openFile(file)
            },
            onItemLongClick = { file ->
                // Handle long click - show options or select
                showFileOptions(file)
            }
        )
        binding.filesRecyclerView.layoutManager = LinearLayoutManager(this)
        binding.filesRecyclerView.adapter = adapter
    }

    private fun openFile(file: DownloadedFile) {
        val fileExtension = file.name.substringAfterLast('.', "").lowercase()

        when (fileExtension) {
            "mp4", "mkv", "avi", "mov", "webm", "3gp" -> {
                // Open video player
                val intent = Intent(this, VideoPlayerActivity::class.java).apply {
                    putExtra(VideoPlayerActivity.EXTRA_VIDEO_PATH, file.path)
                    putExtra(VideoPlayerActivity.EXTRA_VIDEO_TITLE, file.name)
                }
                startActivity(intent)
            }
            "mp3", "m4a", "wav", "flac", "aac" -> {
                Toast.makeText(this, "Audio player coming soon!", Toast.LENGTH_SHORT).show()
            }
            "jpg", "jpeg", "png", "gif", "webp" -> {
                // Open image with system viewer
                try {
                    val intent = Intent(Intent.ACTION_VIEW)
                    val uri = FileProvider.getUriForFile(
                        this,
                        "${packageName}.provider",
                        File(file.path)
                    )
                    intent.setDataAndType(uri, "image/*")
                    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    startActivity(intent)
                } catch (e: Exception) {
                    Toast.makeText(this, "Cannot open image", Toast.LENGTH_SHORT).show()
                }
            }
            else -> {
                Toast.makeText(this, "Cannot open this file type", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showFileOptions(file: DownloadedFile) {
        // TODO: Show bottom sheet or dialog with file options
        // For now, just show a toast
        Toast.makeText(this, "Options for: ${file.name}", Toast.LENGTH_SHORT).show()
    }

    // Call this manually via refresh action
    fun loadFiles() {
        val downloadDir =
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)

        val files = downloadDir?.listFiles()
            ?.filter { it.extension.lowercase() in listOf("mp4", "mp3", "jpg", "jpeg", "png", "mkv", "avi", "mov", "webm") }
            ?.map {
                DownloadedFile(
                    name = it.name,
                    path = it.absolutePath,
                    size = it.length(),
                    timestamp = it.lastModified()
                )
            } ?: emptyList()

        adapter.submitList(files.sortedByDescending { it.timestamp })
    }

    override fun onResume() {
        super.onResume()
        // Refresh files when activity resumes
        loadFiles()
    }
}