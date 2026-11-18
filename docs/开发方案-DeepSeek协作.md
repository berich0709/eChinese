# 开发方案：Claude 设计与验收，DeepSeek 执行

> 状态：方案稿 · 2026-11-19 · 待确认后开工
> 依据：[产品设计.md](产品设计.md)、[模块设计.md](模块设计.md)、[灵活性方案.md](灵活性方案.md)、原型 `design/eChinese原型.html`
> 技术栈：KMP + Compose Multiplatform（已定）；依赖注入 kotlin-inject 或手写依赖图、数据库 SQLDelight（按推荐，待确认）

---

## 0. 一句话方案

**Claude 先把「不能做错的部分」亲手写成能编译的代码（工程骨架、协议模型、插件接口、一个端到端样板），再把剩下的工作拆成 73 张「任务卡」；每张卡交给 DeepSeek 在独立的 git 工作区里实现，先过自动门禁，再由 Claude 对照任务卡和原型做验收，不合格就带着意见退回同一个会话返工。**

---

## 1. 角色分工

| 角色 | 负责 | 不负责 |
|---|---|---|
| 你（产品负责人） | 拍板产品问题；每个里程碑结束时在真机上看一遍；决定合并到主分支 | 逐行看代码 |
| Claude（架构 + 验收） | 工程骨架、协议、接口、样板代码；写任务卡；运行门禁；代码审查和视觉验收；写返工意见；维护任务看板 | 大量重复性实现 |
| DeepSeek（执行） | 按任务卡实现代码和单测，在自己的工作区里自测通过后交付 | 改接口、改依赖规则、加依赖、改别的模块、提交到主分支 |

**原则：DeepSeek 只填空，不定规矩。** 接口、模块边界、依赖、目录结构都由 Claude 预先定死；DeepSeek 越界就是验收失败。

---

## 2. 设计到什么程度再交给 DeepSeek

只给文档让 DeepSeek 从零搭架构，结果一定会偏离设计。所以 Claude 要交付到**「契约 + 样板」**这一层：

| 层次 | 内容 | 谁做 | 为什么 |
|---|---|---|---|
| ① 工程骨架 | KMP 工程、版本目录、`build-logic` 约定插件、20 个模块空壳、`checkModuleRules` 依赖检查、`ci.sh`、代码风格检查、截图测试框架 | **Claude** | 构建配置最容易被改坏，一旦歪了后面全歪 |
| ② 契约 | `core:model` 协议模型 + 示例 JSON；`StepPlugin` / `StepHost` / `ScoringRule` / `NodePlugin` / `TimingPolicy` / 仓库接口等**全部接口**（带 KDoc、可编译） | **Claude** | 接口就是任务之间的边界，必须一次定好 |
| ③ 样板 | 一条端到端的最小链路：设计系统的几个基础组件 + `single_choice` 插件 + 课时播放器最小版 + Mock 课程 → 能在手机上做完一道题 | **Claude** | DeepSeek 擅长照着样板复制模式，样板就是最好的规范 |
| ④ 规范 | `AGENTS.md`：命名、目录、状态写法、测试写法、禁止事项；每个模块一个 `README` 写清职责和边界 | **Claude** | 每次任务都会把它放进提示词 |
| ⑤ 任务卡 | 每张卡写清目标、允许改的文件、要实现的接口、输入数据、原型对应页面、验收命令和标准 | **Claude** | 让每个任务都可以独立完成、独立验收 |
| ⑥ 实现 | 其余全部：设计系统组件、11 个插件、题干块、引擎细节、数据层、各个板块页面 | **DeepSeek** | 量大、模式重复、边界清楚 |

**判断标准：一张任务卡交出去，DeepSeek 不需要做任何架构决定。** 如果某张卡写着写着发现需要做决定，那就先由 Claude 把决定补进契约，再发卡。

---

## 3. 任务卡

### 3.1 粒度

| 约束 | 上限 |
|---|---|
| 涉及模块 | 1 个（测试除外） |
| 改动规模 | 约 300 行以内、5–8 个文件以内 |
| 依赖的前置任务 | 必须都已验收 |
| 新增第三方依赖 | 不允许（需要时由 Claude 先加进版本目录） |
| 验收方式 | 必须能用命令 + 截图判定，不能只靠「看起来对」 |

