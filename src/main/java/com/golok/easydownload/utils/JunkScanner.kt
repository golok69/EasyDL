package com.golok.easydownload.utils

import android.content.Context
import android.os.Environment
import com.golok.easydownload.R
import com.golok.easydownload.models.JunkCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class JunkScanner(private val context: Context) {

    companion object {
        private const val MIN_FILE_SIZE = 1024L // 1 KB minimum
    }

    suspend fun scanAppCache(): JunkCategory = withContext(Dispatchers.IO) {
        val files = mutableListOf<File>()
        var totalSize = 0L

        try {
            // Scan app's internal cache
            context.cacheDir?.let { cacheDir ->
                if (cacheDir.exists()) {
                    cacheDir.listFiles()?.forEach { file ->
                        if (file.isFile && file.length() > MIN_FILE_SIZE) {
                            files.add(file)
                            totalSize += file.length()
                        } else if (file.isDirectory) {
                            val dirFiles = scanDirectory(file)
                            files.addAll(dirFiles)
                            totalSize += dirFiles.sumOf { it.length() }
                        }
                    }
                }
            }

            // Scan external cache
            context.externalCacheDir?.let { externalCache ->
                if (externalCache.exists()) {
                    externalCache.listFiles()?.forEach { file ->
                        if (file.isFile && file.length() > MIN_FILE_SIZE) {
                            files.add(file)
                            totalSize += file.length()
                        } else if (file.isDirectory) {
                            val dirFiles = scanDirectory(file)
                            files.addAll(dirFiles)
                            totalSize += dirFiles.sumOf { it.length() }
                        }
                    }
                }
            }

        } catch (e: Exception) {
            e.printStackTrace()
        }

        JunkCategory(
            name = context.getString(R.string.app_cache),
            description = context.getString(R.string.cache_files_count, files.size),
            icon = R.drawable.ic_folder,
            totalSize = totalSize,
            files = files,
            isSelected = true
        )
    }

    suspend fun scanTempFiles(): JunkCategory = withContext(Dispatchers.IO) {
        val files = mutableListOf<File>()
        var totalSize = 0L

        try {
            val tempDirs = listOf(
                File(Environment.getExternalStorageDirectory(), "temp"),
                File(Environment.getExternalStorageDirectory(), "tmp"),
                File(Environment.getExternalStorageDirectory(), ".temp"),
                File(Environment.getExternalStorageDirectory(), "Android/data/.tmp")
            )

            for (tempDir in tempDirs) {
                if (tempDir.exists() && tempDir.isDirectory) {
                    val tempFiles = scanDirectory(tempDir)
                    files.addAll(tempFiles)
                    totalSize += tempFiles.sumOf { it.length() }
                }
            }

            // Scan for .tmp and .temp files in Downloads
            val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (downloads.exists()) {
                downloads.listFiles()?.forEach { file ->
                    if (file.isFile && (file.name.endsWith(".tmp") || file.name.endsWith(".temp"))) {
                        files.add(file)
                        totalSize += file.length()
                    }
                }
            }

        } catch (e: Exception) {
            e.printStackTrace()
        }

        JunkCategory(
            name = context.getString(R.string.temp_files),
            description = context.getString(R.string.temp_files_count, files.size),
            icon = R.drawable.ic_folder,
            totalSize = totalSize,
            files = files,
            isSelected = true
        )
    }

    suspend fun scanApkFiles(): JunkCategory = withContext(Dispatchers.IO) {
        val files = mutableListOf<File>()
        var totalSize = 0L

        try {
            val searchDirs = listOf(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                Environment.getExternalStorageDirectory()
            )

            for (dir in searchDirs) {
                if (dir.exists()) {
                    val apkFiles = findApkFiles(dir)
                    files.addAll(apkFiles)
                    totalSize += apkFiles.sumOf { it.length() }
                }
            }

        } catch (e: Exception) {
            e.printStackTrace()
        }

        JunkCategory(
            name = context.getString(R.string.apk_files),
            description = context.getString(R.string.apk_files_count, files.size),
            icon = R.drawable.ic_folder,
            totalSize = totalSize,
            files = files,
            isSelected = true
        )
    }

    suspend fun scanEmptyFolders(): JunkCategory = withContext(Dispatchers.IO) {
        val folders = mutableListOf<File>()
        var totalSize = 0L

        try {
            val root = Environment.getExternalStorageDirectory()
            if (root.exists()) {
                val emptyFolders = findEmptyFolders(root)
                folders.addAll(emptyFolders)
            }

        } catch (e: Exception) {
            e.printStackTrace()
        }

        JunkCategory(
            name = context.getString(R.string.empty_folders),
            description = context.getString(R.string.empty_folders_count, folders.size),
            icon = R.drawable.ic_folder,
            totalSize = totalSize,
            files = folders,
            isSelected = true
        )
    }

    suspend fun scanThumbnails(): JunkCategory = withContext(Dispatchers.IO) {
        val files = mutableListOf<File>()
        var totalSize = 0L

        try {
            val thumbnailDirs = listOf(
                File(Environment.getExternalStorageDirectory(), "DCIM/.thumbnails"),
                File(Environment.getExternalStorageDirectory(), ".thumbnails"),
                File(Environment.getExternalStorageDirectory(), "Android/data/.thumbnails")
            )

            for (thumbDir in thumbnailDirs) {
                if (thumbDir.exists() && thumbDir.isDirectory) {
                    val thumbFiles = scanDirectory(thumbDir)
                    files.addAll(thumbFiles)
                    totalSize += thumbFiles.sumOf { it.length() }
                }
            }

        } catch (e: Exception) {
            e.printStackTrace()
        }

        JunkCategory(
            name = context.getString(R.string.image_thumbnails),
            description = context.getString(R.string.thumbnail_files_count, files.size),
            icon = R.drawable.ic_photo,
            totalSize = totalSize,
            files = files,
            isSelected = true
        )
    }

    private fun scanDirectory(dir: File): List<File> {
        val files = mutableListOf<File>()
        try {
            dir.listFiles()?.forEach { file ->
                if (file.isFile && file.length() > MIN_FILE_SIZE) {
                    files.add(file)
                } else if (file.isDirectory) {
                    files.addAll(scanDirectory(file))
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return files
    }

    private fun findApkFiles(dir: File, depth: Int = 0): List<File> {
        if (depth > 3) return emptyList() // Limit recursion depth

        val apkFiles = mutableListOf<File>()
        try {
            dir.listFiles()?.forEach { file ->
                when {
                    file.isFile && file.name.endsWith(".apk", ignoreCase = true) -> {
                        apkFiles.add(file)
                    }
                    file.isDirectory && !file.name.startsWith(".") -> {
                        apkFiles.addAll(findApkFiles(file, depth + 1))
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return apkFiles
    }

    private fun findEmptyFolders(dir: File, depth: Int = 0): List<File> {
        if (depth > 4) return emptyList() // Limit recursion depth

        val emptyFolders = mutableListOf<File>()
        try {
            dir.listFiles()?.forEach { file ->
                if (file.isDirectory && !file.name.startsWith(".")) {
                    val contents = file.listFiles()
                    if (contents.isNullOrEmpty()) {
                        emptyFolders.add(file)
                    } else {
                        emptyFolders.addAll(findEmptyFolders(file, depth + 1))
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return emptyFolders
    }
}