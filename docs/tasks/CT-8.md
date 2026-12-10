# CT-8 网络图片显示 + 媒体离线预取（图片进 Coil 磁盘缓存，音频落本地文件）

- 里程碑：M19
- 执行：DeepSeek
- 模块：`:androidApp`
- 前置：CT-7

## 目标

后端课程里的图片能直接显示；打开课时预取本课和下一课的图片 / 音频，「自动下载下一单元」在 Wi-Fi 下预取下一单元；断网后已预取的图片和音频照常可用。

## 背景与约束

- 开始前先读：`AGENTS.md`、`androidApp/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 方案：docs/sop/24-拉取后端内容方案.md（必读第 2、3 节）。后端 ~/code/learn 只读、不改；本地演示内容与 MockContentApi 不改。所有课走同一条管道：选课（级别 × 目的 → courseId）→ 拉课程包 → 转成现有题型插件的步骤 → 现有课时播放器播放 → 上报。题型插件、判分规则、课时页面不重写。契约已由 Claude 加好（只读）：core/data api/Api.kt 的 LearnContentApi / LearnProgressApi；core/model learn/LearnBackend.kt（LearnCatalogCourse / LearnEvent / LearnEventType / LearnEventResult / LearnLessonProgress）；core/model config/AppConfig.kt 的 courseSlots 与 CourseSlots（key / parse）；Repositories.courseForLevel 已改为不退回别的目的；BuildConfig 新键 COURSE_SLOTS（local.properties，例：1/exam=cr_a,2/exam=cr_b）。后端接口细节以后端代码为准：~/code/learn/apps/api/openapi.json、packages/edu/model/src/document.ts（课程文档）、packages/edu/specs/src/specs/*.ts（组件 payload 与判分）、packages/modules/teaching/server/src/delivery/routes.ts、packages/modules/learning/contracts/src/learning.ts。真实数据样例（预发服务器 2026-12-09 拉取）：core/data/src/jvmTest/resources/learn/（catalog.json、pack-*-manifest/entry/knowledge.json，两门课，覆盖 text / image / entry-card / choice(single/multiple/binary) / match / order / cloze / input）。
- 12-10 产品决定方案一：用网络库直接加载媒体（以后还要接音视频）。Claude 已做（只读）：engine/step 依赖 coil-compose（api）+ coil-network-ktor3（安卓复用已有 Ktor + OkHttp，正式包 +16KB）；androidApp 依赖 coil-compose；core/platform 的 MediaCache.prefetchAssets(assets, wifiOnly) 与 MediaAsset(url, kind: image / audio / video)。
- ① 图片显示：engine/step stem/image/ImageContent.kt 的 SubcomposeAsyncImage 现在可以加载 http(s) 地址；把文件里「不引入网络模块 / 由下载管理器缓存到本地后再加载」的过时注释改正；确认 StepHost.resolve 对 http(s) 地址原样返回；加载失败仍走现有占位图 + image_unavailable 事件。图片选项（engine/step stem/image/ImageOption.kt 等）同样能显示网络图片。
- ② core/data learn/LearnMediaUrls.kt：mediaUrls / unitMediaUrls 改为返回 List<MediaAsset>（图片 / 音频分类型；来源是题干图片、图片选项 → image；题干音频、字词卡读音 / 例句读音 → audio），shell MediaPrefetch 改调 prefetchAssets。
- ③ androidApp 新增 platform/AndroidMediaCache.kt 实现 MediaCache 并接进 PlatformServices.media：image → coil3 的 SingletonImageLoader.get(context).execute(ImageRequest)（与界面同一个单例，命中同一磁盘缓存）；audio / video → 下载到 cacheDir/media/<url 的 sha256>.<扩展名>（HttpURLConnection，走 network_security_config，预发自签名证书在 debug 可用），先写 .part 再改名；已存在的跳过；并发 ≤ 3；wifiOnly 用 ConnectivityManager 判断当前是否非计费网络；audio/video 目录总上限 300MB，超出按最后修改时间删最旧。prefetch(urls) 旧方法按扩展名猜类型后转 prefetchAssets。clear() 清空 media 目录与 Coil 磁盘缓存。
- ④ AndroidAudioPlayer 播放网络音频前先查 cacheDir/media 对应文件，有就播本地文件。
- ⑤ 单测：LearnMediaUrls 分类型（真实样例）；AndroidMediaCache 的纯逻辑（文件名、已存在跳过、超上限删最旧）抽成可在 androidApp/src/test 跑的类。
- ⑥ 截图测试：engine/step 现有图片截图测试不能联网，保持用本地 / 内置图片；不要新增会访问网络的测试。

## 允许修改的路径

- 允许：`androidApp/src/main/kotlin/com/echinese/app/**`
- 允许：`androidApp/src/test/kotlin/com/echinese/app/**`
- 允许：`engine/step/src/commonMain/kotlin/com/echinese/engine/step/stem/image/**`
- 允许：`engine/step/src/commonMain/kotlin/com/echinese/engine/step/api/StepHost.kt`
- 允许：`engine/step/src/commonTest/**`
- 允许：`engine/step/src/jvmTest/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**`
- 允许：`core/data/src/jvmTest/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`shell/src/commonMain/kotlin/com/echinese/shell/**`
- 允许：`shell/src/commonTest/**`
- 允许：`androidApp/src/main/**`
- 允许：`androidApp/src/test/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–⑥

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] PUSH_PROVIDER=jpush 与 fcm 两个变体 assembleDebug 通过
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :androidApp` → 期望退出码 0
3. `./ci.sh test :androidApp` → 期望退出码 0
4. `./ci.sh lint :androidApp` → 期望退出码 0
5. `./ci.sh scope CT-8` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