### 3.2 模板

任务卡放在 `docs/tasks/<ID>.md`，格式固定，插件会原样读取：

```markdown
# I-05 组句插件 reorder

- 模块：interactions:objective（包 com.echinese.interactions.reorder）
- 前置：S-03（single_choice 样板）、E-02（order 判分规则）
- 原型：#s-l-order（截图 docs/tasks/assets/I-05.png）

## 目标
实现 StepPlugin<ReorderPayload, ReorderResponse>：候选词点一下进入答案线，再点一下放回；
支持干扰词；作答结果是 {order:[…]}。

## 允许修改
- interactions/objective/src/commonMain/kotlin/com/echinese/interactions/reorder/**
- interactions/objective/src/commonTest/kotlin/com/echinese/interactions/reorder/**
- shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt（只允许新增一行注册）

## 输入
- payload 示例：core/model/src/commonTest/resources/steps/reorder.json
- 接口：engine/step/.../StepPlugin.kt（不得修改）

## 要求
1. 视觉对齐原型：候选词 wchip 样式、答案线、点按位移；颜色和圆角只从 LocalTokens 取。
2. 结果为空时 host.onResponseChanged(null)，让引擎禁用「检查」。
3. 不写判分逻辑（判分由 engine:scoring 的 order 规则完成）。

## 验收
- ./ci.sh rules build test 通过
- 新增单测：decode/encode 往返、点按进出、干扰词不影响结果
- 截图测试 reorder_initial / reorder_filled 生成，与原型对比无明显偏差
- git diff 只出现在「允许修改」范围内
```

---

## 4. 执行与验收流程

```
Claude 写任务卡 ─► /ds-run I-05
                     │ 新建 git 工作区 ds/I-05（从最新主线拉出）
                     │ 组装提示词：AGENTS.md + 任务卡 + 相关接口和样板代码的摘录
                     │ dsh headless --json --permission-mode workspace-write（只能写这个工作区）
                     ▼
               DeepSeek 实现、自测
                     │
                     ▼
              /ds-verify I-05  ── 门禁 1：机器检查（失败直接退回，不浪费审查）
                     │   · 改动范围是否只在白名单内
                     │   · 依赖规则 checkModuleRules
                     │   · 编译、单测、代码风格
                     │   · 截图测试生成截图；包体增量
                     ▼
               门禁 2：Claude 审查
                     │   · 对照任务卡逐条核对
                     │   · 代码：是否越层、是否硬编码颜色/文案、状态写法是否和样板一致
                     │   · 视觉：截图和原型同一页面并排对比
                     ▼
          通过 ─► /ds-accept：合并到集成分支 dev，更新看板
          不通过 ─► /ds-fix：把问题清单发回同一个 DeepSeek 会话返工（最多 3 轮）
                     └─ 3 轮仍不通过：Claude 自己修，或者重新拆卡
```

- 主分支 `main` 只在**每个里程碑结束、你在真机上看过之后**才合并，由你决定。
- 同一时间可以并行跑多张**互不依赖**的卡（各自的工作区），一般 2–3 张，方便验收跟得上。
- 每张卡的提示词、DeepSeek 的执行记录、门禁报告、审查意见都存在 `.ds/runs/<ID>/`，可以追溯。

---

## 5. DeepSeek 插件设计

### 5.0 执行通道：采用 dsh-bridge

用户让 DeepSeek 自己调研了 DSH 对外的接口，并写了一个桥接 `~/Documents/deepseek-harness/default-workspace/dsh-bridge/`：一个零依赖的 MCP server（工具 `dsh_run_task`、`dsh_doctor`），包住 `dsh headless --json`。Claude 审查后的结论：**可以用，下面几处要改**。

