<div align="center">

<img src="docs/banner.png" alt="Rock34Video" width="100%" />


# Rock34Video

<img src="docs/screenshots/01_home.png" width="220" alt="App preview"/>

**An unofficial Android client for rule34video.com — bilingual / 双语**

[![APK](https://img.shields.io/badge/APK-v1.0.8-2ea44f?style=for-the-badge&logo=android)](https://github.com/rockyanyan/Rock34Video/releases/latest)
[![Platform](https://img.shields.io/badge/Platform-Android%207%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://www.android.com/)
[![Language](https://img.shields.io/badge/Language-Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue?style=for-the-badge&logo=apache)](LICENSE)

English · [简体中文](#简体中文)

> ⚠️ **For personal learning & research only.** This app does not host or distribute any content;
> all media is served by the third-party site rule34video.com. Comply with local laws and the
> site's terms of service. The author assumes no liability for any use.
>
> ⚠️ **仅限个人学习与研究使用。** 本项目不托管、不分发任何内容，所有媒体均由第三方站点
> rule34video.com 提供。请遵守当地法律法规及站点服务条款，作者不承担任何使用后果。

</div>

---

## English

A clean, fast, feature-rich third-party Android client for
[rule34video.com](https://rule34video.com/), with a drawer-navigation and immersive-banner
layout built entirely with native Android technologies — no WebView wrapper.

### Download / 下载

- Latest release: [Releases](https://github.com/rockyanyan/Rock34Video/releases/latest)
- Direct APK: [Rock34Video-1.0.8.apk](https://github.com/rockyanyan/Rock34Video/releases/download/v1.0.8/Rock34Video-1.0.8.apk) (~9 MB)
- Requires Android 7.0 (API 24) or newer. Enable "Install unknown apps" on first install.
  The APK is signed with a debug certificate for sideloading/testing purposes.
- **v1.0.8 (recommended)**: refreshed launcher icon with the new supplied artwork. Built on v1.0.7's
  custom in-app branding — the drawer
  header avatar, the Home hero banner and the Settings *About* card now use this project's own
  artwork instead of the stock glyph. v1.0.8 also carries the earlier fixes: resilient search
  (DNS fallback to system resolution when the pinned IP is dead, consolidated retries, actionable
  error text with a Retry button) and smarter back navigation (Home asks before exiting, any other
  page returns Home). The package id stays `com.rule34.video`, so this is a direct in-place update
  — favourites, history and downloads are preserved. Installs over v1.0.7.

### Features

| Module | Details |
| --- | --- |
| 🏠 Home | Trending searches, top categories, top artists, latest uploads |
| 🆕 Latest | Sort by date / views / rating / duration / random, infinite scroll |
| 🗂 Categories | Full category grid with per-category video lists and sorting |
| 👤 Artists | Browse artists and their works |
| 🏷 Tags | Trending tag cloud + tag-based video lists |
| 🔍 Search | Keyword search with sorting and pagination |
| 🎬 Detail | Title, cover, views/rating/duration, description, uploader, clickable categories & tags, related videos, **embedded in-page playback** |
| ▶️ Player | Built-in ExoPlayer (Media3), 360p/480p/720p switching, **in-page + fullscreen**, **landscape/portrait toggle**, **volume slider & mute**, play/pause/seek/fast-forward, **open original page in browser** |
| ⬇️ Downloads | Foreground service queue, resumable HTTP Range downloads, pause/resume/cancel, notification progress |
| ❤️ Favorites & History | Local persistence, long-press to remove |
| ⚙️ Settings | Site domain, pinned IP, default quality, Wi-Fi-only downloads, download folder, **check for updates & GitHub link** |
| 🎨 Branding | Custom launcher icon and round icon, drawer header avatar, Home hero banner, About card artwork |

### Screenshots

<p align="center">
  <img src="docs/screenshots/01_home.png" width="24%" alt="Home"/>
  <img src="docs/screenshots/02_latest.png" width="24%" alt="Latest"/>
  <img src="docs/screenshots/03_detail.png" width="24%" alt="Detail"/>
  <img src="docs/screenshots/05_settings.png" width="24%" alt="Settings"/>
</p>
<p align="center"><i>Home · Latest · Video detail · Settings</i></p>

<p align="center">
  <img src="docs/screenshots/04_drawer.png" width="24%" alt="Navigation drawer"/>
  <img src="docs/screenshots/06_downloads.png" width="24%" alt="Downloads"/>
</p>
<p align="center"><i>Navigation drawer · Download manager — completed / running / paused tasks</i></p>

> The screenshots above are real renders produced by Robolectric (`ScreenshotTest`), running the
> actual activities, network requests and parsers. Cover images are pixelated for privacy.

### Network access (important)

`rule34video.com` sits behind DDoS-Guard and its DNS can be poisoned in some regions. The app
provides two access paths:

1. **Default** — resolve `https://rule34video.com` with the system DNS (TLS certificate is
   verified normally).
2. **Pinned IP** — set a domain and a working IP in **Settings → Site**; a custom `Dns` forces
   that hostname to the given IP while keeping SNI and certificate validation intact.

```
Domain: rule34video.com
IP    : 190.115.31.243
```

IPs change over time — if the app cannot connect, look up the current A record and update it in
Settings (no rebuild needed). The site's edge nodes also throttle bursts of image requests; the
network layer uses a retry interceptor and a low-concurrency image dispatcher to cope. A few
covers may still show a placeholder — pull to refresh.

### Tech stack

- Kotlin 2.0.21 / AGP 8.11.2 / Gradle 8.13 / JDK 21
- View layer: ViewBinding + Fragment + Material 3 + NavigationView drawer
- Network: OkHttp 4.12 with custom DNS + retry interceptor
- Parsing: Jsoup 1.18.3 (pure HTML parsing, no private API)
- Images: Coil 2.7.0 (memory + 256 MB disk cache)
- Playback: AndroidX Media3 ExoPlayer 1.4.1
- Downloads: foreground service + coroutines + resumable Range requests
- Tests: JUnit4 + Robolectric 4.14.1 (33 cases, including live network tests)

### Build

Requires Android SDK (compileSdk 36) and JDK 17+.

```bash
echo "sdk.dir=/path/to/Android/Sdk" > local.properties
./gradlew :app:assembleDebug
# output: app/build/outputs/apk/debug/app-debug.apk

./gradlew :app:testDebugUnitTest
```

Test suites: `ParserTest` / `ParserLiveTest` (parsers against saved & live HTML), `UiSmokeTest`
(activity/navigation smoke tests), `LiveIntegrationTest` (full online flow), `ScreenshotTest`
(regenerates the screenshots above).

### Project structure

```
app/src/main/java/com/rule34/video/
├── App.kt                    # Application: init + Coil ImageLoader
├── data/
│   ├── Settings.kt           # Preferences (domain / IP / quality / download folder)
│   ├── Repository.kt         # Business entry points
│   ├── model/Models.kt       # Data models
│   ├── net/                  # OkHttp + custom DNS + retry + fetcher
│   ├── parser/Parser.kt      # Jsoup parsers
│   ├── store/                # Favorites & history
│   └── download/             # DownloadStore + DownloadService
└── ui/
    ├── MainActivity.kt       # Drawer navigation
    ├── home/ videolist/ search/ category/ model/ tag/ list/
    ├── video/ player/ download/ settings/
    └── adapter/ common/
```

### Known limitations

- Features requiring a login (comments, rating, server-side favorites, playlists, subscriptions)
  are not implemented; favorites/history are stored locally instead.
- `/tags/` and `/top-characters/` load their main lists via a JS endpoint that currently returns
  404, so the Tags page shows the trending tag cloud from the homepage.
- No parental controls — do not install on devices accessible to minors.

### License

[Apache License 2.0](LICENSE). UI structure and some interaction ideas are inspired by
[nsnans/Han1meViewer1](https://github.com/nsnans/Han1meViewer1) (Apache-2.0). This is an
independent implementation, unrelated to that project's authors.

---

<a name="简体中文"></a>

## 简体中文

一个简洁、快速、功能完整的 [rule34video.com](https://rule34video.com/) 第三方 Android 客户端，
采用抽屉导航与沉浸式头图布局，全部使用原生 Android 技术开发，并非 WebView 套壳。

### 下载

- 最新版本：[Releases](https://github.com/rockyanyan/Rock34Video/releases/latest)
- 直接下载：[Rock34Video-1.0.8.apk](https://github.com/rockyanyan/Rock34Video/releases/download/v1.0.8/Rock34Video-1.0.8.apk)（约 9 MB）
- 需要 Android 7.0（API 24）及以上；首次安装请允许「安装未知应用」。APK 使用 debug 证书签名，仅供侧载测试。
- **推荐 v1.0.8**：采用新提供的美术图更换了启动器图标。沿用 v1.0.7 的全新应用图标与内置品牌视觉——启动器图标、抽屉顶部头像、首页横幅、设置页「关于」卡片都换成了本项目自己的美术图，不再使用系统默认图形。此外还包含之前的修复：搜索容错（固定 IP 失效时回退系统 DNS、收敛重试、失败时显示具体原因并提供「重试」按钮）与返回键优化（HOME 页弹窗确认退出，其它页面直接回到 HOME）。包名仍是 `com.rule34.video`，属于原地更新，收藏、历史、下载记录都会保留，可直接覆盖安装 v1.0.7。

### 功能

| 模块 | 说明 |
| --- | --- |
| 🏠 首页 | 热门搜索、热门分类、热门作者、最新视频 |
| 🆕 最新 | 按 发布时间 / 播放量 / 评分 / 时长 / 随机 排序，无限滚动 |
| 🗂 分类 | 全部分类网格，分类内视频列表支持排序 |
| 👤 作者 | 浏览作者及其作品 |
| 🏷 标签 | 热门标签云，标签内视频列表 |
| 🔍 搜索 | 关键词搜索，支持排序与分页 |
| 🎬 详情 | 标题、封面、播放量/评分/时长、简介、上传者、可点击的分类与标签、相关视频、**页内内嵌播放** |
| ▶️ 播放 | 内置 ExoPlayer（Media3），360p/480p/720p 切换、**页内 + 全屏**、**横竖屏切换**、**音量滑杆 + 静音**、播放/暂停/拖动进度/快进快退、**浏览器打开原网页** |
| ⬇️ 下载 | 前台服务队列、HTTP Range 断点续传、暂停/恢复/取消、通知栏进度 |
| ❤️ 收藏与历史 | 本地持久化，长按移除 |
| ⚙️ 设置 | 站点域名、固定 IP、默认清晰度、仅 WiFi 下载、下载目录、**检查更新与 GitHub 链接** |
| 🎨 品牌视觉 | 自定义启动器图标与圆形图标、抽屉顶部头像、首页横幅、关于卡片插图 |

### 界面预览

<p align="center">
  <img src="docs/screenshots/01_home.png" width="24%" alt="首页"/>
  <img src="docs/screenshots/02_latest.png" width="24%" alt="最新"/>
  <img src="docs/screenshots/03_detail.png" width="24%" alt="详情"/>
  <img src="docs/screenshots/05_settings.png" width="24%" alt="设置"/>
</p>
<p align="center"><i>首页 · 最新 · 视频详情 · 设置</i></p>

<p align="center">
  <img src="docs/screenshots/04_drawer.png" width="24%" alt="导航抽屉"/>
  <img src="docs/screenshots/06_downloads.png" width="24%" alt="下载"/>
</p>
<p align="center"><i>导航抽屉 · 下载管理 — 已完成 / 进行中 / 已暂停</i></p>

> 以上截图由 Robolectric（`ScreenshotTest`）真实渲染生成，运行的是真实的 Activity、网络请求与解析器；
> 封面已做马赛克处理以保护隐私。

### 站点访问说明

`rule34video.com` 位于 DDoS-Guard 之后，部分地区 DNS 被污染。App 提供两条访问路径：

1. **默认**：使用系统 DNS 访问 `https://rule34video.com`，HTTPS 证书正常校验。
2. **固定 IP**：在「设置 → 站点」里填写域名与可用 IP，自定义 `Dns` 会强制把该域名解析到该 IP，
   同时保持 SNI 与证书校验不变。

```
域名: rule34video.com
IP  : 190.115.31.243
```

IP 会变化，若打不开请自行查询当前 A 记录并填入设置页（无需重新编译）。站点边缘节点对高频图片请求有限流，
网络层内置重试拦截器与低并发图片加载；少数封面可能显示占位图，下拉刷新即可。

### 技术栈

- Kotlin 2.0.21 / AGP 8.11.2 / Gradle 8.13 / JDK 21
- 视图层：ViewBinding + Fragment + Material 3 + NavigationView 抽屉
- 网络：OkHttp 4.12 + 自定义 DNS + 重试拦截器
- 解析：Jsoup 1.18.3（纯 HTML 解析，无私有 API）
- 图片：Coil 2.7.0（内存 + 256 MB 磁盘缓存）
- 播放：AndroidX Media3 ExoPlayer 1.4.1
- 下载：前台服务 + 协程 + Range 断点续传
- 测试：JUnit4 + Robolectric 4.14.1（33 个用例，含真实联网测试）

### 构建

需要 Android SDK（compileSdk 36）与 JDK 17+。

```bash
echo "sdk.dir=/path/to/Android/Sdk" > local.properties
./gradlew :app:assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk

./gradlew :app:testDebugUnitTest
```

测试套件：`ParserTest` / `ParserLiveTest`（解析器校验）、`UiSmokeTest`（界面冒烟）、
`LiveIntegrationTest`（真实联网全链路）、`ScreenshotTest`（重新生成截图）。

### 已知限制

- 需要登录的功能（评论、评分、在线收藏、播放列表、订阅）未实现，收藏与历史改为本地存储。
- `/tags/` 与 `/top-characters/` 的主列表由 JS 接口加载（目前返回 404），因此「标签」页展示首页热门标签云。
- 未做家长控制，请勿在未成年人可接触的设备上安装。

### 许可证

[Apache License 2.0](LICENSE)。UI 结构与部分交互思路参考自
[nsnans/Han1meViewer1](https://github.com/nsnans/Han1meViewer1)（Apache-2.0）。
本项目为独立实现，与该项目的作者无关。
