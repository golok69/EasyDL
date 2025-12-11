package com.golok.easydownload.ui.dialogs

import android.content.Context
import android.os.Environment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.golok.easydownload.R
import java.io.File

/**
 * Visual file browser for selecting download path
 * Provides an intuitive folder navigation experience
 */
class FileBrowserDialog(
    private val context: Context,
    initialPath: String? = null,
    private val onPathSelected: (String) -> Unit
) {

    private var currentPath: File = initialPath?.let {
        val file = File(it)
        if (file.exists() && file.isDirectory) file
        else Environment.getExternalStorageDirectory()
    } ?: Environment.getExternalStorageDirectory()

    private lateinit var dialog: AlertDialog
    private lateinit var recyclerView: RecyclerView
    private lateinit var currentPathText: TextView
    private lateinit var parentButton: View
    private lateinit var newFolderButton: View

    fun show() {
        showBrowserDialog()
    }

    private fun showBrowserDialog() {
        val view = LayoutInflater.from(context).inflate(R.layout.dialog_file_browser, null)

        recyclerView = view.findViewById(R.id.foldersRecyclerView)
        currentPathText = view.findViewById(R.id.currentPathText)
        val selectButton = view.findViewById<View>(R.id.selectCurrentButton)
        val cancelButton = view.findViewById<View>(R.id.cancelButton)
        parentButton = view.findViewById(R.id.goUpButton)
        newFolderButton = view.findViewById(R.id.newFolderButton)

        currentPathText.text = currentPath.absolutePath

        dialog = AlertDialog.Builder(context)
            .setTitle("Select Download Folder")
            .setView(view)
            .create()

        // Setup RecyclerView
        recyclerView.layoutManager = LinearLayoutManager(context)
        updateFolderList()

        // Go up button
        parentButton.setOnClickListener {
            currentPath.parent?.let { parentPath ->
                currentPath = File(parentPath)
                currentPathText.text = currentPath.absolutePath
                updateFolderList()
            }
        }

        // Select current folder
        selectButton.setOnClickListener {
            if (isValidDownloadPath(currentPath)) {
                onPathSelected(currentPath.absolutePath)
                dialog.dismiss()
            } else {
                Toast.makeText(
                    context,
                    "Cannot select this folder. Please choose a folder in storage.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        // Cancel button
        cancelButton.setOnClickListener {
            dialog.dismiss()
        }

        // New folder button
        newFolderButton.setOnClickListener {
            showNewFolderDialog()
        }

        dialog.show()
    }

    private fun updateFolderList() {
        val folders = getFoldersInPath(currentPath)

        recyclerView.adapter = FolderAdapter(folders) { selectedFolder ->
            currentPath = selectedFolder
            currentPathText.text = currentPath.absolutePath
            updateFolderList()
        }

        // Enable/disable parent button
        val canGoUp = currentPath.parent != null && currentPath.absolutePath != "/"
        parentButton.isEnabled = canGoUp
        parentButton.alpha = if (canGoUp) 1f else 0.5f

        // Enable/disable new folder button based on write permissions
        newFolderButton.isEnabled = currentPath.canWrite()
        newFolderButton.alpha = if (currentPath.canWrite()) 1f else 0.5f
    }

    private fun getFoldersInPath(path: File): List<File> {
        return try {
            val folders = path.listFiles { file ->
                file.isDirectory && !file.name.startsWith(".") && file.canRead()
            }?.sortedBy { it.name.lowercase() } ?: emptyList()

            folders
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun isValidDownloadPath(path: File): Boolean {
        return try {
            val absolutePath = path.absolutePath
            // Must be in storage and writable
            absolutePath.startsWith("/storage/") &&
                    !absolutePath.contains("..") &&
                    (path.canWrite() || path.mkdirs())
        } catch (e: Exception) {
            false
        }
    }

    private fun showNewFolderDialog() {
        val input = android.widget.EditText(context)
        input.hint = "Folder name"

        val container = android.widget.FrameLayout(context)
        val params = android.widget.FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        params.leftMargin = 48
        params.rightMargin = 48
        input.layoutParams = params
        container.addView(input)

        AlertDialog.Builder(context)
            .setTitle("Create New Folder")
            .setView(container)
            .setPositiveButton("Create") { _, _ ->
                val folderName = input.text.toString().trim()
                if (folderName.isNotEmpty() && isValidFolderName(folderName)) {
                    val newFolder = File(currentPath, folderName)
                    if (newFolder.mkdir()) {
                        Toast.makeText(context, "Folder created", Toast.LENGTH_SHORT).show()
                        updateFolderList()
                    } else {
                        Toast.makeText(context, "Failed to create folder", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(context, "Invalid folder name", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun isValidFolderName(name: String): Boolean {
        // Check for invalid characters
        val invalidChars = charArrayOf('/', '\\', ':', '*', '?', '"', '<', '>', '|')
        return name.isNotEmpty() &&
                !name.any { it in invalidChars } &&
                name != "." &&
                name != ".."
    }

    private inner class FolderAdapter(
        private val folders: List<File>,
        private val onFolderClick: (File) -> Unit
    ) : RecyclerView.Adapter<FolderAdapter.FolderViewHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FolderViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_folder, parent, false)
            return FolderViewHolder(view)
        }

        override fun onBindViewHolder(holder: FolderViewHolder, position: Int) {
            holder.bind(folders[position])
        }

        override fun getItemCount() = folders.size

        inner class FolderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val folderName: TextView = itemView.findViewById(R.id.folderName)
            private val folderIcon: View = itemView.findViewById(R.id.folderIcon)

            fun bind(folder: File) {
                folderName.text = folder.name

                // Visual feedback for writable folders
                folderIcon.alpha = if (folder.canWrite()) 1f else 0.5f

                itemView.setOnClickListener {
                    if (folder.canRead()) {
                        onFolderClick(folder)
                    } else {
                        Toast.makeText(
                            itemView.context,
                            "Cannot access this folder",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }
}