| # | 问题 | 影响 | 修改 |
|---|---|---|---|
| 1 | 超时和取消时只结束了 dsh 启动进程 | DeepSeek 起的 Gradle、shell 子进程可能残留 | 用新进程组启动（`start_new_session=True`），结束时整组结束 |
| 2 | 没有保存完整事件流和任务书 | 验收和追溯时看不到中间过程 | 增加 `log_dir` 参数，写 `.ds/runs/<ID>/task.md`、`events.ndjson`、`report.md` |
| 3 | MCP 调用会阻塞直到任务结束（默认 30 分钟） | 可能超过 Claude Code 的 MCP 调用超时 | 增加命令行模式 `run --task-file … --cwd … --log-dir …`，Claude 用后台 Bash 调用，完成后自动通知；MCP 工具保留给手动使用 |
| 4 | 同一会话的并发检查没有加锁；请求 id 和会话 id 放在同一个字典里 | 极少数情况下误判 | 加锁，分成两个字典 |

凭据：采用桥接 README 里的办法，在 `~/.dsh/profiles/headless/cordis.patch.yml` 打开 credentials 相关三项，让 headless 复用 Harness 里已保存的 Key，不在任何文件或环境变量里写 Key。

`deepseek-dev` 插件（下面 5.1）建在这个桥接之上：桥接负责「把一份任务书交给 DeepSeek 并拿回报告」，插件负责「任务卡 → 工作区 → 门禁 → 验收 → 看板」。

### 5.1 deepseek-dev 插件

做成一个 Claude Code 插件 `deepseek-dev`，放在仓库的 `tools/deepseek-dev/`。

| 命令 | 作用 |
|---|---|
| `/ds-run <ID>` | 建工作区 → 组装提示词 → 调用 `dsh --profile headless --json` → 记录会话 id 和日志 |
| `/ds-verify <ID>` | 跑门禁 1，生成报告；Claude 读报告、看改动和截图，写审查意见 |
| `/ds-fix <ID>` | 把审查意见发回同一个会话（`--session-id`），重跑门禁 |
| `/ds-accept <ID>` | 合并到 `dev`，删除工作区，更新看板 |
| `/ds-status` | 显示看板：每张卡的状态、返工次数、耗时 |

组成：

```
tools/deepseek-dev/
  .claude-plugin/plugin.json
  commands/ds-run.md  ds-verify.md  ds-fix.md  ds-accept.md  ds-status.md
  scripts/
    run.sh          # git worktree + 组装提示词 + 调用 dsh，写 .ds/runs/<ID>/
    gate.sh         # 改动白名单检查 + ci.sh + 截图 + 包体
    prompt.py       # 从任务卡里取「允许修改」「输入」，摘录相关接口和样板代码
    board.py        # 维护 docs/tasks/README.md 看板
  templates/prompt.md   # 发给 DeepSeek 的固定前言（角色、规则、禁止事项、交付格式）
```

安全约束：
- DeepSeek 只有工作区的写权限（`workspace-write`），碰不到主仓库和其他目录；
- 插件不会 push，不会合并到 `main`；
- API Key 只在 DeepSeek Harness 的凭据服务里（或者你的环境变量），插件不读取、不保存。

---

## 6. 任务拆解

编号规则：`F` 骨架（Claude）、`C` 契约（Claude）、`S` 样板（Claude）、`D` 设计系统、`E` 引擎、`I` 交互插件、`T` 题干、`R` 数据、`P` 平台、`L` 学习、`X` 练习、`K` 考试、`B` 班级、`A` 账号、`M` 我的与付费、`H` 组装。
「原型」一列是 `eChinese原型.html` 里的页面 id。

### 里程碑 M0：骨架、契约、样板（全部由 Claude 做）

