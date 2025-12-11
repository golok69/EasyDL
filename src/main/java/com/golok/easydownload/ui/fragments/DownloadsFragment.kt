package com.golok.easydownload.ui.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.golok.easydownload.EasyDownloadApp
import com.golok.easydownload.adapters.DownloadProgressAdapter
import com.golok.easydownload.databinding.FragmentDownloadsBinding
import com.golok.easydownload.download.DownloadRepository
import com.golok.easydownload.services.DownloadService
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class DownloadsFragment : Fragment() {

    private var _binding: FragmentDownloadsBinding? = null
    private val binding get() = _binding!!

    private lateinit var downloadAdapter: DownloadProgressAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDownloadsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        observeDownloads()
    }

    private fun setupRecyclerView() {
        downloadAdapter = DownloadProgressAdapter(
            onPause = { downloadId ->
                (requireActivity().application as? EasyDownloadApp)
                    ?.downloadManager?.pauseDownload(downloadId)
            },
            onResume = { downloadId ->
                (requireActivity().application as? EasyDownloadApp)
                    ?.downloadManager?.resumeDownload(downloadId)
            },
            onCancel = { downloadId ->
                // Cancel via service
                DownloadService.stopDownload(requireContext(), downloadId)

                // Also cancel in download manager
                (requireActivity().application as? EasyDownloadApp)
                    ?.downloadManager?.cancelDownload(downloadId)

                // Remove from repository
                DownloadRepository.removeDownload(downloadId)
            }
        )

        binding.downloadsRecyclerView.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = downloadAdapter

            // Performance optimizations
            setHasFixedSize(true)
            setItemViewCacheSize(20)

            // Smooth scrolling
            isNestedScrollingEnabled = true
        }
    }

    private fun observeDownloads() {
        // Single optimized observer using collectLatest
        viewLifecycleOwner.lifecycleScope.launch {
            DownloadRepository.downloadsListFlow.collectLatest { downloads ->
                // Sort by most recent first
                val sortedDownloads = downloads.sortedByDescending { it.downloadId }

                // Update adapter (DiffUtil handles efficient updates)
                downloadAdapter.submitList(sortedDownloads)

                // Update UI visibility
                updateUI(sortedDownloads.isNotEmpty())
            }
        }
    }

    private fun updateUI(hasDownloads: Boolean) {
        if (hasDownloads) {
            binding.emptyState.visibility = View.GONE
            binding.downloadsRecyclerView.visibility = View.VISIBLE
        } else {
            binding.emptyState.visibility = View.VISIBLE
            binding.downloadsRecyclerView.visibility = View.GONE
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}