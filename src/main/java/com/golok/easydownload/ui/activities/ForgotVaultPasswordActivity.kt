package com.golok.easydownload.ui.activities

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.golok.easydownload.R
import com.golok.easydownload.databinding.ActivityForgotVaultPasswordBinding
import com.golok.easydownload.vault.VaultManager

class ForgotVaultPasswordActivity : AppCompatActivity() {

    private lateinit var binding: ActivityForgotVaultPasswordBinding
    private lateinit var vaultManager: VaultManager

    private var isNewPasswordVisible = false
    private var isConfirmPasswordVisible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityForgotVaultPasswordBinding.inflate(layoutInflater)
        setContentView(binding.root)

        vaultManager = VaultManager.getInstance(this)

        setupToolbar()
        loadSecurityQuestion()
        setupClickListeners()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            title = "Reset Password"
        }
    }

    private fun loadSecurityQuestion() {
        val question = vaultManager.getSecurityQuestion()
        binding.securityQuestionText.text = question ?: "No security question set"
    }

    private fun setupClickListeners() {
        binding.toggleNewPasswordVisibility.setOnClickListener {
            isNewPasswordVisible = !isNewPasswordVisible
            togglePasswordVisibility(
                binding.newPasswordEditText,
                binding.toggleNewPasswordVisibility,
                isNewPasswordVisible
            )
        }

        binding.toggleConfirmPasswordVisibility.setOnClickListener {
            isConfirmPasswordVisible = !isConfirmPasswordVisible
            togglePasswordVisibility(
                binding.confirmPasswordEditText,
                binding.toggleConfirmPasswordVisibility,
                isConfirmPasswordVisible
            )
        }

        binding.resetPasswordButton.setOnClickListener {
            resetPassword()
        }
    }

    private fun togglePasswordVisibility(
        editText: android.widget.EditText,
        imageView: android.widget.ImageView,
        isVisible: Boolean
    ) {
        if (isVisible) {
            editText.inputType = InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            imageView.setImageResource(R.drawable.ic_visibility_off)
        } else {
            editText.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            imageView.setImageResource(R.drawable.ic_visibility)
        }
        editText.setSelection(editText.text?.length ?: 0)
    }

    private fun resetPassword() {
        val answer = binding.securityAnswerEditText.text.toString()
        val newPassword = binding.newPasswordEditText.text.toString()
        val confirmPassword = binding.confirmPasswordEditText.text.toString()

        // Validation
        if (answer.isEmpty()) {
            Toast.makeText(this, "Please answer the security question", Toast.LENGTH_SHORT).show()
            return
        }

        if (newPassword.isEmpty()) {
            Toast.makeText(this, "Please enter new password", Toast.LENGTH_SHORT).show()
            return
        }

        if (newPassword.length < 4) {
            Toast.makeText(this, "Password must be at least 4 characters", Toast.LENGTH_SHORT).show()
            return
        }

        if (newPassword != confirmPassword) {
            Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show()
            return
        }

        // Reset password
        val success = vaultManager.resetPassword(answer, newPassword)

        if (success) {
            Toast.makeText(this, "Password reset successfully", Toast.LENGTH_SHORT).show()

            // FIXED: Navigate to VaultAuthActivity instead of non-existent VaultActivity
            val intent = Intent(this, VaultAuthActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        } else {
            Toast.makeText(this, "Incorrect security answer", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}