| ID | 任务 | 验收 |
|---|---|---|
| F-01 | KMP 工程、Gradle wrapper、版本目录、`build-logic` 约定插件 | `./gradlew help` 通过 |
| F-02 | 20 个模块空壳 + `checkModuleRules` | 故意违反依赖规则时构建失败 |
| F-03 | `ci.sh`（rules / build / test / lint / screenshot / size 子命令） | 本地一条命令跑完 |
| F-04 | 截图测试框架（Roborazzi 或 Paparazzi）+ 原型截图导出脚本 | 能生成截图并和原型并排输出 |
| F-05 | `AGENTS.md` + 每个模块的 `README.md` | — |
| C-01 | `core:model` 协议模型 + 示例 JSON（课程、节点、课时、步骤、试卷、权益、事件） | 解析往返单测通过 |
| C-02 | `engine:step` 接口：`StepPlugin`、`StepHost`、`StepUiState`、`StepMode`、注册表、降级插件 | 可编译 |
| C-03 | `engine:scoring` 接口：`ScoringRule`、`ScoreResult`（含 Pending） | 可编译 |
| C-04 | 其他扩展点接口：`NodePlugin`、`CourseLayout`、`TimingPolicy`、`NavigationPolicy`、`TabEntry`、`AuthProvider`、`PaymentProvider`、`RouteHandler` | 可编译 |
| C-05 | 全部仓库接口 + Mock 开关；Mock 数据：1 门课（2 单元 10 课）、1 套示例模考、1 个班级 | Mock 能返回数据 |
| C-06 | 平台服务接口：音频、录音、崩溃、埋点、推送、扫码、设备档位 | 可编译 |
| S-01 | 样板：token + 文案包最小版 + 按钮、卡片两个组件 | 截图 |
| S-02 | 样板：课时播放器最小版（检查/继续、反馈浮层） | 单测 |
| S-03 | 样板：`single_choice` 插件 + `exact` 规则 + 文本/音频题干 → 真机做完一道题 | 真机演示 |

M0 结束：你在真机上做完一道题；之后的任务全部可以交给 DeepSeek。

### 里程碑 M1：设计系统与题干

| ID | 任务 | 原型 | 前置 |
|---|---|---|---|
| D-01 | 全量设计 token（颜色、圆角、字号、间距、阴影）+ 3 套皮肤 | 顶栏皮肤切换 | S-01 |
| D-02 | 三语文案包：从原型文案整理键值，内置加载，运行时切换 | 顶栏语言切换 | S-01 |
| D-03 | 图标集：原型里约 45 个 SVG 图标转成 ImageVector | 全部 | S-01 |
| D-04 | 按钮全套（主按钮 3D、对/错态、禁用、幽灵、线框、图标按钮） | 多处 | D-01 |
| D-05 | 卡片、胶囊标签、进度条、迷你进度环 | 多处 | D-01 |
| D-06 | 底部面板、对话确认、Toast | 课程切换、退出确认 | D-01 |
| D-07 | 动效分级：按设备档位开关动效；统一的按压、弹出、抖动动画 | — | D-01 |
| T-01 | 文本题干块：汉字 + 拼音（拼音显示的三档设置） | 多处 | S-03 |
| T-02 | 点字查词：可点击的汉字、底部查词面板、`DictionaryRepository` Mock | #s-l-sentence | T-01 |
| T-03 | 图片题干块 + 图片选项渲染 | #s-l-image | S-03 |
| T-04 | 声调曲线选项渲染 | #s-l-tone | S-03 |
| T-05 | 部件题干块 | #s-l-parts | T-01 |
| T-06 | 短文题干块（拼音开关、逐句朗读） | #s-l-passage | T-01 |

### 里程碑 M2：判分与交互插件

| ID | 任务 | 原型 | 前置 |
|---|---|---|---|
| E-01 | 判分规则 `set`、`per_blank`、`numeric` + 单测 | — | C-03 |
| E-02 | 判分规则 `order` + 单测 | — | C-03 |
| E-03 | 判分规则 `stroke`（纯函数：起点、终点、偏离距离）+ 单测 | — | C-03 |
| E-04 | `remote` / `teacher` 规则 → Pending；Mock 服务 2 秒后返回分数 | #s-l-speak | C-03 |
| I-01 | `true_false` 判断题 | — | S-03 |
| I-02 | `multi_choice` 多选（勾选角标） | #s-l-parts | T-05 |
| I-03 | `fill_blank` 选词填空（多空） | #s-l-fill | E-01 |
| I-04 | `match` 配对（点左再点右、配对成功变淡、配错抖动） | #s-l-match | E-01 |
| I-05 | `reorder` 组句 | #s-l-order | E-02 |
| I-06 | `match` 共用选项模式（句库匹配） | #s-l-pool | I-04 |
| I-07 | `char_compose` 部首组字（左右结构，结构枚举可扩展） | #s-l-radical | E-02 |
| I-08 | `stroke_trace` 描红：绘制、按笔顺判定、笔顺动画、提示、隐藏模板 | #s-l-trace | E-03 |
| I-09 | `record` 跟读：录音、上传 Mock、待出分、逐字标注 | #s-l-speak | E-04、C-06 |
| I-10 | `word_card` 词卡 | #s-l-card | T-01 |
| I-11 | `explain_card` 讲解卡（富文本） | — | T-01 |
| I-12 | 句子步骤（点字查词展示步骤） | #s-l-sentence | T-02 |

