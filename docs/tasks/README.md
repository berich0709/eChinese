# 任务看板

> 由生成脚本根据任务数据产出；状态列由 `/ds-status` 维护。任务卡格式说明见 [../开发方案-DeepSeek协作.md](../开发方案-DeepSeek协作.md) 第 3 章。

共 **254** 张卡：Claude 21 张，DeepSeek 233 张。已完成 **229** 张。

状态：⬜ 待开始 · 🟦 执行中 · 🟨 待验收 · 🔁 返工中 · ✅ 已验收

## M0 骨架、契约、样板（14 张）

| ID | 任务 | 执行 | 模块 | 前置 | 原型 | 批次 | 状态 |
|---|---|---|---|---|---|---|---|
| [F-01](F-01.md) | KMP 工程与构建约定 | Claude | `:` | — | — | 0 | ✅ |
| [F-02](F-02.md) | 20 个模块空壳与依赖规则检查 | Claude | `:` | F-01 | — | 1 | ✅ |
| [F-03](F-03.md) | ci.sh 与门禁脚本 | Claude | `:` | F-02 | — | 2 | ✅ |
| [F-04](F-04.md) | 截图测试与原型截图导出 | Claude | `:` | F-03 | — | 3 | ✅ |
| [F-05](F-05.md) | AGENTS.md 编码规范 | Claude | `:` | F-02 | — | 2 | ✅ |
| [C-01](C-01.md) | 协议模型与示例 JSON | Claude | `:core:model` | F-02 | — | 2 | ✅ |
| [C-02](C-02.md) | 步骤插件接口 | Claude | `:engine:step` | C-01 | — | 3 | ✅ |
| [C-03](C-03.md) | 判分接口 | Claude | `:engine:scoring` | C-01 | — | 3 | ✅ |
| [C-04](C-04.md) | 其他扩展点接口 | Claude | `:core:model` | C-01 | — | 3 | ✅ |
| [C-05](C-05.md) | 仓库接口与 Mock 数据 | Claude | `:core:data` | C-01 | — | 3 | ✅ |
| [C-06](C-06.md) | 平台服务接口 | Claude | `:core:platform` | C-01 | — | 3 | ✅ |
| [S-01](S-01.md) | 样板：token、文案、按钮、卡片 | Claude | `:core:designsystem` | C-01、F-04 | — | 4 | ✅ |
| [S-02](S-02.md) | 样板：课时播放器最小版 | Claude | `:engine:lesson` | C-02、C-03、S-01 | — | 5 | ✅ |
| [S-03](S-03.md) | 样板：single_choice 端到端 | Claude | `:interactions:objective` | S-02 | s-l-choice | 6 | ✅ |

## M1 设计系统与题干（13 张）

| ID | 任务 | 执行 | 模块 | 前置 | 原型 | 批次 | 状态 |
|---|---|---|---|---|---|---|---|
| [D-01](D-01.md) | 组件画廊（调试页） | DeepSeek | `:core:designsystem` | S-01 | s-welcome、s-exam | 5 | ⬜ |
| [D-02](D-02.md) | 服务端语言包覆盖机制 | DeepSeek | `:core:designsystem` | S-01 | s-me | 5 | ⬜ |
| [D-03](D-03.md) | 图标集 | DeepSeek | `:core:designsystem` | S-01 | s-learn、s-me | 5 | ✅ |
| [D-04](D-04.md) | 按钮全套 | DeepSeek | `:core:designsystem` | S-01 | s-l-choice、s-login、s-exam-run | 5 | ✅ |
| [D-05](D-05.md) | 卡片、胶囊标签、进度条、进度环 | DeepSeek | `:core:designsystem` | S-01 | s-learn、s-practice、s-exam | 5 | ✅ |
| [D-06](D-06.md) | 底部面板、确认框、Toast | DeepSeek | `:core:designsystem` | S-01 | s-course、s-unlock、s-exam-card | 5 | ✅ |
| [D-07](D-07.md) | 动效分级 | DeepSeek | `:core:designsystem` | S-01、C-06 | — | 5 | ✅ |
| [T-01](T-01.md) | 文本题干块（汉字 + 拼音） | DeepSeek | `:engine:step` | S-03、S-01 | s-l-fill、s-l-speak | 7 | ✅ |
| [T-02](T-02.md) | 点字查词 | DeepSeek | `:engine:step` | T-01、D-06 | s-l-sentence | 8 | ✅ |
| [T-03](T-03.md) | 图片题干块与图片选项 | DeepSeek | `:engine:step` | S-03 | s-l-image | 7 | ✅ |
| [T-04](T-04.md) | 声调曲线选项 | DeepSeek | `:engine:step` | S-03 | s-l-tone | 7 | ✅ |
| [T-05](T-05.md) | 部件题干块 | DeepSeek | `:engine:step` | T-01 | s-l-parts | 8 | ✅ |
| [T-06](T-06.md) | 短文题干块 | DeepSeek | `:engine:step` | T-01 | s-l-passage | 8 | ✅ |

