package com.rule34.video.ui

import android.content.Intent
import android.os.Bundle
import android.view.MenuItem
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.fragment.app.Fragment
import com.google.android.material.navigation.NavigationView
import com.rule34.video.R
import com.rule34.video.databinding.ActivityMainBinding
import com.rule34.video.ui.category.CategoryListFragment
import com.rule34.video.ui.download.DownloadActivity
import com.rule34.video.ui.home.HomeFragment
import com.rule34.video.ui.list.MyListFragment
import com.rule34.video.ui.model.ModelListFragment
import com.rule34.video.ui.search.SearchFragment
import com.rule34.video.ui.settings.SettingsActivity
import com.rule34.video.ui.tag.TagFragment
import com.rule34.video.ui.videolist.LatestFragment

/**
 * 主界面：抽屉导航 + 单 Fragment 容器（对齐 Han1meViewer 的主界面结构）。
 */
class MainActivity : AppCompatActivity(), NavigationView.OnNavigationItemSelectedListener {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        binding.toolbar.setNavigationOnClickListener {
            binding.drawerLayout.openDrawer(GravityCompat.START)
        }

        binding.navView.setNavigationItemSelectedListener(this)

        if (savedInstanceState == null) {
            select(R.id.nav_home)
        } else {
            binding.toolbar.title = savedInstanceState.getCharSequence("title") ?: getString(R.string.app_name)
        }
    }

    private fun select(itemId: Int) {
        binding.navView.setCheckedItem(itemId)
        val pair: Pair<Fragment, String> = when (itemId) {
            R.id.nav_latest -> LatestFragment() to getString(R.string.nav_latest)
            R.id.nav_search -> SearchFragment() to getString(R.string.nav_search)
            R.id.nav_categories -> CategoryListFragment() to getString(R.string.nav_categories)
            R.id.nav_models -> ModelListFragment() to getString(R.string.nav_models)
            R.id.nav_tags -> TagFragment() to getString(R.string.nav_tags)
            R.id.nav_history ->
                MyListFragment.newInstance(MyListFragment.TYPE_HISTORY) to getString(R.string.nav_history)
            R.id.nav_favorite ->
                MyListFragment.newInstance(MyListFragment.TYPE_FAVORITE) to getString(R.string.nav_favorite)
            else -> HomeFragment() to getString(R.string.nav_home)
        }
        binding.toolbar.title = pair.second
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, pair.first)
            .commit()
        binding.drawerLayout.closeDrawer(GravityCompat.START)
    }

    override fun onNavigationItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.nav_download -> startActivity(Intent(this, DownloadActivity::class.java))
            R.id.nav_settings -> startActivity(Intent(this, SettingsActivity::class.java))
            else -> select(item.itemId)
        }
        return true
    }

    fun setToolbarTitle(text: CharSequence) {
        binding.toolbar.title = text
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (binding.drawerLayout.isDrawerOpen(GravityCompat.START)) {
            binding.drawerLayout.closeDrawer(GravityCompat.START)
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putCharSequence("title", binding.toolbar.title)
    }
}
