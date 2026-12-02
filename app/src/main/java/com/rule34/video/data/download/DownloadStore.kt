package com.rule34.video.data.download

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** 一个下载任务。 */
data class DownloadTask(
    val id: Long,
    val videoId: Long,
    val title: String,
    val cover: String,
    val url: String,
    val quality: String,
    val filePath: String,
    val totalBytes: Long = 0L,
    val doneBytes: Long = 0L,
    val status: Int = STATUS_PENDING,
    val error: String = "",
) {
    val progress: Int
        get() = if (totalBytes <= 0) 0 else ((doneBytes * 100) / totalBytes).toInt().coerceIn(0, 100)

    val isFinished: Boolean get() = status == STATUS_DONE
    val isRunning: Boolean get() = status == STATUS_RUNNING

    companion object {
        const val STATUS_PENDING = 0
        const val STATUS_RUNNING = 1
        const val STATUS_PAUSED = 2
        const val STATUS_DONE = 3
        const val STATUS_FAILED = 4
    }
}

/** 下载任务持久化。 */
object DownloadStore {

    private const val KEY = "tasks_v1"
    private lateinit var sp: SharedPreferences

    fun init(context: Context) {
        sp = context.getSharedPreferences("downloads", Context.MODE_PRIVATE)
    }

    fun all(): List<DownloadTask> {
        val raw = sp.getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                DownloadTask(
                    id = o.optLong("id"),
                    videoId = o.optLong("videoId"),
                    title = o.optString("title"),
                    cover = o.optString("cover"),
                    url = o.optString("url"),
                    quality = o.optString("quality"),
                    filePath = o.optString("filePath"),
                    totalBytes = o.optLong("total"),
                    doneBytes = o.optLong("done"),
                    status = o.optInt("status"),
                    error = o.optString("error"),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun save(tasks: List<DownloadTask>) {
        val arr = JSONArray()
        tasks.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("videoId", t.videoId)
                    put("title", t.title)
                    put("cover", t.cover)
                    put("url", t.url)
                    put("quality", t.quality)
                    put("filePath", t.filePath)
                    put("total", t.totalBytes)
                    put("done", t.doneBytes)
                    put("status", t.status)
                    put("error", t.error)
                }
            )
        }
        sp.edit().putString(KEY, arr.toString()).apply()
    }

    fun upsert(task: DownloadTask) {
        val list = all().toMutableList()
        val idx = list.indexOfFirst { it.id == task.id }
        if (idx >= 0) list[idx] = task else list.add(0, task)
        save(list)
    }

    fun remove(id: Long) = save(all().filterNot { it.id == id })

    fun clearFinished() = save(all().filterNot { it.isFinished })
}
