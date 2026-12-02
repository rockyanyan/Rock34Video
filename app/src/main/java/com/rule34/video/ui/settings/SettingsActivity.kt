package com.rule34.video.ui.settings

import android.os.Bundle
import android.os.Environment
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.rule34.video.BuildConfig
import com.rule34.video.R
import com.rule34.video.data.Settings
import com.rule34.video.databinding.ActivitySettingsBinding
import java.io.File

/** 设置页：站点地址 / 固定 IP / 清晰度 / 下载目录 / 仅 Wi-Fi。 */
class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { finish() }

        binding.etBaseUrl.setText(Settings.baseUrl)
        binding.etHostIp.setText(Settings.hostIp)

        val qualities = listOf("360", "480", "720")
        // 系统默认的 spinner item 用主题深色字，在暗色卡片上几乎看不见，这里用自带配色的布局
        binding.spQuality.adapter = ArrayAdapter(
            this, R.layout.item_spinner, qualities.map { "${it}p" }
        )
        binding.spQuality.setSelection(qualities.indexOf(Settings.quality).coerceAtLeast(0))

        binding.swWifi.isChecked = Settings.onlyWifiDownload
        binding.tvVersion.text = getString(R.string.settings_version, BuildConfig.VERSION_NAME)

        showPath()

        binding.btnPath.setOnClickListener { chooseDir() }

        binding.btnReset.setOnClickListener {
            Settings.reset()
            binding.etBaseUrl.setText(Settings.baseUrl)
            binding.etHostIp.setText(Settings.hostIp)
            binding.spQuality.setSelection(2)
            binding.swWifi.isChecked = false
            showPath()
            Toast.makeText(this, R.string.settings_restart_needed, Toast.LENGTH_LONG).show()
        }

        binding.btnSave.setOnClickListener {
            val url = binding.etBaseUrl.text?.toString().orEmpty().trim().trimEnd('/')
            if (url.isNotEmpty() && !url.startsWith("http")) {
                Toast.makeText(this, R.string.open_url_failed, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            Settings.baseUrl = url
            Settings.hostIp = binding.etHostIp.text?.toString().orEmpty().trim()
            Settings.quality = qualities[binding.spQuality.selectedItemPosition.coerceIn(0, 2)]
            Settings.onlyWifiDownload = binding.swWifi.isChecked
            Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun privateDir(): File = File(
        getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: filesDir, "Rule34"
    )

    private fun publicDir(): File = File(
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "Rule34"
    )

    private fun showPath() {
        val custom = Settings.downloadPath
        binding.tvPath.text =
            if (custom.isNotEmpty()) custom else privateDir().absolutePath
    }

    private fun chooseDir() {
        val options = arrayOf(
            getString(R.string.path_private),
            getString(R.string.path_public),
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.settings_download_path)
            .setItems(options) { _, which ->
                val dir = if (which == 0) privateDir() else publicDir()
                runCatching { dir.mkdirs() }
                Settings.downloadPath = dir.absolutePath
                showPath()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