## M2 判分与交互插件（16 张）

| ID | 任务 | 执行 | 模块 | 前置 | 原型 | 批次 | 状态 |
|---|---|---|---|---|---|---|---|
| [E-01](E-01.md) | 判分规则 set / per_blank / numeric | DeepSeek | `:engine:scoring` | C-03 | — | 4 | ✅ |
| [E-02](E-02.md) | 判分规则 order | DeepSeek | `:engine:scoring` | C-03 | — | 4 | ✅ |
| [E-03](E-03.md) | 判分规则 stroke（描红） | DeepSeek | `:engine:scoring` | C-03 | — | 4 | ✅ |
| [E-04](E-04.md) | remote / teacher 规则与待出分 | DeepSeek | `:engine:scoring` | C-03 | s-l-speak、s-exam-result | 4 | ✅ |
| [I-01](I-01.md) | 判断题 true_false | DeepSeek | `:interactions:objective` | S-03 | — | 7 | ✅ |
| [I-02](I-02.md) | 多选 multi_choice | DeepSeek | `:interactions:objective` | S-03、T-05 | s-l-parts | 9 | ✅ |
| [I-03](I-03.md) | 选词填空 fill_blank | DeepSeek | `:interactions:objective` | E-01、T-01 | s-l-fill | 8 | ✅ |
| [I-04](I-04.md) | 配对 match | DeepSeek | `:interactions:objective` | E-01、S-03 | s-l-match | 7 | ✅ |
| [I-05](I-05.md) | 组句 reorder | DeepSeek | `:interactions:objective` | E-02、S-03 | s-l-order | 7 | ✅ |
| [I-06](I-06.md) | 句库匹配（match 共用选项模式） | DeepSeek | `:interactions:objective` | I-04 | s-l-pool | 8 | ✅ |
| [I-07](I-07.md) | 部首组字 char_compose | DeepSeek | `:interactions:objective` | E-02、S-03 | s-l-radical | 7 | ✅ |
| [I-08](I-08.md) | 描红 stroke_trace | DeepSeek | `:interactions:objective` | E-03、D-07 | s-l-trace | 6 | ✅ |
| [I-09](I-09.md) | 跟读 record | DeepSeek | `:interactions:speaking` | E-04、C-06 | s-l-speak | 5 | ✅ |
| [I-10](I-10.md) | 词卡 word_card | DeepSeek | `:interactions:cards` | T-01 | s-l-card | 8 | ✅ |
| [I-11](I-11.md) | 讲解卡 explain_card | DeepSeek | `:interactions:cards` | T-01 | — | 8 | ✅ |
| [I-12](I-12.md) | 句子步骤 sentence | DeepSeek | `:interactions:cards` | T-02 | s-l-sentence | 9 | ✅ |

## M3 课时引擎与数据层（10 张）

