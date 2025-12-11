package com.golok.easydownload

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.golok.easydownload.databinding.ActivityVideoPlayerBinding
import java.util.Locale

class VideoPlayerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityVideoPlayerBinding
    private var player: ExoPlayer? = null
    private var playWhenReady = true
    private var currentPosition = 0L

    companion object {
        const val EXTRA_VIDEO_PATH = "video_path"
        const val EXTRA_VIDEO_TITLE = "video_title"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Make fullscreen
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        binding = ActivityVideoPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val videoPath = intent.getStringExtra(EXTRA_VIDEO_PATH)
        val videoTitle = intent.getStringExtra(EXTRA_VIDEO_TITLE) ?: "Video"

        binding.videoTitle.text = videoTitle

        if (videoPath != null) {
            initializePlayer(videoPath)
        } else {
            finish()
        }

        setupControls()
    }

    private fun initializePlayer(videoPath: String) {
        player = ExoPlayer.Builder(this).build().also { exoPlayer ->
            // FIXED: Changed from hplayerView to playerView
            binding.playerView.player = exoPlayer

            val mediaItem = MediaItem.fromUri(Uri.parse(videoPath))
            exoPlayer.setMediaItem(mediaItem)
            exoPlayer.playWhenReady = playWhenReady
            exoPlayer.seekTo(currentPosition)
            exoPlayer.prepare()

            // Listen for player state changes
            exoPlayer.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    updatePlayPauseButton()

                    when (playbackState) {
                        Player.STATE_ENDED -> {
                            // Video ended, show replay
                            exoPlayer.seekTo(0)
                            exoPlayer.pause()
                        }
                        Player.STATE_READY -> {
                            updateDuration()
                        }
                    }
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    updatePlayPauseButton()
                }
            })
        }

        startProgressUpdate()
    }

    private fun setupControls() {
        // Back button
        binding.btnBack.setOnClickListener {
            finish()
        }

        // Play/Pause button
        binding.btnPlayPause.setOnClickListener {
            player?.let {
                if (it.isPlaying) {
                    it.pause()
                } else {
                    it.play()
                }
            }
        }

        // Forward 10s
        binding.btnForward.setOnClickListener {
            player?.let {
                val newPosition = (it.currentPosition + 10000).coerceAtMost(it.duration)
                it.seekTo(newPosition)
            }
        }

        // Rewind 10s
        binding.btnRewind.setOnClickListener {
            player?.let {
                val newPosition = (it.currentPosition - 10000).coerceAtLeast(0)
                it.seekTo(newPosition)
            }
        }

        // SeekBar
        binding.seekBar.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: android.widget.SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    player?.seekTo(progress.toLong())
                }
            }

            override fun onStartTrackingTouch(seekBar: android.widget.SeekBar?) {
                player?.pause()
            }

            override fun onStopTrackingTouch(seekBar: android.widget.SeekBar?) {
                player?.play()
            }
        })

        // Toggle controls visibility
        binding.playerView.setOnClickListener {
            toggleControlsVisibility()
        }
    }

    private fun startProgressUpdate() {
        binding.playerView.post(object : Runnable {
            override fun run() {
                player?.let { player ->
                    if (player.isPlaying) {
                        val currentPos = player.currentPosition
                        val duration = player.duration.coerceAtLeast(1)

                        binding.seekBar.max = duration.toInt()
                        binding.seekBar.progress = currentPos.toInt()

                        binding.currentTime.text = stringForTime(currentPos)
                    }
                }
                binding.playerView.postDelayed(this, 500)
            }
        })
    }

    private fun updateDuration() {
        player?.let {
            val duration = it.duration
            if (duration > 0) {
                binding.totalTime.text = stringForTime(duration)
                binding.seekBar.max = duration.toInt()
            }
        }
    }

    private fun updatePlayPauseButton() {
        player?.let {
            if (it.isPlaying) {
                binding.btnPlayPause.setImageResource(R.drawable.ic_pause)
            } else {
                binding.btnPlayPause.setImageResource(R.drawable.ic_play)
            }
        }
    }

    private fun toggleControlsVisibility() {
        if (binding.controlsContainer.visibility == View.VISIBLE) {
            hideSystemUI()
            binding.controlsContainer.visibility = View.GONE
            binding.topBar.visibility = View.GONE
        } else {
            showSystemUI()
            binding.controlsContainer.visibility = View.VISIBLE
            binding.topBar.visibility = View.VISIBLE
        }
    }

    private fun hideSystemUI() {
        WindowInsetsControllerCompat(window, binding.root).let { controller ->
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun showSystemUI() {
        WindowInsetsControllerCompat(window, binding.root).show(WindowInsetsCompat.Type.systemBars())
    }

    private fun stringForTime(timeMs: Long): String {
        val totalSeconds = timeMs / 1000
        val seconds = totalSeconds % 60
        val minutes = (totalSeconds / 60) % 60
        val hours = totalSeconds / 3600

        return if (hours > 0) {
            String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
        }
    }

    override fun onStart() {
        super.onStart()
        player?.let {
            it.playWhenReady = playWhenReady
            it.seekTo(currentPosition)
        }
    }

    override fun onStop() {
        super.onStop()
        player?.let {
            playWhenReady = it.playWhenReady
            currentPosition = it.currentPosition
            it.pause()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        player?.release()
        player = null
    }
}