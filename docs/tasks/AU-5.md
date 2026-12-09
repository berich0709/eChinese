# AU-5 我的页：游客点头像 / 名字直接进登录，并给一句登录理由

- 里程碑：M17
- 执行：DeepSeek
- 模块：`:feature:profile`
- 前置：AU-4

## 目标

12-07 跟进项：登录入口太深（只在设置页里）。游客在「我的」页点头像或名字就能进登录页；登录完成回到「我的」页（LoginEntry 已是 nav.back，不改）。

## 背景与约束

- 开始前先读：`AGENTS.md`、`feature/profile/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 现状：feature/profile/src/commonMain/kotlin/com/echinese/feature/profile/me/MeScreen.kt 的 MeHeader 只显示头像首字母与名字（游客显示 profile.me.guest），不可点；登录入口在 SettingsGroups.kt:224/232（Route.LoginRoute("save_progress")）
- ① 游客（当前会话为空或 guest）时：头像与名字整块可点 → nav.go(Route.LoginRoute("save_progress"))；名字下方加一行小字链接色文案「登录 / 注册 · 换手机进度也在」（三语，键 profile.me.guest.login_hint；印尼语 Masuk / Daftar · progres tetap ada di HP baru；英语 Sign in / Sign up · keep progress on any phone）；已登录时保持现状不可点
- ② 游客判断用现有 MeUiState / 账号仓库已有的数据（如 session 或 isGuest），不新增契约；没有现成字段时在 MeLogic 里从 AccountRepository 当前会话推导
- ③ 截图测试：游客态与登录态各一张（沿用该模块现有截图测试写法）；单测：游客点击发出 LoginRoute

## 允许修改的路径

- 允许：`feature/profile/src/commonMain/kotlin/com/echinese/feature/profile/**`
- 允许：`feature/profile/src/commonTest/kotlin/com/echinese/feature/profile/**`
- 允许：`feature/profile/src/jvmTest/kotlin/com/echinese/feature/profile/**`（截图测试，只能放 jvmTest）
- 允许：`feature/profile/screenshots/AU-5/**`（截图测试基准图）
- 允许：`feature/profile/src/commonMain/**`
- 允许：`feature/profile/src/commonTest/**`
- 允许：`feature/profile/src/jvmTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–③

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 截图两张
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :feature:profile` → 期望退出码 0
3. `./ci.sh test :feature:profile` → 期望退出码 0
4. `./ci.sh lint :feature:profile` → 期望退出码 0
5. `./ci.sh shot :feature:profile AU-5` → 期望退出码 0，截图输出到 `build/shots/AU-5/`
6. `./ci.sh scope AU-5` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