| ID | 任务 | 执行 | 模块 | 前置 | 原型 | 批次 | 状态 |
|---|---|---|---|---|---|---|---|
| [E-05](E-05.md) | 课时播放器完整版 | DeepSeek | `:engine:lesson` | S-02、D-04、D-05、D-07 | s-l-choice、s-l-speak | 6 | ✅ |
| [E-06](E-06.md) | 课内退出确认与进度恢复 | DeepSeek | `:engine:lesson` | E-05、R-03、D-06 | — | 7 | ✅ |
| [E-07](E-07.md) | 课时完成页与错题再练 | DeepSeek | `:engine:lesson` | E-05 | s-l-done | 7 | ✅ |
| [E-08](E-08.md) | 未知步骤降级 | DeepSeek | `:engine:step` | C-02 | — | 4 | ✅ |
| [R-01](R-01.md) | 本地数据库表结构 | DeepSeek | `:core:data` | C-05 | — | 4 | ✅ |
| [R-02](R-02.md) | 内容仓库：缓存优先 | DeepSeek | `:core:data` | R-01 | — | 5 | ✅ |
| [R-03](R-03.md) | 学习事件与同步队列 | DeepSeek | `:core:data` | R-01 | — | 5 | ✅ |
| [R-04](R-04.md) | 乐观进度与本机进度（持久化） | DeepSeek | `:core:data` | R-03 | — | 6 | ✅ |
| [R-05](R-05.md) | 下载管理器 | DeepSeek | `:core:data` | R-01、C-06 | s-downloads | 5 | ⬜ |
| [R-06](R-06.md) | 设置存储 | DeepSeek | `:core:data` | R-01 | s-me | 5 | ✅ |

## M4 学习与练习板块（10 张）

| ID | 任务 | 执行 | 模块 | 前置 | 原型 | 批次 | 状态 |
|---|---|---|---|---|---|---|---|
| [L-01](L-01.md) | 学习 Tab 顶部 HUD | DeepSeek | `:feature:learn` | D-05 | s-learn | 6 | ✅ |
| [L-02](L-02.md) | 路径布局 CourseLayout(path) | DeepSeek | `:feature:learn` | C-04、D-05 | s-learn | 6 | ✅ |
| [L-03](L-03.md) | 节点插件 ×5 | DeepSeek | `:feature:learn` | L-02 | s-learn | 7 | ✅ |
| [L-04](L-04.md) | 学习页底部双卡 | DeepSeek | `:feature:learn` | L-01 | s-learn | 7 | ✅ |
| [L-05](L-05.md) | 课程切换面板 | DeepSeek | `:feature:learn` | D-06 | s-course | 6 | ✅ |
| [L-06](L-06.md) | 课时页宿主与刷新 | DeepSeek | `:feature:learn` | E-05、L-03 | — | 8 | ✅ |
| [X-01](X-01.md) | 练习 Tab | DeepSeek | `:feature:practice` | D-05 | s-practice | 6 | ✅ |
| [X-02](X-02.md) | 工具区：拼音表与定级入口 | DeepSeek | `:feature:practice` | X-01 | s-practice | 7 | ✅ |
| [X-03](X-03.md) | 掌握度 | DeepSeek | `:feature:practice` | R-03 | s-practice | 6 | ⬜ |
| [X-04](X-04.md) | 复习 / 错题 / 生词模式 | DeepSeek | `:feature:practice` | E-05 | — | 7 | ✅ |

## M5 考试板块（9 张）