M2 的验收要求：I-07（部首组字）合并时，git diff 里**只有新增文件和一行注册**，引擎和页面没有改动。这一条用来证明插件化真正生效。

### 里程碑 M3：课时引擎与数据层

| ID | 任务 | 原型 | 前置 |
|---|---|---|---|
| E-05 | 课时播放器完整版：进度条、KOMBO、XP、「现在不方便听/说」跳过 | #s-l-choice | S-02 |
| E-06 | 课内退出确认 + 按步骤保存进度、恢复 | 退出面板 | E-05、R-03 |
| E-07 | 课时完成页数据：星级、XP、正确率、用时、错题列表 → 错题再练 | #s-l-done | E-05 |
| E-08 | 未知步骤降级：学习模式跳过并提示更新 | — | C-02 |
| R-01 | SQLDelight 表结构：内容缓存、学习事件、同步队列、进度、下载、设置 | — | C-05 |
| R-02 | 内容仓库：缓存优先 + Mock 网络 + 版本号 | — | R-01 |
| R-03 | 学习事件写入 + 同步队列（联网后上报、去重） | — | R-01 |
| R-04 | 乐观进度：本地先解锁下一节，同步后以服务端为准 | — | R-03 |
| R-05 | 下载管理器：断点续传、优先级、仅 Wi-Fi、存储上限 | #s-downloads | R-01 |
| R-06 | 设置存储：语言、讲解语言、皮肤、拼音显示、省流量 | #s-me | R-01 |

### 里程碑 M4：学习与练习板块

| ID | 任务 | 原型 | 前置 |
|---|---|---|---|
| L-01 | 学习 Tab 顶部 HUD（课程胶囊、连续天数、XP、目标环） | #s-learn | D-05 |
| L-02 | 路径布局 `CourseLayout(path)`：节点左右交错、单元横幅吸顶 | #s-learn | C-04 |
| L-03 | 节点插件 ×5：lesson、checkpoint、review、paper、group（含锁定原因提示） | #s-learn | L-02 |
| L-04 | 底部双卡：今日任务 + 复习 | #s-learn | L-01 |
| L-05 | 课程切换面板（主线课、专项课、付费锁） | #s-course | D-06 |
| L-06 | 课时页宿主：从节点进入课时，完成后回到路径并刷新 | — | E-05、L-03 |
| X-01 | 练习 Tab：今日复习、错题本、生词本入口 | #s-practice | D-05 |
| X-02 | 专项练习与工具区（拼音表页面、定级入口） | #s-practice | X-01 |
| X-03 | 掌握度（按知识点） | #s-practice | R-03 |
| X-04 | 复习 / 错题 / 生词模式接入课时播放器 | — | E-05 |

### 里程碑 M5：考试板块

| ID | 任务 | 原型 | 前置 |
|---|---|---|---|
| K-01 | 考试引擎：分部、题组、`TimingPolicy`（统一 / 分部计时） | — | C-04 |
| K-02 | `NavigationPolicy`：能否回看、分部交卷锁定、听力只播一次 | — | K-01 |
| K-03 | 考试 Tab：目标与预估分、试卷列表（免费 / 付费锁 / 已完成成绩）、分部练、定级入口 | #s-exam | D-05 |
| K-04 | 考试作答页：深色头部、计时胶囊（最后 1 分钟变红）、分部标签、考试模式下的选项样式 | #s-exam-run | K-01 |
| K-05 | 答题卡面板：按分部分组、图例、跳题、交本部分 | #s-exam-card | K-02 |
| K-06 | 返回拦截与交卷确认 | — | K-04 |
| K-07 | 成绩报告：总分、分部得分、作答详情网格、待出分、薄弱点直达课时、AI 复盘 | #s-exam-result | K-05、E-04 |
| K-08 | 成绩回写列表 + 预估分更新 | #s-exam | K-07 |
| K-09 | 定级测试结果页 | #s-place | K-01 |

### 里程碑 M6：账号、班级、我的、付费、组装

