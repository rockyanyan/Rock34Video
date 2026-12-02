package com.rule34.video.data.store

import android.content.Context
import android.content.SharedPreferences
import com.rule34.video.data.model.VideoCard
import org.json.JSONArray
import org.json.JSONObject

/** 观看历史（本地）。 */
object HistoryStore {

    private const val KEY = "history_v1"
    private const val MAX = 200
    private lateinit var sp: SharedPreferences

    fun init(context: Context) {
        sp = context.getSharedPreferences("history", Context.MODE_PRIVATE)
    }

    fun all(): List<VideoCard> {
        val raw = sp.getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i)
                VideoCard(
                    id = o.optLong("id"),
                    url = o.optString("url"),
                    title = o.optString("title"),
                    cover = o.optString("cover"),
                    preview = o.optString("preview"),
                    duration = o.optString("duration"),
                    views = o.optString("views"),
                    rating = o.optString("rating"),
                    added = o.optString("added"),
                    comments = o.optString("comments"),
                    isHd = o.optBoolean("hd"),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun add(card: VideoCard) {
        val list = all().filterNot { it.id == card.id }
        val next = (listOf(card) + list).take(MAX)
        save(next)
    }

    fun remove(id: Long) {
        save(all().filterNot { it.id == id })
    }

    fun clear() {
        sp.edit().remove(KEY).apply()
    }

    private fun save(list: List<VideoCard>) {
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("url", c.url)
                    put("title", c.title)
                    put("cover", c.cover)
                    put("preview", c.preview)
                    put("duration", c.duration)
                    put("views", c.views)
                    put("rating", c.rating)
                    put("added", c.added)
                    put("comments", c.comments)
                    put("hd", c.isHd)
                }
            )
        }
        sp.edit().putString(KEY, arr.toString()).apply()
    }
}
