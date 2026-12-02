package com.rule34.video.ui.common

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.rule34.video.databinding.ActivityListBinding

/**
 * 二级列表页容器：承载 [VideoListFragment]。
 */
class VideoListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityListBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityListBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.toolbar.title = intent.getStringExtra(EXTRA_TITLE) ?: ""

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(
                    binding.container.id,
                    VideoListFragment.newInstance(
                        intent.getStringExtra(EXTRA_KIND).orEmpty(),
                        intent.getStringExtra(EXTRA_KEY).orEmpty(),
                        intent.getBooleanExtra(EXTRA_SORTABLE, true),
                    )
                )
                .commit()
        }
    }

    companion object {
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_KIND = "kind"
        private const val EXTRA_KEY = "key"
        private const val EXTRA_SORTABLE = "sortable"

        fun intent(
            context: Context,
            title: String,
            kind: String,
            key: String,
            sortable: Boolean = true,
        ): Intent = Intent(context, VideoListActivity::class.java).apply {
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_KIND, kind)
            putExtra(EXTRA_KEY, key)
            putExtra(EXTRA_SORTABLE, sortable)
        }
    }
}