| ID | 任务 | 原型 | 前置 |
|---|---|---|---|
| A-01 | 欢迎 / 选语言 | #s-welcome | D-02 |
| A-02 | 目标设置 | #s-goal | D-05 |
| A-03 | 登录页 + `AuthProvider`：手机号（WhatsApp / 短信验证码）、邮箱、机构账号（Mock） | #s-login | C-04 |
| A-04 | Google 登录（androidApp 里的真实实现） | #s-login | A-03 |
| A-05 | 游客模式 + 登录后合并本地数据 | — | A-03、R-03 |
| B-01 | 班级 Tab：机构信息、统一考试卡、作业列表、批改结果、通知 | #s-class | D-05 |
| B-02 | Tab 列表由配置决定（机构学员才显示班级） | — | H-01 |
| M-01 | 我的 Tab：资料、学习数据、菜单、设置项 | #s-me | R-06 |
| M-02 | 下载管理页面 | #s-downloads | R-05 |
| M-03 | 解锁 / 兑换码面板 + `PaymentProvider(redeem_code)` + 权益校验 | #s-unlock | C-04 |
| H-01 | 导航宿主：类型安全路由、Tab 栈、返回规则 | — | C-01 |
| H-02 | 深度链接 + 扫码路由（join / redeem / lesson / paper / assignment） | #s-scan | H-01 |
| H-03 | 扫码页（系统扫码能力） | #s-scan | H-02 |
| P-01 | 崩溃上报、埋点接入（androidApp） | — | C-06 |
| P-02 | 最低版本强制升级 | — | H-01 |
| P-03 | Baseline Profile、启动和包体预算检查 | — | 全部 |

合计 **88 张卡**：Claude 15 张（M0 的 14 张 + P-03 性能与包体），DeepSeek 73 张。

**全部任务卡已生成**：[tasks/README.md](tasks/README.md)（看板、并行批次）、`tasks/<ID>.md`（每张卡）、`tasks/assets/`（31 个原型页面的参考截图）。任务数据和生成脚本在 `tools/tasks/`。

---

## 7. 节奏估计

| 阶段 | 内容 | 粗略时间 |
|---|---|---|
| M0 | Claude 搭骨架、契约、样板；同时写 M1/M2 的任务卡 | 2–3 天 |
| M1–M2 | 设计系统、题干、判分、12 类题型 | 约 1 周 |
| M3–M4 | 引擎、数据层、学习与练习 | 约 1 周 |
| M5–M6 | 考试、账号、班级、我的、组装 | 约 1–1.5 周 |

每个里程碑结束时：你在真机上走一遍 → 合并到 `main`。实际速度取决于 DeepSeek 的一次通过率，前两个里程碑结束后再根据数据调整。

---

## 8. 风险与对策

| 风险 | 对策 |
|---|---|
| DeepSeek 越界改接口或其他模块 | 白名单检查（门禁 1）直接拒绝；接口文件设为只读 |
| 代码能编译但风格各异、慢慢腐化 | 样板 + `AGENTS.md` + lint；审查时对照样板 |
| 视觉和原型偏差大 | 每张 UI 卡都有原型截图和截图测试，并排比对 |
| 返工循环太多 | 最多 3 轮；超过就由 Claude 修或重新拆卡；记录原因，用来改进任务卡模板 |
| Compose Multiplatform 的坑（字体、iOS 差异） | M0 的样板阶段就在 Android 和 iOS 模拟器上各跑一次 |
| 后端接口和 Mock 不一致 | Mock 严格按协议示例 JSON；后端接口出来后单独开卡对齐 |

---

## 9. 开工前需要你做的

1. **配置 DeepSeek Key**：在 DeepSeek Harness 的 Models 页面填写 DeepSeek API Key（headless 模式目前报 `MISSING_CREDENTIAL`）。
2. **确认本方案**，尤其是：M0 全部由 Claude 自己写；任务卡的粒度；`main` 只在里程碑结束、你看过之后才合并。
3. **确认技术选型**：依赖注入（kotlin-inject 或手写）、数据库（SQLDelight）。
4. **旧代码怎么处理**：建议在当前仓库新建分支 `v2` 从零开始，旧代码留在 `main` 的历史里作参考；或者新建一个仓库。
