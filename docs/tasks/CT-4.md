# CT-4 后端课程离线：图片 / 音频提前下载，没网也能学

- 里程碑：M19
- 执行：DeepSeek
- 模块：`:androidApp`
- 前置：CT-3

## 目标

学后端的课时，当前课和下一课的图片 / 音频提前下好；「自动下载下一单元」打开时在 Wi-Fi 下把下一单元也下好；断网后已下载的课能完整学（文字、图片、音频都在）。

## 背景与约束

- 开始前先读：`AGENTS.md`、`androidApp/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 方案：docs/sop/24-拉取后端内容方案.md（必读第 2、3 节）。后端 ~/code/learn 只读、不改；本地演示内容与 MockContentApi 不改。所有课走同一条管道：选课（级别 × 目的 → courseId）→ 拉课程包 → 转成现有题型插件的步骤 → 现有课时播放器播放 → 上报。题型插件、判分规则、课时页面不重写。契约已由 Claude 加好（只读）：core/data api/Api.kt 的 LearnContentApi / LearnProgressApi；core/model learn/LearnBackend.kt（LearnCatalogCourse / LearnEvent / LearnEventType / LearnEventResult / LearnLessonProgress）；core/model config/AppConfig.kt 的 courseSlots 与 CourseSlots（key / parse）；Repositories.courseForLevel 已改为不退回别的目的；BuildConfig 新键 COURSE_SLOTS（local.properties，例：1/exam=cr_a,2/exam=cr_b）。后端接口细节以后端代码为准：~/code/learn/apps/api/openapi.json、packages/edu/model/src/document.ts（课程文档）、packages/edu/specs/src/specs/*.ts（组件 payload 与判分）、packages/modules/teaching/server/src/delivery/routes.ts、packages/modules/learning/contracts/src/learning.ts。真实数据样例（预发服务器 2026-12-09 拉取）：core/data/src/jvmTest/resources/learn/（catalog.json、pack-*-manifest/entry/knowledge.json，两门课，覆盖 text / image / entry-card / choice(single/multiple/binary) / match / order / cloze / input）。
- 契约（Claude 已加，只读）：core/platform api/Platform.kt 的 MediaCache（prefetch / cachedCount / clear）与 PlatformServices.media（默认 NoopMediaCache）
- ① Android 实现 androidApp/src/main/kotlin/com/echinese/app/platform/AndroidMediaCache.kt：图片用 Coil 的 ImageLoader 预取进它的磁盘缓存（与界面 SubcomposeAsyncImage 用同一个 ImageLoader / 磁盘缓存，确保界面能命中）；音频下载到 cacheDir/media/（文件名用 URL 的哈希），AndroidAudioPlayer 播放网络音频前先查这个目录，有就播本地文件；wifiOnly 用 ConnectivityManager 判断；并发 ≤ 3；总上限 300MB，超出删最旧
- ② 课程里的媒体清单：core/data 的 LearnCourseContent 新增 fun mediaUrls(lessonId): List<String> 与 fun unitMediaUrls(courseId, unitId)（从已转换的步骤 / 课程包 manifest 取图片与音频 URL，去重）
- ③ 触发（shell AppGraph / 课时宿主）：打开一节后端课时 → prefetch(本课 + 下一课)；设置 autoDownloadNextUnit=true 时，完成一课后 prefetch(下一单元, wifiOnly=true)。设置页「存储」里的清除缓存同时调 media.clear()
- ④ 课程包本身（entry / manifest / knowledge）CT-1 已缓存在 content_blob；本卡确认断网时 LearnCourseContent 走缓存（补单测：断网 + 有缓存 → 能取大纲和课）
- ⑤ 单测：mediaUrls 从真实样例取到图片 / 音频；prefetch 只下载未缓存的；超上限删最旧（JVM 可测的部分放纯逻辑类）

## 允许修改的路径

- 允许：`androidApp/src/main/kotlin/com/echinese/app/**`
- 允许：`androidApp/src/test/kotlin/com/echinese/app/**`
- 允许：`androidApp/src/main/**`
- 允许：`androidApp/src/test/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**`
- 允许：`core/data/src/jvmTest/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`shell/src/commonMain/kotlin/com/echinese/shell/**`
- 允许：`shell/src/commonTest/**`
- 允许：`feature/profile/src/commonMain/**`
- 允许：`feature/profile/src/commonTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–⑤

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :androidApp` → 期望退出码 0
3. `./ci.sh test :androidApp` → 期望退出码 0
4. `./ci.sh lint :androidApp` → 期望退出码 0
5. `./ci.sh scope CT-4` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
