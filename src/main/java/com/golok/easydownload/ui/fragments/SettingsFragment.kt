package com.golok.easydownload.ui.fragments

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.golok.easydownload.BuildConfig
import com.golok.easydownload.R
import com.golok.easydownload.databinding.FragmentSettingsBinding
import com.golok.easydownload.ui.activities.DownloadSettingsActivity
import com.golok.easydownload.ui.activities.JunkCleanActivity
import com.golok.easydownload.ui.activities.NotificationSettingsActivity
import com.golok.easydownload.ui.activities.RecoverFilesActivity
import com.golok.easydownload.ui.activities.ThemeActivity
import com.golok.easydownload.ui.activities.VaultAuthActivity

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupClickListeners()
    }

    private fun setupClickListeners() {
        // General Section
        binding.downloadSettingsItem.setOnClickListener {
            val intent = Intent(requireContext(), DownloadSettingsActivity::class.java)
            startActivity(intent)
        }

        binding.notificationSettingsItem.setOnClickListener {
            val intent = Intent(requireContext(), NotificationSettingsActivity::class.java)
            startActivity(intent)
        }

        binding.themeItem.setOnClickListener {
            val intent = Intent(requireContext(), ThemeActivity::class.java)
            startActivity(intent)
            requireActivity().recreate()
        }

        // Download Tools Section
        binding.recoverFilesItem.setOnClickListener {
            val intent = Intent(requireContext(), RecoverFilesActivity::class.java)
            startActivity(intent)
        }

        binding.whatsappStatusItem.setOnClickListener {
            Toast.makeText(requireContext(), "WhatsApp Status Saver - Coming Soon!", Toast.LENGTH_SHORT).show()
        }

        // Vault Integration
        binding.vaultItem.setOnClickListener {
            val intent = Intent(requireContext(), VaultAuthActivity::class.java)
            startActivity(intent)
        }

        // Phone Clean Section
        // ✅ JUNK CLEAN - NOW ACTIVE
        binding.junkCleanItem.setOnClickListener {
            val intent = Intent(requireContext(), JunkCleanActivity::class.java)
            startActivity(intent)
        }

        binding.boostItem.setOnClickListener {
            Toast.makeText(requireContext(), "Boost - Coming Soon!", Toast.LENGTH_SHORT).show()
        }

        binding.batterySaverItem.setOnClickListener {
            Toast.makeText(requireContext(), "Battery Saver - Coming Soon!", Toast.LENGTH_SHORT).show()
        }

        binding.largeFilesItem.setOnClickListener {
            Toast.makeText(requireContext(), "Large Files Clean - Coming Soon!", Toast.LENGTH_SHORT).show()
        }

        binding.whatsappCleanItem.setOnClickListener {
            Toast.makeText(requireContext(), "WhatsApp Clean - Coming Soon!", Toast.LENGTH_SHORT).show()
        }

        binding.photosCleanItem.setOnClickListener {
            Toast.makeText(requireContext(), "Photos Clean - Coming Soon!", Toast.LENGTH_SHORT).show()
        }

        binding.appUninstallerItem.setOnClickListener {
            Toast.makeText(requireContext(), "App Uninstaller - Coming Soon!", Toast.LENGTH_SHORT).show()
        }

        // Info Section
        binding.accountItem.setOnClickListener {
            Toast.makeText(requireContext(), "Account - Coming Soon!", Toast.LENGTH_SHORT).show()
        }

        binding.regionLanguageItem.setOnClickListener {
            Toast.makeText(requireContext(), "Region & Language - Coming Soon!", Toast.LENGTH_SHORT).show()
        }

        binding.feedbackItem.setOnClickListener {
            sendFeedbackEmail()
        }

        binding.shareItem.setOnClickListener {
            shareApp()
        }

        binding.aboutItem.setOnClickListener {
            showAboutDialog()
        }
    }

    private fun sendFeedbackEmail() {
        try {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:")
                putExtra(Intent.EXTRA_EMAIL, arrayOf("support@easydownload.com"))
                putExtra(Intent.EXTRA_SUBJECT, "Easy Download Feedback")
                putExtra(Intent.EXTRA_TEXT, "App Version: ${BuildConfig.VERSION_NAME}\n\n")
            }
            startActivity(Intent.createChooser(intent, "Send Feedback"))
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "No email app found", Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareApp() {
        try {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Easy Download")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Check out Easy Download - Download videos from YouTube, TikTok, Instagram and more!\n\n" +
                            "Download now: [App Link]"
                )
            }
            startActivity(Intent.createChooser(shareIntent, "Share Easy Download"))
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Unable to share", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showAboutDialog() {
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("About Easy Download")
            .setMessage(
                "Easy Download - Video Downloader\n\n" +
                        "Version: ${BuildConfig.VERSION_NAME}\n\n" +
                        "Developed by ${BuildConfig.APP_AUTHOR}\n\n" +
                        "A powerful and easy-to-use video downloader supporting multiple platforms."
            )
            .setPositiveButton("OK") { dialog, _ ->
                dialog.dismiss()
            }
            .create()
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}