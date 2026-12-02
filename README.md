# rockRule34V

一个非官方的 [rule34video.com](https://rule34video.com/) 第三方 Android 客户端，UI 与功能结构参考了
[nsnans/Han1meViewer1](https://github.com/nsnans/Han1meViewer1)（Han1meViewer）的设计。

> **仅限个人学习与研究使用。** 本项目不托管、不分发任何内容，所有视频与图片均由第三方站点提供。
> 请遵守你所在地区的法律法规，并遵守目标站点的服务条款。作者不对任何使用后果负责。

---

## 功能

| 模块 | 说明 |
| --- | --- |
| 首页 | 热门搜索标签、Top Categories、Top Artists、最新视频（24 条/页） |
| 最新 | 支持按 发布时间 / 播放量 / 评分 / 时长 / 随机 排序，无限滚动分页 |
| 分类 | 全部分类网格（36 个/页），点进去是该分类的视频列表（带排序） |
| 作者 | 全部作者列表（48 个/页），点进去是该作者的作品列表 |
| 标签 | 热门标签云 + 标签内视频列表 |
| 搜索 | 关键词搜索，支持排序与分页 |
| 详情 | 标题、封面、播放量/评分/时长、简介、上传者、分类与标签（可点击跳转）、相关视频 |
| 播放 | ExoPlayer（Media3）内置播放器，支持 360p / 480p / 720p 切换，全屏、进度条 |
| 下载 | 前台 Service 多任务队列、断点续传（HTTP Range）、暂停/恢复/取消、通知栏进度 |
| 收藏 / 历史 | 本地持久化（SharedPreferences + JSON），长按可移除 |
| 设置 | 站点域名、固定 IP、默认清晰度、仅 WiFi 下载、下载目录 |

## 站点访问说明（重要）

`rule34video.com` 位于 DDoS-Guard 之后，且部分地区 DNS 被污染。本项目内置两条访问路径：

1. **默认**：直接使用系统 DNS 访问 `https://rule34video.com`（HTTPS 证书正常校验）。
2. **固定 IP**：在「设置 → 站点」里填写域名与一个可用的 IP，
   App 会用自定义 `Dns` 把该域名强制解析到这个 IP，同时保持 SNI 与证书校验不变。

默认值：

```
域名: rule34video.com
IP  : 190.115.31.243
```

IP 会变化，如果打不开，请自行查询当前 A 记录后填入设置页（无需重新编译）。

另外，该站边缘节点对并发请求很敏感，连续拉取大量封面时会被随机掐断 TLS 连接
（`SSLHandshakeException: connection closed`）。为此：

- `Http.kt` 内置了 `RetryInterceptor`（3 次退避重试，覆盖 5xx / 429 / 408）；
- Coil 的图片加载器使用独立 Dispatcher，`maxRequestsPerHost = 2`；
- 少数封面仍可能显示占位图，下拉刷新即可。

## 技术栈

- Kotlin 2.0.21 / AGP 8.11.2 / Gradle 8.13 / JDK 21（编译目标 17）
- 视图层：ViewBinding + Fragment + Material 3 + NavigationView 抽屉
- 网络：OkHttp 4.12 + 自定义 DNS
- 解析：Jsoup 1.18.3（纯 HTML 解析，无 API、无签名校验）
- 图片：Coil 2.7.0（内存 + 256MB 磁盘缓存）
- 播放：AndroidX Media3 ExoPlayer 1.4.1
- 下载：前台 Service + 协程 + Range 断点续传
- 测试：JUnit4 + Robolectric 4.14.1（19 个用例，含线上真实抓取）

## 构建

需要 Android SDK（compileSdk 36）与 JDK 17+。

```bash
# 1. 配置 SDK 路径
echo "sdk.dir=/path/to/Android/Sdk" > local.properties

# 2. 构建
./gradlew :app:assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

Windows 下若没有 `gradlew`，可用本地 Gradle：

```powershell
$env:JAVA_HOME="C:\path\to\jdk-21"
$env:ANDROID_HOME="C:\path\to\Android\Sdk"
gradle --no-daemon :app:assembleDebug
```

### 运行测试

```bash
./gradlew :app:testDebugUnitTest
```

- `ParserTest` / `ParserLiveTest`：用真实抓取的 HTML 样本校验解析器
- `UiSmokeTest`：Robolectric 启动 Activity、切换 8 个导航页、校验设置保存
- `LiveIntegrationTest`：真实联网跑通「首页 → 列表 → 详情 → 视频流」全链路
  （需要网络；离线时自动跳过）

> Robolectric 首次运行会下载 `android-all-instrumented` jar（约 150~200MB）。
> 若网络受限，可预下载后通过 `robolectric.offline=true` +
> `robolectric.dependency.dir` 指向本地目录（见 `app/build.gradle.kts`）。

## 目录结构

```
app/src/main/java/com/rule34/video/
├── App.kt                      # Application：初始化 + Coil ImageLoader
├── data/
│   ├── Settings.kt             # SharedPreferences 配置（域名/IP/清晰度/下载目录）
│   ├── Repository.kt           # 业务入口（home/latest/search/category/tag/model/detail）
│   ├── model/Models.kt         # 数据模型
│   ├── net/Http.kt             # OkHttp + 自定义 DNS + 重试拦截器
│   ├── net/Fetcher.kt          # 带重试的 GET
│   ├── parser/Parser.kt        # Jsoup 解析器（列表/分类/作者/详情/相关）
│   ├── store/                  # 收藏、历史（本地 JSON 持久化）
│   └── download/               # DownloadStore + DownloadService（前台服务）
└── ui/
    ├── MainActivity.kt         # 抽屉导航
    ├── home/ videolist/ search/ category/ model/ tag/ list/
    ├── video/VideoDetailActivity.kt
    ├── player/PlayerActivity.kt
    ├── download/DownloadActivity.kt
    ├── settings/SettingsActivity.kt
    └── adapter/ common/
```

## 解析要点（给自己看的备忘）

站点是 KVS 内核，所有信息都在 HTML 里：

- 列表卡片：`div.item.thumb.video_1[data-video-card-id]`，链接 `a.th.js-open-popup`，
  封面 `img.thumb`，时长 `div.time`，标题 `div.thumb_title`，
  元信息 `div.video-card-meta__date/__views/__rating/__comments`
- 分页：`div.pagination div.item a[data-page]`，取最大页数
- 详情播放地址：页面内 `var flashvars = { ... }` 的
  `video_url`(360p) / `video_alt_url`(480p) / `video_alt_url2`(720p)
- 下载直链：`div.vp-sheet[data-sheet=download] a.tag_item_download[href*=download=true]`
- 分类与标签：`div.vp-group` 内 `a.tag_item` 与 `a.video_meta_pill`

## 已知限制

- 站点需要登录的功能（评论、评分、在线收藏、播放列表、订阅）未实现，
  收藏与历史改为纯本地存储。
- `/tags/` 与 `/top-characters/` 的主列表由站点 JS 通过 `tag_wiki.php` 动态加载，
  该接口目前返回 404，因此「标签」页展示的是首页的热门标签云。
- 未做 R18 年龄确认弹窗之外的家长控制；请勿在未成年人可接触的设备上安装。

## 许可证

[Apache License 2.0](LICENSE)

UI 结构与部分交互思路参考自 [nsnans/Han1meViewer1](https://github.com/nsnans/Han1meViewer1)（Apache-2.0），
本项目为独立实现，与该项目的作者无关。
