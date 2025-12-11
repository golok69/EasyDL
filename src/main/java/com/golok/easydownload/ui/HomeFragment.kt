package com.golok.easydownload.ui

import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.bumptech.glide.Glide
import com.golok.easydownload.MainActivity
import com.golok.easydownload.R
import com.golok.easydownload.adapters.PlatformAdapter
import com.golok.easydownload.databinding.FragmentHomeBinding
import com.golok.easydownload.download.DownloadTracker
import com.golok.easydownload.models.DownloadRequest
import com.golok.easydownload.models.InfoRequest
import com.golok.easydownload.models.Platform
import com.golok.easydownload.network.RetrofitClient
import com.golok.easydownload.services.DownloadService
import com.golok.easydownload.ui.dialogs.VideoInfoDialog
import com.golok.easydownload.utils.CustomToast
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import java.net.URLDecoder

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private lateinit var platformAdapter: PlatformAdapter

    companion object {
        private const val TAG = "HomeFragment"
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupPlatforms()
        setupClickListeners()
        setupProgressCard()

        binding.downloadButton.isEnabled = false

        // ✅ Handle shared URL from MainActivity
        handleSharedUrl()
    }

    private fun handleSharedUrl() {
        val sharedUrl = arguments?.getString(MainActivity.EXTRA_SHARED_URL)

        if (!sharedUrl.isNullOrEmpty()) {
            Log.d(TAG, "Received shared URL: $sharedUrl")

            // Set the URL in the EditText
            binding.urlEditText.setText(sharedUrl)

            // Show a visual indicator
            binding.urlEditText.requestFocus()

            // Show a simple toast instead of auto-download dialog
            CustomToast.success(requireContext(), getString(R.string.link_ready_download))

            // Clear the argument so it doesn't re-trigger
            arguments?.remove(MainActivity.EXTRA_SHARED_URL)

            // User can now manually click the Download button when ready
        }
    }

    private fun setupPlatforms() {
        val platforms = listOf(
            Platform(getString(R.string.platform_youtube), R.drawable.ic_youtube, "#FF0000"),
            Platform(getString(R.string.platform_tiktok), R.drawable.ic_tiktok, "#000000"),
            Platform(getString(R.string.platform_instagram), R.drawable.ic_instagram, "#E4405F"),
            Platform(getString(R.string.platform_facebook), R.drawable.ic_facebook, "#1877F2"),
            Platform(getString(R.string.platform_twitter), R.drawable.ic_home, "#1DA1F2"),
            Platform(getString(R.string.platform_reddit), R.drawable.ic_reddit, "#FF4500")
        )

        platformAdapter = PlatformAdapter(platforms) { platform ->
            CustomToast.info(requireContext(), getString(R.string.platform_selected, platform.name))
        }

        binding.platformsRecyclerView.apply {
            layoutManager = GridLayoutManager(requireContext(), 3)
            adapter = platformAdapter
            setHasFixedSize(true)
            isNestedScrollingEnabled = false
        }
    }

    private fun setupProgressCard() {
        binding.progressCard.closeButton.setOnClickListener {
            binding.progressCard.root.visibility = View.GONE
        }
    }

    private fun setupClickListeners() {
        binding.downloadButton.setOnClickListener {
            val url = binding.urlEditText.text.toString().trim()

            if (url.isEmpty()) {
                CustomToast.warning(requireContext(), getString(R.string.error_enter_url))
                return@setOnClickListener
            }

            if (!isValidUrl(url)) {
                CustomToast.error(requireContext(), getString(R.string.error_invalid_url))
                return@setOnClickListener
            }

            fetchVideoInfoFast(url)
        }

        binding.pasteCard.setOnClickListener { pasteFromClipboard() }
        binding.clearCard.setOnClickListener {
            binding.urlEditText.text?.clear()
            CustomToast.info(requireContext(), getString(R.string.input_cleared))
        }

        binding.urlEditText.addTextChangedListener { text ->
            val hasText = !text.isNullOrEmpty()
            binding.downloadButton.isEnabled = hasText
            binding.downloadButton.alpha = if (hasText) 1.0f else 0.5f
        }
    }

    private fun pasteFromClipboard() {
        val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clipData = clipboard.primaryClip
        if (clipData != null && clipData.itemCount > 0) {
            val text = clipData.getItemAt(0).text?.toString() ?: ""
            if (text.isNotEmpty()) {
                binding.urlEditText.setText(text)
                CustomToast.success(requireContext(), getString(R.string.url_pasted))
            } else {
                CustomToast.warning(requireContext(), getString(R.string.clipboard_empty))
            }
        } else {
            CustomToast.warning(requireContext(), getString(R.string.clipboard_empty))
        }
    }

    private fun isValidUrl(url: String): Boolean {
        return url.startsWith("http://", ignoreCase = true) ||
                url.startsWith("https://", ignoreCase = true) ||
                url.contains(".")
    }

    private fun fetchVideoInfoFast(url: String) {
        binding.downloadButton.isEnabled = false
        binding.downloadButton.text = getString(R.string.loading)

        lifecycleScope.launch {
            try {
                val startTime = System.currentTimeMillis()

                val infoDeferred = async {
                    try {
                        RetrofitClient.apiService.getVideoInfo(InfoRequest(url))
                    } catch (e: Exception) {
                        Log.e(TAG, "Info fetch failed: ${e.message}")
                        null
                    }
                }

                val formatsDeferred = async {
                    try {
                        RetrofitClient.apiService.getFormats(InfoRequest(url))
                    } catch (e: Exception) {
                        Log.e(TAG, "Formats fetch failed: ${e.message}")
                        null
                    }
                }

                val infoResponse = infoDeferred.await()

                if (infoResponse == null || !infoResponse.isSuccessful) {
                    showError(getString(R.string.error_fetch_info))
                    return@launch
                }

                val videoInfo = infoResponse.body()
                if (videoInfo == null || !videoInfo.success) {
                    showError(getString(R.string.error_retrieve_info))
                    return@launch
                }

                val infoTime = System.currentTimeMillis() - startTime
                Log.d(TAG, "Info fetched in ${infoTime}ms")

                val formatsResponse = formatsDeferred.await()
                val formatsJson = formatsResponse?.body()?.string() ?: "{}"

                val totalTime = System.currentTimeMillis() - startTime
                Log.d(TAG, "Total fetch time: ${totalTime}ms")

                val dialog = VideoInfoDialog.newInstance(videoInfo, formatsJson) { videoFormatId, audioFormatId, container ->
                    startServerDownloadFast(url, container, videoFormatId, audioFormatId)
                }
                dialog.show(childFragmentManager, "VideoInfoDialog")

            } catch (e: Exception) {
                Log.e(TAG, "Error fetching video info", e)
                showError(getString(R.string.error_prefix, e.message))
            } finally {
                binding.downloadButton.isEnabled = true
                binding.downloadButton.text = getString(R.string.download_video)
            }
        }
    }

    private fun startServerDownloadFast(
        url: String,
        format: String? = null,
        videoFormatId: String? = null,
        audioFormatId: String? = null
    ) {
        binding.downloadButton.isEnabled = false
        binding.downloadButton.text = getString(R.string.please_wait)

        lifecycleScope.launch {
            try {
                Log.d(TAG, "Starting download - Format: $videoFormatId")

                val req = DownloadRequest(
                    url = url,
                    format = format,
                    videoFormatId = videoFormatId,
                    audioFormatId = null,
                    recode = false,
                    threads = 8
                )

                val resp = RetrofitClient.apiService.startDownload(req)

                if (!resp.isSuccessful) {
                    showError(getString(R.string.server_error, resp.code()))
                    binding.downloadButton.isEnabled = true
                    binding.downloadButton.text = getString(R.string.download_video)
                    return@launch
                }

                val body = resp.body()
                if (body == null || !body.success || body.downloadId == null) {
                    showError(body?.message ?: getString(R.string.error_start_download))
                    binding.downloadButton.isEnabled = true
                    binding.downloadButton.text = getString(R.string.download_video)
                    return@launch
                }

                val downloadId = body.downloadId
                Log.d(TAG, "Download started: $downloadId")

                binding.progressCard.root.visibility = View.VISIBLE
                binding.progressCard.progressTitle.text = getString(R.string.processing_video)
                binding.progressCard.progressBar.progress = 0
                binding.progressCard.progressPercent.text = getString(R.string.progress_zero)
                binding.progressCard.speedText.text = getString(R.string.please_wait)

                DownloadTracker.startTracking(
                    downloadId = downloadId,
                    onCompleted = { downloadUrl ->
                        lifecycleScope.launch {
                            handleDownloadCompleted(downloadUrl)
                        }
                    },
                    onError = { error ->
                        lifecycleScope.launch {
                            showError(error)
                            if (_binding != null) {
                                binding.progressCard.root.visibility = View.GONE
                                binding.downloadButton.isEnabled = true
                                binding.downloadButton.text = getString(R.string.download_video)
                            }
                        }
                    }
                )

                observeDownloadStatus(downloadId)

            } catch (e: Exception) {
                Log.e(TAG, "Download start failed", e)
                showError(getString(R.string.error_prefix, e.message))
                binding.downloadButton.isEnabled = true
                binding.downloadButton.text = getString(R.string.download_video)
            }
        }
    }

    private fun observeDownloadStatus(downloadId: String) {
        lifecycleScope.launch {
            val statusFlow = DownloadTracker.getStatusFlow(downloadId) ?: return@launch

            statusFlow.collect { status ->
                if (_binding == null) return@collect

                binding.progressCard.progressBar.progress = status.progress
                binding.progressCard.progressPercent.text = getString(R.string.progress_percent, status.progress)
                binding.progressCard.speedText.text = getString(R.string.speed_format, status.speed)

                status.videoInfo?.let { info ->
                    binding.progressCard.videoTitle.text = info.title ?: getString(R.string.unknown)
                    binding.progressCard.videoAuthor.text = info.author ?: getString(R.string.unknown)

                    info.thumbnail?.let { thumbnailUrl ->
                        Glide.with(this@HomeFragment)
                            .load(thumbnailUrl)
                            .placeholder(R.drawable.ic_video_placeholder)
                            .into(binding.progressCard.videoThumbnail)
                    }
                }

                when (status.status) {
                    "downloading", "queued" -> {
                        binding.downloadButton.text = if (status.progress > 0) {
                            getString(R.string.processing_percent, status.progress)
                        } else {
                            getString(R.string.processing)
                        }
                    }
                }
            }
        }
    }

    private suspend fun handleDownloadCompleted(downloadUrl: String?) {
        try {
            if (_binding != null) {
                binding.progressCard.root.visibility = View.GONE
            }

            var fileUrl = downloadUrl ?: ""
            if (fileUrl.isEmpty()) {
                showError(getString(R.string.error_no_download_url))
                return
            }

            if (fileUrl.startsWith("/")) {
                fileUrl = "${RetrofitClient.baseUrl().trimEnd('/')}$fileUrl"
            }

            val filename = try {
                URLDecoder.decode(fileUrl.substringAfterLast('/'), "UTF-8")
            } catch (_: Exception) {
                fileUrl.substringAfterLast('/')
            }

            Log.d(TAG, "Starting download: $filename")

            if (!fileUrl.startsWith("http")) {
                showError(getString(R.string.error_invalid_download_url))
                return
            }

            startMultiThreadDownload(fileUrl, filename)

            if (_binding != null) {
                binding.downloadButton.isEnabled = true
                binding.downloadButton.text = getString(R.string.download_video)
            }

            CustomToast.info(requireContext(), getString(R.string.download_started_background))

        } catch (e: Exception) {
            Log.e(TAG, "Download handling failed", e)
            showError(getString(R.string.error_prefix, e.message))
        }
    }

    private fun startMultiThreadDownload(url: String, filename: String) {
        try {
            val downloadId = System.currentTimeMillis().toString()

            DownloadService.startDownload(
                context = requireContext(),
                downloadUrl = url,
                filename = filename,
                downloadId = downloadId
            )

            Log.d(TAG, "Download started via service")

        } catch (e: Exception) {
            Log.e(TAG, "Failed to start download", e)
            showError(getString(R.string.error_failed_start_download, e.message))
        }
    }

    private fun showError(message: String) {
        Log.e(TAG, "Error: $message")
        if (context != null) {
            CustomToast.error(requireContext(), message, Toast.LENGTH_LONG)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}