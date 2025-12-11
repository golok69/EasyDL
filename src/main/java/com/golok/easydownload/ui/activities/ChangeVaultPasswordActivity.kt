package com.golok.easydownload.ui.activities

import android.os.Bundle
import android.text.InputType
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.golok.easydownload.R
import com.golok.easydownload.databinding.ActivityChangeVaultPasswordBinding
import com.golok.easydownload.vault.VaultManager

class ChangeVaultPasswordActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChangeVaultPasswordBinding
    private lateinit var vaultManager: VaultManager

    private var isOldPasswordVisible = false
    private var isNewPasswordVisible = false
    private var isConfirmPasswordVisible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChangeVaultPasswordBinding.inflate(layoutInflater)
        setContentView(binding.root)

        vaultManager = VaultManager.getInstance(this)

        setupToolbar()
        setupClickListeners()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            title = getString(R.string.change_password_title)
        }
    }

    private fun setupClickListeners() {
        binding.toggleOldPasswordVisibility.setOnClickListener {
            isOldPasswordVisible = !isOldPasswordVisible
            togglePasswordVisibility(
                binding.oldPasswordEditText,
                binding.toggleOldPasswordVisibility,
                isOldPasswordVisible
            )
        }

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

        binding.changePasswordButton.setOnClickListener {
            changePassword()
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

    private fun changePassword() {
        val oldPassword = binding.oldPasswordEditText.text.toString()
        val newPassword = binding.newPasswordEditText.text.toString()
        val confirmPassword = binding.confirmPasswordEditText.text.toString()

        // Validation
        if (oldPassword.isEmpty()) {
            Toast.makeText(this, R.string.error_enter_current_password, Toast.LENGTH_SHORT).show()
            return
        }

        if (newPassword.isEmpty()) {
            Toast.makeText(this, R.string.error_password_required, Toast.LENGTH_SHORT).show()
            return
        }

        if (newPassword.length < 4) {
            Toast.makeText(this, R.string.error_password_too_short, Toast.LENGTH_SHORT).show()
            return
        }

        if (newPassword != confirmPassword) {
            Toast.makeText(this, R.string.error_new_passwords_not_match, Toast.LENGTH_SHORT).show()
            return
        }

        if (oldPassword == newPassword) {
            Toast.makeText(this, R.string.error_new_password_must_differ, Toast.LENGTH_SHORT).show()
            return
        }

        // Change password
        val success = vaultManager.changePassword(oldPassword, newPassword)

        if (success) {
            Toast.makeText(this, R.string.password_change_success, Toast.LENGTH_SHORT).show()
            finish()
        } else {
            Toast.makeText(this, R.string.error_current_password_incorrect, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}