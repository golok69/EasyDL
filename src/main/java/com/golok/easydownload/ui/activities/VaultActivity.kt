package com.golok.easydownload.ui.activities

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import com.golok.easydownload.R
import com.golok.easydownload.adapters.VaultAdapter
import com.golok.easydownload.databinding.ActivityVaultBinding
import com.golok.easydownload.vault.VaultManager
import java.io.File

/**
 * Main Vault Activity - displays encrypted/protected files
 * This is the activity users see after successfully authenticating
 */
class VaultActivity : AppCompatActivity() {

    private lateinit var binding: ActivityVaultBinding
    private lateinit var vaultManager: VaultManager
    private var vaultAdapter: VaultAdapter? = null
    private var vaultFiles: List<File> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityVaultBinding.inflate(layoutInflater)
        setContentView(binding.root)

        vaultManager = VaultManager.getInstance(this)

        setupToolbar()
        setupRecyclerView()
        loadVaultFiles()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            title = "Vault"
        }
    }

    private fun setupRecyclerView() {
        binding.recyclerView.apply {
            layoutManager = GridLayoutManager(this@VaultActivity, 2)
        }
    }

    private fun loadVaultFiles() {
        // Get vault directory
        val vaultDir = File(filesDir, "vault")

        if (!vaultDir.exists()) {
            vaultDir.mkdirs()
            showEmptyState(true)
            return
        }

        // Get all files in vault
        vaultFiles = vaultDir.listFiles()?.toList() ?: emptyList()

        if (vaultFiles.isEmpty()) {
            showEmptyState(true)
        } else {
            showEmptyState(false)
            setupAdapter()
        }
    }

    private fun setupAdapter() {
        vaultAdapter = VaultAdapter(
            files = vaultFiles,
            onItemClick = { file ->
                playVideo(file)
            },
            onDeleteClick = { file ->
                confirmDeleteFile(file)
            },
            onUnlockClick = { file ->
                confirmUnlockFile(file)
            }
        )
        binding.recyclerView.adapter = vaultAdapter
    }

    private fun showEmptyState(show: Boolean) {
        if (show) {
            binding.emptyView.visibility = View.VISIBLE
            binding.recyclerView.visibility = View.GONE
        } else {
            binding.emptyView.visibility = View.GONE
            binding.recyclerView.visibility = View.VISIBLE
        }
    }

    private fun playVideo(file: File) {
        // TODO: Implement video player
        Toast.makeText(this, "Playing: ${file.name}", Toast.LENGTH_SHORT).show()
    }

    private fun confirmDeleteFile(file: File) {
        AlertDialog.Builder(this)
            .setTitle("Delete File")
            .setMessage("Are you sure you want to permanently delete '${file.name}'?")
            .setPositiveButton("Delete") { _, _ ->
                deleteFile(file)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun deleteFile(file: File) {
        try {
            if (file.delete()) {
                Toast.makeText(this, "File deleted", Toast.LENGTH_SHORT).show()
                loadVaultFiles() // Refresh list
            } else {
                Toast.makeText(this, "Failed to delete file", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun confirmUnlockFile(file: File) {
        AlertDialog.Builder(this)
            .setTitle("Unlock File")
            .setMessage("Move '${file.name}' back to Downloads folder?")
            .setPositiveButton("Unlock") { _, _ ->
                unlockFile(file)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun unlockFile(file: File) {
        try {
            // Move file back to Downloads directory
            val downloadsDir = File(getExternalFilesDir(null), "Downloads")
            if (!downloadsDir.exists()) {
                downloadsDir.mkdirs()
            }

            val destFile = File(downloadsDir, file.name)

            if (file.renameTo(destFile)) {
                Toast.makeText(this, "File unlocked and moved to Downloads", Toast.LENGTH_SHORT).show()
                loadVaultFiles() // Refresh list
            } else {
                // Try copying if rename fails
                file.copyTo(destFile, overwrite = true)
                file.delete()
                Toast.makeText(this, "File unlocked and moved to Downloads", Toast.LENGTH_SHORT).show()
                loadVaultFiles()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Error unlocking file: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.vault_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_change_password -> {
                // TODO: Create ChangeVaultPasswordActivity when ready
                Toast.makeText(this, "Change password feature coming soon", Toast.LENGTH_SHORT).show()
                true
            }
            R.id.action_lock_vault -> {
                lockVault()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun lockVault() {
        AlertDialog.Builder(this)
            .setTitle("Lock Vault")
            .setMessage("Are you sure you want to lock the vault?")
            .setPositiveButton("Lock") { _, _ ->
                finish()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    override fun onResume() {
        super.onResume()
        // Refresh files when returning to this activity
        loadVaultFiles()
    }
}