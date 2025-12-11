package com.golok.easydownload.ui.activities

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.golok.easydownload.R
import com.golok.easydownload.databinding.ActivityVaultAuthBinding
import com.golok.easydownload.vault.VaultManager

class VaultAuthActivity : AppCompatActivity() {

    private lateinit var binding: ActivityVaultAuthBinding
    private lateinit var vaultManager: VaultManager
    private var isPasswordVisible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityVaultAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)

        vaultManager = VaultManager.getInstance(this)

        // Check if vault is set up
        if (!vaultManager.isVaultSetup()) {
            startActivity(Intent(this, VaultSetupActivity::class.java))
            finish()
            return
        }

        setupToolbar()
        setupClickListeners()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            title = getString(R.string.enter_password_title)
        }
    }

    private fun setupClickListeners() {
        binding.togglePasswordVisibility.setOnClickListener {
            isPasswordVisible = !isPasswordVisible
            if (isPasswordVisible) {
                binding.passwordEditText.inputType = InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                binding.togglePasswordVisibility.setImageResource(R.drawable.ic_visibility_off)
            } else {
                binding.passwordEditText.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                binding.togglePasswordVisibility.setImageResource(R.drawable.ic_visibility)
            }
            binding.passwordEditText.setSelection(binding.passwordEditText.text?.length ?: 0)
        }

        binding.unlockButton.setOnClickListener {
            verifyPassword()
        }

        binding.forgotPasswordText.setOnClickListener {
            startActivity(Intent(this, ForgotVaultPasswordActivity::class.java))
        }
    }

    private fun verifyPassword() {
        val password = binding.passwordEditText.text.toString()

        if (password.isEmpty()) {
            Toast.makeText(this, R.string.error_enter_password, Toast.LENGTH_SHORT).show()
            return
        }

        if (vaultManager.verifyPassword(password)) {
            // Navigate to VaultActivity
            val intent = Intent(this, VaultActivity::class.java)
            startActivity(intent)
            finish()
        } else {
            Toast.makeText(this, R.string.error_incorrect_password, Toast.LENGTH_SHORT).show()
            binding.passwordEditText.text?.clear()
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}