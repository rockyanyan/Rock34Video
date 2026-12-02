package com.rule34.video.data.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.rule34.video.R
import com.rule34.video.data.Settings
import com.rule34.video.data.net.Http
import com.rule34.video.ui.download.DownloadActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile

/**
 * 前台下载服务：支持断点续传（HTTP Range），一次只跑一个任务，其余排队。
 */
class DownloadService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var worker: Job? = null
    private val queue = ArrayDeque<Long>()
    /** 用户点了暂停 / 取消的任务 id，用来中断正在写入的循环。 */
    private val pausedIds = java.util.Collections.synchronizedSet(mutableSetOf<Long>())
    private val cancelledIds = java.util.Collections.synchronizedSet(mutableSetOf<Long>())
    @Volatile private var currentTaskId: Long = -1L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        DownloadStore.init(this)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_ENQUEUE -> {
                val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
                if (taskId > 0) enqueue(taskId)
            }
            ACTION_PAUSE -> {
                val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
                pause(taskId)
            }
            ACTION_CANCEL -> {
                val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
                cancelTask(taskId)
            }
        }
        return START_STICKY
    }

    private fun enqueue(taskId: Long) {
        pausedIds.remove(taskId)
        cancelledIds.remove(taskId)
        if (!queue.contains(taskId)) queue.addLast(taskId)
        startForegroundCompat()
        if (worker?.isActive != true) worker = scope.launch { drain() }
    }

    private suspend fun drain() {
        while (queue.isNotEmpty()) {
            val id = queue.removeFirst()
            val task = DownloadStore.all().firstOrNull { it.id == id } ?: continue
            if (task.isFinished) continue
            if (pausedIds.contains(id) || cancelledIds.contains(id)) continue
            currentTaskId = id
            runCatching { download(task) }
            currentTaskId = -1L
        }
        stopSelf()
    }

    private fun pause(taskId: Long) {
        pausedIds.add(taskId)
        queue.remove(taskId)
        val t = DownloadStore.all().firstOrNull { it.id == taskId } ?: return
        DownloadStore.upsert(t.copy(status = DownloadTask.STATUS_PAUSED))
        if (queue.isEmpty() && currentTaskId != taskId) {
            worker?.cancel()
            worker = null
            stopSelf()
        }
    }

    private fun cancelTask(taskId: Long) {
        cancelledIds.add(taskId)
        queue.remove(taskId)
        DownloadStore.remove(taskId)
    }

    private suspend fun download(task: DownloadTask) {
        val dir = downloadDir()
        dir.mkdirs()
        val target = File(task.filePath)
        var done = if (target.exists()) target.length() else 0L
        DownloadStore.upsert(task.copy(status = DownloadTask.STATUS_RUNNING, doneBytes = done))

        val requestBuilder = Request.Builder()
            .url(task.url)
            .get()
            .apply { Http.mediaHeaders(Settings.baseUrl).forEach { (k, v) -> header(k, v) } }
        if (done > 0) requestBuilder.header("Range", "bytes=$done-")

        try {
            Http.client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val body = response.body ?: error("empty body")
                val len = body.contentLength()
                val total = if (len > 0) done + len else 0L
                var written = done
                var lastNotify = 0L
                body.byteStream().use { input ->
                    RandomAccessFile(target, "rw").use { out ->
                        out.seek(done)
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            // 用户暂停或取消时立即跳出写入循环
                            if (pausedIds.contains(task.id) || cancelledIds.contains(task.id)) break
                            val n = input.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            written += n
                            if (System.currentTimeMillis() - lastNotify > 800) {
                                lastNotify = System.currentTimeMillis()
                                DownloadStore.upsert(
                                    task.copy(
                                        status = DownloadTask.STATUS_RUNNING,
                                        totalBytes = total,
                                        doneBytes = written,
                                    )
                                )
                                notifyProgress(task.title, written, total)
                            }
                        }
                    }
                }
                if (cancelledIds.contains(task.id)) {
                    runCatching { target.delete() }
                    return
                }
                if (pausedIds.contains(task.id)) {
                    DownloadStore.upsert(
                        task.copy(
                            status = DownloadTask.STATUS_PAUSED,
                            totalBytes = if (total > 0) total else written,
                            doneBytes = written,
                        )
                    )
                    return
                }
                DownloadStore.upsert(
                    task.copy(
                        status = DownloadTask.STATUS_DONE,
                        totalBytes = if (total > 0) total else written,
                        doneBytes = written,
                    )
                )
                notifyDone(task.title)
            }
        } catch (e: Exception) {
            if (cancelledIds.contains(task.id)) return
            val now = DownloadStore.all().firstOrNull { it.id == task.id }
            if (now != null && now.status != DownloadTask.STATUS_PAUSED && !pausedIds.contains(task.id)) {
                DownloadStore.upsert(
                    task.copy(
                        status = DownloadTask.STATUS_FAILED,
                        doneBytes = if (target.exists()) target.length() else 0L,
                        error = e.message.orEmpty(),
                    )
                )
            }
        }
        delay(120)
    }

    private fun downloadDir(): File {
        val custom = Settings.downloadPath
        return if (custom.isNotEmpty()) File(custom)
        else File(
            getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: filesDir,
            "Rule34"
        )
    }

    // ------------------------------------------------------------ 通知

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID, "Downloads", NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    private fun startForegroundCompat() {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.download_running))
            .setSmallIcon(R.drawable.ic_download)
            .setOngoing(true)
            .setProgress(0, 0, true)
            .build()
        startForeground(NOTIFY_ID, notification)
    }

    private fun notifyProgress(title: String, done: Long, total: Long) {
        val percent = if (total > 0) ((done * 100) / total).toInt() else 0
        val n = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title.take(40))
            .setContentText(if (total > 0) "$percent%  ${fmt(done)} / ${fmt(total)}" else fmt(done))
            .setSmallIcon(R.drawable.ic_download)
            .setOngoing(true)
            .setProgress(100, percent, total <= 0)
            .setContentIntent(contentIntent())
            .build()
        getSystemService(NotificationManager::class.java).notify(NOTIFY_ID, n)
    }

    private fun notifyDone(title: String) {
        val n = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.download_done))
            .setContentText(title.take(60))
            .setSmallIcon(R.drawable.ic_check)
            .setAutoCancel(true)
            .setContentIntent(contentIntent())
            .build()
        getSystemService(NotificationManager::class.java).notify(NOTIFY_ID + 1, n)
    }

    private fun contentIntent(): PendingIntent {
        val intent = Intent(this, DownloadActivity::class.java)
        return PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun fmt(bytes: Long): String {
        val mb = bytes / 1024.0 / 1024.0
        return if (mb >= 1024) String.format("%.2f GB", mb / 1024) else String.format("%.1f MB", mb)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "download"
        private const val NOTIFY_ID = 1001
        const val ACTION_ENQUEUE = "com.rule34.video.ENQUEUE"
        const val ACTION_PAUSE = "com.rule34.video.PAUSE"
        const val ACTION_CANCEL = "com.rule34.video.CANCEL"
        const val EXTRA_TASK_ID = "task_id"

        fun enqueue(context: Context, taskId: Long) {
            val i = Intent(context, DownloadService::class.java).apply {
                action = ACTION_ENQUEUE
                putExtra(EXTRA_TASK_ID, taskId)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(i)
            else context.startService(i)
        }

        fun pause(context: Context, taskId: Long) {
            context.startService(
                Intent(context, DownloadService::class.java).apply {
                    action = ACTION_PAUSE
                    putExtra(EXTRA_TASK_ID, taskId)
                }
            )
        }

        fun cancel(context: Context, taskId: Long) {
            context.startService(
                Intent(context, DownloadService::class.java).apply {
                    action = ACTION_CANCEL
                    putExtra(EXTRA_TASK_ID, taskId)
                }
            )
        }
    }
}
