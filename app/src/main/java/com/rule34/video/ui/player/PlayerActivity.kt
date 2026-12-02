package com.rule34.video.ui.player

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.rule34.video.R
import com.rule34.video.data.Settings
import com.rule34.video.data.net.Http
import com.rule34.video.databinding.ActivityPlayerBinding

/**
 * 播放器：ExoPlayer + 自定义 HTTP 数据源（复用站点的 DNS 固定与 UA/Referer 策略）。
 */
class PlayerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPlayerBinding
    private var player: ExoPlayer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        val videoUrl = intent.getStringExtra(EXTRA_URL).orEmpty()
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        if (videoUrl.isEmpty()) {
            showError(getString(R.string.no_video_source))
            return
        }

        val exo = buildPlayer(videoUrl, title)
        player = exo
        binding.playerView.player = exo
        exo.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                binding.progress.visibility =
                    if (state == Player.STATE_BUFFERING) View.VISIBLE else View.GONE
                if (state == Player.STATE_ENDED) finish()
            }

            override fun onPlayerError(error: PlaybackException) {
                showError(getString(R.string.play_error) + "\n" + error.errorCodeName)
            }
        })
        exo.prepare()
        exo.playWhenReady = true
    }

    private fun buildPlayer(url: String, title: String): ExoPlayer {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(Http.USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(20_000)
            .setReadTimeoutMs(30_000)
            .setDefaultRequestProperties(
                mapOf(
                    "Referer" to Settings.baseUrl + "/",
                    "Accept" to "*/*",
                )
            )

        val dataSourceFactory = DefaultDataSource.Factory(this, httpFactory)
        return ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(url))
                repeatMode = Player.REPEAT_MODE_OFF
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
        private const val EXTRA_PREVIEW = "preview"
        private const val EXTRA_COVER = "cover"

        fun intent(context: Context, title: String, url: String, preview: String, cover: String): Intent =
            Intent(context, PlayerActivity::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_URL, url)
                putExtra(EXTRA_PREVIEW, preview)
                putExtra(EXTRA_COVER, cover)
            }
    }
}
