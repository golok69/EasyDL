package com.golok.easydownload.ui.activities

import android.os.Bundle
import android.text.InputType
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.golok.easydownload.R
import com.golok.easydownload.databinding.ActivityVaultSetupBinding
import com.golok.easydownload.vault.VaultManager

class VaultSetupActivity : AppCompatActivity() {

    private lateinit var binding: ActivityVaultSetupBinding
    private lateinit var vaultManager: VaultManager
    private var isPasswordVisible = false
    private var isConfirmPasswordVisible = false

    // Define questions in code
    private val securityQuestions by lazy {
        resources.getStringArray(R.array.security_questions).toList()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityVaultSetupBinding.inflate(layoutInflater)
        setContentView(binding.root)

        vaultManager = VaultManager.getInstance(this)

        setupToolbar()
        setupSecurityQuestionSpinner()
        setupClickListeners()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            title = getString(R.string.setup_vault_title)
        }
    }

    private fun setupSecurityQuestionSpinner() {
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            securityQuestions
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.securityQuestionSpinner.adapter = adapter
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

        binding.toggleConfirmPasswordVisibility.setOnClickListener {
            isConfirmPasswordVisible = !isConfirmPasswordVisible
            if (isConfirmPasswordVisible) {
                binding.confirmPasswordEditText.inputType = InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                binding.toggleConfirmPasswordVisibility.setImageResource(R.drawable.ic_visibility_off)
            } else {
                binding.confirmPasswordEditText.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                binding.toggleConfirmPasswordVisibility.setImageResource(R.drawable.ic_visibility)
            }
            binding.confirmPasswordEditText.setSelection(binding.confirmPasswordEditText.text?.length ?: 0)
        }

        binding.setupButton.setOnClickListener {
            setupVault()
        }
    }

    private fun setupVault() {
        val password = binding.passwordEditText.text.toString()
        val confirmPassword = binding.confirmPasswordEditText.text.toString()
        val securityQuestion = binding.securityQuestionSpinner.selectedItem.toString()
        val securityAnswer = binding.securityAnswerEditText.text.toString()

        // Validation
        if (password.isEmpty()) {
            Toast.makeText(this, R.string.error_enter_password, Toast.LENGTH_SHORT).show()
            return
        }

        if (password.length < 4) {
            Toast.makeText(this, R.string.error_password_too_short, Toast.LENGTH_SHORT).show()
            return
        }

        if (password != confirmPassword) {
            Toast.makeText(this, R.string.error_passwords_not_match, Toast.LENGTH_SHORT).show()
            return
        }

        if (securityAnswer.isEmpty()) {
            Toast.makeText(this, R.string.error_enter_security_answer, Toast.LENGTH_SHORT).show()
            return
        }

        if (securityAnswer.length < 2) {
            Toast.makeText(this, R.string.error_security_answer_too_short, Toast.LENGTH_SHORT).show()
            return
        }

        // Setup vault
        val success = vaultManager.setupVault(password, securityQuestion, securityAnswer)

        if (success) {
            Toast.makeText(this, R.string.vault_setup_success, Toast.LENGTH_SHORT).show()
            finish()
        } else {
            Toast.makeText(this, R.string.vault_setup_failed, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}
