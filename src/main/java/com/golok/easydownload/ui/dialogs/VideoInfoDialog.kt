package com.golok.easydownload.ui.dialogs

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.golok.easydownload.R
import com.golok.easydownload.adapters.FormatAdapter
import com.golok.easydownload.databinding.DialogVideoInfoBinding
import com.golok.easydownload.models.BackendFormatsResponse
import com.golok.easydownload.models.VideoFormat
import com.golok.easydownload.models.InfoResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class VideoInfoDialog : DialogFragment() {

    private var _binding: DialogVideoInfoBinding? = null
    private val binding get() = _binding!!

    private lateinit var formatAdapter: FormatAdapter

    private var onFormatSelected: ((videoFormatId: String?, audioFormatId: String?, container: String?) -> Unit)? = null

    private var videoInfo: InfoResponse? = null
    private var formatsJson: String? = null

    companion object {
        private const val TAG = "VideoInfoDialog"
        private const val ARG_VIDEO_INFO = "arg_video_info"
        private const val ARG_FORMATS_JSON = "arg_formats_json"

        fun newInstance(videoInfo: InfoResponse, formatsJson: String?, onSelect: (String?, String?, String?) -> Unit): VideoInfoDialog {
            val dlg = VideoInfoDialog()
            val args = Bundle()
            args.putParcelable(ARG_VIDEO_INFO, videoInfo)
            args.putString(ARG_FORMATS_JSON, formatsJson)
            dlg.arguments = args
            dlg.onFormatSelected = onSelect
            return dlg
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            videoInfo = it.getParcelable(ARG_VIDEO_INFO)
            formatsJson = it.getString(ARG_FORMATS_JSON)
        }
        setStyle(STYLE_NORMAL, android.R.style.Theme_DeviceDefault_Light_Dialog_NoActionBar)
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT
        )
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = DialogVideoInfoBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Setup basic UI first (instant)
        binding.videoTitle.text = videoInfo?.title ?: getString(R.string.unknown)
        binding.videoAuthor.text = videoInfo?.author ?: ""
        binding.videoPlatform.text = videoInfo?.platform ?: ""

        // Load thumbnail using Glide
        videoInfo?.thumbnail?.let { thumbnailUrl ->
            Glide.with(this)
                .load(thumbnailUrl)
                .placeholder(R.drawable.ic_video_placeholder)
                .error(R.drawable.ic_video_error)
                .centerCrop()
                .into(binding.videoThumbnail)
        }

        // UPDATED: Change title to show only video quality selection
        binding.formatTitle.text = "Select Video Quality (Best audio included)"

        // Setup adapter
        formatAdapter = FormatAdapter { selectedFormat ->
            Log.d(TAG, "Selected quality: ${selectedFormat.label}")
            binding.downloadButton.isEnabled = true
        }

        binding.formatRecyclerView.apply {
            adapter = formatAdapter
            layoutManager = LinearLayoutManager(requireContext())
            isNestedScrollingEnabled = false
        }

        // Parse formats in background to avoid ANR
        setupFormatsAsync(formatsJson)

        binding.closeButton.setOnClickListener { dismiss() }

        binding.cancelButton.setOnClickListener { dismiss() }

        binding.downloadButton.setOnClickListener {
            val selected = formatAdapter.getSelectedFormat()
            if (selected == null) {
                formatAdapter.selectFirst()
            }
            val sel = formatAdapter.getSelectedFormat()

            // UPDATED: Only pass video format, audio is automatic (best)
            onFormatSelected?.invoke(
                sel?.videoFormatId ?: sel?.formatId,
                null, // Audio format is null - server will use best automatically
                sel?.resolvedExtension ?: "mp4"
            )
            dismiss()
        }

        binding.downloadButton.isEnabled = false
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    /**
     * Parse formats in background coroutine to prevent ANR
     */
    private fun setupFormatsAsync(json: String?) {
        if (json.isNullOrBlank()) {
            Log.w(TAG, "⚠️ No formats JSON provided")
            formatAdapter.submitList(emptyList())
            return
        }

        // Show loading state
        binding.downloadButton.isEnabled = false

        lifecycleScope.launch {
            val items = withContext(Dispatchers.Default) {
                // Parse in background thread
                parseFormats(json)
            }

            Log.d(TAG, "✅ Parsed ${items.size} quality options")
            items.forEach {
                Log.d(TAG, "  - ${it.label} (formatId: ${it.formatId})")
            }

            // Update UI on main thread
            formatAdapter.submitList(items)

            // Auto-select first if available
            if (items.isNotEmpty()) {
                formatAdapter.selectFirst()
                binding.downloadButton.isEnabled = true
            }
        }
    }

    /**
     * FIXED: Parse only video formats - returns ONLY 2K, 1080p, 720p (no duplicates)
     */
    private fun parseFormats(json: String): List<VideoFormat> {
        val formats = mutableListOf<VideoFormat>()
        val gson = Gson()

        try {
            // Try parsing as BackendFormatsResponse first
            val backend = try {
                gson.fromJson(json, BackendFormatsResponse::class.java)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to parse as BackendFormatsResponse: ${e.message}")
                null
            }

            if (backend != null && backend.formats.video.isNotEmpty()) {
                Log.d(TAG, "📋 Processing ${backend.formats.video.size} video formats from backend")

                // Get only unique resolutions: 2K (1440p), 1080p, 720p
                val resolutionMap = mutableMapOf<Int, VideoFormat>()

                backend.formats.video.forEach { f ->
                    val height = f.height ?: 0
                    // Only process if it's one of our target resolutions
                    if (height in listOf(1440, 1080, 720)) {
                        // Keep the highest bitrate version of each resolution (since fps may not be available)
                        val existing = resolutionMap[height]
                        val currentBitrate = f.bitrate ?: 0.0
                        val existingBitrate = existing?.bitrate ?: 0.0

                        // Compare by bitrate if fps is not available
                        if (existing == null || currentBitrate > existingBitrate) {
                            val qualityLabel = when (height) {
                                1440 -> "2K (1440p)"
                                1080 -> "1080p"
                                720 -> "720p"
                                else -> "${height}p"
                            }

                            resolutionMap[height] = VideoFormat(
                                formatId = f.formatId,
                                videoFormatId = f.formatId,
                                label = qualityLabel,
                                extension = "mp4",
                                height = height,
                                bitrate = f.bitrate,
                                resolvedExtension = "mp4"
                            )
                        }
                    }
                }

                // Add in order: 2K, 1080p, 720p
                listOf(1440, 1080, 720).forEach { height ->
                    resolutionMap[height]?.let { formats.add(it) }
                }

            } else {
                // Fallback: Try manual JSON parsing
                Log.d(TAG, "📋 Attempting manual JSON parsing")
                try {
                    val parser = JsonParser.parseString(json)
                    if (parser.isJsonObject) {
                        val root = parser.asJsonObject
                        val formatsObj = if (root.has("formats")) {
                            root.getAsJsonObject("formats")
                        } else {
                            root
                        }

                        if (formatsObj.has("video")) {
                            val videoArray = formatsObj.getAsJsonArray("video")
                            val resolutionMap = mutableMapOf<Int, VideoFormat>()

                            videoArray.forEach { element ->
                                if (!element.isJsonObject) return@forEach
                                val obj = element.asJsonObject

                                val formatId = obj.get("formatId")?.asString
                                    ?: obj.get("format_id")?.asString
                                val height = obj.get("height")?.takeIf { !it.isJsonNull }?.asInt
                                val bitrate = obj.get("bitrate")?.takeIf { !it.isJsonNull }?.asDouble
                                val label = obj.get("label")?.takeIf { !it.isJsonNull }?.asString

                                if (height != null && height in listOf(1440, 1080, 720)) {
                                    val existing = resolutionMap[height]
                                    val existingBitrate = existing?.bitrate ?: 0.0

                                    // Compare by bitrate to get best quality
                                    if (existing == null || (bitrate ?: 0.0) > existingBitrate) {
                                        val qualityLabel = label ?: when (height) {
                                            1440 -> "2K (1440p)"
                                            1080 -> "1080p"
                                            720 -> "720p"
                                            else -> "${height}p"
                                        }

                                        resolutionMap[height] = VideoFormat(
                                            formatId = formatId,
                                            videoFormatId = formatId,
                                            label = qualityLabel,
                                            extension = "mp4",
                                            height = height,
                                            bitrate = bitrate,
                                            resolvedExtension = "mp4"
                                        )
                                    }
                                }
                            }

                            // Add in order
                            listOf(1440, 1080, 720).forEach { height ->
                                resolutionMap[height]?.let { formats.add(it) }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "❌ Manual JSON parsing failed: ${e.message}")
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "❌ Error parsing formats: ${e.message}", e)
        }

        // If no formats found, add a default option
        if (formats.isEmpty()) {
            Log.w(TAG, "⚠️ No formats found, adding default 1080p option")
            formats.add(
                VideoFormat(
                    formatId = "best",
                    videoFormatId = "best",
                    label = "Best Quality Available",
                    extension = "mp4",
                    height = null,
                    resolvedExtension = "mp4"
                )
            )
        }

        Log.d(TAG, "✅ Final format list (${formats.size} items):")
        formats.forEach {
            Log.d(TAG, "  → ${it.label} (formatId: ${it.formatId})")
        }

        return formats
    }
}