| ID | 任务 | 执行 | 模块 | 前置 | 原型 | 批次 | 状态 |
|---|---|---|---|---|---|---|---|
| [K-01](K-01.md) | 考试引擎：分部、题组、计时策略 | DeepSeek | `:engine:exam` | C-04、S-02 | — | 6 | ✅ |
| [K-02](K-02.md) | 翻页策略与分部交卷 | DeepSeek | `:engine:exam` | K-01 | — | 7 | ✅ |
| [K-03](K-03.md) | 考试 Tab | DeepSeek | `:feature:exam` | D-05 | s-exam | 6 | ✅ |
| [K-04](K-04.md) | 考试作答页 | DeepSeek | `:feature:exam` | K-01、D-04 | s-exam-run | 7 | ✅ |
| [K-05](K-05.md) | 答题卡面板 | DeepSeek | `:feature:exam` | K-02、D-06 | s-exam-card | 8 | ✅ |
| [K-06](K-06.md) | 返回拦截与交卷确认 | DeepSeek | `:feature:exam` | K-04 | — | 8 | ✅ |
| [K-07](K-07.md) | 成绩报告 | DeepSeek | `:feature:exam` | K-05、E-04 | s-exam-result | 9 | ✅ |
| [K-08](K-08.md) | 成绩回写与预估分 | DeepSeek | `:feature:exam` | K-07 | s-exam | 10 | ✅ |
| [K-09](K-09.md) | 定级测试结果页 | DeepSeek | `:feature:exam` | K-01 | s-place | 7 | ✅ |

## M6 账号、班级、我的、付费、组装（18 张）

| ID | 任务 | 执行 | 模块 | 前置 | 原型 | 批次 | 状态 |
|---|---|---|---|---|---|---|---|
| [A-01](A-01.md) | 欢迎 / 选语言 | DeepSeek | `:feature:account` | D-02、D-04 | s-welcome | 6 | ⬜ |
| [A-02](A-02.md) | 目标设置 | DeepSeek | `:feature:account` | D-05 | s-goal | 6 | ✅ |
| [A-03](A-03.md) | 登录页与 AuthProvider（Mock） | DeepSeek | `:feature:account` | C-04、D-04 | s-login | 6 | ✅ |
| [A-04](A-04.md) | Google 登录 | DeepSeek | `:androidApp` | A-03 | — | 7 | ⬜ |
| [A-06](A-06.md) | 演示账号退出选项与快速水平测试 | DeepSeek | `:feature:account` | A-03、K-09 | — | 8 | ✅ |
| [A-05](A-05.md) | 游客模式与数据合并 | DeepSeek | `:feature:account` | A-03、R-03 | — | 7 | ⬜ |
| [B-01](B-01.md) | 班级 Tab | DeepSeek | `:feature:class` | D-05 | s-class | 6 | ✅ |
| [B-02](B-02.md) | Tab 由配置决定 | DeepSeek | `:shell` | H-01 | — | 4 | ✅ |
| [M-01](M-01.md) | 我的 Tab | DeepSeek | `:feature:profile` | D-05 | s-me | 6 | ✅ |
| [M-02](M-02.md) | 下载管理页 | DeepSeek | `:feature:profile` | R-05 | s-downloads | 6 | ⬜ |
| [M-03](M-03.md) | 解锁面板与兑换码 | DeepSeek | `:feature:commerce` | C-04、D-06 | s-unlock | 6 | ✅ |
| [H-01](H-01.md) | 导航宿主 | DeepSeek | `:shell` | C-01 | s-learn | 3 | ✅ |
| [H-02](H-02.md) | 深度链接与扫码路由 | DeepSeek | `:shell` | H-01 | — | 4 | ✅ |
| [H-03](H-03.md) | 扫码页 | DeepSeek | `:shell` | H-02、C-06 | s-scan | 5 | ✅ |
| [P-01](P-01.md) | 崩溃上报与埋点接入 | DeepSeek | `:androidApp` | C-06 | — | 4 | ⬜ |
| [P-04](P-04.md) | Android 音频播放与录音 | DeepSeek | `:androidApp` | C-06 | — | 4 | ✅ |
| [P-02](P-02.md) | 最低版本强制升级 | DeepSeek | `:shell` | H-01 | — | 4 | ⬜ |
| [P-03](P-03.md) | 性能与包体 | Claude | `:` | L-06、K-08、M-01、B-01 | — | 11 | ⬜ |

