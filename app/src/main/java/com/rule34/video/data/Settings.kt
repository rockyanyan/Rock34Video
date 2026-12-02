package com.rule34.video.data

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.PreferenceManager

/**
 * 全局配置。
 *
 * 关键点：rule34video.com 的域名会被部分网络环境污染解析，所以默认内置固定 IP，
 * 通过自定义 DNS 把站点域名解析到该 IP；同时用 SNI 正常完成 TLS 校验。
 */
object Settings {

    private const val KEY_BASE_URL = "base_url"
    private const val KEY_HOST_IP = "host_ip"
    private const val KEY_QUALITY = "quality"
    private const val KEY_DOWNLOAD_PATH = "download_path"
    private const val KEY_ONLY_WIFI = "only_wifi"

    const val DEFAULT_BASE_URL = "https://rule34video.com"
    const val DEFAULT_HOST_IP = "190.115.31.243"

    private lateinit var sp: SharedPreferences

    fun init(context: Context) {
        sp = PreferenceManager.getDefaultSharedPreferences(context)
    }

    /** 站点根地址，不带结尾斜杠。 */
    var baseUrl: String
        get() = sp.getString(KEY_BASE_URL, DEFAULT_BASE_URL).orEmpty().trimEnd('/').ifEmpty { DEFAULT_BASE_URL }
        set(value) = sp.edit().putString(KEY_BASE_URL, value.trim().trimEnd('/')).apply()

    /** 站点固定 IP，为空表示使用系统 DNS。 */
    var hostIp: String
        get() = sp.getString(KEY_HOST_IP, DEFAULT_HOST_IP).orEmpty().trim()
        set(value) = sp.edit().putString(KEY_HOST_IP, value.trim()).apply()

    /** 站点主机名（从 baseUrl 推导）。 */
    val host: String
        get() = runCatching { java.net.URI(baseUrl).host ?: "rule34video.com" }
            .getOrDefault("rule34video.com")

    /** 首选清晰度：720 / 480 / 360。 */
    var quality: String
        get() = sp.getString(KEY_QUALITY, "720").orEmpty()
        set(value) = sp.edit().putString(KEY_QUALITY, value).apply()

    var downloadPath: String
        get() = sp.getString(KEY_DOWNLOAD_PATH, "").orEmpty()
        set(value) = sp.edit().putString(KEY_DOWNLOAD_PATH, value).apply()

    var onlyWifiDownload: Boolean
        get() = sp.getBoolean(KEY_ONLY_WIFI, false)
        set(value) = sp.edit().putBoolean(KEY_ONLY_WIFI, value).apply()

    fun reset() {
        sp.edit()
            .putString(KEY_BASE_URL, DEFAULT_BASE_URL)
            .putString(KEY_HOST_IP, DEFAULT_HOST_IP)
            .putString(KEY_QUALITY, "720")
            .putString(KEY_DOWNLOAD_PATH, "")
            .apply()
    }

    fun absolute(path: String): String = when {
        path.startsWith("http://") || path.startsWith("https://") -> path
        path.startsWith("//") -> "https:$path"
        path.startsWith("/") -> baseUrl + path
        else -> "$baseUrl/$path"
    }
}
