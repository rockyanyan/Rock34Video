package com.rule34.video

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.drawable.BitmapDrawable
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import com.rule34.video.data.Settings
import com.rule34.video.data.download.DownloadStore
import com.rule34.video.data.download.DownloadTask
import com.rule34.video.ui.MainActivity
import com.rule34.video.ui.download.DownloadActivity
import com.rule34.video.ui.settings.SettingsActivity
import com.rule34.video.ui.video.VideoDetailActivity
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * 用 Robolectric 的原生图形模式把真实布局渲染成 PNG，用于 README 截图。
 *
 * 这不是"画个示意图"：它启动真正的 Activity、跑真正的网络请求与解析、
 * 走真正的 View 测量/布局/绘制，只是把输出落成文件而已。
 *
 * 运行：gradlew :app:testDebugUnitTest --tests "com.rule34.video.ScreenshotTest"
 * 产物：E:\rule34\_work\shots\out\*.png
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class ScreenshotTest {

    private val outDir = File("E:/rule34/_work/shots/out")
    private val coverDir = File("E:/rule34/_work/shots/covers")

    @Before
    fun setUp() {
        Settings.init(ApplicationProvider.getApplicationContext())
        DownloadStore.init(ApplicationProvider.getApplicationContext())
        outDir.mkdirs()
    }

    private fun covers(): List<Bitmap> =
        (coverDir.listFiles() ?: emptyArray())
            .filter { it.extension.equals("jpg", true) && it.length() > 800 }
            .sortedBy { it.name }
            .mapNotNull { runCatching { BitmapFactory.decodeFile(it.absolutePath) }.getOrNull() }

    /** 把封面 ImageView 填上真实封面（center-crop + 轻微马赛克），让截图看起来是完整加载后的状态。 */
    private fun fillImages(root: View, pool: List<Bitmap>) {
        if (pool.isEmpty()) return
        var i = 0
        fun walk(v: View) {
            if (v is ImageView && v.id == R.id.iv_cover && v.visibility == View.VISIBLE &&
                v.width > 8 && v.height > 8
            ) {
                val src = pool[i++ % pool.size]
                v.setImageDrawable(BitmapDrawable(v.resources, centerCrop(src, v.width, v.height)))
            }
            if (v is ViewGroup) for (k in 0 until v.childCount) walk(v.getChildAt(k))
        }
        walk(root)
    }

    /** 缩到很小再放大 = 马赛克。block 越大越糊。 */
    private fun pixelate(src: Bitmap, block: Int): Bitmap {
        val w = maxOf(1, src.width / block)
        val h = maxOf(1, src.height / block)
        val small = Bitmap.createScaledBitmap(src, w, h, false)
        val out = Bitmap.createScaledBitmap(small, src.width, src.height, false)
        if (small !== out) small.recycle()
        return out
    }

    private fun centerCrop(src: Bitmap, w: Int, h: Int): Bitmap {
        val cropped = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(cropped)
        c.drawColor(Color.parseColor("#1E222B"))
        val scale = maxOf(w.toFloat() / src.width, h.toFloat() / src.height)
        val m = Matrix().apply {
            postScale(scale, scale)
            postTranslate((w - src.width * scale) / 2f, (h - src.height * scale) / 2f)
        }
        c.drawBitmap(src, m, null)
        // 轻微打码：24px 一块，保留构图但看不清细节
        val safe = pixelate(cropped, 24)
        if (safe !== cropped) cropped.recycle()
        return safe
    }

    private fun idle(times: Int = 12, sleepMs: Long = 100) {
        repeat(times) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(sleepMs)
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    /**
     * 站点很慢（单页 200KB，还经常被掐连接重试），固定次数的 idle 往往等不到数据回来。
     * 这里轮询到条件满足或超时为止。
     */
    private fun waitUntil(tag: String, timeoutMs: Long = 60_000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            if (runCatching(condition).getOrDefault(false)) return
            Thread.sleep(150)
        }
        println("WAIT TIMEOUT [$tag]")
    }

    /**
     * 判断"内容已经加载"。
     * 注意不能笼统地找 RecyclerView：抽屉里的 NavigationView 自带一个满员的 RecyclerView，
     * 会让条件立刻为真，截到空白页。这里只认内容区的 id。
     */
    private fun hasItems(root: View, vararg ids: Int): Boolean {
        var found = false
        fun walk(v: View) {
            if (found) return
            if (v is RecyclerView && ids.contains(v.id) && v.adapter != null && v.adapter!!.itemCount > 0) {
                found = true
                return
            }
            if (v is ViewGroup) for (k in 0 until v.childCount) walk(v.getChildAt(k))
        }
        walk(root)
        return found
    }

    private fun dumpState(root: View, tag: String) {
        val sb = StringBuilder("STATE[$tag] ")
        fun walk(v: View) {
            if (v is RecyclerView) sb.append("RV#").append(v.id).append('=').append(v.adapter?.itemCount).append(' ')
            if (v is android.widget.TextView && v.text.isNotEmpty()) {
                sb.append('"').append(v.text.take(24)).append("\" ")
            }
            if (v is ViewGroup) for (k in 0 until v.childCount) walk(v.getChildAt(k))
        }
        walk(root)
        println(sb.toString().take(600))
    }

    private fun layoutPass(root: View, w: Int = 1080, h: Int = 2340) {
        root.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, w, h)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun shoot(activity: Activity, name: String) {
        val root = activity.window.decorView
        val w = 1080
        val h = 2340
        layoutPass(root, w, h)
        fillImages(root, covers())
        layoutPass(root, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        val file = File(outDir, "$name.png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("SHOT $name -> ${file.absolutePath} ${file.length()} bytes")
    }

    @Test
    fun home() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        waitUntil("home") { hasItems(a.window.decorView, R.id.rv_videos) }
        idle(20)
        dumpState(a.window.decorView, "home")
        shoot(a, "01_home")
    }

    /** 抽屉展开态：验证 nav_header 里的头像与品牌名排版。 */
    @Test
    fun drawer() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        waitUntil("drawer") { hasItems(a.window.decorView, R.id.rv_videos) }
        idle(10)
        val dl = a.findViewById<androidx.drawerlayout.widget.DrawerLayout>(R.id.drawer_layout)
        // animate=false：截图时没有真实时间轴，带动画打开会停在起始位置，抽不出抽屉。
        dl.openDrawer(androidx.core.view.GravityCompat.START, false)
        idle(10)
        shoot(a, "04_drawer")
    }

    @Test
    fun latest() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle()
        runCatching {
            val mtd = MainActivity::class.java.getDeclaredMethod("select", Int::class.java)
            mtd.isAccessible = true
            mtd.invoke(a, R.id.nav_latest)
        }
        waitUntil("latest") { hasItems(a.window.decorView, R.id.rv_videos) }
        idle(20)
        dumpState(a.window.decorView, "latest")
        shoot(a, "02_latest")
    }

    @Test
    fun detail() {
        // 站点边缘节点经常掐连接，详情页偶尔会解析失败（标题为空）。
        // 这里最多重开 3 次 Activity，直到拿到有标题的完整页面。
        for (attempt in 0 until 3) {
            val intent = VideoDetailActivity.intent(
                ApplicationProvider.getApplicationContext(),
                "https://rule34video.com/video/4756745/x/"
            )
            val a = Robolectric.buildActivity(VideoDetailActivity::class.java, intent).setup().get()
            waitUntil("detail#$attempt", timeoutMs = 90_000) { detailTitle(a).isNotBlank() }
            idle(20)
            dumpState(a.window.decorView, "detail")
            if (detailTitle(a).isNotBlank()) {
                shoot(a, "03_detail")
                return
            }
            runCatching { a.finish() }
        }
    }

    /**
     * 只取详情页顶部的标题。不能用 tv_title 全局找——相关视频条目
     * (item_video_small.xml) 也用这个 id，会造成"标题已加载"的假阳性。
     */
    private fun detailTitle(a: Activity): String = runCatching {
        val bf = a.javaClass.getDeclaredField("binding").apply { isAccessible = true }
        val binding = bf.get(a)
        val tf = binding.javaClass.getDeclaredField("tvTitle").apply { isAccessible = true }
        ((tf.get(binding) as? android.widget.TextView)?.text ?: "").toString()
    }.getOrDefault("")

    @Test
    fun settings() {
        val a = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        idle(10)
        shoot(a, "05_settings")
    }

    @Test
    fun downloads() {
        // 造几条不同状态的下载任务，截图才有内容可看
        val demo = listOf(
            DownloadTask(
                id = 1L, videoId = 4756745L, title = "Quarian's Den",
                cover = "", url = "https://rule34video.com/v.mp4", quality = "720p",
                filePath = "/storage/emulated/0/Movies/Rule34/quarians_den_720p.mp4",
                totalBytes = 734_003_200L, doneBytes = 734_003_200L,
                status = DownloadTask.STATUS_DONE,
            ),
            DownloadTask(
                id = 2L, videoId = 4757003L, title = "Vocaloid Party",
                cover = "", url = "https://rule34video.com/v.mp4", quality = "1080p",
                filePath = "/storage/emulated/0/Movies/Rule34/vocaloid_party_1080p.mp4",
                totalBytes = 1_288_490_188L, doneBytes = 611_240_000L,
                status = DownloadTask.STATUS_RUNNING,
            ),
            DownloadTask(
                id = 3L, videoId = 4757011L, title = "Lynae x Futa Carlotta sex video (wuwa)",
                cover = "", url = "https://rule34video.com/v.mp4", quality = "480p",
                filePath = "/storage/emulated/0/Movies/Rule34/lynae_480p.mp4",
                totalBytes = 251_658_240L, doneBytes = 88_080_384L,
                status = DownloadTask.STATUS_PAUSED,
            ),
        )
        demo.forEach { DownloadStore.upsert(it) }
        val a = Robolectric.buildActivity(DownloadActivity::class.java).setup().get()
        idle(10)
        shoot(a, "06_downloads")
    }
}
