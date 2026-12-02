package com.rule34.video

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.rule34.video.data.Settings
import com.rule34.video.data.net.Http
import com.rule34.video.data.store.FavoriteStore
import com.rule34.video.data.store.HistoryStore
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.io.File

/**
 * 全局 Application：初始化配置、图片加载器、本地存储。
 */
class App : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        instance = this
        Settings.init(this)
        HistoryStore.init(this)
        FavoriteStore.init(this)
    }

    /**
     * Coil 使用与页面抓取相同的 OkHttpClient（自定义 DNS + connection:close），
     * 否则缩略图域名会被污染解析而超时。
     *
     * 该站边缘节点对并发很敏感：一次拉 20 多张封面时会被随机掐断 TLS 连接，
     * 所以给图片单独配一个低并发 Dispatcher，牺牲一点加载速度换成功率。
     */
    override fun newImageLoader(): ImageLoader {
        val dispatcher = Dispatcher().apply {
            maxRequests = 4
            maxRequestsPerHost = 2
        }
        val client: OkHttpClient = Http.client.newBuilder()
            .dispatcher(dispatcher)
            .build()
        return ImageLoader.Builder(this)
            .okHttpClient(client)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "image_cache").absoluteFile)
                    .maxSizeBytes(256L * 1024 * 1024)
                    .build()
            }
            .diskCachePolicy(CachePolicy.ENABLED)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .crossfade(180)
            .build()
    }

    companion object {
        lateinit var instance: App
            private set
    }
}
