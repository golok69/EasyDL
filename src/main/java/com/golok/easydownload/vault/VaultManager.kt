package com.golok.easydownload.vault

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.File
import java.security.MessageDigest

class VaultManager private constructor(private val context: Context) {

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val encryptedPrefs: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        "vault_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    companion object {
        @Volatile
        private var INSTANCE: VaultManager? = null

        fun getInstance(context: Context): VaultManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: VaultManager(context.applicationContext).also { INSTANCE = it }
            }
        }

        private const val KEY_PASSWORD_HASH = "password_hash"
        private const val KEY_SECURITY_QUESTION = "security_question"
        private const val KEY_SECURITY_ANSWER = "security_answer"
        private const val VAULT_DIR_NAME = "vault"
    }

    // Get vault directory
    fun getVaultDirectory(): File {
        val vaultDir = File(context.filesDir, VAULT_DIR_NAME)
        if (!vaultDir.exists()) {
            vaultDir.mkdirs()
            // ✅ Create .nomedia file to hide from gallery
            createNoMediaFile(vaultDir)
        }
        return vaultDir
    }

    // ✅ NEW: Create .nomedia file to prevent gallery scanning
    private fun createNoMediaFile(directory: File) {
        try {
            val noMediaFile = File(directory, ".nomedia")
            if (!noMediaFile.exists()) {
                noMediaFile.createNewFile()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // Check if vault is set up
    fun isVaultSetup(): Boolean {
        return encryptedPrefs.contains(KEY_PASSWORD_HASH)
    }

    // Setup vault with password
    fun setupVault(password: String, securityQuestion: String, securityAnswer: String): Boolean {
        return try {
            val passwordHash = hashPassword(password)
            val answerHash = hashPassword(securityAnswer.lowercase().trim())

            encryptedPrefs.edit().apply {
                putString(KEY_PASSWORD_HASH, passwordHash)
                putString(KEY_SECURITY_QUESTION, securityQuestion)
                putString(KEY_SECURITY_ANSWER, answerHash)
                apply()
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    // Verify password
    fun verifyPassword(password: String): Boolean {
        val storedHash = encryptedPrefs.getString(KEY_PASSWORD_HASH, null) ?: return false
        val inputHash = hashPassword(password)
        return storedHash == inputHash
    }

    // Get security question
    fun getSecurityQuestion(): String? {
        return encryptedPrefs.getString(KEY_SECURITY_QUESTION, null)
    }

    // Verify security answer
    fun verifySecurityAnswer(answer: String): Boolean {
        val storedHash = encryptedPrefs.getString(KEY_SECURITY_ANSWER, null) ?: return false
        val inputHash = hashPassword(answer.lowercase().trim())
        return storedHash == inputHash
    }

    // Change password
    fun changePassword(oldPassword: String, newPassword: String): Boolean {
        if (!verifyPassword(oldPassword)) return false

        return try {
            val newHash = hashPassword(newPassword)
            encryptedPrefs.edit().putString(KEY_PASSWORD_HASH, newHash).apply()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    // Reset password using security answer
    fun resetPassword(answer: String, newPassword: String): Boolean {
        if (!verifySecurityAnswer(answer)) return false

        return try {
            val newHash = hashPassword(newPassword)
            encryptedPrefs.edit().putString(KEY_PASSWORD_HASH, newHash).apply()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    // Move file to vault
    fun moveToVault(sourceFile: File): File? {
        return try {
            val vaultDir = getVaultDirectory()
            val destFile = File(vaultDir, sourceFile.name)

            // If file already exists in vault, generate unique name
            var finalDestFile = destFile
            var counter = 1
            while (finalDestFile.exists()) {
                val nameWithoutExt = sourceFile.nameWithoutExtension
                val extension = sourceFile.extension
                finalDestFile = File(vaultDir, "${nameWithoutExt}_$counter.$extension")
                counter++
            }

            sourceFile.copyTo(finalDestFile, overwrite = false)
            sourceFile.delete()
            finalDestFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // Move file from vault back to original location
    fun moveFromVault(vaultFile: File, destinationDir: File): File? {
        return try {
            if (!destinationDir.exists()) {
                destinationDir.mkdirs()
            }

            val destFile = File(destinationDir, vaultFile.name)

            // If file already exists, generate unique name
            var finalDestFile = destFile
            var counter = 1
            while (finalDestFile.exists()) {
                val nameWithoutExt = vaultFile.nameWithoutExtension
                val extension = vaultFile.extension
                finalDestFile = File(destinationDir, "${nameWithoutExt}_$counter.$extension")
                counter++
            }

            vaultFile.copyTo(finalDestFile, overwrite = false)
            vaultFile.delete()
            finalDestFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // Get all files in vault
    fun getVaultFiles(): List<File> {
        val vaultDir = getVaultDirectory()
        return vaultDir.listFiles()?.filter { it.name != ".nomedia" }?.toList() ?: emptyList()
    }

    // Delete file from vault
    fun deleteFromVault(file: File): Boolean {
        return try {
            file.delete()
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    // Hash password using SHA-256
    private fun hashPassword(password: String): String {
        val bytes = password.toByteArray()
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    // Clear vault data (for testing or reset)
    fun clearVault() {
        encryptedPrefs.edit().clear().apply()
        val vaultDir = getVaultDirectory()
        vaultDir.deleteRecursively()
    }
}