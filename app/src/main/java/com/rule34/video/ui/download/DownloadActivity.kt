package com.rule34.video.ui.download

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.rule34.video.R
import com.rule34.video.data.Settings
import com.rule34.video.data.download.DownloadService
import com.rule34.video.data.download.DownloadStore
import com.rule34.video.data.download.DownloadTask
import com.rule34.video.databinding.ActivityDownloadBinding
import com.rule34.video.databinding.ItemDownloadBinding
import java.io.File

/** 下载管理页：进度自动刷新，支持暂停 / 继续 / 重试 / 删除 / 播放。 */
class DownloadActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDownloadBinding
    private lateinit var adapter: DownloadAdapter

    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            reload()
            handler.postDelayed(this, 900)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDownloadBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { finish() }

        DownloadStore.init(this)
        adapter = DownloadAdapter(
            onAction = { task -> onAction(task) },
            onClick = { task -> play(task) },
            onLongClick = { task -> shareFile(task) },
        )
        binding.rvDownloads.layoutManager = LinearLayoutManager(this)
        binding.rvDownloads.adapter = adapter
        reload()
    }

    override fun onResume() {
        super.onResume()
        handler.post(tick)
    }

    override fun onPause() {
        handler.removeCallbacks(tick)
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun reload() {
        val list = DownloadStore.all()
        adapter.submitList(list)
        binding.layoutEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun onAction(task: DownloadTask) {
        when (task.status) {
            DownloadTask.STATUS_DONE -> MaterialAlertDialogBuilder(this)
                .setTitle(task.title)
                .setItems(
                    arrayOf(getString(R.string.download_open), getString(R.string.download_delete))
                ) { _, which ->
                    if (which == 0) play(task) else delete(task)
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()

            DownloadTask.STATUS_FAILED -> MaterialAlertDialogBuilder(this)
                .setTitle(task.title)
                .setItems(
                    arrayOf(getString(R.string.download_retry), getString(R.string.download_delete))
                ) { _, which ->
                    if (which == 0) resume(task) else delete(task)
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()

            DownloadTask.STATUS_PAUSED -> MaterialAlertDialogBuilder(this)
                .setTitle(task.title)
                .setItems(
                    arrayOf(getString(R.string.download_resume), getString(R.string.download_delete))
                ) { _, which ->
                    if (which == 0) resume(task) else delete(task)
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()

            else -> MaterialAlertDialogBuilder(this)
                .setTitle(task.title)
                .setItems(
                    arrayOf(getString(R.string.download_pause), getString(R.string.download_cancel))
                ) { _, which ->
                    if (which == 0) {
                        DownloadService.pause(this, task.id)
                        DownloadStore.upsert(task.copy(status = DownloadTask.STATUS_PAUSED))
                    } else {
                        DownloadService.cancel(this, task.id)
                        DownloadStore.remove(task.id)
                    }
                    reload()
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
    }

    private fun resume(task: DownloadTask) {
        DownloadStore.upsert(task.copy(status = DownloadTask.STATUS_PENDING, error = ""))
        DownloadService.enqueue(this, task.id)
        reload()
    }

    private fun delete(task: DownloadTask) {
        DownloadService.cancel(this, task.id)
        runCatching { File(task.filePath).delete() }
        DownloadStore.remove(task.id)
        reload()
    }

    private fun play(task: DownloadTask) {
        if (task.status != DownloadTask.STATUS_DONE) return
        val file = File(task.filePath)
        if (!file.exists()) {
            Toast.makeText(this, R.string.file_missing, Toast.LENGTH_SHORT).show()
            return
        }
        val uri = androidx.core.content.FileProvider.getUriForFile(
            this, "$packageName.fileprovider", file
        )
        val i = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/mp4")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { startActivity(i) }
            .onFailure { Toast.makeText(this, R.string.no_player, Toast.LENGTH_SHORT).show() }
    }

    private inner class DownloadAdapter(
        private val onAction: (DownloadTask) -> Unit,
        private val onClick: (DownloadTask) -> Unit,
        private val onLongClick: (DownloadTask) -> Unit,
    ) : ListAdapter<DownloadTask, DownloadAdapter.VH>(DIFF) {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
            VH(ItemDownloadBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

        inner class VH(private val b: ItemDownloadBinding) : RecyclerView.ViewHolder(b.root) {
            fun bind(t: DownloadTask) {
                b.tvTitle.text = t.title
                b.tvQuality.text = t.quality
                b.ivCover.load(Settings.absolute(t.cover)) {
                    crossfade(true)
                    placeholder(R.drawable.bg_card)
                    error(R.drawable.ic_broken_image)
                }
                b.progress.progress = t.progress
                b.tvStatus.text = statusText(t)
                b.btnAction.setImageResource(
                    when (t.status) {
                        DownloadTask.STATUS_RUNNING, DownloadTask.STATUS_PENDING -> R.drawable.ic_pause
                        else -> R.drawable.ic_more
                    }
                )
                b.btnAction.setOnClickListener { onAction(t) }
                b.root.setOnClickListener { onClick(t) }
                b.root.setOnLongClickListener {
                    onLongClick(t)
                    true
                }
            }
        }
    }

    /** 长按：把已下载的文件分享出去。 */
    private fun shareFile(task: DownloadTask) {
        if (task.status != DownloadTask.STATUS_DONE) return
        val file = File(task.filePath)
        if (!file.exists()) {
            Toast.makeText(this, R.string.file_missing, Toast.LENGTH_SHORT).show()
            return
        }
        val uri = androidx.core.content.FileProvider.getUriForFile(
            this, "$packageName.fileprovider", file
        )
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { startActivity(Intent.createChooser(i, getString(R.string.action_share))) }
            .onFailure { Toast.makeText(this, R.string.no_player, Toast.LENGTH_SHORT).show() }
    }

    private fun statusText(t: DownloadTask): String = when (t.status) {
        DownloadTask.STATUS_DONE -> getString(
            R.string.download_size_fmt, fmt(t.doneBytes), fmt(t.totalBytes)
        )
        DownloadTask.STATUS_FAILED -> getString(R.string.download_failed) +
            if (t.error.isNotBlank()) " · ${t.error}" else ""
        DownloadTask.STATUS_PAUSED -> getString(R.string.download_paused)
        DownloadTask.STATUS_RUNNING -> getString(
            R.string.download_progress_fmt, t.progress, fmt(t.doneBytes), fmt(t.totalBytes)
        )
        else -> getString(R.string.download_waiting)
    }

    private fun fmt(bytes: Long): String {
        val mb = bytes / 1024.0 / 1024.0
        return if (mb >= 1024) String.format("%.2f GB", mb / 1024) else String.format("%.1f MB", mb)
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<DownloadTask>() {
            override fun areItemsTheSame(a: DownloadTask, b: DownloadTask) = a.id == b.id
            override fun areContentsTheSame(a: DownloadTask, b: DownloadTask) = a == b
        }
    }
}
