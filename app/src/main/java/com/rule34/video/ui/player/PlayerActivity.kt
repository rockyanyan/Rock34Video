package com.rule34.video.ui.player

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.SeekBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.rule34.video.R
import com.rule34.video.databinding.ActivityPlayerBinding

/**
 * 全屏播放器：ExoPlayer + 默认控制器（播放/暂停/进度/快进快退/时间），
 * 顶部叠加返回、横竖屏切换、浏览器打开；右上叠加音量条。
 */
class PlayerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPlayerBinding
    private var player: ExoPlayer? = null
    private var pageUrl: String = ""
    private var isLandscape = true
    private var volumeBeforeMute = 1f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        applyOrientation(true)

        val videoUrl = intent.getStringExtra(EXTRA_URL).orEmpty()
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        pageUrl = intent.getStringExtra(EXTRA_PAGE_URL).orEmpty()
        val startPosition = intent.getLongExtra(EXTRA_START_POSITION, 0L)
        binding.tvTitle.text = title

        if (videoUrl.isEmpty()) {
            showError(getString(R.string.no_video_source))
            return
        }

        val exo = PlayerFactory.build(this, videoUrl)
        player = exo
        binding.playerView.player = exo
        setupVolume(exo)
        exo.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                binding.progress.visibility =
                    if (state == Player.STATE_BUFFERING) View.VISIBLE else View.GONE
            }

            override fun onPlayerError(error: PlaybackException) {
                showError(getString(R.string.play_error) + "\n" + error.errorCodeName)
            }
        })
        exo.prepare()
        if (startPosition > 0L) exo.seekTo(startPosition)
        exo.playWhenReady = true

        binding.btnBack.setOnClickListener { finish() }
        binding.btnRotate.setOnClickListener {
            isLandscape = !isLandscape
            applyOrientation(isLandscape)
        }
        binding.btnBrowser.setOnClickListener { openInBrowser() }
    }

    private fun applyOrientation(landscape: Boolean) {
        requestedOrientation = if (landscape)
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        else
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
    }

    private fun setupVolume(exo: ExoPlayer) {
        val am = getSystemService(AUDIO_SERVICE) as android.media.AudioManager
        val max = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
        volumeBeforeMute = 1f

        binding.seekVolume.max = max
        binding.seekVolume.progress = am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
        updateMuteIcon(am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) == 0)

        binding.seekVolume.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                am.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, progress, 0)
                if (progress > 0) volumeBeforeMute = progress.toFloat() / max
                updateMuteIcon(progress == 0)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        binding.btnMute.setOnClickListener {
            val current = am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
            if (current > 0) {
                volumeBeforeMute = current.toFloat() / max
                am.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, 0, 0)
                updateMuteIcon(true)
            } else {
                val restore = (volumeBeforeMute * max).toInt().coerceAtLeast(1)
                am.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, restore, 0)
                updateMuteIcon(false)
            }
            binding.seekVolume.progress =
                am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
        }
    }

    private fun updateMuteIcon(muted: Boolean) {
        binding.btnMute.setImageResource(
            if (muted) R.drawable.ic_volume_off else R.drawable.ic_volume_up
        )
        binding.btnMute.contentDescription =
            getString(if (muted) R.string.action_unmute else R.string.action_mute)
    }

    private fun openInBrowser() {
        val target = pageUrl.ifEmpty {
            Toast.makeText(this, R.string.open_url_failed, Toast.LENGTH_SHORT).show()
            return
        }
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
        }.onFailure {
            Toast.makeText(this, R.string.open_url_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun showError(text: String) {
        binding.progress.visibility = View.GONE
        binding.tvError.visibility = View.VISIBLE
        binding.tvError.text = text
    }

    override fun onPause() {
        super.onPause()
        player?.pause()
    }

    override fun onDestroy() {
        player?.release()
        player = null
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_URL = "url"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_PAGE_URL = "page_url"
        const val EXTRA_START_POSITION = "start_position"

        fun intent(
            context: Context,
            title: String,
            url: String,
            pageUrl: String,
        ): Intent = Intent(context, PlayerActivity::class.java).apply {
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_URL, url)
            putExtra(EXTRA_PAGE_URL, pageUrl)
        }
    }
}