## 并行批次

「批次」= 依赖链上的层数。同一批次、且前置都已验收的卡可以并行执行（建议同时 2–3 张）。

- 批次 0：F-01、U-06、U-07、LP-00、V-00、A-1、CT-1、FX-1、XLG-FX-6、XLG-CS-1
- 批次 1：F-02、U-18、U-17、M-21、M-23、M-26、M-27、P-11、P-12、AI-01、V-01、V-06、V-07、B-1、B-4、B-5、CT-2、FX-2、XLG-FX-7、XLG-CS-2
- 批次 2：F-03、F-05、C-01、AI-02、AI-05、U-24、PY-01、V-02、B-2、CT-3、MD-1、XLG-FX-8、XLG-CS-3
- 批次 3：F-04、C-02、C-03、C-04、C-05、C-06、AI-03、TB-01、H-01、V-03、B-3、CT-4、CT-5、MD-2、XLG-FX-9、XLG-CS-4
- 批次 4：S-01、E-01、E-02、E-03、E-04、E-08、R-01、B-02、H-02、P-01、P-04、P-02、V-04、C-1、CT-6、CT-9、XLG-CS-5
- 批次 5：S-02、D-01、D-02、D-03、D-04、D-05、D-06、D-07、I-09、R-02、R-03、R-05、R-06、H-03、V-05、C-2、CT-7、RB-1、XLG-CS-6
- 批次 6：S-03、I-08、E-05、R-04、L-01、L-02、L-05、X-01、X-03、K-01、K-03、A-01、A-02、A-03、U-41、SP-01、B-01、M-01、M-02、M-03、V-08、V-10、D-1、CT-8、PF-1、RB-2
- 批次 7：T-01、T-03、T-04、I-01、I-04、I-05、I-07、E-06、E-07、L-03、L-04、X-02、X-04、K-02、K-04、K-09、A-04、U-11、R-10、LP-02、A-05、V-11、Z-1、PF-2、PF-3、FX-3
- 批次 8：T-02、T-05、T-06、I-03、I-06、I-10、I-11、L-06、K-05、K-06、A-06、U-30、M-22、AI-04、LP-06、V-12、C-3、AU-1、RB-3
- 批次 9：I-02、I-12、K-07、M-24、M-25、O-01、LP-01、LP-03、LP-05、LP-04、V-13、B-6、AU-2、RB-4
- 批次 10：K-08、U-20、V-14、B-7、RB-5
- 批次 11：U-23、P-03、V-15、B-8、RB-6
- 批次 12：V-16、Z-2、RB-7
- 批次 13：V-17、AU-3、XLG-FX-4
- 批次 14：V-18、Z-3、XLG-FX-5
- 批次 15：V-19、AU-4、XLG-CC-0
- 批次 16：V-20、PU-1、AU-5、XLG-CC-1
- 批次 17：Q-01、Q-03、Q-04、Q-05、Q-08、Q-09、Q-10、PU-2、XLG-CC-2
- 批次 18：Q-02、Q-06、XLG-CC-3
- 批次 19：Q-07、XLG-CC-4
- 批次 20：Q-11、XLG-CC-5
- 批次 21：Z-01、Z-02、Z-03、Z-04、Z-05、Z-06、Z-07、Z-08、Z-09、XLG-CC-6
- 批次 22：Y-01
- 批次 23：Y-02、Y-03
- 批次 24：W-01
- 批次 25：W-04
- 批次 26：W-05
- 批次 27：W-08
- 批次 28：W-09
- 批次 29：Y-04、Y-05、Z-10
- 批次 30：Y-06
- 批次 31：Z-11、Z-12、Z-13、Z-14
- 批次 32：Z-15
- 批次 33：RV-01
- 批次 34：RV-02、RV-03
- 批次 35：RV-04
- 批次 36：RV-05
