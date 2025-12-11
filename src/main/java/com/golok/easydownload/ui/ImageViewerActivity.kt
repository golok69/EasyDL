package com.golok.easydownload.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.golok.easydownload.R
import com.golok.easydownload.databinding.ActivityImageViewerBinding
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import java.io.File
import java.io.FileOutputStream
import java.text.DecimalFormat
import kotlin.math.log10
import kotlin.math.pow

class ImageViewerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityImageViewerBinding
    private var currentRotation = 0f
    private lateinit var imagePath: String
    private lateinit var imageName: String
    private var isModified = false
    private var isUIVisible = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityImageViewerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Get image details from intent
        imagePath = intent.getStringExtra("image_path") ?: run {
            finish()
            return
        }
        imageName = intent.getStringExtra("image_name") ?: "Image"

        setupToolbar()
        setupImageView()
        setupButtons()
        setupImageInfo()
        setupFullscreenMode()
        animateUIEntry()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            title = imageName
            setDisplayHomeAsUpEnabled(true)
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_image_viewer, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> {
                onBackPressed()
                true
            }
            R.id.action_info -> {
                toggleInfoCard()
                true
            }
            R.id.action_edit -> {
                openAdvancedEditor()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun setupImageView() {
        binding.progressBar.visibility = View.VISIBLE

        // Load image with smooth transition
        Glide.with(this)
            .load(File(imagePath))
            .transition(DrawableTransitionOptions.withCrossFade(300))
            .into(binding.imageView)

        binding.progressBar.visibility = View.GONE

        // PhotoView allows pinch-to-zoom automatically
        // Tap to toggle UI visibility
        binding.imageView.setOnClickListener {
            toggleUIVisibility()
        }
    }

    private fun setupButtons() {
        // Rotate Right (90 degrees clockwise)
        binding.rotateButton.setOnClickListener {
            rotateImage(90f)
        }

        // Rotate Left (90 degrees counter-clockwise)
        binding.rotateLeftButton.setOnClickListener {
            rotateImage(-90f)
        }

        // Crop (placeholder for now)
        binding.cropButton.setOnClickListener {
            Toast.makeText(this, "Crop feature coming soon!", Toast.LENGTH_SHORT).show()
            // You can integrate UCrop or similar library here
        }

        // Share Image
        binding.shareButton.setOnClickListener {
            shareImage()
        }

        // More Options
        binding.moreButton.setOnClickListener {
            showMoreOptionsSheet()
        }

        // Save Button (FAB)
        binding.fabSave.setOnClickListener {
            saveRotatedImage()
        }
    }

    private fun setupImageInfo() {
        val file = File(imagePath)

        binding.tvFileName.text = imageName
        binding.tvFileSize.text = "Size: ${getFileSize(file.length())}"

        // Get image dimensions
        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(imagePath, options)
        binding.tvDimensions.text = "${options.outWidth}×${options.outHeight}"
    }

    private fun rotateImage(degrees: Float) {
        currentRotation += degrees
        isModified = true

        // Animate rotation
        binding.imageView.animate()
            .rotationBy(degrees)
            .setDuration(300)
            .setInterpolator(AccelerateDecelerateInterpolator())
            .start()

        // Show save button with animation
        if (binding.fabSave.visibility != View.VISIBLE) {
            binding.fabSave.visibility = View.VISIBLE
            binding.fabSave.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(200)
                .start()
        }

        // Show snackbar
        Snackbar.make(binding.root, "Image rotated", Snackbar.LENGTH_SHORT)
            .setAction("Save") { saveRotatedImage() }
            .show()
    }

    private fun saveRotatedImage() {
        binding.progressBar.visibility = View.VISIBLE

        try {
            // Create properly rotated bitmap
            val matrix = Matrix().apply {
                postRotate(currentRotation)
            }

            val originalBitmap = BitmapFactory.decodeFile(imagePath)
            val rotatedBitmap = Bitmap.createBitmap(
                originalBitmap,
                0, 0,
                originalBitmap.width,
                originalBitmap.height,
                matrix,
                true
            )

            // Save to file
            val file = File(imagePath)
            FileOutputStream(file).use { out ->
                rotatedBitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
            }

            // Cleanup
            originalBitmap.recycle()
            rotatedBitmap.recycle()

            isModified = false
            currentRotation = 0f

            // Hide FAB with animation
            binding.fabSave.animate()
                .alpha(0f)
                .scaleX(0f)
                .scaleY(0f)
                .setDuration(200)
                .withEndAction {
                    binding.fabSave.visibility = View.GONE
                }
                .start()

            // Reload image
            Glide.with(this)
                .load(file)
                .skipMemoryCache(true)
                .into(binding.imageView)

            Snackbar.make(binding.root, "✓ Image saved successfully", Snackbar.LENGTH_LONG)
                .setBackgroundTint(getColor(R.color.green_500))
                .show()

        } catch (e: Exception) {
            Snackbar.make(binding.root, "Failed to save: ${e.message}", Snackbar.LENGTH_LONG)
                .setBackgroundTint(getColor(R.color.red_500))
                .show()
        } finally {
            binding.progressBar.visibility = View.GONE
        }
    }

    private fun shareImage() {
        try {
            val file = File(imagePath)
            val uri: Uri = FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",
                file
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/*"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            startActivity(Intent.createChooser(shareIntent, "Share image via"))
        } catch (e: Exception) {
            Snackbar.make(binding.root, "Failed to share image", Snackbar.LENGTH_SHORT).show()
        }
    }

    private fun showMoreOptionsSheet() {
        val bottomSheet = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.bottom_sheet_image_options, null)

        view.findViewById<View>(R.id.optionDelete).setOnClickListener {
            bottomSheet.dismiss()
            confirmDelete()
        }

        view.findViewById<View>(R.id.optionSetAs).setOnClickListener {
            bottomSheet.dismiss()
            setAsWallpaper()
        }

        view.findViewById<View>(R.id.optionDetails).setOnClickListener {
            bottomSheet.dismiss()
            showImageDetails()
        }

        bottomSheet.setContentView(view)
        bottomSheet.show()
    }

    private fun confirmDelete() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Delete Image?")
            .setMessage("This action cannot be undone. The image will be permanently deleted.")
            .setPositiveButton("Delete") { _, _ ->
                deleteImage()
            }
            .setNegativeButton("Cancel", null)
            .setIcon(R.drawable.ic_delete_24)
            .show()
    }

    private fun deleteImage() {
        try {
            val file = File(imagePath)
            if (file.delete()) {
                Snackbar.make(binding.root, "Image deleted", Snackbar.LENGTH_SHORT).show()
                setResult(RESULT_OK)
                finish()
            } else {
                Snackbar.make(binding.root, "Failed to delete", Snackbar.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Snackbar.make(binding.root, "Error: ${e.message}", Snackbar.LENGTH_SHORT).show()
        }
    }

    private fun setAsWallpaper() {
        try {
            val intent = Intent(Intent.ACTION_ATTACH_DATA).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                setDataAndType(
                    FileProvider.getUriForFile(
                        this@ImageViewerActivity,
                        "${packageName}.fileprovider",
                        File(imagePath)
                    ),
                    "image/*"
                )
                putExtra("mimeType", "image/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Set as"))
        } catch (e: Exception) {
            Snackbar.make(binding.root, "Failed to set wallpaper", Snackbar.LENGTH_SHORT).show()
        }
    }

    private fun showImageDetails() {
        val file = File(imagePath)
        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(imagePath, options)

        val details = """
            Name: $imageName
            Size: ${getFileSize(file.length())}
            Dimensions: ${options.outWidth}×${options.outHeight}
            Format: ${options.outMimeType}
            Path: $imagePath
        """.trimIndent()

        MaterialAlertDialogBuilder(this)
            .setTitle("Image Details")
            .setMessage(details)
            .setPositiveButton("OK", null)
            .setIcon(R.drawable.ic_info_24)
            .show()
    }

    private fun openAdvancedEditor() {
        Toast.makeText(this, "Advanced editor coming soon!", Toast.LENGTH_SHORT).show()
        // Integrate photo editor library here
    }

    private fun toggleInfoCard() {
        if (binding.infoCard.visibility == View.VISIBLE) {
            binding.infoCard.animate()
                .alpha(0f)
                .scaleY(0.8f)
                .setDuration(200)
                .withEndAction {
                    binding.infoCard.visibility = View.GONE
                }
                .start()
        } else {
            binding.infoCard.visibility = View.VISIBLE
            binding.infoCard.alpha = 0f
            binding.infoCard.scaleY = 0.8f
            binding.infoCard.animate()
                .alpha(1f)
                .scaleY(1f)
                .setDuration(200)
                .start()
        }
    }

    private fun setupFullscreenMode() {
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
    }

    private fun toggleUIVisibility() {
        isUIVisible = !isUIVisible

        if (!isUIVisible) {
            // Hide UI
            binding.appBarLayout.animate()
                .translationY(-binding.appBarLayout.height.toFloat())
                .setDuration(300)
                .start()

            binding.bottomBar.animate()
                .translationY(binding.bottomBar.height.toFloat())
                .setDuration(300)
                .start()

            binding.topGradient.animate().alpha(0f).setDuration(300).start()
            binding.bottomGradient.animate().alpha(0f).setDuration(300).start()

            if (binding.fabSave.visibility == View.VISIBLE) {
                binding.fabSave.animate().alpha(0f).setDuration(300).start()
            }

            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        } else {
            // Show UI
            binding.appBarLayout.animate()
                .translationY(0f)
                .setDuration(300)
                .start()

            binding.bottomBar.animate()
                .translationY(0f)
                .setDuration(300)
                .start()

            binding.topGradient.animate().alpha(1f).setDuration(300).start()
            binding.bottomGradient.animate().alpha(1f).setDuration(300).start()

            if (binding.fabSave.visibility == View.VISIBLE) {
                binding.fabSave.animate().alpha(1f).setDuration(300).start()
            }

            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        }
    }

    private fun animateUIEntry() {
        // Animate bottom bar entrance
        binding.bottomBar.translationY = binding.bottomBar.height.toFloat()
        binding.bottomBar.animate()
            .translationY(0f)
            .setDuration(400)
            .setInterpolator(AccelerateDecelerateInterpolator())
            .start()
    }

    private fun getFileSize(size: Long): String {
        if (size <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(size.toDouble()) / log10(1024.0)).toInt()
        return DecimalFormat("#,##0.#").format(size / 1024.0.pow(digitGroups.toDouble())) + " " + units[digitGroups]
    }

    override fun onBackPressed() {
        if (isModified) {
            MaterialAlertDialogBuilder(this)
                .setTitle("Unsaved Changes")
                .setMessage("You have unsaved changes. Do you want to save before leaving?")
                .setPositiveButton("Save") { _, _ ->
                    saveRotatedImage()
                    super.onBackPressed()
                }
                .setNegativeButton("Discard") { _, _ ->
                    super.onBackPressed()
                }
                .setNeutralButton("Cancel", null)
                .show()
        } else {
            super.onBackPressed()
        }
    }
}