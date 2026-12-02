package com.rule34.video.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.rule34.video.BuildConfig
import com.rule34.video.R
import com.rule34.video.data.Settings
import com.rule34.video.data.net.Http
import com.rule34.video.databinding.ActivitySettingsBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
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
        binding.btnGithub.setOnClickListener { openUrl(GITHUB_URL) }
        binding.btnCheckUpdate.setOnClickListener { checkUpdate() }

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

    private fun openUrl(url: String) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            .onFailure { Toast.makeText(this, R.string.open_url_failed, Toast.LENGTH_SHORT).show() }
    }

    /** 查询 GitHub 最新 release，比对 versionName。 */
    private fun checkUpdate() {
        val dlg = MaterialAlertDialogBuilder(this)
            .setMessage(R.string.update_checking)
            .setCancelable(false)
            .show()
        lifecycleScope.launch {
            val latest = withContext(Dispatchers.IO) { fetchLatestRelease() }
            dlg.dismiss()
            if (latest == null) {
                Toast.makeText(this@SettingsActivity, R.string.update_check_failed, Toast.LENGTH_LONG).show()
                return@launch
            }
            val (tag, htmlUrl) = latest
            if (!isNewer(tag)) {
                Toast.makeText(this@SettingsActivity, R.string.update_latest, Toast.LENGTH_SHORT).show()
                return@launch
            }
            MaterialAlertDialogBuilder(this@SettingsActivity)
                .setTitle(R.string.settings_check_update)
                .setMessage(getString(R.string.update_available, tag))
                .setPositiveButton(R.string.update_download) { _, _ -> openUrl(htmlUrl) }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
    }

    /** @return Pair(tag_name, html_url) of the newest non-draft release. */
    private fun fetchLatestRelease(): Pair<String, String>? = runCatching {
        val req = Request.Builder()
            .url("https://api.github.com/repos/rockyanyan/Rock34Video/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", Http.USER_AGENT)
            .build()
        Http.client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string().orEmpty()
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "")
            val html = json.optString("html_url", GITHUB_URL + "/releases")
            if (tag.isEmpty()) null else tag to html
        }
    }.getOrNull()

    /** 比较 tag（如 v1.0.3）与当前 versionName（如 1.0.3）。 */
    private fun isNewer(tag: String): Boolean {
        val parse = { s: String -> s.trim().trimStart('v', 'V').split('.').mapNotNull { it.toIntOrNull() } }
        val a = parse(tag)
        val b = parse(BuildConfig.VERSION_NAME)
        for (i in 0 until maxOf(a.size, b.size)) {
            val av = a.getOrNull(i) ?: 0
            val bv = b.getOrNull(i) ?: 0
            if (av > bv) return true
            if (av < bv) return false
        }
        return false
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

    companion object {
        const val GITHUB_URL = "https://github.com/rockyanyan/Rock34Video"
    }
}
