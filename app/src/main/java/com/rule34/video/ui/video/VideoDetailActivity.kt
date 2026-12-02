package com.rule34.video.ui.video

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil.load
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.rule34.video.R
import com.rule34.video.data.Repository
import com.rule34.video.data.Settings
import com.rule34.video.data.download.DownloadService
import com.rule34.video.data.download.DownloadStore
import com.rule34.video.data.download.DownloadTask
import com.rule34.video.data.model.VideoCard
import com.rule34.video.data.model.VideoDetail
import com.rule34.video.data.store.FavoriteStore
import com.rule34.video.data.store.HistoryStore
import com.rule34.video.databinding.ActivityVideoDetailBinding
import com.rule34.video.ui.adapter.SmallVideoAdapter
import com.rule34.video.ui.common.ChipStyle
import com.rule34.video.ui.common.VideoListActivity
import com.rule34.video.ui.common.VideoListFragment
import com.rule34.video.ui.player.PlayerActivity
import kotlinx.coroutines.launch
import java.io.File

/** 视频详情页：封面 + 元信息 + 播放/收藏/下载 + 标签 + 相关视频。 */
class VideoDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityVideoDetailBinding
    private lateinit var relatedAdapter: SmallVideoAdapter
    private var detail: VideoDetail? = null
    private var url: String = ""
    private var embedPlayer: ExoPlayer? = null
    private var currentVideoUrl: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityVideoDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { finish() }

        url = intent.getStringExtra(EXTRA_URL).orEmpty()

        relatedAdapter = SmallVideoAdapter { card ->
            startActivity(intent(this, card.url))
        }
        binding.rvRelated.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.rvRelated.adapter = relatedAdapter

        binding.btnPlay.setOnClickListener { embedOrFullscreen() }
        binding.ivCover.setOnClickListener { embedOrFullscreen() }
        binding.btnFullscreenEmbed.setOnClickListener { openFullscreen() }
        binding.btnFavorite.setOnClickListener { toggleFavorite() }
        binding.btnDownload.setOnClickListener { chooseQuality() }
        binding.btnShare.setOnClickListener { share() }
        binding.refresh.setOnRefreshListener { load() }

        load()
    }

    private fun load() {
        lifecycleScope.launch {
            // 站点边缘节点会随机掐断 TLS 连接，Fetcher/Http 层已经重试，
            // 这里再兜底 2 次，避免详情页整页空白。
            var d: VideoDetail? = null
            for (attempt in 0 until 3) {
                d = runCatching { Repository.detail(url) }.getOrNull()
                if (d != null) break
                if (attempt < 2) kotlinx.coroutines.delay(800L * (attempt + 1))
            }
            if (d != null) {
                detail = d
                bind(d!!)
                HistoryStore.add(d!!.toCard())
            } else {
                Toast.makeText(this@VideoDetailActivity, R.string.error_network, Toast.LENGTH_LONG)
                    .show()
            }
            binding.progress.visibility = View.GONE
            binding.refresh.isRefreshing = false
            // 站点的边缘节点会对并发请求做限流，详情和相关视频必须串行拉取，
            // 否则经常出现"相关视频加载成功、详情却被掐断"的情况。
            runCatching { Repository.related(url) }
                .onSuccess { list -> relatedAdapter.submitList(list) }
        }
    }

    private fun bind(d: VideoDetail) {
        binding.toolbar.title = ""
        binding.tvTitle.text = d.title
        binding.tvViews.text = d.views
        binding.tvRating.text = d.rating
        binding.tvAdded.text = d.added
        binding.tvDuration.text = d.duration
        binding.ivCover.load(d.cover)

        binding.tvUploader.text =
            if (d.uploader != null) "${getString(R.string.uploaded_by)}  ${d.uploader.name}" else ""
        binding.tvUploader.visibility = if (d.uploader != null) View.VISIBLE else View.GONE

        binding.chipCategories.removeAllViews()
        d.categories.forEach { item ->
            binding.chipCategories.addView(makeChip(item.name) {
                openList(item.name, VideoListFragment.KIND_CATEGORY, item.url)
            })
        }
        binding.chipCategories.visibility =
            if (d.categories.isEmpty()) View.GONE else View.VISIBLE

        binding.chipTags.removeAllViews()
        (d.characters + d.tags).distinctBy { it.url }.forEach { item ->
            binding.chipTags.addView(makeChip(item.name) {
                openList(item.name, VideoListFragment.KIND_TAG, item.url)
            })
        }
        binding.chipTags.visibility = if (d.tags.isEmpty() && d.characters.isEmpty()) View.GONE else View.VISIBLE

        if (d.description.isNotBlank()) {
            binding.tvDesc.text = d.description
            binding.tvDesc.visibility = View.VISIBLE
        }

        updateFavoriteIcon()
    }

    private fun makeChip(text: String, onClick: () -> Unit): Chip =
        ChipStyle.simple(this, text, onClick)

    private fun openList(title: String, kind: String, key: String) {
        startActivity(VideoListActivity.intent(this, title, kind, key))
    }

    /** 点击封面/播放键：若已有内嵌播放器则控制播放暂停；否则在页内开始播放。 */
    private fun embedOrFullscreen() {
        if (embedPlayer != null) {
            if (embedPlayer!!.isPlaying) embedPlayer!!.pause() else embedPlayer!!.play()
            return
        }
        val d = detail ?: return
        val quality = pick(d, Settings.quality)
        if (quality == null) {
            Toast.makeText(this, R.string.no_video_source, Toast.LENGTH_SHORT).show()
            return
        }
        currentVideoUrl = quality.url
        startEmbedded(quality.url)
    }

    /** 在详情页内嵌播放，不跳转全屏。 */
    private fun startEmbedded(videoUrl: String) {
        val exo = com.rule34.video.ui.player.PlayerFactory.build(this, videoUrl)
        embedPlayer = exo
        binding.playerView.player = exo
        binding.playerView.visibility = View.VISIBLE
        binding.ivCover.visibility = View.GONE
        binding.coverScrim.visibility = View.GONE
        binding.btnPlay.visibility = View.GONE
        binding.btnFullscreenEmbed.visibility = View.VISIBLE
        exo.addListener(object : Player.Listener {
            override fun onRenderedFirstFrame() {
                binding.tvDuration.visibility = View.GONE
            }
        })
        exo.prepare()
        exo.playWhenReady = true
    }

    /** 用当前清晰度打开全屏播放器。 */
    private fun openFullscreen() {
        val d = detail ?: return
        if (currentVideoUrl.isEmpty()) {
            val quality = pick(d, Settings.quality) ?: return
            currentVideoUrl = quality.url
        }
        // 保存内嵌播放进度，全屏接续
        val pos = embedPlayer?.currentPosition ?: 0L
        embedPlayer?.pause()
        startActivity(
            PlayerActivity.intent(this, d.title, currentVideoUrl, d.url.ifEmpty { url })
                .putExtra(EXTRA_START_POSITION, pos)
        )
    }

    private fun releaseEmbedded() {
        binding.playerView.player = null
        embedPlayer?.release()
        embedPlayer = null
    }

    override fun onPause() {
        super.onPause()
        embedPlayer?.pause()
    }

    override fun onDestroy() {
        releaseEmbedded()
        super.onDestroy()
    }

    private fun pick(d: VideoDetail, preferred: String): com.rule34.video.data.model.VideoQuality? {
        val want = preferred.filter { it.isDigit() }.toIntOrNull() ?: 720
        return d.qualities.minByOrNull { kotlin.math.abs(it.height - want) }
            ?: d.qualities.firstOrNull()
    }

    private fun chooseQuality() {
        val d = detail ?: return
        if (d.qualities.isEmpty()) {
            Toast.makeText(this, R.string.no_video_source, Toast.LENGTH_SHORT).show()
            return
        }
        val labels = d.qualities.map { it.label }.toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.download_choose)
            .setItems(labels) { _, which -> startDownload(d, which) }
            .show()
    }

    private fun startDownload(d: VideoDetail, index: Int) {
        val q = d.qualities[index]
        val dir = downloadDir()
        dir.mkdirs()
        val name = sanitize(d.title) + "_" + q.label + ".mp4"
        val file = File(dir, name)
        val task = DownloadTask(
            id = System.currentTimeMillis(),
            videoId = d.id,
            title = d.title,
            cover = d.cover,
            url = q.url,
            quality = q.label,
            filePath = file.absolutePath,
        )
        DownloadStore.init(this)
        DownloadStore.upsert(task)
        DownloadService.enqueue(this, task.id)
        Toast.makeText(this, R.string.download_started, Toast.LENGTH_SHORT).show()
    }

    private fun downloadDir(): File {
        val custom = Settings.downloadPath
        return if (custom.isNotEmpty()) File(custom)
        else File(getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES) ?: filesDir, "Rule34")
    }

    private fun sanitize(name: String): String =
        name.replace(Regex("[\\\\/:*?\"<>|\\n\\r]"), "_").take(80).trim().ifEmpty { "video" }

    private fun toggleFavorite() {
        val d = detail ?: return
        val added = FavoriteStore.toggle(d.toCard())
        updateFavoriteIcon()
        Toast.makeText(
            this,
            if (added) R.string.favorite_added else R.string.favorite_removed,
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun updateFavoriteIcon() {
        val d = detail ?: return
        val fav = FavoriteStore.contains(d.id)
        binding.btnFavorite.setIconResource(
            if (fav) R.drawable.ic_favorite else R.drawable.ic_favorite_border
        )
        binding.btnFavorite.text = if (fav) {
            getString(R.string.action_favorited)
        } else {
            getString(R.string.action_favorite)
        }
    }

    private fun share() {
        val d = detail ?: return
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, d.title)
            putExtra(Intent.EXTRA_TEXT, d.url.ifEmpty { url })
        }
        startActivity(Intent.createChooser(share, getString(R.string.action_share)))
    }

    private fun VideoDetail.toCard(): VideoCard = VideoCard(
        id = id,
        url = url.ifEmpty { this@VideoDetailActivity.url },
        title = title,
        cover = cover,
        preview = previewMp4,
        duration = duration,
        views = views,
        rating = rating,
        added = added,
        comments = "",
        isHd = qualities.any { it.isHd },
    )

    companion object {
        private const val EXTRA_URL = "url"
        const val EXTRA_START_POSITION = "start_position"

        fun intent(context: Context, url: String): Intent =
            Intent(context, VideoDetailActivity::class.java).putExtra(EXTRA_URL, url)
    }
}
