# MD-1 音视频基础：ExoPlayer 播音频、共享缓存、离线预取写进同一个缓存

- 里程碑：M20
- 执行：DeepSeek
- 模块：`:androidApp`
- 前置：PF-3

## 目标

音频播放从 MediaPlayer 换成 ExoPlayer；音频 / 视频共用一个磁盘缓存，播放时边播边存，离线预取也写进这个缓存，断网照常播；网络统一走 OkHttp。

## 背景与约束

- 开始前先读：`AGENTS.md`、`androidApp/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 方案：docs/sop/26-音视频方案.md（必读，第 2 节是验收标准）。Claude 已做（只读）：androidApp 依赖 media3-exoplayer / -hls / -datasource-okhttp / -ui-compose 1.11.1（只用 foundation，不带 Material）；契约 core/designsystem slot/Video.kt（平台只实现 VideoEngine：VideoSession 内核 + Surface 画面 + preload；共享层用 VideoState / VideoSource / VideoCaption / VideoEvent / VideoOptions / VideoPositions，LocalVideoEngine / LocalVideoPositions 注入）；core/platform 的 AudioPlayer 与 MediaCache 接口不变。为以后 iOS（AVPlayer）着想：控制条、封面、加载圈、字幕、全屏、续播一律写在共享层，平台层只做播放器内核与画面。
- ① androidApp/platform 新增 MediaInfra（单例，随 Application / MainActivity 创建一次）：一个 OkHttpClient（连接 / 读超时 15 秒）；Media3 SimpleCache（目录 cacheDir/media3，LeastRecentlyUsedCacheEvictor 500MB，StandaloneDatabaseProvider）；CacheDataSource.Factory（上游 OkHttpDataSource.Factory，FLAG_IGNORE_CACHE_ON_ERROR）。
- ② AndroidAudioPlayer 改用 ExoPlayer（用 ①的数据源）：保留现有 AudioPlayer 接口与 AudioState 语义（Loading / Playing(position,duration) / Failed / Idle）、TTS 分支、倍速（PlaybackParameters）、「同时只播一个」；音频焦点（AudioAttributes USAGE_MEDIA + handleAudioFocus=true）；Activity 销毁时 release。
- ③ AndroidMediaCache：audio / video 预取改用 Media3 CacheWriter 写进 ①的 SimpleCache（删除 HttpURLConnection 下载与 cacheDir/media 目录逻辑，启动时把旧目录删掉）；图片仍走 Coil。cachedCount 用 cache.isCached；clear() 清 SimpleCache 与 Coil 磁盘缓存。并发 ≤ 3，wifiOnly 逻辑保留。
- ④ 单测：androidApp/src/test 里可测的纯逻辑（缓存键、并发与 wifiOnly 判断）；保留 CT-8 既有用例并改到新实现。
- ⑤ 两个推送变体 assembleDebug / assembleRelease 通过；报告里贴两个变体的 release 包大小。

## 允许修改的路径

- 允许：`androidApp/src/main/kotlin/com/echinese/app/**`
- 允许：`androidApp/src/test/kotlin/com/echinese/app/**`
- 允许：`androidApp/src/main/**`
- 允许：`androidApp/src/test/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–⑤

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 报告列出包大小
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :androidApp` → 期望退出码 0
3. `./ci.sh test :androidApp` → 期望退出码 0
4. `./ci.sh lint :androidApp` → 期望退出码 0
5. `./ci.sh scope MD-1` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
