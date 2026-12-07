# AU-4 本机学习数据按账号分开；退出登录回欢迎页；新账号走首次流程

- 里程碑：M18
- 执行：DeepSeek
- 模块：`:core:data`（包 `study`）
- 前置：Z-3

## 目标

12-07 产品负责人：退出登录后回到欢迎（你好）页；游客期间的进度存在本机、归游客。现在本机只有一份学习数据，换账号或退出后都看到同一份——改成游客与每个账号各一份。

## 背景与约束

- 开始前先读：`AGENTS.md`、`core/data/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 产品设计 v1：docs/sop/19-产品设计-v1.html（必读，视觉数值以其中 CSS 为准，px = dp；手机线框里的结构就是验收标准），实施计划 docs/sop/20-产品设计v1-实施计划.md。四个 Tab：学习（课程表）/ 书房（积累 · 资料 · 训练）/ 探索（AI + 内容流）/ 我的（学习足迹 + 设置）。调性：严肃的教材感，纸、墨绿、朱红印章；不用吉祥物、庆祝动画；AI 内容一律用 AI 蓝紫卡片。遇到卡的限制只能绕路时停下报告（preamble 第 5 条）。
- 契约（只读）：core/model account/Account.kt 的 LocalOwner（GUEST、of(session)）
- 数据现状：学习数据全部经 StudyStore（core/data study/StudyStore.kt）：attempt 表（作答，也是上传队列）+ kv 表里 study.* 与 score:* 键（StudyStorage.kt：目标、课进度、熟悉、收藏、环节日志、定级、模考成绩、分数快照）；课时断点在 settings/DbResumeStore.kt；account/PersistentAccountRepository.kt 还有一个 goal 键。设置（语言、皮肤等）、会话、内容缓存是整机共用，不分账号
- 做法：① 迁移 core/data/src/commonMain/sqldelight/…/db/4.sqm：attempt 加列 owner TEXT NOT NULL DEFAULT 'guest' 并建索引；Attempt.sq 的查询都按 owner 过滤 ② DbStudyStore / MemoryStudyStore 构造时传 owner: () -> String，attempt 读写带 owner；kv 里的学习键对非游客加前缀 u/<owner>/（游客沿用现有不带前缀的键，老数据自然归游客）③ DbResumeStore 与 account 的 goal 键同样按 owner 区分 ④ AppGraph 用 LocalOwner.of(repos.account.session.value) 作为 owner；会话变化时调用 store 的 notifyChanged，让依赖 observe 的仓库和页面刷新（LocalStudyRepository / AttemptRecorder 若有内存缓存，owner 变了要作废）
- 退出登录：本地登出后清掉「首次欢迎已完成」标记（core/data settings/OnboardingStore.kt），App 回到欢迎页（shell App.kt 的 showWelcome 门）；退出确认文案改为「退出后回到欢迎页；这个账号的学习进度保留在本机，下次登录可以继续」（三语）
- 登录 / 开户（sign-up）后：如果这个账号在本机没有目标（study.goal），走首次流程（学习目的 → 考级设目标 → 定级可跳过 → 结果），否则直接进学习页
- DemoSeed.kt（Z-3 遗留，只剩测试在用）：挪到测试夹具或删掉，测试改用直接写 StudyStore

## 允许修改的路径

- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/study/**`
- 允许：`core/data/src/commonTest/kotlin/com/echinese/core/data/study/**`
- 允许：`core/data/src/**`
- 允许：`shell/src/**`
- 允许：`feature/account/src/**`
- 允许：`feature/profile/src/**`
- 允许：`feature/learn/src/**`
- 允许：`feature/practice/src/**`
- 允许删除注册行：本卡是重构卡，可以删除 / 改写 `shell/.../Plugins.kt` 已有的注册行（scope S3 对本卡关闭）
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. 按上述实现；老数据升级后归游客，不丢
2. 单测：A 账号作答后切到 B 账号看不到、切回 A 还在；游客数据不受账号影响；迁移后老作答归 guest；退出后显示欢迎页
3. 额外跑全量 ./ci.sh build 与 ./ci.sh test 并贴退出码

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :core:data` → 期望退出码 0
3. `./ci.sh test :core:data` → 期望退出码 0
4. `./ci.sh lint :core:data` → 期望退出码 0
5. `./ci.sh scope AU-4` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
