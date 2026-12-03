package com.rule34.video

import android.app.Activity
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.rule34.video.data.Settings
import com.rule34.video.data.download.DownloadStore
import com.rule34.video.data.store.FavoriteStore
import com.rule34.video.data.store.HistoryStore
import com.rule34.video.ui.MainActivity
import com.rule34.video.ui.download.DownloadActivity
import com.rule34.video.ui.home.HomeFragment
import com.rule34.video.ui.player.PlayerActivity
import com.rule34.video.ui.settings.SettingsActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/**
 * UI 冒烟测试（Robolectric）：在没有真机/模拟器的情况下验证
 * Activity 能正常启动、布局能正常 inflate、导航切换不会崩溃。
 * 网络请求在测试环境中必然失败，因此这里只验证"失败时优雅降级"。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UiSmokeTest {

    @Before
    fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        Settings.init(ctx)
        HistoryStore.init(ctx)
        FavoriteStore.init(ctx)
        DownloadStore.init(ctx)
    }

    @Test
    fun mainActivityLaunchesWithHome() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNotNull(activity)
        val fragment = activity.supportFragmentManager.findFragmentById(R.id.fragment_container)
        assertTrue("首页应该是 HomeFragment，实际是 $fragment", fragment is HomeFragment)
        controller.pause().stop().destroy()
    }

    @Test
    fun drawerNavigationSwitchesFragments() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val fm = activity.supportFragmentManager

        val ids = listOf(
            R.id.nav_latest, R.id.nav_search, R.id.nav_categories, R.id.nav_models,
            R.id.nav_tags, R.id.nav_history, R.id.nav_favorite, R.id.nav_home,
        )
        for (id in ids) {
            activity.onNavigationItemSelected(activity.findViewById<com.google.android.material.navigation.NavigationView>(R.id.nav_view).menu.findItem(id))
            fm.executePendingTransactions()
            ShadowLooper.idleMainLooper()
            val f = fm.findFragmentById(R.id.fragment_container)
            assertNotNull("切换到 $id 后应该有 Fragment", f)
        }
        controller.pause().stop().destroy()
    }

    @Test
    fun settingsActivityLoadsAndSaves() {
        val controller = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        val activity = controller.get()
        val url = activity.findViewById<android.widget.EditText>(R.id.et_base_url)
        val ip = activity.findViewById<android.widget.EditText>(R.id.et_host_ip)
        assertEquals(Settings.DEFAULT_BASE_URL, url.text.toString())
        assertEquals(Settings.DEFAULT_HOST_IP, ip.text.toString())

        url.setText("https://example.org/")
        ip.setText("1.2.3.4")
        activity.findViewById<android.view.View>(R.id.btn_save).performClick()
        ShadowLooper.idleMainLooper()

        assertEquals("https://example.org", Settings.baseUrl)
        assertEquals("1.2.3.4", Settings.hostIp)
        assertTrue("保存后应关闭页面", activity.isFinishing)

        // 还原，避免污染其它测试
        Settings.reset()
        controller.pause().stop().destroy()
    }

    @Test
    fun downloadActivityShowsEmptyState() {
        DownloadStore.clearFinished()
        val controller = Robolectric.buildActivity(DownloadActivity::class.java).setup()
        val activity = controller.get()
        assertNotNull(activity.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rv_downloads))
        controller.pause().stop().destroy()
    }

    @Test
    fun playerWithoutUrlShowsError() {
        val controller = Robolectric.buildActivity(PlayerActivity::class.java).setup()
        val activity = controller.get()
        val tv = activity.findViewById<TextView>(R.id.tv_error)
        assertEquals(android.view.View.VISIBLE, tv.visibility)
        assertTrue(tv.text.toString().isNotEmpty())
        controller.pause().stop().destroy()
    }

    @Test
    fun backFromOtherPageReturnsHome() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val nav = activity.findViewById<com.google.android.material.navigation.NavigationView>(R.id.nav_view)
        activity.onNavigationItemSelected(nav.menu.findItem(R.id.nav_latest))
        ShadowLooper.idleMainLooper()
        assertTrue(
            "切换后应不在首页",
            activity.supportFragmentManager.findFragmentById(R.id.fragment_container) !is HomeFragment
        )

        @Suppress("DEPRECATION")
        activity.onBackPressed()
        ShadowLooper.idleMainLooper()
        assertTrue(
            "非首页按返回应回到首页",
            activity.supportFragmentManager.findFragmentById(R.id.fragment_container) is HomeFragment
        )
        assertTrue("回到首页不应退出应用", !activity.isFinishing)
        controller.pause().stop().destroy()
    }

    @Test
    fun backFromHomeShowsExitDialog() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        @Suppress("DEPRECATION")
        activity.onBackPressed()
        ShadowLooper.idleMainLooper()
        // MaterialAlertDialog 是 Dialog 子类，用 ShadowDialog 捕获比 ShadowAlertDialog 更可靠
        val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog()
        assertNotNull("首页按返回应弹出退出确认框", dialog)
        assertTrue("未确认退出时不应关闭应用", !activity.isFinishing)
        dialog?.dismiss()
        controller.pause().stop().destroy()
    }

    @Test
    fun mainActivityTitleFollowsNavigation() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val nav = activity.findViewById<com.google.android.material.navigation.NavigationView>(R.id.nav_view)
        activity.onNavigationItemSelected(nav.menu.findItem(R.id.nav_latest))
        ShadowLooper.idleMainLooper()
        val toolbar = activity.findViewById<androidx.appcompat.widget.Toolbar>(R.id.toolbar)
        assertEquals(activity.getString(R.string.nav_latest), toolbar.title.toString())
        controller.pause().stop().destroy()
    }

    @Test
    fun unknownActivityStillRenders() {
        // 直接构造一个空的详情页 Intent 场景：URL 为空时不应崩溃
        val intent = com.rule34.video.ui.video.VideoDetailActivity.intent(
            ApplicationProvider.getApplicationContext(), ""
        )
        val controller = Robolectric.buildActivity(
            com.rule34.video.ui.video.VideoDetailActivity::class.java, intent
        ).setup()
        val activity: Activity = controller.get()
        assertNotNull(activity)
        controller.pause().stop().destroy()
    }
}
