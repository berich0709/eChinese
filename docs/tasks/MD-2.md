# MD-2 视频播放器：平台层 ExoPlayer 内核 + 共享层控制条（iOS 可复用），按 sop/26 体验标准；后端 video 组件接入课时

- 里程碑：M20
- 执行：DeepSeek
- 模块：`:core:designsystem`
- 前置：MD-1

## 目标

课时里的视频（后端 video 组件）用我们自己的播放器播放，达到 sop/26 第 2 节全部体验标准；控制条等界面全部在共享层，iOS 以后只需实现 VideoEngine。

## 背景与约束

- 开始前先读：`AGENTS.md`、`core/designsystem/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 方案：docs/sop/26-音视频方案.md（必读，第 2 节是验收标准）。Claude 已做（只读）：androidApp 依赖 media3-exoplayer / -hls / -datasource-okhttp / -ui-compose 1.11.1（只用 foundation，不带 Material）；契约 core/designsystem slot/Video.kt（平台只实现 VideoEngine：VideoSession 内核 + Surface 画面 + preload；共享层用 VideoState / VideoSource / VideoCaption / VideoEvent / VideoOptions / VideoPositions，LocalVideoEngine / LocalVideoPositions 注入）；core/platform 的 AudioPlayer 与 MediaCache 接口不变。为以后 iOS（AVPlayer）着想：控制条、封面、加载圈、字幕、全屏、续播一律写在共享层，平台层只做播放器内核与画面。
- ① 平台层 androidApp/platform/AndroidVideoEngine.kt 实现 VideoEngine：create() 返回基于 ExoPlayer 的 VideoSession（MD-1 的 CacheDataSource；mp4 与 HLS；state 每 200ms 更新 position / buffered；onRenderedFirstFrame → firstFrameRendered；PlaybackParameters 倍速；音频焦点 handleAudioFocus=true；clipStart/End 用 ClippingConfiguration）；Surface() 用 media3-ui-compose 的 PlayerSurface（SURFACE_TYPE_SURFACE_VIEW）；**同一时间只有一个 session 在播**（新的 play 时暂停其它）；preload() 用 CacheWriter 缓存开头 3 秒。MainActivity 经 CompositionLocalProvider(LocalVideoEngine provides …) 注入（或经 shell App 参数传入，选改动最小的）。切后台（Activity onStop）时暂停所有 session。
- ② 共享层 core/designsystem components/video/VideoPlayer.kt：`@Composable fun VideoPlayer(source: VideoSource, modifier: Modifier = Modifier, options: VideoOptions = VideoOptions(), onEvent: (VideoEvent) -> Unit = {})`。用 LocalVideoEngine 创建 / 释放 session（DisposableEffect），用 engine.Surface 画面；控制条用 designsystem 现有组件与 Tokens（不用 Material）：播放 / 暂停、进度条（含缓冲段，可拖，拖动时显示目标时间）、已播 / 总时长、双击左右半屏 ±10 秒、倍速、字幕开关（中文 / 拼音 / 界面语言）、全屏；3 秒无操作自动隐藏、点画面显示。没有引擎时只画封面占位（16:9，colors 取 Tokens）。
- ③ 体验细节（逐条对照 sop/26 第 2 节）：firstFrameRendered 前一直盖着封面（posterUrl 或纯色），**不出现黑屏**；Buffering 持续 > 300ms 才显示加载圈；全屏 = 共享层的全屏层（同一个 session 换一个 Surface，不重新加载）+ 平台隐藏系统栏 / 横屏（经 VideoEvent.Fullscreen 让 androidApp 处理，或在 VideoEngine 的 Android 实现里处理），返回键先退出全屏（designsystem 的 LocalBackInterceptors）；续播：LocalVideoPositions 按 source.id 读写，看完 ≥ 95% 下次从头；失败显示「视频加载失败」+ 重试（三语，DesignStrings）。
- ④ 续播存储：shell 用本机 kv（StudyStore 或 settings 的 kv 表，按 LocalOwner 区分）实现 VideoPositions 并注入 LocalVideoPositions。
- ⑤ 后端 video 组件：core/data learn 新增 LearnVideoAdapter（type=video；payload：media → mediaUrl、startSeconds / endSeconds → clip、captions LocalizedText → 字幕整段文本作为单条 cue），转成讲解卡里的视频块；讲解卡插件（interactions/cards explaincard）遇到视频块调用 designsystem 的 VideoPlayer。课时里「继续」不强制看完；VideoEvent.Progress / Completed 经 host.event("video_progress") 发出。下一步含视频时调用 LocalVideoEngine.current?.preload。MediaPrefetch 把视频以 MediaAsset.Kind.VIDEO 预取（只在 wifiOnly 满足时整段）。
- ⑤b（MD-1 评审 C1）HLS（.m3u8）离线：CacheWriter 只能缓存清单；视频整段预取遇到 HLS 时用 Media3 的 DownloadHelper + DownloadManager（同一个 SimpleCache，选最低码率轨道），mp4 仍用 CacheWriter。
- ⑥ 测试：共享层 VideoPlayer 用假的 VideoEngine / VideoSession 做单测与截图（未开始：封面；加载中：封面 + 加载圈；播放中控制条；失败态；全屏层）；续播「≥95% 从头」的纯逻辑单测；LearnVideoAdapter 单测（构造含 video 组件的课程文档样例）。真机体验由 Claude 验收。

## 允许修改的路径

- 允许：`core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/**`
- 允许：`core/designsystem/src/commonTest/kotlin/com/echinese/core/designsystem/**`
- 允许：`core/designsystem/src/jvmTest/kotlin/com/echinese/core/designsystem/**`（截图测试，只能放 jvmTest）
- 允许：`core/designsystem/screenshots/MD-2/**`（截图测试基准图）
- 允许：`androidApp/src/main/**`
- 允许：`androidApp/src/test/**`
- 允许：`shell/src/commonMain/kotlin/com/echinese/shell/**`
- 允许：`shell/src/commonTest/**`
- 允许：`core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/components/video/**`
- 允许：`core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/i18n/DesignStrings.kt`
- 允许：`core/designsystem/src/commonTest/**`
- 允许：`core/designsystem/src/jvmTest/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**`
- 允许：`core/data/src/jvmTest/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`interactions/cards/src/commonMain/kotlin/com/echinese/interactions/cards/explaincard/**`
- 允许：`interactions/cards/src/commonTest/**`
- 允许：`interactions/cards/src/jvmTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–⑥

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 截图 5 张（封面 / 加载 / 控制条 / 失败 / 全屏层）
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :core:designsystem` → 期望退出码 0
3. `./ci.sh test :core:designsystem` → 期望退出码 0
4. `./ci.sh lint :core:designsystem` → 期望退出码 0
5. `./ci.sh shot :core:designsystem MD-2` → 期望退出码 0，截图输出到 `build/shots/MD-2/`
6. `./ci.sh scope MD-2` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
