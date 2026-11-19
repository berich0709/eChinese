# -*- coding: utf-8 -*-
# eChinese v2 任务卡数据。字段：
# id, title, ms(里程碑), owner(Claude/DeepSeek), module(gradle 路径), pkg(包内子目录, 可空),
# pre(前置), proto(原型页面 id 列表), goal, ctx(背景与约束), extra_allow(额外允许路径),
# reqs(要求), accept(验收标准), ui(是否需要截图测试), register(是否允许在 shell 注册一行)

T = []
def t(**kw):
    kw.setdefault("pkg", ""); kw.setdefault("pre", []); kw.setdefault("proto", [])
    kw.setdefault("ctx", []); kw.setdefault("extra_allow", []); kw.setdefault("reqs", [])
    kw.setdefault("accept", []); kw.setdefault("ui", False); kw.setdefault("register", False)
    kw.setdefault("owner", "DeepSeek")
    T.append(kw)

# ---------------- M0 骨架 / 契约 / 样板（Claude） ----------------
t(id="F-01", ms="M0", owner="Claude", title="KMP 工程与构建约定", module=":", goal="建立 KMP + Compose Multiplatform 工程，版本目录与 build-logic 约定插件就绪。",
  reqs=["Gradle wrapper、gradle/libs.versions.toml（Kotlin、CMP、Ktor、kotlinx.serialization、SQLDelight、kotlin-inject、Coil3、Roborazzi）",
        "build-logic 约定插件：echinese.core / echinese.engine / echinese.interaction / echinese.feature / echinese.app，统一 Android 与 iOS 目标、JVM 17、Compose 开关",
        "根目录 settings.gradle.kts 引入 20 个模块"],
  accept=["./gradlew help 通过", "新增一个模块只需要 plugins { id(\"echinese.feature\") }"])
t(id="F-02", ms="M0", owner="Claude", title="20 个模块空壳与依赖规则检查", module=":", pre=["F-01"], goal="按模块设计第 2 章建立全部模块，并让依赖规则 R1–R7 由构建强制执行。",
  reqs=["每个模块一个 README.md：职责、可以依赖谁、禁止什么", "checkModuleRules 任务：违反 R1–R7 时构建失败", "接口文件所在目录写进 .ds/readonly.txt（DeepSeek 不得修改）"],
  accept=["故意让 feature:learn 依赖 feature:exam 时 ./ci.sh rules 失败"])
t(id="F-03", ms="M0", owner="Claude", title="ci.sh 与门禁脚本", module=":", pre=["F-02"], goal="一条命令完成依赖检查、编译、单测、风格检查、截图、包体统计、改动范围检查。",
  reqs=["子命令：rules / build / test [模块] / lint / shot [模块] / size / scope <任务ID>", "scope：读取 docs/tasks/<ID>.md 的「允许修改的路径」，对比 git diff，越界即失败", "lint：ktlint + detekt 基础规则；禁止在 feature/interactions 中出现硬编码颜色和中文/印尼文字符串"],
  accept=["每个子命令失败时退出码非 0"])
t(id="F-04", ms="M0", owner="Claude", title="截图测试与原型截图导出", module=":", pre=["F-03"], goal="Compose 截图测试可用，并能导出原型同一页面截图用于并排对比。",
  reqs=["Roborazzi（JVM 截图，不需要设备）", "tools/proto-shot.sh <页面id>：用无头 Chrome 导出 design/eChinese原型.html 的指定页面", "./ci.sh shot 输出 build/shots/<模块>/*.png 和对比图"],
  accept=["样板组件生成截图并与原型并排输出"])
t(id="F-05", ms="M0", owner="Claude", title="AGENTS.md 编码规范", module=":", pre=["F-02"], goal="写清 DeepSeek 每次都要遵守的规范，作为每张任务卡的固定前言。",
  reqs=["目录与包名：<层>/<模块>/src/commonMain/kotlin/com/echinese/<层>/<模块>/…；feature:class 的包名用 classroom", "状态写法（不可变 UiState + 单向数据流）、组件写法、颜色与文案只从 LocalTokens / LocalStrings 取", "测试写法、命名、禁止事项（改接口、加依赖、改构建脚本、跨模块改动、提交 git）"],
  accept=["规范里每条禁止事项都有对应的门禁检查"])
t(id="C-01", ms="M0", owner="Claude", title="协议模型与示例 JSON", module=":core:model", pre=["F-02"], goal="定义全部协议模型，未知类型解析为 Unknown，不崩溃。",
  reqs=["Course / Node / Lesson / Step / StemBlock / Paper / Section / Group / Item / Entitlement / LearningEvent / AppConfig / Route", "LocalizedText（id/en/zh）、版本字段", "core/model/src/commonTest/resources/ 下每种步骤、节点、试卷各一份示例 JSON（任务卡的输入数据都来自这里）"],
  accept=["所有示例 JSON 解析 → 序列化往返一致", "未知 type 解析为 Unknown"])
t(id="C-02", ms="M0", owner="Claude", title="步骤插件接口", module=":engine:step", pre=["C-01"], goal="StepPlugin / StepHost / StepUiState / StepMode / StemRenderer / 注册表 / 降级插件。",
  accept=["可编译；接口带 KDoc；目录登记为只读"])
t(id="C-03", ms="M0", owner="Claude", title="判分接口", module=":engine:scoring", pre=["C-01"], goal="ScoringRule / ScoreResult（Graded、Pending、Ungraded）/ 规则注册表，内置 exact。",
  accept=["exact 规则单测通过；scoring 模块不依赖 Compose"])
t(id="C-04", ms="M0", owner="Claude", title="其他扩展点接口", module=":core:model", pre=["C-01"], goal="NodePlugin、CourseLayout、TimingPolicy、NavigationPolicy、TabEntry、HomeModule、AuthProvider、PaymentProvider、EntitlementChecker、RouteHandler、Navigator。",
  accept=["可编译；接口所在文件登记为只读"])
t(id="C-05", ms="M0", owner="Claude", title="仓库接口与 Mock 数据", module=":core:data", pre=["C-01"], goal="全部仓库接口 + Mock 实现 + Mock 开关；Mock 课程 1 门（2 单元 10 课，覆盖 12 类题型）、示例模考 1 套、班级 1 个。",
  accept=["Mock 仓库单测能取到课程树、课时、试卷"])
t(id="C-06", ms="M0", owner="Claude", title="平台服务接口", module=":core:platform", pre=["C-01"], goal="AudioPlayer、Recorder、CrashReporter、Analytics、PushService、Scanner、DeviceTier 接口 + Android 空实现。",
  accept=["可编译"])
t(id="S-01", ms="M0", owner="Claude", title="样板：token、文案、按钮、卡片", module=":core:designsystem", pre=["C-01", "F-04"], goal="设计系统最小版，作为 DeepSeek 写组件时的样板。",
  accept=["按钮、卡片截图与原型一致"], ui=True)
t(id="S-02", ms="M0", owner="Claude", title="样板：课时播放器最小版", module=":engine:lesson", pre=["C-02", "C-03", "S-01"], goal="步骤序列、检查/继续、反馈浮层、判分调度。",
  accept=["用假插件跑完 3 步的单测通过"])
t(id="S-03", ms="M0", owner="Claude", title="样板：single_choice 端到端", module=":interactions:objective", pkg="choice", pre=["S-02"], proto=["s-l-choice"], goal="single_choice 插件 + 文本/音频题干 + exact 规则，在真机上从 Mock 课程做完一道题。",
  accept=["真机演示；作为后续插件任务的样板"], ui=True)

# ---------------- M1 设计系统与题干 ----------------
DS = ":core:designsystem"
t(id="D-01", ms="M1", title="组件画廊（调试页）", module=DS, pkg="gallery", pre=["S-01"], proto=["s-welcome", "s-exam"],
  goal="一个调试页面，集中展示全部 token（三套皮肤的色板、圆角、字号阶梯）和设计系统组件，作为验收与回归的截图基准。",
  ctx=["token 与三套皮肤已由 S-01 写好（tokens/Tokens.kt、tokens/Skins.kt），本任务不修改它们", "画廊只在 Debug 构建入口可见，由 shell 决定是否挂出入口"],
  reqs=["GalleryScreen(skinId)：色板、圆角样例、TextStyles 全部字号、已有组件全部状态", "随着 D-04 / D-05 / D-06 完成，组件会增加；画廊按组件分区，新增组件只追加分区"],
  accept=["截图：gallery_jade / gallery_sky / gallery_batik"], ui=True)
t(id="D-02", ms="M1", title="服务端语言包覆盖机制", module=DS, pkg="i18n/pack", pre=["S-01"], proto=["s-me"],
  goal="支持服务端下发的语言包覆盖内置文案：新增一种语言、修正翻译都不需要发版。",
  ctx=["文案机制已由 S-01 写好：每个模块一张 StringTable（i18n/Strings.kt），Strings 支持 overrides；本任务不修改 Strings.kt 的已有签名",
       "语言包格式：{\"lang\":\"vi\",\"version\":3,\"strings\":{\"learn.hud.streak\":\"…\"}}"],
  reqs=["LanguagePack 数据类与解析（容错：坏条目跳过）", "LanguagePacks：按语言合并内置文案与语言包，生成 Strings；语言包版本更高才替换", "内置文案里没有的语言（如 vi）：语言包提供的键用语言包，其余回退印尼语"],
  accept=["单测：覆盖、回退、版本比较、坏条目跳过"])
t(id="D-03", ms="M1", title="图标集", module=DS, pkg="icons", pre=["S-01"], proto=["s-learn", "s-me"],
  goal="把原型 <svg> 里的约 45 个 symbol（i-* 与 p-*）转成 ImageVector。",
  reqs=["线性图标统一 24×24、描边 2；实心图标（星、火、闪电、声音）保留填充", "EIcons.Check、EIcons.Lock … 命名与原型 id 对应（i-check → Check）", "插画类（p-rice、p-noodle、p-tea、p-coffee）单独放 Illustrations"],
  accept=["截图：全部图标网格 icons_all", "原型中每个 symbol 都有对应的 ImageVector"], ui=True)
t(id="D-04", ms="M1", title="按钮全套", module=DS, pkg="components/button", pre=["S-01"], proto=["s-l-choice", "s-login", "s-exam-run"],
  goal="实现原型中所有按钮样式。",
  ctx=["PrimaryButton（3D，含 Brand / Ok / Bad / 禁用）和 GhostButton 已由 S-01 写好（components/button/PrimaryButton.kt），不要修改，只新增"],
  reqs=["LineButton（.btn-line：白底描边 + 3dp 厚度，可带前置图标）", "IconButton（.iconbtn：40dp 方形热区，图标颜色 muted）", "ExamButton（.xbtn / .xbtn.pri：考试专用扁平样式，无 3D 厚度）", "SmallButton（.smallbtn / .smallbtn.pri）", "全部放在 components/button/ 下的新文件里"],
  accept=["截图：buttons_all（每种状态一张）与原型对应按钮对比"], ui=True)
t(id="D-05", ms="M1", title="卡片、胶囊标签、进度条、进度环", module=DS, pkg="components/basic", pre=["S-01"], proto=["s-learn", "s-practice", "s-exam"],
  goal="实现通用展示组件。",
  ctx=["ECard 与 EText / TextStyles 已由 S-01 写好（components/basic/ECard.kt、components/text/EText.kt），不要修改，只新增"],
  reqs=["Chip：free / prem / pend / brand / grey 五种（.chip.*）", "LinearBar（.lbar，带高光条）、MiniBar（.minibar / .mbar）、RingProgress（.ring-mini）", "SectionTitle（.sec-t）、KindBadge（.kind 题型徽标）"],
  accept=["截图：basic_components"], ui=True)
t(id="D-06", ms="M1", title="底部面板、确认框、Toast", module=DS, pkg="components/overlay", pre=["S-01"], proto=["s-course", "s-unlock", "s-exam-card"],
  goal="实现覆盖层组件。",
  reqs=["BottomSheet：遮罩 + 圆角 26dp + 拖动把手；点遮罩关闭", "ConfirmSheet：标题、说明、主按钮、危险操作按钮（用于课内退出、交卷确认）", "Toast：底部浮出 1.8 秒"],
  accept=["截图：sheet_open、confirm_sheet、toast"], ui=True)
t(id="D-07", ms="M1", title="动效分级", module=DS, pkg="motion", pre=["S-01", "C-06"],
  goal="按设备档位统一控制动效，低端机关闭非必要动画。",
  reqs=["MotionLevel：Full / Reduced / Off，由 DeviceTier 和省流量设置决定", "统一动画：press（按压下沉）、pop（星星弹出）、shake（答错抖动）、pulse（当前节点呼吸）、slideUp（反馈浮层）", "Off 时 shake / pulse 不播放，pop 直接显示终态"],
  accept=["单测：三个档位下动画规格正确"])
t(id="T-01", ms="M1", title="文本题干块（汉字 + 拼音）", module=":engine:step", pkg="stem/text", pre=["S-03", "D-01"], proto=["s-l-fill", "s-l-speak"],
  goal="实现 hanzi_text 题干块：每个字上方可显示拼音，支持拼音显示三档设置。",
  ctx=["拼音显示设置：all / new_words / off（我的 → 设置），题干内可以临时切换"],
  reqs=["输入：字符序列 + 每字拼音 + 生字标记（示例 core/model/src/commonTest/resources/stems/hanzi_text.json）", "排版对齐原型 .rc / .tc：拼音 12sp 在上、汉字在下；标点不占拼音行", "预留点击回调 onCharTap（T-02 使用），本任务不实现查词"],
  accept=["截图：stem_text_all / stem_text_new / stem_text_off"], ui=True)
t(id="T-02", ms="M1", title="点字查词", module=":engine:step", pkg="stem/lookup", pre=["T-01", "D-06"], proto=["s-l-sentence"],
  goal="点题干里的任意汉字，弹出查词面板：拼音、发音、释义（讲解语言）、组词、加入生词本。",
  ctx=["查词是文本题干块的通用能力，不是单独插件", "数据来自 DictionaryRepository（Mock 实现在 core:data，已由 C-05 提供接口）"],
  reqs=["被点的字高亮（.tc.on），面板打开时自动滚动让该字露在面板上方", "点空白处关闭面板", "每次查词通过 StepHost 记录一条 lookup 事件"],
  accept=["截图：lookup_open（点「茶」）", "单测：面板数据映射"], ui=True)
t(id="T-03", ms="M1", title="图片题干块与图片选项", module=":engine:step", pkg="stem/image", pre=["S-03"], proto=["s-l-image"],
  goal="图片题干块，以及供 single_choice 使用的图片选项渲染。",
  reqs=["Coil3 加载，按显示尺寸解码；失败显示占位插画", "选项渲染器 option_image 注册到选项渲染注册表（S-03 样板中有 option_text 示例）"],
  accept=["截图：option_image_grid"], ui=True)
t(id="T-04", ms="M1", title="声调曲线选项", module=":engine:step", pkg="stem/tone", pre=["S-03"], proto=["s-l-tone"],
  goal="选项渲染器 option_tone_contour：五度标记法画出 1–4 声和轻声的调型。",
  reqs=["Canvas 绘制：5 条参考线 + 调型曲线；颜色取品牌色", "数据只给声调编号，曲线由组件生成（原型 path：一声平、二声升、三声降升、四声降）"],
  accept=["截图：tone_contours（1–4 声 + 轻声）"], ui=True)
t(id="T-05", ms="M1", title="部件题干块", module=":engine:step", pkg="stem/component", pre=["T-01"], proto=["s-l-parts"],
  goal="component 题干块：部件大字 + 名称拼音 + 释义（原型 .part-stem）。",
  accept=["截图：stem_component"], ui=True)
t(id="T-06", ms="M1", title="短文题干块", module=":engine:step", pkg="stem/passage", pre=["T-01"], proto=["s-l-passage"],
  goal="passage 题干块：多句短文，拼音开关，点句子朗读，汉字可点查词。",
  reqs=["复用 T-01 的逐字排版", "拼音开关是题干块自己的状态（原型 .pytoggle）", "句子朗读通过 StepHost.audio()"],
  accept=["截图：passage_py_off / passage_py_on"], ui=True)

# ---------------- M2 判分与交互插件 ----------------
SC = ":engine:scoring"
t(id="E-01", ms="M2", title="判分规则 set / per_blank / numeric", module=SC, pkg="rules", pre=["C-03"],
  goal="实现三条声明式判分规则。",
  reqs=["set：集合相等（多选、配对），可配置 all_or_nothing 或按比例", "per_blank：每个空分别判分，支持一个空多个正确答案", "numeric：数值误差（CSCA 数学预留）", "规则参数结构见 core/model 示例 scoring/*.json"],
  accept=["每条规则 ≥ 6 个单测（全对、全错、部分对、空作答、参数缺失、额外字段）"])
t(id="E-02", ms="M2", title="判分规则 order", module=SC, pkg="rules", pre=["C-03"],
  goal="顺序判分：组句、部首组字使用。",
  reqs=["支持多个可接受顺序", "可忽略标点与空格（参数控制）"],
  accept=["≥ 6 个单测"])
t(id="E-03", ms="M2", title="判分规则 stroke（描红）", module=SC, pkg="rules/stroke", pre=["C-03"],
  goal="判分规则 stroke：用 core:model 的 StrokeMatch 复核作答里每一笔的轨迹，全部合格才算对。",
  ctx=["几何算法已由 Claude 写在 core:model 的 com.echinese.core.model.algo.StrokeMatch（描红插件和本规则共用，保证同一个算法），本任务不要重写算法",
       "作答格式：{strokes:[{points:[[x,y],…]}, …]}；标准笔画来自规则参数或 payload 的 strokes[].median；阈值来自 spec.tolerance"],
  reqs=["笔画数不一致直接判错", "detail 里给出每一笔的 Verdict，供解析页展示"],
  accept=["单测：全部正确、少一笔、某一笔方向反、阈值参数生效"])
t(id="E-04", ms="M2", title="remote / teacher 规则与待出分", module=SC, pkg="rules/pending", pre=["C-03"], proto=["s-l-speak", "s-exam-result"],
  goal="服务端判分和老师批改都返回 Pending；Mock 服务 2 秒后回填分数。",
  reqs=["Pending 带 ticket；ScoreUpdates 流在分数回填时发出", "Mock：remote 返回 70–95 随机分 + 逐字问题标注；teacher 永远不回填（用于演示待老师评分）"],
  accept=["单测：Pending → Graded 的状态流"])
OBJ = ":interactions:objective"
t(id="I-01", ms="M2", title="判断题 true_false", module=OBJ, pkg="truefalse", pre=["S-03"],
  goal="对 / 错两个大按钮的判断题（HSK 听力第二部分会用到）。",
  ctx=["示例：core/model/src/commonTest/resources/steps/true_false.json（payload 为空，题干是 audio + hanzi_text；判分 exact，spec {answer: true}）",
       "作答结构约定（同单选）：{answer: true|false}；未选时 host.onResponse(null)",
       "照着 S-03 single_choice 写；选项卡片用 engine:step kit 的 OptionCard（考试页会自动变成考试风格），对 / 错图标用 EIcons.Check / EIcons.X"],
  reqs=["两个并排大按钮（对 ✓ / 错 ✗，文案走本包 TrueFalseStrings，prefix objective.tf.）；选中样式同 single_choice；学习模式交卷后显示对错（按 Graded.detail.expected），考试模式不显示"],
  accept=["单测：编码解码往返", "截图：true_false_idle / selected"], ui=True, register=True)
t(id="I-02", ms="M2", title="多选 multi_choice", module=OBJ, pkg="multichoice", pre=["S-03", "T-05"], proto=["s-l-parts"],
  goal="多选题：选项右上角勾选角标，至少选一个才能检查。",
  reqs=["支持 2 列和 3 列布局（payload.columns）", "检查后：应选的标绿，误选的标红"],
  accept=["截图：multi_idle / multi_selected / multi_checked", "单测：作答结果 {answer:[…]}"], ui=True, register=True)
t(id="I-03", ms="M2", title="选词填空 fill_blank", module=OBJ, pkg="fillblank", pre=["E-01", "T-01"], proto=["s-l-fill"],
  goal="句子里有一个或多个空格，点候选词填入，点已填的词取回。",
  reqs=["多个空时，填入当前选中的空；填完自动跳到下一个空", "作答结果 {blanks:[…]}；判分交给 per_blank"],
  accept=["截图：fill_empty / fill_filled", "单测：多空填入、替换、取回"], ui=True, register=True)
t(id="I-04", ms="M2", title="配对 match", module=OBJ, pkg="match", pre=["E-01", "S-03"], proto=["s-l-match"],
  goal="两列配对：先点一边再点另一边，配对成功变淡，配错抖动。",
  reqs=["左右两列的单元可以是文字、拼音+汉字、图片、音频（复用选项渲染器）", "全部配对完成后自动提交", "作答结果 {pairs:[[l,r],…]}"],
  accept=["截图：match_idle / match_partial", "单测：配对、错配、重复点击"], ui=True, register=True)
t(id="I-05", ms="M2", title="组句 reorder", module=OBJ, pkg="reorder", pre=["E-02", "S-03"], proto=["s-l-order"],
  goal="候选词点一下进入答案线，再点一下放回；支持干扰词。",
  reqs=["答案线为空时 host.onResponse(null)，引擎禁用「检查」", "作答结果 {order:[…]}；不写判分逻辑"],
  accept=["截图：reorder_initial / reorder_filled", "单测：进出、干扰词不影响结果、编码往返"], ui=True, register=True)
t(id="I-06", ms="M2", title="句库匹配（match 共用选项模式）", module=OBJ, pkg="match", pre=["I-04"], proto=["s-l-pool"],
  goal="多道问句共用一组回答（A–E），每个回答只能用一次。",
  ctx=["不是新插件：在 match 插件里增加 layout = pool 模式"],
  reqs=["先点问句再点回答；已用的回答变淡；点问句里的字母清空", "填完一道自动跳到下一道空问句", "判分 per_blank"],
  accept=["截图：pool_partial / pool_checked", "单测：重复使用回答时自动从原问句移走"], ui=True)
t(id="I-07", ms="M2", title="部首组字 char_compose", module=OBJ, pkg="charcompose", pre=["E-02", "S-03"], proto=["s-l-radical"],
  goal="把部件点进按结构划分的字框槽位，拼对后显示完整汉字。",
  ctx=["**插件化验收任务**：合并时 git diff 只允许新增本包文件 + shell 注册一行"],
  reqs=["结构枚举 LeftRight / TopBottom / Enclose（本任务实现 LeftRight、TopBottom）", "点部件填入第一个空槽，点槽位取回", "检查通过后字框显示合成字（payload.result）"],
  accept=["截图：compose_empty / compose_filled / compose_done", "./ci.sh scope I-07 通过（无引擎/页面改动）"], ui=True, register=True)
t(id="I-08", ms="M2", title="描红 stroke_trace", module=OBJ, pkg="stroketrace", pre=["E-03", "D-07"], proto=["s-l-trace"],
  goal="田字格里按笔顺描写，描对一笔变墨色，描错闪红并提示起笔点。",
  reqs=["指针事件采样轨迹；每笔抬笔时调用 core:model 的 StrokeMatch.judge 给即时反馈（不要自己写几何算法）", "工具按钮：笔顺动画、提示、显示/隐藏模板（隐藏即默写）", "全部笔画完成后提交 {strokes:[…]}"],
  accept=["截图：trace_empty / trace_one_stroke / trace_done", "单测：按顺序描写、乱序描写被拒"], ui=True, register=True)
SPK = ":interactions:speaking"
t(id="I-09", ms="M2", title="跟读 record", module=SPK, pkg="record", pre=["E-04", "C-06"], proto=["s-l-speak"],
  goal="跟读：听示范 → 录音 → 上传 → 待出分 → 显示分数和逐字标注。",
  ctx=["示例 core/model/src/commonTest/resources/steps/record.json：payload = {sentence: [{c, pinyin}], translation, audio}；判分 rule = remote（ScoreResult.Pending），Mock 待出分服务约 2 秒后回填 Graded：detail = {percent, chars: [{index, char, ok}], issues: [{index, char, kind: tone | initial | final | fluency}], expected}",
       "流程由引擎负责：插件给出作答后，引擎「检查」→ 判分 Pending → 课时页显示「已提交，稍后出分」→ 回填后 StepUiState.result 变成 Graded，插件据此在原句上标字；插件不自己判分、不自己轮询",
       "录音：host.recorder（core:platform Recorder：hasPermission / requestPermission / start / stop → Recording(localPath, durationMs) / level 音量流）；作答 {audioRef: localPath, durationMs}；示范音频 host.audio.play(payload.audio)",
       "跳过：步骤 skippable = speaking 时引擎已显示「现在不方便说」；没有麦克风权限且用户拒绝授权时，插件提示并保持未作答（onResponse(null)）",
       "Mock 平台 FakeRecorder 可直接录到假文件，截图测试用它"],
  reqs=["原型 s-l-speak：句子（engine:step 公共逐字排版 HanziTextRow，带拼音）+ 译文；示范播放按钮（可 0.6× 慢速）；大圆形麦克风按钮：点一下开始录音（按钮变红 + 音量波形，波形按 MotionLevel 分级，Off 时只显示静态条）、再点停止 → onResponse({audioRef, durationMs})；可重录（再次录音覆盖作答）",
        "评分回填后：句子上有问题的字标成红色并在字下加小点；顶部显示分数「85 分」与等级文案（≥ 90 很棒 / ≥ 75 不错 / 其余 再练练）；issue kind 的说明文案（声调 / 声母 / 韵母 / 流利度）列在句子下方",
        "考试模式：只录音不显示评分（交卷后由成绩报告显示）；文案写在 record/RecordStrings.kt（prefix speaking.record.），在 Plugins.kt strings 注册"],
  accept=["截图：record_idle / record_recording / record_scored", "单测：作答编码解码；评分 detail 解析（缺字段不崩溃）；分数等级文案"], ui=True, register=True)
CARDS = ":interactions:cards"
t(id="I-10", ms="M2", title="词卡 word_card", module=CARDS, pkg="wordcard", pre=["T-01"], proto=["s-l-card"],
  goal="展示类插件：汉字、拼音、发音、释义（讲解语言）、词性、HSK 等级、例句。",
  reqs=["answerable = false，引擎直接显示「继续」", "例句使用 T-01 文本题干块（可点字查词）"],
  accept=["截图：word_card"], ui=True, register=True)
t(id="I-11", ms="M2", title="讲解卡 explain_card", module=CARDS, pkg="explaincard", pre=["T-01"],
  goal="展示类插件：语法讲解等富文本（标题、段落、例句块、强调）。",
  ctx=["示例 core/model/src/commonTest/resources/steps/explain_card.json：payload = {title: LocalizedText, blocks: [{type: p | em, text: LocalizedText} | {type: example, chars: [{c, pinyin}], translation: LocalizedText}]}；讲解文字按 host.explainLang 取；不认识的 block type 跳过不崩溃",
       "展示类插件（answerable = false）：不调 onResponse，引擎显示「继续」",
       "例句块用 engine:step 的公共逐字排版（stem/text 的 HanziTextRow 或 LocalLookupController 可点字查词，参考 interactions:cards 的 wordcard 例句写法），拼音显示跟随 host.pinyinDisplay",
       "样式参考原型的讲解卡（.explain：白卡片、标题 H2、段落正文、例句灰底圆角块、强调为主色浅底条）"],
  reqs=["富文本只支持 p / example / em 三种块，不支持 HTML", "文案（如没有）不需要文案表；如有界面文字写在本包 ExplainStrings（prefix cards.explain.）并注册"],
  accept=["截图：explain_card", "单测：解析（含未知 block 跳过）"], ui=True, register=True)
t(id="I-12", ms="M2", title="句子步骤 sentence", module=CARDS, pkg="sentence", pre=["T-02"], proto=["s-l-sentence"],
  goal="展示类插件：一句课文 + 译文 + 发音，整句可点字查词。",
  accept=["截图：sentence_idle / sentence_lookup"], ui=True, register=True)

# ---------------- M3 课时引擎与数据层 ----------------
LES = ":engine:lesson"
t(id="E-05", ms="M3", title="课时播放器完整版", module=LES, pre=["S-02", "D-04", "D-05", "D-07"], proto=["s-l-choice", "s-l-speak"],
  goal="在样板基础上补齐：进度条、连对 KOMBO、XP、反馈浮层（含问 AI 入口）、「现在不方便听/说」跳过。",
  ctx=["LessonSession 已有 combo / xp / skippedCategories / skipCategory()，状态机逻辑不用重写；本卡主要补界面，需要时可以在 LessonSession 里加字段，但不能改已有行为（已有单测必须继续通过）",
       "LessonScreen 已在根部挂了查词面板（LookupPanelHost）与 LocalLookupController，保留不动"],
  reqs=["顶部：关闭按钮 + 进度条（D-05 LinearBar，按已完成步数/总步数）+ 连对 ≥3 时进度条右侧显示 KOMBO ×N（原型 .combo）",
        "跳过：当前步骤 skippable 不为空时，作答区下方显示「现在不方便听/说」幽灵按钮（文案按 skippable=listen/speak 区分），点了调 skipCategory()；本课剩余同类题不再出现，不计分不算错，记一条 skip 事件",
        "反馈浮层（原型 .fb）：固定在底部，覆盖在内容上，不改变页面高度；对：绿色、标题 + 正确答案；错：红色、标题 + 正确答案（来自 Graded.detail.expected，没有就不显示）；右上角「问 AI」入口只调 host.event(\"ask_ai\", …)，不接真实 AI",
        "判分结果为 Pending（老师/AI 判分）时，浮层显示中性色「已提交，稍后出分」，不计对错",
        "XP 在本卡只在浮层里显示 +N（完成页 E-07 再汇总）",
        "动效只用 MotionLevel：Off 时浮层直接出现，不做位移动画"],
  accept=["单测：用假插件验证跳过、连对计数、XP 累计", "截图：lesson_feedback_ok / lesson_feedback_bad / lesson_combo"], ui=True)
t(id="E-06", ms="M3", title="课内退出确认与进度恢复", module=LES, pre=["E-05", "R-03", "D-06"],
  goal="点关闭弹出「保存并退出」确认；进度按步骤保存，下次从退出的那一步继续。",
  ctx=["返回拦截契约（只读）：core:designsystem slot 的 InterceptBack(enabled) { … }；页面主动 nav.back() 不受拦截",
       "断点契约（只读）：core:data api 的 LessonResumeStore（save(lessonId, stepIndex, statsJson) / load / clear）；AppGraph.resume 已有实现（有数据库时持久化）",
       "LessonSession（只读）不支持从中间开始：本卡在 engine:lesson 新增 fun resumeLesson(lesson: Lesson, fromIndex: Int): Lesson（取 fromIndex 起的步骤，id 不变），由宿主用它新建会话；已答统计（answered / correct / xp）存在 statsJson 里，完成页时加回去",
       "宿主：feature:learn 的 lesson/LessonEntry.kt + LessonFlow.kt（L-06 写的），engine:lesson 的 LessonRuntime.Player；LessonRuntime 是只读的，需要的参数通过宿主传",
       "原型文案（design/eChinese原型.html 的 ex_title / ex_sub / ex_stay / ex_leave）：「退出本课？」「进度已保存，随时可以从这道题继续。」「继续学习」「保存并退出」"],
  reqs=["engine:lesson ui/exit/ExitSheet.kt：退出确认面板（designsystem ConfirmSheet，学习风格）；LessonScreen 的关闭按钮与系统返回键（InterceptBack）都先弹它",
        "保存并退出：resume.save(lessonId, 当前步骤下标, 统计 JSON) 后 nav.back()；完成整课时 resume.clear(lessonId)",
        "再次进入同一课时：LessonEntry 先 load；有断点则用 resumeLesson 从那一步开始播放（进度条按总步数显示正确位置），完成页的统计 = 断点统计 + 本次统计",
        "复习 / 错题再练（ReviewEntry、错题再练）不保存断点"],
  extra_allow=["feature/learn/src/commonMain/kotlin/com/echinese/feature/learn/lesson/**", "feature/learn/src/commonTest/kotlin/com/echinese/feature/learn/lesson/**", "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt"],
  accept=["单测：退出后恢复到同一步；完成后断点清除；统计合并", "截图：lesson_exit_sheet"], ui=True)
t(id="E-07", ms="M3", title="课时完成页与错题再练", module=LES, pre=["E-05"], proto=["s-l-done"],
  ctx=["完成页是纯界面，放在 ui/done/：@Composable LessonDoneScreen(state: LessonState, streakDays: Int, isGuest: Boolean, motion: MotionLevel, onRetryWrong: (() -> Unit)?, onContinue: () -> Unit, onSignUp: () -> Unit)；连续天数、是否游客由宿主（L-06）传入，本卡不读仓库",
       "错题再练不改 LessonSession（只读）：写纯函数 retryLesson(lesson: Lesson, wrongStepIds: List<String>): Lesson?（没有错题返回 null，入口隐藏），宿主用它新建一个 LessonSession；retry_failed 事件由宿主在再练仍答错时记，本卡只提供函数与单测",
       "用时 = finishedAtMs - startedAtMs；正确率 = correct / answered（answered 为 0 时不显示）"],
  goal="完成页：奖杯、星级、XP / 正确率 / 用时、连续天数、错题再练入口；游客显示注册引导。",
  reqs=["错题再练：用本课错题重新启动播放器，再错进入复习（记 retry_failed 事件）", "动效分级：Off 时星星直接显示"],
  accept=["截图：lesson_done / lesson_done_guest", "单测：错题再练的题目列表"], ui=True)
t(id="E-08", ms="M3", title="未知步骤降级", module=":engine:step", pkg="fallback", pre=["C-02"],
  goal="遇到未注册的步骤类型：学习模式显示「需要更新 App」并允许跳过，考试模式拒绝开考。",
  accept=["单测：Learn / Exam 两种模式的行为", "截图：fallback_step"], ui=True)
DATA = ":core:data"
t(id="R-01", ms="M3", title="本地数据库表结构", module=DATA, pkg="db", pre=["C-05"],
  goal="SQLDelight 表：content_blob、learning_event、outbox、progress_overlay、license、download（kv 已有）。",
  ctx=["表结构见 docs/模块设计.md 第 6.1 节（content_blob、learning_event、outbox、progress_overlay、license、kv）；下载任务另建 download 表（courseId、state、bytesDone、bytesTotal、priority、pinned、updatedAt）；内容以 JSON 列存储，新增题型不需要迁移",
       "SQLDelight 已接好（Claude 配置，构建脚本只读）：数据库 EchineseDb，包 com.echinese.core.data.db；样板 Kv.sq（src/commonMain/sqldelight/com/echinese/core/data/db/）与样板测试 jvmTest/…/db/KvTableTest.kt（内存 JdbcSqliteDriver + EchineseDb.Schema.create）；每张表一个 .sq 文件，照样板写",
       "本卡只建表和查询，不改仓库实现（R-02…R-06 再接）"],
  reqs=["每张表的常用查询：按主键取、插入或替换、删除；learning_event 按 synced = 0 取待上传（按 ts 排序、限条数）与批量标记已同步；content_blob 按 (id, version) 取、按 kind 列表、按 lastAccess 淘汰未固定的；outbox 按 nextAt 取到期任务、attempts 自增；progress_overlay 按 nodeId 取、按 source 清理",
        "时间字段一律 epoch 毫秒（INTEGER），布尔用 INTEGER 0/1"],
  extra_allow=["core/data/src/commonMain/sqldelight/com/echinese/core/data/db/**", "core/data/src/jvmTest/kotlin/com/echinese/core/data/db/**"],
  accept=["单测：每张表增删改查（JVM 内存驱动），含 learning_event 待上传 / 标记已同步、content_blob 淘汰规则"])
t(id="R-02", ms="M3", title="内容仓库：缓存优先", module=DATA, pkg="content", pre=["R-01"],
  goal="CourseRepository / PaperRepository 的本地缓存实现：先读缓存，再请求（Mock）网络，按版本号更新。",
  ctx=["数据库（只读）：EchineseDb 的 contentBlobQueries（按 (id, version) 取、按 kind 列表、touch lastAccess、按 lastAccess 淘汰未固定的）；样板测试 jvmTest/…/db/",
       "远端契约（只读）：core:data api/Remote.kt 的 ContentApi（courses / tree / lesson / paper，带 knownVersion，服务端没更新返回 null，网络失败抛异常）；Mock：mock/MockRemote.kt 的 MockContentApi（version、failNext、calls）",
       "仓库契约（只读）：CourseRepository（courses、tree: Flow、lesson、completeNode）、PaperRepository（papers、paper、recordResult、predictedScore、placementPaper、placementOutcome）；本卡只把「内容」部分（courses / tree / lesson / paper）换成缓存实现，其余方法转给 delegate",
       "协议 JSON 用 core:model 的 EJson 序列化存进 content_blob.json；kind 取 course_list / tree / lesson / paper"],
  reqs=["content/CachedCourseRepository.kt：class CachedCourseRepository(db: EchineseDb, api: ContentApi, scope: CoroutineScope, delegate: CourseRepository) : CourseRepository——tree(courseId)：先发缓存（有的话），再后台请求 api.tree(courseId, 缓存版本)，有新版本写缓存并发新值；离线 / 失败时只用缓存，没有缓存且失败则发 delegate 的数据（Mock 兜底）；lesson(lessonId)：缓存命中直接返回并后台刷新，未命中请求网络后写缓存",
        "正在学的课时不被新版本打断：提供 fun pin(lessonId) / unpin(lessonId)，被 pin 的课时即使有新版本也继续返回旧缓存，unpin 后下一次读取才换新版本",
        "completeNode 转给 delegate 并让 tree 流随之更新（乐观进度在 R-04 改造）",
        "content/CachedPaperRepository.kt：paper(paperId) 同样缓存优先；其余方法转给 delegate"],
  extra_allow=["core/data/src/jvmTest/kotlin/com/echinese/core/data/content/**"],
  accept=["单测（jvmTest，内存数据库 + MockContentApi + runTest）：缓存命中不请求网络内容、版本更新后发新值、离线用缓存、学习中（pin）不切换版本、无缓存且网络失败时用 delegate"])
t(id="R-03", ms="M3", title="学习事件与同步队列", module=DATA, pkg="learning", pre=["R-01"],
  goal="LearningRepository.record 写入事件表并进入同步队列；联网后批量上报（Mock），按事件 id 去重。",
  ctx=["数据库（只读，R-01 已建）：EchineseDb 的 learningEventQueries（插入、按 synced = 0 取待上传、批量标记已同步、pendingCount）；样板测试 jvmTest/…/db/TestDatabase.kt",
       "远端契约（只读）：core:data api/Remote.kt 的 SyncApi.uploadEvents(events) → SyncAck(acceptedIds)，网络失败抛异常；Mock：mock/MockRemote.kt 的 MockSyncApi（failNext 模拟失败、received 记录收到的事件）",
       "联网状态：core:platform DeviceProfile.online（StateFlow<Boolean>）；时钟用注入的 Clock；协程作用域由调用方传入",
       "LearningEvent 里 6.1 表没有单列的字段（stepType、durationMs、knowledge、extra 等）整体序列化进 JSON 列，读出时完整还原"],
  reqs=["learning/DbLearningRepository.kt：class DbLearningRepository(db: EchineseDb, api: SyncApi, online: StateFlow<Boolean>, scope: CoroutineScope, delegate: LearningRepository) : LearningRepository——record() 先写事件表（synced = 0）再调度同步；progress / reviewQueue / wrongBook / wordBook / addWord / scoreUpdates / practiceLesson 暂时转给 delegate（后续卡替换）",
        "learning/SyncWorker.kt：flush()：取待上传（每批最多 50 条，按时间排序）→ uploadEvents → 把 acceptedIds 标记已同步；失败时保留未同步并指数退避（1s、2s、4s… 上限 60s）；online 由 false 变 true 时立即 flush；record 后在线就尽快 flush（合并 300ms 内的多次写入）",
        "暴露 val pendingCount: StateFlow<Int>（「我的」页以后显示「N 条待同步」）"],
  extra_allow=["core/data/src/jvmTest/kotlin/com/echinese/core/data/learning/**"],
  accept=["单测（放 jvmTest，JVM 内存数据库 + MockSyncApi + 可控 online 流 + runTest 虚拟时间）：离线写入不上报、恢复联网后批量上报、上报失败后退避重试成功、重复上报同一 id 服务端只记一次、事件 JSON 往返完整"])
t(id="R-04", ms="M3", title="乐观进度与本机进度（持久化）", module=DATA, pkg="progress", pre=["R-03"],
  goal="节点进度写进本地数据库（重启后还在）：完成课时先解锁下一节（乐观），服务端返回后以服务端为准；实现 LocalProgress（清空 / 按测试结果设定起点）。",
  ctx=["现状问题：节点状态只在 Mock 仓库的内存里（MockCourseRepository 的 tree），App 重启后进度丢失；演示账号「保存进度」因此没有意义",
       "数据库（只读）：EchineseDb 的 progressOverlayQueries（progress_overlay：nodeId 主键、state JSON、source optimistic / server、ts）；样板测试 jvmTest/…/db/",
       "契约（只读）：core:data api 的 CourseRepository（tree: Flow<NodeTree>、completeNode）、LocalProgress（hasProgress: StateFlow<Boolean>、clear、startFrom(courseId, nodeId)）；NodeTree / NodeState / LockReason 在 core:model content",
       "已有：MockLocalProgress + MockCourseRepository.resetProgress / startFrom（内存版，给无数据库的测试用）；R-03 的 DbLearningRepository（learning_event 表）；DbResumeStore（kv 表 resume/<lessonId>）"],
  reqs=["progress/OverlayCourseRepository.kt：class OverlayCourseRepository(db: EchineseDb, delegate: CourseRepository) : CourseRepository——tree(courseId) = delegate.tree 叠加 progress_overlay 里的状态（overlay 优先）；completeNode：写 overlay（Done，星级只升不降）并按 Node.unlockHints 把下一节写成 Available（已是 Done 的不回退）；其余方法转给 delegate",
        "progress/DbLocalProgress.kt：class DbLocalProgress(db: EchineseDb, courses: CourseRepository) : LocalProgress——hasProgress = overlay 里有 Done 节点或 learning_event 有记录；clear()：清空 progress_overlay、learning_event、kv 里 resume/ 开头的键（设置、会话不动）；startFrom(courseId, nodeId)：读该课程的树，按单元顺序 + 单元内 order 排列的学习节点，之前的写 Done(3)，nodeId 写 Available，之后的写 Locked(Prerequisite)",
        "服务端以后返回新状态时调 fun applyServerStates(courseId, states)：用 source = server 覆盖同一节点的 optimistic 记录（本卡写好函数和单测，暂时没有调用方）"],
  extra_allow=["core/data/src/jvmTest/kotlin/com/echinese/core/data/progress/**"],
  accept=["单测（jvmTest，内存数据库）：完成课时后下一节解锁且重启（新建仓库读同一数据库）后还在；clear 后 hasProgress 为 false、树回到初始状态；startFrom 之后之前的节点为 Done；服务端状态覆盖乐观状态"])
t(id="R-05", ms="M3", title="下载管理器", module=DATA, pkg="download", pre=["R-01", "C-06"], proto=["s-downloads"],
  goal="DownloadRepository：断点续传、优先级（当前课 > 下一课 > 整门课）、仅 Wi-Fi、存储上限、固定保留。",
  accept=["单测：优先级排序、暂停续传、超出上限淘汰未固定内容"])
t(id="R-06", ms="M3", title="设置存储", module=DATA, pkg="settings", pre=["R-01"], proto=["s-me"],
  goal="界面语言、讲解语言、皮肤、拼音显示、省流量、提醒时间的持久化与 StateFlow。",
  ctx=["数据库（只读）：EchineseDb 的 kvQueries（get / put / remove / all）；样板测试 jvmTest/…/db/KvTableTest.kt",
       "契约（只读）：core:data api 的 SettingsRepository（settings: StateFlow<UserSettings>、update(transform)）；UserSettings 在 core:model account（含 currentCourseId）"],
  reqs=["settings/DbSettingsRepository.kt：class DbSettingsRepository(db: EchineseDb, defaults: UserSettings = UserSettings()) : SettingsRepository——启动时从 kv 表读出（键 \"settings\"，值为 UserSettings 的 JSON，用 core:model 的 EJson）；读不到或 JSON 损坏时用默认值；update 先更新 StateFlow 再写库",
        "新增字段向前兼容：旧 JSON 缺字段时取默认值（EJson 已忽略未知键 / 缺省值）"],
  extra_allow=["core/data/src/jvmTest/kotlin/com/echinese/core/data/settings/**"],
  accept=["单测（放 jvmTest，用 JVM 内存数据库）：读写与默认值（界面和讲解语言默认印尼语）、重启后（新建仓库读同一个数据库）设置还在、损坏 JSON 回退默认"])

# ---------------- M4 学习与练习 ----------------
LRN = ":feature:learn"
t(id="L-01", ms="M4", title="学习 Tab 顶部 HUD", module=LRN, pkg="hud", pre=["D-05"], proto=["s-learn"],
  goal="课程胶囊（点开课程切换）、连续天数、XP、今日目标环。",
  ctx=["学习 Tab 骨架已就绪（只读）：LearnTab / LearnScreen / LearnModel。LearnScreen 已调用 hud/LearnHud.kt 里的 LearnHud(course, progress, onCourseClick, modifier)；该文件目前是占位实现，本卡重写它，签名不变",
       "数据：Course.level（如 HSK 2）、Course.kind；ProgressSnapshot.streakDays / xpToday / minutesToday / dailyGoalMinutes；course 或 progress 为 null 时显示骨架态（不崩溃）",
       "文案写在本包自己的 hud/HudStrings.kt（prefix = \"learn.hud.\"，三语一致），在 shell/Plugins.kt 的 strings 列表加一行注册；不要改 LearnStrings.kt"],
  reqs=["原型 .hud：左侧课程胶囊（科目小徽标 + 等级 + 下拉箭头，整块可点）；右侧火焰 + 连续天数、闪电 + 今日 XP（金色）、今日目标环（D-05 RingProgress，minutesToday / dailyGoalMinutes）", "底部 2dp 分隔线（原型）", "图标用 EIcon(EIcons.Flame / Bolt / ChevD …)"],
  register=True,
  accept=["截图：learn_hud（有数据）、learn_hud_loading（course、progress 为 null）"], ui=True)
t(id="L-02", ms="M4", title="路径布局 CourseLayout(path)", module=LRN, pkg="layout/path", pre=["C-04", "D-05"], proto=["s-learn"],
  goal="节点左右交错的竖向路径，单元横幅吸顶，单元分隔线。",
  ctx=["契约（只读）：core:designsystem slot/Slots.kt 的 CourseLayout.Layout(course, tree, nodes: Registry<NodePlugin>, onNode)；LearnScreen 按 course.layout 查找并调用，点击分发（锁定提示、解锁面板）已由 LearnScreen 处理，布局只调 onNode(node)",
       "课程树：NodeTree.children(null) 是单元（type=group，payload 有 unitNo、section、可选 hanzi；标题是 LocalizedText），children(unitId) 是单元内节点，状态用 tree.stateOf(id)；Mock 数据见 core/model/src/commonTest/resources/course/tree.json",
       "注册：在 shell/Plugins.kt 的 layouts 列表加一行 PathLayout"],
  reqs=["layout/path/PathLayout.kt：object PathLayout : CourseLayout，type = \"path\"；用 LazyColumn",
        "单元横幅（原型 .unit-banner）：吸顶（stickyHeader），显示「BAGIAN {section} · UNIT {unitNo}」和标题（hanzi · 当前讲解语言标题），文案写在本包自己的 PathStrings（prefix = \"learn.path.\"，三语一致），在 Plugins.kt 的 strings 列表加一行注册",
        "节点左右交错（原型：中 → 右 → 右偏 → 中 → 左 …，用一个纯函数 offsetFor(index): Dp 计算，单测覆盖），节点本身由 nodes[node.type]?.PathNode(node, state) { onNode(node) } 渲染；未注册的类型跳过不占位",
        "单元之间有分隔（原型 .unit-sep）",
        "初次进入滚动到当前节点（第一个 Available 或 InProgress 的节点）",
        "列表底部留 140dp 空白，避免被学习页底部双卡（HomeModule）挡住",
        "截图测试用测试里自建的假 NodePlugin（画一个 70dp 圆，按状态着色），不依赖 L-03"],
  accept=["截图：path_unit3", "单测：交错偏移计算、当前节点下标计算"], ui=True, register=True)
t(id="L-03", ms="M4", title="节点插件 ×5", module=LRN, pkg="nodes", pre=["L-02"], proto=["s-learn"],
  goal="lesson、checkpoint、review、paper、milestone 五种节点：完成（勾 + 星级）/ 当前（呼吸 + 开始气泡）/ 锁定。",
  ctx=["契约（只读）：slot/Slots.kt 的 NodePlugin（PathNode 画节点、open 给路由）；路径布局 L-02 已负责位置，节点只画自己（约 70dp 圆 + 下方元素）",
       "锁定节点的提示和「没有权益打开解锁面板」已由 LearnScreen 处理：锁定时 open() 返回 null 即可；不要在节点里弹 Toast",
       "group 是单元，不在路径上画，不需要节点插件",
       "路由：lesson / review 用 payload.lessonId → Route.LessonRoute(courseId, node.id, lessonId)；checkpoint / paper 用 payload.paperId → Route.PaperRoute(paperId)；milestone 打开时不跳转（返回 null，领取宝箱以后做）"],
  reqs=["nodes/ 下每种节点一个 object（LessonNode、ReviewNode、CheckpointNode、PaperNode、MilestoneNode），共用的圆形底座写在 nodes/kit/",
        "状态（原型 .node / .node.done / .node.cur / .node.lock）：Done = 主色圆 + 白勾 + 下方星级（Done.stars，满 3）；Available / InProgress = 主色圆 + 节点图标、外圈光环、上方「MULAI」气泡、下方标题胶囊（node.title，按界面语言取，没有就不显示）；Locked = 灰圆 + 锁；Unknown 按锁定画",
        "图标：lesson 星、review 复习、checkpoint 奖杯、paper 试卷、milestone 宝箱（EIcons 已有）",
        "当前节点的光环用 designsystem 的脉冲修饰符（motion/MotionModifiers.kt 里的 pulse，已按 MotionLevel 分级：Off / Reduced 不动），不自己写 infiniteTransition",
        "文案（MULAI 等）写在 nodes/NodeStrings.kt（prefix learn.node.），在 Plugins.kt strings 注册；节点在 Plugins.kt 的 nodes 列表注册"],
  accept=["截图：nodes_all_states（五种节点 × 完成/当前/锁定）、learn_path（用真实 PathLayout + Mock 课程树）", "单测：每种节点每种状态的 open() 路由"], ui=True, register=True)
t(id="L-04", ms="M4", title="学习页底部双卡", module=LRN, pkg="home", pre=["L-01"], proto=["s-learn"],
  goal="今日任务（进度条）+ 复习（到期数），作为 HomeModule 注册。",
  ctx=["契约（只读）：slot/Slots.kt 的 HomeModule（type + Content(config, nav)）；LearnScreen 已按 AppConfig.homeModules（默认 daily_quest、review_due）并排摆放在路径底部，本卡只画卡片本身",
       "需要数据的模块用构造函数拿仓库：class DailyQuestModule(repos: Repositories)、class ReviewDueModule(repos: Repositories)；在 shell/Plugins.kt 的 homeModules(g) 里各加一行 XxxModule(g.repos)",
       "当前课程的进度复用 LearnModel(repos).state（取 progress），不要重新写选课逻辑；复习到期数用 repos.learning.reviewQueue() 的 dueToday.size"],
  reqs=["原型 .qcard 两张：今日任务（目标图标、「Misi hari ini」、minutesToday / dailyGoalMinutes 分钟、金色进度条 D-05 LinearBar）；复习（复习图标、「Ulasan」、N 到期）",
        "复习卡点击 → nav.go(Route.ReviewRoute(\"due\"))；今日任务卡不可点",
        "数据为空时显示 0，不崩溃；文案写在 home/HomeStrings.kt（prefix learn.home.），在 Plugins.kt strings 注册"],
  accept=["截图：learn_cards（两张卡并排）", "单测：进度比例计算（目标为 0、超过目标）"], ui=True, register=True)
t(id="L-05", ms="M4", title="课程切换面板", module=LRN, pkg="courses", pre=["D-06"], proto=["s-course"],
  goal="主线课（HSK 1 … 7–9）、专项课；当前课高亮；无权益显示 Premium 并打开解锁面板（通过路由）。",
  ctx=["面板式二级页（契约只读）：ScreenEntry.sheet = true 时导航宿主先渲染学习 Tab，再把本页画在上面；本页用 designsystem 的 BottomSheet 画面板，onDismiss 调 nav.back()",
       "HUD 的课程胶囊已调用 nav.go(Route.CoursePickerRoute)；切换课程用 LearnModel(repos).selectCourse(id)（写设置，学习 Tab 自动刷新）",
       "数据：repos.courses.courses(\"hsk\")（Course.kind main / special、level、unitCount、lessonCount、offerIds）；完成度 repos.learning.progress(courseId).completion；当前课 = LearnModel.pickCourse(courses, settings.currentCourseId)；是否拥有：repos.entitlements.entitlements 的 covers(ContentRef(\"course\", id), clock.nowMs())（core:model commerce），offerIds 为空即免费",
       "Mock：hsk1 完成度 1.0、hsk2 当前在学 0.45、hsk5 / hsk6 / hsk79 需要 of-hsk-adv（兑换码 HSK-ADV-2026 可解锁）"],
  reqs=["courses/CoursePickerEntry.kt：class CoursePickerEntry(repos: Repositories, clock: Clock) : ScreenEntry，route = Route.CoursePickerRoute::class，sheet = true；在 Plugins.kt 的 screens(g) 注册 CoursePickerEntry(g.repos, g.platform.clock)",
        "原型 s-course：标题、「主线课程」「专项课程」分组标题；每行左侧方块（等级数字，7–9 等用 level 去掉 HSK 前缀），右侧按状态：完成（完成度 = 1）绿勾、当前（高亮底 + 描边 + 进度条 + 「正在学习 · 45%」）、可学（箭头 + 「12 单元 · 60 课」）、锁定（灰方块 + Premium 胶囊）",
        "点可学 / 完成的课：selectCourse 后 nav.back()；点当前课：nav.back()；点锁定的课：nav.back() 后 nav.go(Route.UnlockRoute(course.offerIds))",
        "列表可滚动（LazyColumn），面板最高到屏幕 85%；文案写在 courses/CourseStrings.kt（prefix learn.course.），在 Plugins.kt strings 注册"],
  accept=["截图：course_sheet（盖在学习 Tab 上）", "单测：行状态判断（完成 / 当前 / 可学 / 锁定，含拥有权益后不再锁定）"], ui=True, register=True)
t(id="L-06", ms="M4", title="课时页宿主与刷新", module=LRN, pkg="lesson", pre=["E-05", "L-03"],
  goal="从节点进入课时，完成后显示完成页，回到路径时节点状态已刷新（先乐观，后以服务端为准）。",
  ctx=["已有（Claude 写的骨架，本卡在它上面改）：feature/learn/.../lesson/LessonEntry.kt（ScreenEntry，LessonRoute → 取课时 → LessonRuntime.Player）；当前关闭和完成都直接 nav.back()",
       "可用：engine:lesson 的 LessonRuntime.Player(lesson, onClose, onFinished, mode, context, key)、ui/done/LessonDoneScreen(state, streakDays, isGuest, motion, onRetryWrong, onContinue, onSignUp, subtitle)、retryLesson(lesson, wrongStepIds)；core:data 的 CourseRepository.completeNode(courseId, nodeId, stars)、LearningRepository.progress(courseId)、AccountRepository.session；LocalMotion",
       "LessonRoute 带 courseId、nodeId、lessonId；副标题用课程树里该节点父单元的中文标题 + 节点中文标题（如「在饭馆 · 点菜」），取不到就不显示"],
  reqs=["页面状态（不可变 UiState + 单向数据流）：Playing → Done → (Retrying → Done) …；写成纯 Kotlin 的小状态机（lesson/LessonFlow.kt）便于单测，界面只渲染它",
        "完成：先调 completeNode(courseId, nodeId, state.stars)（只在第一次完成时调，错题再练完成不再调），再显示完成页；连续天数取 progress(courseId).streakDays；isGuest = session 为空或 session.guest",
        "完成页「继续」→ nav.back() 回到路径（路径已因 completeNode 刷新）；「错题再练」→ 用 retryLesson 生成的课时重新播放，EventContext(\"retry\", lesson.id)，key 变化保证重新开始；再练结束后再次显示完成页（没有错题时入口自动隐藏）",
        "游客注册引导 onSignUp：账号板块还没有，先 nav.switchTab(\"me\")",
        "课中点关闭仍然直接 nav.back()（退出确认是 E-06）"],
  accept=["单测：LessonFlow 状态转换；完成后当前节点前移（用 mockRepositories：完成 u3l3 后 u3l4 变为 Available）；错题再练完成不重复调用 completeNode", "截图：lesson_flow_done（走完一节只有一步的课后显示的完成页）"], ui=True)
PRA = ":feature:practice"
t(id="X-01", ms="M4", title="练习 Tab", module=PRA, pre=["D-05"], proto=["s-practice"],
  goal="今日复习卡、错题本、生词本、专项练习入口。",
  ctx=["Tab 契约（只读）：slot/Slots.kt 的 TabEntry（type、labelKey、Icon、visible、Root(nav)）；参考已完成的 feature:learn 的 LearnTab（构造函数拿仓库，Icon 用 EIcon，Root 里 remember 一个模型类再 collectAsState）",
       "数据：repos.learning.reviewQueue().dueToday.size（Mock 14）、wrongBook().size（Mock 9）、wordBook().size（Mock 126）；预计用时按每题 25 秒取整到分钟",
       "路由：今日复习 → Route.ReviewRoute(\"due\")；错题本 → ReviewRoute(\"wrong\")；生词本 → ReviewRoute(\"words\")；专项练习（声调 / 听力 / 阅读 / 汉字）→ ReviewRoute(\"tone\" / \"listening\" / \"reading\" / \"hanzi\")；复习页本身是 X-04，本卡只跳转",
       "「工具」分组（拼音表、定级测试）是 X-02，本卡在列表末尾留一个 PracticeToolsSlot 占位（空 Composable，X-02 填）"],
  reqs=["PracticeTab.kt：class PracticeTab(repos: Repositories) : TabEntry，type = \"practice\"，图标 EIcons.Practice；在 shell/Plugins.kt 的 tabs(g) 里加一行 PracticeTab(g.repos)",
        "原型 s-practice：页标题；主色复习大卡（右侧大号「复」字水印、到期数 · 预计分钟、白色「开始复习」按钮）；错题本 / 生词本两张数字卡；「专项练习」分组 2×2 卡片（彩色图标块 + 印尼语名 + 中文小字）",
        "整页 LazyColumn；文案写在 PracticeStrings（prefix practice.），在 Plugins.kt strings 注册"],
  accept=["截图：practice_tab", "单测：预计分钟计算；文案三语一致"], ui=True, register=True)
t(id="X-02", ms="M4", title="工具区：拼音表与定级入口", module=PRA, pkg="tools", pre=["X-01"], proto=["s-practice"],
  goal="拼音表页面（声调、声母、韵母，点读）和定级测试入口。",
  ctx=["练习 Tab 的「工具」分组由 tools/PracticeToolsSlot.kt 占位（目前无参数）；本卡给它加 nav: Navigator 参数并在 PracticeScreen.kt 调用处传入（只改这一处）",
       "原型（s-practice 的 .stile）：「工具」分组两格：拼音表（扬声器图标，小字「声调、声母、韵母」）→ Route.PinyinChartRoute；定级测试（目标图标，小字「5–20 分钟」）→ Route.PlacementRoute",
       "拼音表内容是固定的教学数据（不是界面文案）：声调 ā á ǎ à（以 ma 为例）、声母 21 个、韵母（单韵母、复韵母、鼻韵母分组）；写在 tools/pinyin/PinyinData.kt",
       "点读：host 外的普通页面直接用平台音频 PlatformServices.audio.play(MediaRef(url))，url 约定 media/pinyin/<音节><声调数字>.m4a（如 ma1）；Mock 平台的 FakeAudioPlayer 会记录播放，测试可断言"],
  reqs=["tools/PinyinChartEntry.kt：class PinyinChartEntry(audio: AudioPlayer) : ScreenEntry，route = Route.PinyinChartRoute::class，fullScreen = true；在 shell/Plugins.kt 的 screens(g) 注册 PinyinChartEntry(g.platform.audio)",
        "拼音表页：返回、标题；分段切换（声调 / 声母 / 韵母，用 designsystem Chip）；网格格子（拼音大字 + 点读），点中的格子高亮一下（MotionLevel 分级）",
        "文案写在 tools/ToolsStrings.kt（prefix practice.tools.），在 Plugins.kt strings 注册"],
  extra_allow=["feature/practice/src/commonMain/kotlin/com/echinese/feature/practice/PracticeScreen.kt"],
  accept=["截图：pinyin_chart（声母）、practice_tools（练习 Tab 工具分组）", "单测：拼音数据完整（21 声母、韵母分组）、点读 url 生成"], ui=True, register=True)
t(id="X-03", ms="M4", title="掌握度", module=PRA, pkg="mastery", pre=["R-03"], proto=["s-practice"],
  goal="按知识点类别（词汇、语法、听力、阅读）显示掌握度条。", accept=["截图：mastery_card"], ui=True)
t(id="X-04", ms="M4", title="复习 / 错题 / 生词模式", module=PRA, pkg="session", pre=["E-05"],
  goal="用课时播放器的 Review 模式播放复习队列、错题本、生词本和专项练习。",
  ctx=["入口：练习 Tab（X-01）已跳 Route.ReviewRoute(source)，source = due / wrong / words / tone / listening / reading / hanzi",
       "数据：repos.learning.practiceLesson(source)（服务端编排好的一节课，Mock 已实现）；播放用 engine:lesson 的 LessonRuntime.Player(lesson, onClose, onFinished, mode = StepMode.Review, context = EventContext(\"review\", source), key)；完成页用 engine:lesson ui/done/LessonDoneScreen（错题再练用 retryLesson）；可参考 feature:learn 的 lesson/LessonEntry.kt + LessonFlow.kt 的写法（不能直接引用 feature:learn，规则 R1）",
       "复习模式不发 XP（LessonSession 已按 mode 处理）"],
  reqs=["session/ReviewEntry.kt：class ReviewEntry(repos: Repositories, runtime: LessonRuntime) : ScreenEntry，route = Route.ReviewRoute::class，fullScreen = true；在 shell/Plugins.kt 的 screens(g) 注册 ReviewEntry(g.repos, g.lessons)",
        "加载中显示空白底；课时步骤为空时显示空态页（「暂时没有要复习的内容」+ 返回按钮）",
        "完成后显示完成页：副标题按来源显示（今日复习 / 错题本 / 生词本 / 声调 …），继续 → nav.back()；有错题时可再练",
        "文案写在 session/ReviewStrings.kt（prefix practice.review.），在 Plugins.kt strings 注册"],
  accept=["单测：来源 → 副标题文案键；空课时走空态；完成后状态转换", "截图：review_empty、review_done"], ui=True, register=True)

# ---------------- M5 考试 ----------------
EXE = ":engine:exam"
t(id="K-01", ms="M5", title="考试引擎：分部、题组、计时策略", module=EXE, pre=["C-04", "S-02"],
  goal="按试卷配置播放分部和题组；TimingPolicy：paper_total / per_section / untimed。",
  ctx=["契约已定（只读）：engine/exam/.../api/ExamSession.kt（ExamSession、ExamState、ExamResult、SectionResult、SheetCell）；core:model ext 的 TimingPolicy / TimerState / TimerOutcome / NavigationPolicy / Position；照着 engine:lesson 的 LessonSession 写法（StepResolver 解析、encodeResponse + ScoringEngine 判分、LearningRepository 记事件、注入的 Clock）",
       "示例试卷：core/model/src/commonTest/resources/exam/paper_hsk4_mock1.json（per_section 计时、section_locked 翻页、三个分部、满分 300、及格 180），单测里用 core:data 的 mockRepositories(clock).papers.paper(\"pp-hsk4-m1\")（suspend，用 runTest）读取，MockJson 是 internal 不能直接用；单测里用假插件和假仓库，不依赖具体题型",
       "翻页策略本卡只实现 free；forward_only / section_locked 是 K-02"],
  reqs=["session/DefaultExamSession.kt：class DefaultExamSession(paper, practice: Boolean, catalog: StepCatalog, scoring: ScoringEngine, timing: Registry<TimingPolicy>, navigation: Registry<NavigationPolicy>, learning: LearningRepository, clock: Clock, scope: CoroutineScope) : ExamSession；paper.timing / paper.navigation 未注册时分别降级为 untimed / free",
        "timing/：PaperTotalTiming（整卷计时，键 \"paper\"，时长 paper.durationSec）、PerSectionTiming（每分部一个键，进入分部时切换 activeKey，分部到时 SectionExpired）、UntimedTiming；fun builtInTiming(): List<TimingPolicy>",
        "navigation/FreeNavigation.kt（任意跳）；fun builtInNavigation(): List<NavigationPolicy>（K-02 往里追加）",
        "tick：Running 更新计时；SectionExpired 自动 submitSection；PaperExpired 自动 submit；暂停时 tick 不减",
        "submit：按 ExamResult 的 KDoc 规则算分（分部换算、待出分不计入、passLine 为空时 passed = null），durationSec 来自 Clock；记一条 exam_submit 学习事件（EventContext(\"exam\", paper.id)）",
        "sheet()：整卷顺序编号，标记优先级 Flagged > Answered > Unanswered"],
  accept=["单测：paper_total 与 per_section 的剩余时间、分部到时自动进入下一分部、整卷到时自动交卷；暂停只在练习模式生效",
          "单测：算分（含部分得分、未作答、待出分、passLine 为空）；答题卡编号与标记；next / prev 跨题组跨分部；未注册的 timing / navigation 降级"])
t(id="K-02", ms="M5", title="翻页策略与分部交卷", module=EXE, pkg="navigation", pre=["K-01"],
  goal="NavigationPolicy：free / forward_only / section_locked；分部交卷后锁定；听力音频只播一次。",
  ctx=["K-01 已有：engine/exam 的 DefaultExamSession、navigation/FreeNavigation.kt、navigation/BuiltInNavigation.kt（builtInNavigation() 列表，本卡往里追加）；契约 core:model ext 的 NavigationPolicy（只读）",
       "forward_only：只能往后翻（同分部、跨分部都不能回到之前的题），sectionSubmit = false",
       "section_locked（HSK 模考用）：分部内自由翻；不能进入还没开放的后续分部（必须先交本分部）；已交分部不能回去；sectionSubmit = true；DefaultExamSession 已在 sectionSubmit 时写 submittedSections 并拒绝改已交分部的作答",
       "音频次数：forward_only / section_locked 的 audioPlays(group) = group.audioPlays ?: 1（材料里有音频的题组只播一次，数据可覆盖）；free 保持 group.audioPlays"],
  accept=["单测：交卷后不能再改本分部；未交分部不能进入；forward_only 不能回翻；音频次数限制（用 DefaultExamSession + 示例试卷 pp-hsk4-m1 跑一遍完整流程）"])
EXF = ":feature:exam"
t(id="K-03", ms="M5", title="考试 Tab", module=EXF, pre=["D-05"], proto=["s-exam"],
  goal="目标与预估分、试卷列表（免费 / 付费锁 / 已完成成绩）、分部练、定级入口、最近成绩。",
  ctx=["考试板块使用严肃视觉：深蓝头部（tokens 的 exam / exam2 / examSoft 色）、细边框，不用 3D 按钮和 XP",
       "Tab 契约（只读）：slot/Slots.kt 的 TabEntry；参考 feature:learn 的 LearnTab 写法",
       "数据：目标 repos.account.goal（LearningGoal.targetLevel、examDateMs，Mock 为 HSK 4、2027-03-12；为 null 时头部显示「设定目标」入口，跳 Route.TabRoute(\"me\") 暂代）；预估分 repos.papers.predictedScore(level)；及格线、满分取该等级第一张模考 Paper 的 scoring（repos.papers.paper(id)），取不到时用 180 / 300；试卷 repos.papers.papers(\"hsk\", level)：kind = mock 为整卷模考，kind = section 为分部练",
       "锁定：PaperSummary.free 为 true 或 offerIds 为空即免费；否则用 core:model commerce 的 covers(ContentRef(\"paper_pack\", paperId), clock.nowMs()) 判断（Mock 兑换码 HSK4-MOCK-2026 解锁 pp-hsk4-m2）；距考试天数用注入的 Clock",
       "路由：免费 / 已拥有的试卷 → Route.PaperRoute(id, \"exam\")；锁定 → Route.UnlockRoute(offerIds)；分部练 → PaperRoute(id, \"practice\")；定级测试 → Route.PlacementRoute（作答页是 K-04，本卡只跳转）"],
  reqs=["ExamTab.kt：class ExamTab(repos: Repositories, clock: Clock) : TabEntry，type = \"exam\"，图标 EIcons.Exam；在 Plugins.kt 的 tabs(g) 加一行 ExamTab(g.repos, g.platform.clock)",
        "原型 s-exam：深蓝头部（页标题、目标卡：Target HSK 4 · 日期 · N 天后、预估分 x / 300、及格 ≥ 180、进度条带及格线刻度）；「整卷模考」列表（等级方块、标题、已完成显示「完成 · 214 / 300 · 通过」、未完成显示「100 题 · 105 分钟」、右侧 免费 / 🔒Premium 胶囊）；「分部练」三格（中文大字 + 印尼语名 + 练习模式）；定级测试卡",
        "整页 LazyColumn；文案写在 ExamStrings（prefix exam.），在 Plugins.kt strings 注册；日期按界面语言格式化（只用 kotlinx-datetime，不用 java.time）"],
  accept=["截图：exam_tab（有目标）、exam_tab_no_goal", "单测：距考试天数、试卷行状态（免费 / 已完成 / 锁定 / 兑换后解锁）"], ui=True, register=True)
t(id="K-04", ms="M5", title="考试作答页", module=EXF, pkg="run", pre=["K-01", "D-04"], proto=["s-exam-run"],
  goal="深色头部、计时胶囊（最后 1 分钟变红）、分部标签、题号、考试模式下的作答（复用插件，mode = Exam）。",
  ctx=["已有（只读）：engine:exam 的 api/ExamSession（state / result / section / group / item / resolve / sheet / onResponse / go / next / prev / canPlayAudio / onAudioPlayed / tick / submitSection / submit）、runtime/ExamRuntime.open(paper, practice, scope)、runtime/ExamHost(session, itemId, catalog, explainLang, motion, audio, recorder)；AppGraph 已有 exams: ExamRuntime",
       "插件渲染：engine:step 的 RenderStep(playable, response, StepPhase.Answering, null, host)；题组材料用 StemColumn(blocks, catalog, host)；不支持的题型用 engine:step fallback 的 FallbackStepCard；选项卡片的考试风格由页面提供 CompositionLocalProvider(LocalOptionStyle provides OptionStyle.Exam)（engine:step kit），插件不用改",
       "入口：Route.PaperRoute(paperId, mode)（mode = practice 为练习模式）；关闭按钮先直接 nav.back()（返回拦截与交卷确认是 K-06）；答题卡面板是 K-05，本卡底部中间按钮先只显示「已答 / 总数」，点了不做事（留回调）；成绩报告是 K-07，交卷后先 nav.back()",
       "示例试卷 pp-hsk4-m1：per_section 计时、section_locked 翻页（分部内自由翻，跨分部要交本部分）"],
  reqs=["run/ExamEntry.kt：class ExamEntry(repos: Repositories, exams: ExamRuntime) : ScreenEntry，route = Route.PaperRoute::class，fullScreen = true；在 shell/Plugins.kt 的 screens(g) 注册 ExamEntry(g.repos, g.exams)",
        "页面状态与计时：remember 一个 ExamSession（rememberCoroutineScope 作为 scope）；LaunchedEffect 每秒 session.tick()（delay(1000)），finished 后停止",
        "原型 s-exam-run：深色头部（关闭、「HSK 4 · 试卷标题」、计时胶囊 mm:ss，剩余 ≤ 60 秒变红；untimed 不显示）；分部标签（中文 · 界面语言标题，当前分部白底，已交或未开放的分部变暗不可点）；正文：「第 n 部分 · 题组说明（没有就省略）」+ 右侧「第 x / 本分部题数」；题组材料；题号 + 题目（插件）",
        "材料音频（原型 .exam-audio）：题组材料里的 audio 块不交给 StemColumn，由本页画一条音频条：可播放次数受 session.canPlayAudio(groupId) 限制，播放时调 session.onAudioPlayed 再 host.audio.play；次数用完显示「音频只能播放一次」并禁用",
        "底部：上一题（第一题禁用）/ 中间「已答 n / 总数」/ 下一题（深蓝实心）；分部最后一题时下一题变为「交本部分」（session.submitSection()），整卷最后一题变为「交卷」（session.submit()）",
        "文案追加到 ExamStrings（exam.run.*），三语一致"],
  extra_allow=["feature/exam/src/commonMain/kotlin/com/echinese/feature/exam/ExamStrings.kt"],
  accept=["截图：exam_run（听力分部第一题已选 B）、exam_run_last_minute（剩余 0:45 红色计时）", "单测：计时格式 mm:ss、底部按钮在分部末题 / 整卷末题的切换逻辑"], ui=True, register=True)
t(id="K-05", ms="M5", title="答题卡面板", module=EXF, pkg="sheet", pre=["K-02", "D-06"], proto=["s-exam-card"],
  goal="按分部分组的题号网格、图例、跳题、交本部分、未答数量。",
  ctx=["考试作答页（K-04）已在 run/ExamEntry.kt 把底部中间按钮接到 ExamRunScreen 的 onOpenSheet = {}（空回调）；本卡把它接上：页面内用一个状态控制答题卡面板显示（不走路由）",
       "数据全部来自 ExamSession（engine:exam api，只读）：sheet()（整卷题号、位置、标记 Answered / Unanswered / Flagged）、state（position、submittedSections）、section(i)、go(position)（翻页策略不允许时返回 false）、submitSection()、toggleFlag(itemId)",
       "面板用 designsystem 的 BottomSheet；考试风格（深蓝、细边框），不用 3D 按钮"],
  reqs=["sheet/AnswerSheet.kt：@Composable AnswerSheet(session: ExamSession, onDismiss: () -> Unit)；在 run/ExamEntry.kt 里接上（只改 onOpenSheet 那一处和显示面板的几行）",
        "原型 s-exam-card：标题「答题卡」；图例（已答深蓝实心 / 未答描边 / 标记黄底 / 当前蓝框）；按分部分组：分部标题「中文 · 名称 起–止题号」，已交或未开放的分部标题后加锁、格子变淡不可点；格子 9 列网格",
        "点可去的格子：session.go(position) 后关闭面板；不允许去的格子不可点",
        "底部：「本部分还有 N 题未答」（N = 当前分部未答数，为 0 时不显示）；「返回」幽灵按钮关闭面板；「交本部分」深蓝按钮 → session.submitSection() 后关闭面板（sectionSubmit 为 false 的翻页策略下改为「交卷」→ session.submit()）",
        "作答页题目区域加一个「标记」小按钮（右上角旗子图标 EIcons.Flag，已标记时黄底）调 toggleFlag；文案追加到 ExamStrings（exam.sheet.*）"],
  extra_allow=["feature/exam/src/commonMain/kotlin/com/echinese/feature/exam/run/ExamEntry.kt", "feature/exam/src/commonMain/kotlin/com/echinese/feature/exam/run/ExamRunScreen.kt", "feature/exam/src/commonMain/kotlin/com/echinese/feature/exam/ExamStrings.kt"],
  accept=["截图：answer_sheet（示例试卷，第 1 题已答、第 2 题标记、当前第 2 题）", "单测：格子状态（已答 / 未答 / 标记 / 当前 / 锁定）、未答数量、底部按钮文字随翻页策略变化"], ui=True)
t(id="K-06", ms="M5", title="返回拦截与交卷确认", module=EXF, pkg="run", pre=["K-04"],
  goal="考试中按返回弹出确认；交卷前提示未答题数。",
  ctx=["返回拦截契约（只读）：core:designsystem slot/Slots.kt 的 InterceptBack(enabled) { … }——页面在组合中时系统返回键交给它；页面自己调 nav.back() 不受拦截（确认退出后直接 nav.back() 即可）",
       "确认面板用 designsystem 的 ConfirmSheet（D-06）；考试风格（深蓝主按钮）",
       "已有：run/ExamEntry.kt、run/ExamRunScreen.kt（关闭按钮 onClose、交卷 / 交本部分按钮）、sheet/AnswerSheet.kt（交本部分 / 交卷按钮）；ExamSession.state.value.responses / sheet() 可算未答数"],
  reqs=["考试进行中（未交卷）：InterceptBack 生效；系统返回键和左上角关闭按钮都弹「退出考试？」确认：说明「计时不会暂停，已作答的内容会保留到交卷」（练习模式说明改为「进度不会保存」），按钮「继续作答」「退出」；退出 → nav.back()",
        "交卷确认：作答页的「交卷」按钮和答题卡的「交卷」都先弹确认：「还有 N 题未答，确定交卷？」（N = 整卷未答数；为 0 时文案为「确定交卷？」），按钮「再检查一下」「交卷」→ session.submit()",
        "交本部分确认：同上，N 为本分部未答数，文案说明「交本部分后不能再修改」",
        "计时到自动交卷时不弹确认",
        "确认逻辑写成纯函数（run/ConfirmLogic.kt：给出要弹的确认种类与文案键、未答数），界面只渲染；文案追加到 ExamStrings（exam.confirm.*）"],
  extra_allow=["feature/exam/src/commonMain/kotlin/com/echinese/feature/exam/sheet/**", "feature/exam/src/commonMain/kotlin/com/echinese/feature/exam/ExamStrings.kt", "feature/exam/src/jvmTest/kotlin/com/echinese/feature/exam/run/**"],
  accept=["单测：返回事件被拦截（考试中拦截、交卷后不拦截）；确认种类与未答数", "截图：exam_exit_confirm、exam_submit_confirm"], ui=True)
t(id="K-07", ms="M5", title="成绩报告", module=EXF, pkg="result", pre=["K-05", "E-04"], proto=["s-exam-result"],
  goal="总分与及格、分部得分（含待老师评分）、作答详情网格、薄弱点直达课时、AI 复盘、查看解析。",
  ctx=["交卷后由考试页切到成绩报告（不另开路由）：run/ExamEntry.kt 里 session.result 不为空时显示 result/ExamResultScreen；返回 → nav.back()",
       "数据：ExamSession.result（ExamResult：total、totalMax、passed、sections（SectionResult）、items（itemId → ScoreResult）、pendingItemIds、durationSec）、ExamSession.sheet()（题号与位置）、paper.sections（分部标题）、paper.scoring.passLine",
       "待老师 / AI 评分的分部：该分部有题在 pendingItemIds 里时，分数后加 *、黄色虚线标签「等老师评分」、进度条用斜纹黄色，并在下方说明「*AI 临时分，老师评分后为最终分」",
       "交卷后调用 repos.papers.recordResult(paper.id, total, passed ?: false) 回写成绩（只调一次）",
       "「薄弱点直达课时」「AI 复盘」「查看解析」本卡只做入口按钮：薄弱点、AI 复盘调 nav.go 前先不跳（留回调，按钮显示即可），查看解析进入回看模式（session.go 到第一题，作答页只读）可以下一张卡做，本卡按钮置灰"],
  reqs=["result/ExamResultScreen.kt：原型 s-exam-result：深蓝头部（返回、标题「成绩报告」、大号总分 / 满分、及格胶囊「通过（预估）· 及格线 180」或未通过红色、「HSK 4 · 试卷名 · 用时 N 分钟」）；「分部得分」卡（中文 · 名称、分数 / 满分、深蓝进度条）；「作答详情」卡（图例：对 绿 / 错 橙 / 等评分 灰；按分部分组的题号网格，10 列）",
        "成绩数据整理写成纯函数（result/ResultLogic.kt：每格状态、每分部是否待评分、用时分钟），界面只渲染；文案追加到 ExamStrings（exam.result.*）"],
  extra_allow=["feature/exam/src/commonMain/kotlin/com/echinese/feature/exam/run/ExamEntry.kt", "feature/exam/src/commonMain/kotlin/com/echinese/feature/exam/ExamStrings.kt"],
  accept=["截图：exam_result（含一个待评分分部）、exam_result_failed", "单测：格子状态、待评分判断、用时分钟、recordResult 只调用一次"], ui=True)
t(id="K-08", ms="M5", title="成绩回写与预估分", module=EXF, pkg="result", pre=["K-07"], proto=["s-exam"],
  ctx=["K-01 遗留：DefaultExamSession 对未作答题按 Graded(0, max = 1) 计入分母，满分不是 1 的题（多空填空等）会被低估；回写成绩时按 ScoringSpec 的满分修正（需要时在 engine:exam 的 session 里改，并补单测）"],
  goal="交卷后试卷列表显示「已完成 · 分数」，预估分更新；修正未作答题的满分计算。",
  extra_allow=["engine/exam/src/commonMain/kotlin/com/echinese/engine/exam/session/**", "engine/exam/src/commonTest/kotlin/com/echinese/engine/exam/session/**"],
  reqs=["成绩报告（K-07）已在交卷后调 repos.papers.recordResult；确认考试 Tab 的试卷列表与预估分随之刷新（Mock 仓库是 StateFlow），没刷新的地方修好",
        "engine:exam 的 DefaultExamSession：未作答题当前按 Graded(0, max = 1) 计入分母；改为按该题判分规则的满分计算——ScoringSpec.spec 里有 max 用 max，填空 / 多空题按空数（spec.answers 的长度），否则 1；补单测（多空题未作答时分部得分率正确）"],
  accept=["单测：交卷后列表状态（已完成 · 分数）与预估分；未作答多空题的分母"])
t(id="K-09", ms="M5", title="定级测试结果页", module=EXF, pkg="placement", pre=["K-01"], proto=["s-place"],
  goal="定级测试整条流程：作答（复用考试作答页）→ 交卷 → 结果页（建议等级徽章、能力条、推荐起始单元；可以自己选课）。",
  ctx=["契约（只读）：core:data PaperRepository.placementPaper()（不计时、自由翻页的定级卷）、placementOutcome(paperId, sectionScores: Map<分部 id, 得分率 0..1>) → core:model exam 的 PlacementOutcome(level, courseId, unitNo, startNodeId, abilities)；Mock 已实现",
       "作答复用考试板块已有的 run/ExamRunScreen（看 run/ExamEntry.kt 的写法：AppGraph.exams 的 ExamRuntime.open(paper, practice = true, scope)）；不用成绩报告页，交卷后由本卡算各分部得分率（ExamResult.sections 的 score / max）并调 placementOutcome，然后显示结果页",
       "入口：Route.PlacementRoute（练习 Tab 工具区、考试 Tab 定级卡已跳转）"],
  reqs=["placement/PlacementEntry.kt：class PlacementEntry(repos: Repositories, exams: ExamRuntime) : ScreenEntry，route = Route.PlacementRoute::class，fullScreen = true；在 shell/Plugins.kt 的 screens(g) 注册 PlacementEntry(g.repos, g.exams)；页面状态：加载 → 作答 → 计算中 → 结果",
        "结果页（原型 s-place）：关闭；倾斜的主色 3D 徽章「LEVEL / HSK 2」；标题「你的水平大约是 HSK 2」；说明「建议从 HSK 2 · 第 3 单元开始，前面的单元会标记为已完成」（unitNo 为空时只说等级）；能力条卡片（词汇 / 听力 / 阅读，D-05 LinearBar + 百分比）；底部主按钮「从 HSK 2 · 第 3 单元开始」→ 写设置 currentCourseId = outcome.courseId、nav.back() 后 nav.switchTab(\"learn\")；幽灵按钮「自己选课程」→ nav.back() 后 nav.go(Route.CoursePickerRoute)",
        "结果整理写成纯函数（placement/PlacementLogic.kt：得分率计算、文案键与参数），文案追加到 ExamStrings（exam.placement.*）"],
  extra_allow=["feature/exam/src/commonMain/kotlin/com/echinese/feature/exam/ExamStrings.kt"],
  accept=["截图：placement_result", "单测：分部得分率计算（max 为 0 时按 0）、选「从推荐单元开始」后 settings.currentCourseId 更新"], ui=True, register=True)

# ---------------- M6 账号、班级、我的、付费、组装 ----------------
ACC = ":feature:account"
t(id="A-01", ms="M6", title="欢迎 / 选语言", module=ACC, pkg="welcome", pre=["D-02", "D-04"], proto=["s-welcome"],
  goal="欢迎页与界面语言三选一，切换立即生效。", accept=["截图：welcome_id / welcome_en / welcome_zh"], ui=True)
t(id="A-02", ms="M6", title="目标设置", module=ACC, pkg="goal", pre=["D-05"], proto=["s-goal"],
  goal="学习目的、HSK 目标等级（1–6、7–9）、考试日期、每日目标；定级入口。",
  ctx=["契约（只读）：Route.GoalRoute(onboarding)；core:model account 的 LearningGoal(purpose = exam / daily, targetLevel, examDateMs, dailyMinutes)；repos.account.goal（StateFlow，初值为当前目标）、saveGoal(goal)",
       "日期显示用 core:designsystem i18n/Dates.kt（formatDate、calendarDaysBetween、formatDaysLeft），当前时间用注入的 Clock",
       "designsystem 没有日期选择器：本卡在 goal/ 包内做一个简单的底部面板（BottomSheet）选日期：年 / 月 / 日各一行 −/+ 步进（用 kotlinx-datetime 的 LocalDate 加减，避免非法日期），确定 / 清除（考试日期可选）；不引入新依赖"],
  reqs=["goal/GoalEntry.kt：class GoalEntry(repos: Repositories, clock: Clock) : ScreenEntry，route = Route.GoalRoute::class，fullScreen = true；在 shell/Plugins.kt 的 screens(g) 注册 GoalEntry(g.repos, g.platform.clock)",
        "原型 s-goal：返回；标题「你的学习目标是？」；两张目的卡（备考 HSK / 日常学习，选中主色浅底 + 描边）；「HSK 目标等级」网格（HSK 1–6 + 7–9 占两格）；「不知道自己的水平？定级测试 20 分钟」链接 → Route.PlacementRoute；「考试日期（可选）」行（时钟图标、日期、「还有 N 天」，点开日期面板）；「每日目标」四格（5′ 轻松 / 10′ 正常 / 15′ 认真 / 20′ 冲刺）；底部「继续」",
        "日常学习时隐藏「HSK 目标等级」和「考试日期」两组",
        "继续：saveGoal(...)；onboarding 为 true → nav.back() 后 nav.switchTab(\"learn\")，否则 nav.back()",
        "页面状态写成不可变 GoalUiState + 纯函数（goal/GoalLogic.kt），文案追加到 AccountStrings（account.goal.*）"],
  extra_allow=["feature/account/src/commonMain/kotlin/com/echinese/feature/account/login/AccountStrings.kt"],
  accept=["截图：goal（备考、HSK 4、2027-03-12、10 分钟）、goal_daily、goal_date_sheet", "单测：日期步进（月末、闰年）、保存的 LearningGoal、日常学习时不保存等级与日期"], ui=True, register=True)
t(id="A-03", ms="M6", title="登录页与 AuthProvider（Mock）", module=ACC, pkg="login", pre=["C-04", "D-04"], proto=["s-login"],
  goal="手机号（WhatsApp / 短信验证码）、邮箱、机构账号三种 AuthProvider 的 Mock 实现与登录页。",
  ctx=["契约（只读）：core:model ext 的 AuthProvider（type、kind = Otp / Password / External、labelKey、icon、start(input) → AuthStep、complete(input) → AuthResult）、AuthInput(fields)、AuthStep.NeedInput / Failed、AuthResult.Success(session) / Failed / NeedsAction；Route.LoginRoute(reason)；shell/Plugins.kt 的 authProviders(g) 注册表（目前为空）",
       "登录成功后 repos.account.signIn(session)，然后 nav.back()；游客数据合并是 A-05，本卡不做",
       "输入框用 designsystem 的 ETextField（手机号带 +62 前缀）；按钮用 PrimaryButton / LineButton；Google 按钮由 A-04 注册 type = google 的 Provider 后才出现（本卡按注册表渲染，没有就不显示）"],
  reqs=["providers/：PhoneOtpProvider(channel = \"whatsapp\" | \"sms\")（type phone_otp_whatsapp / phone_otp_sms，start 校验印尼手机号 8xx 开头 9–12 位并返回 NeedInput(code)；complete 时 Mock 验证码 123456 成功，其余 Failed）、EmailProvider（Password：邮箱格式 + 密码 ≥ 6 位；Mock 任意合法输入成功）、OrgAccountProvider（Password：机构账号 + 密码；Mock 账号 jaya001 / 123456 成功，Session.orgIds = [org-jaya]）；在 Plugins.kt 的 authProviders(g) 各加一行",
        "login/LoginEntry.kt：class LoginEntry(repos: Repositories, providers: List<AuthProvider>) : ScreenEntry（route LoginRoute，fullScreen）；在 Plugins.kt 的 screens(g) 注册 LoginEntry(g.repos, authProviders(g))",
        "原型 s-login：关闭、标题按 reason（save_progress「登录以保存进度」等）、副标题；手机号输入 + 主按钮「通过 WhatsApp 发送验证码」+ 次级「通过短信发送」；「或」分隔；其余 Provider 一行一个描边按钮（Google / 邮箱 / 机构账号）；底部条款小字",
        "验证码步骤：同页切换到验证码输入（6 位），显示「已发送到 +62…」与「重新发送」（60 秒倒计时，用注入的 Clock 或协程 delay）；邮箱 / 机构账号点按钮后同页展开对应表单",
        "错误：输入框红框 + 文案（messageKey 在 AccountStrings 有三语）；登录中按钮显示加载态并禁用",
        "页面状态写成纯 Kotlin 状态机（login/LoginFlow.kt），界面只渲染；文案写在 AccountStrings（prefix account.），在 Plugins.kt strings 注册"],
  accept=["截图：login、login_code、login_error", "单测：三种 Provider 的成功与失败；LoginFlow 状态转换；成功后 session 写入"], ui=True, register=True)
t(id="A-04", ms="M6", title="Google 登录", module=":androidApp", pre=["A-03"],
  goal="Credential Manager 实现 google AuthProvider（只在 androidApp）。", accept=["真机登录成功"], register=True)
t(id="A-06", ms="M6", title="演示账号退出选项与快速水平测试", module=ACC, pkg="demo", pre=["A-03", "K-09"],
  goal="演示账号退出时让用户选「保存进度」或「不保存」；没有保存进度的账号登录后先做 5 道题的快速水平测试，按结果设定学习起点。",
  ctx=["演示账号：feature:account 的 DemoAccountProvider（会话 userId = u-demo，机构学员）；登录门在 shell/App.kt（未登录时整屏显示登录页，登录后回到学习 Tab）",
       "契约（只读）：core:data api 的 LocalProgress（hasProgress、clear、startFrom(courseId, nodeId)）；AppGraph.localProgress 已有（目前是内存版，R-04 会换成数据库版，接口不变）；Route.QuickCheckRoute(count = 5)；PaperRepository.placementPaper()（演示数据是 20 题定级卷）与 placementOutcome(paperId, sectionScores) → PlacementOutcome(level, courseId, unitNo, startNodeId, abilities)",
       "作答复用考试板块的 run/ExamRunScreen 与 ExamRuntime（参考 feature:exam 的 placement/PlacementEntry.kt）：从定级卷里随机取 count 道题组成一张临时卷（保留题目所在分部，计时 untimed、翻页 free）",
       "演示课程的节点 id：u1l1 … u1l5、u1c、u1t、u2l1 …（core/data/mock/demo/tree.json）；Mock 的 placementOutcome 演示分支要返回演示课程里存在的 startNodeId",
       "确认面板用 designsystem 的 BottomSheet / ConfirmSheet；文案三语一致"],
  reqs=["「我的」页退出登录（feature:profile）：当前会话是演示账号（userId = u-demo）时，点「退出登录」弹面板：标题「退出演示账号」；选项一「保存进度并退出」（只 signOut）；选项二「不保存，清空进度」（先 localProgress.clear() 再 signOut，红色文字）；「取消」；其他账号保持原来的直接退出",
        "demo/QuickCheckEntry.kt（feature:exam 或 feature:account 里合适的位置，ScreenEntry，route = Route.QuickCheckRoute::class，fullScreen = true）：开场说明页（「先做 5 道题，了解你的水平」+ 开始按钮 + 「跳过，从第一课开始」）→ 作答（ExamRunScreen，练习模式）→ 交卷后按分部得分率调 placementOutcome → localProgress.startFrom(outcome.courseId, outcome.startNodeId ?: 第一课) 并写设置 currentCourseId → 结果页（「你的水平大约是 HSK 1 · 建议从第 N 单元开始」+「开始学习」→ nav.back() 后 switchTab(learn)）；跳过 = startFrom(课程第一课)",
        "core:data 的 MockPaperRepository 演示分支：placementOutcome 按得分率返回演示课程节点：≥ 0.8 → u2l1（第 2 单元），否则 u1l1；courseId = hsk1",
        "登录后自动进入：shell/App.kt 里登录成功（会话由空变为非空）且 localProgress.hasProgress 为 false 时，nav.go(Route.QuickCheckRoute())；同一次登录只触发一次",
        "在 shell/Plugins.kt 注册 QuickCheckEntry（screens）与文案表"],
  extra_allow=["feature/profile/src/commonMain/kotlin/com/echinese/feature/profile/**", "feature/profile/src/commonTest/kotlin/com/echinese/feature/profile/**",
               "feature/exam/src/commonMain/kotlin/com/echinese/feature/exam/quick/**", "feature/exam/src/commonTest/kotlin/com/echinese/feature/exam/quick/**", "feature/exam/src/jvmTest/kotlin/com/echinese/feature/exam/quick/**",
               "core/data/src/commonMain/kotlin/com/echinese/core/data/mock/MockContent.kt",
               "shell/src/commonMain/kotlin/com/echinese/shell/App.kt"],
  accept=["截图：logout_demo_sheet、quick_check_intro、quick_check_result", "单测：演示账号退出两种选择（保存 / 不保存后 hasProgress）、快速测试取题数量与分部、得分率 → 起始节点、登录后只自动进入一次"], ui=True, register=True)
t(id="U-41", ms="M7", title="「语言」二级菜单", module=":feature:profile", pkg="", pre=["D-07"],
  goal="「我的」页设置区把「界面语言」「讲解语言」两行合并成一行「语言」，点进去是二级菜单：界面语言 / 讲解语言 / 拼音显示，每项一句说明。",
  ctx=["用户真机反馈：两行语言设置分不清、切换没反应的感觉；要收进一个「语言」菜单里",
       "现状：ProfileScreen.kt 设置分组里有 profile.row.ui_lang、profile.row.explain_lang 两行，点击打开 ProfileSheets.kt 的 ProfileOptionSheet（ProfileSheet.UiLang / ExplainLang / Theme）；ProfileModel.selectUiLang / selectExplainLang 写设置",
       "设置字段（只读契约）：core:model account/Account.kt 的 UserSettings.uiLang、explainLang、pinyinDisplay（all / new_words / off）；写入用 repos.settings 的 update（参考 ProfileModel 现有写法）",
       "不新增路由、不改其他模块：二级菜单用 designsystem 的 BottomSheet 实现（面板内两级：菜单 → 选项，选项页顶部有返回箭头回到菜单）"],
  reqs=["设置分组：原两行替换为一行「语言」（EIcons.Globe），右侧值显示当前界面语言名；主题行不变",
        "LanguageMenuSheet：三行，每行 = 标题 + 一句灰色说明 + 右侧当前值 + 箭头。界面语言（「按钮、菜单用的语言」）；讲解语言（「题目解析、词义用的语言」）；拼音显示（「汉字上方的拼音：全部 / 只标生词 / 不显示」）",
        "点任一行 → 同一面板内切换到选项列表（复用 OptionRow 的样式：当前项浅底 + 描边 + 勾），顶部返回箭头回到菜单；选中后写设置并回到菜单（不关闭面板），菜单上的当前值立即更新；界面语言改了以后面板文案立即换语言",
        "ProfileModel 增加 selectPinyinDisplay(value)；ProfileUiState 增加 pinyinDisplay",
        "文案写在 ProfileStrings（id / en / zh 三语齐全，key 前缀 profile.lang.），删除不再使用的 key"],
  accept=["截图：profile_settings（一行「语言」）、language_menu、language_pinyin_options",
          "单测：selectPinyinDisplay 写入设置；菜单三行的当前值随设置变化"], ui=True)
# ---------------- M7 可用版第一批（对标多邻国 / SuperChinese 后的修正，见 docs/体验改进计划.md） ----------------
t(id="U-06", ms="M7", owner="Claude", title="插件契约：点选即交与标准答案文字", module=":engine:step",
  goal="StepPlugin 增加 submitOnSelect 与 answerText；core:data 加 kotlinx-datetime 与 learning_event 的 all / count / deleteAll 查询；安卓壳换真实时钟。",
  accept=["./ci.sh build 全部模块通过"])
t(id="U-18", ms="M7", title="题型插件：点选即交与标准答案文字", module=OBJ, pkg="", pre=["U-06"],
  goal="单选、判断两种题点选即交；所有客观题插件把标准答案转成人能看懂的文字（真机上答错显示「正确答案：b」）。",
  ctx=["契约（只读，已由 Claude 加好）：engine:step api/StepPlugin.kt 新增 `val submitOnSelect: Boolean`（默认 false）和 `fun answerText(payload: P, expected: JsonElement): String?`（默认 null）；expected 与插件 encodeResponse 的作答 JSON 同构（来自 ScoreResult.Graded 的 detail.expected）",
       "各插件的 expected 形状以各自 scoring 规则为准：先读插件包里的 Response / encodeResponse 和 core/model/src/commonTest/resources 里对应的示例 JSON，再写转换；转换失败返回 null（引擎会回退到通用显示），不能抛异常",
       "引擎侧显示（反馈条）由 U-11 负责，本卡只实现插件里的两个成员"],
  reqs=["choice（single_choice）：submitOnSelect = true；answerText：选项 id → 选项文字，有拼音时「米饭 mǐfàn」，图片选项用选项的 label / alt（没有就返回 null）",
        "truefalse：submitOnSelect = true；answerText 保持默认 null（answerText 不是组合函数，取不到界面文案；引擎会显示通用的对 / 错）",
        "multichoice：answerText：选中的多个选项文字用「、」连接",
        "fillblank：answerText：每空答案按顺序填回句子，返回整句（如「我想喝一杯茶。」）；做不到时返回各空答案用「、」连接",
        "reorder：answerText：按正确顺序拼出整句（词块文字直接相连，中文不加空格）",
        "match：answerText：「左 — 右」每对一行（\\n 分隔）",
        "charcompose / stroketrace：answerText 返回目标字（payload 里的目标汉字），取不到返回 null",
        "每个插件都写单测：answerText 对正常 expected 与坏数据（缺字段、类型不对）的输出"],
  accept=["单测：七个插件的 answerText（正常 + 坏数据返回 null）、single_choice 与 true_false 的 submitOnSelect 为 true、其余为 false"])
t(id="U-11", ms="M7", title="反馈条与点选即交（引擎）", module=LES, pkg="ui", pre=["U-06", "E-05"],
  goal="反馈条显示真正的答案文字、答对也给讲解，标题轮换；点选即交的题型不再要求点「检查」。",
  ctx=["现状：engine/lesson/ui/Feedback.kt + FeedbackModel.kt（expectedAnswerText 把 detail.expected 直接显示，单选显示成选项 id「b」）；LessonScreen.kt 底部「检查 / 继续」按钮；LessonSession.check() 判分",
       "契约（只读）：StepPlugin.submitOnSelect、StepPlugin.answerText(payload, expected)（engine:step）；插件实现由 U-18 并行完成——本卡测试用测试插件，不依赖 U-18 的具体输出",
       "Step.explanation（LocalizedText，跟随讲解语言）是这道题的讲解 / 整句意思"],
  reqs=["点选即交：当前步骤插件 submitOnSelect 为 true、模式是 Learn / Review、阶段为 Answering 时，作答由空变为非空后约 250ms 自动调用 check()（期间不显示「检查」按钮；MotionLevel.Off 时立即）；其他题型保持原样",
        "正确答案文字：先调插件 answerText(payload, expected)，为 null 再用现有 expectedAnswerText；正确答案文字支持多行",
        "反馈条答对时：标题从「答对了 / 太棒了 / 很好」三条里按步骤序号轮换（文案 key lesson.feedback.ok.1…3，三语）；有 explanation 时在标题下显示一行讲解（灰字，最多 3 行）",
        "反馈条答错时：标题轮换（lesson.feedback.bad.1…2）；「正确答案：」+ 答案文字；有 explanation 时显示在答案下方",
        "反馈条右侧的「问 AI 为什么」保持不变；文案写进 LessonStrings（三语一致）"],
  accept=["截图：feedback_ok_explain、feedback_bad_answer_text（单选答错显示选项文字）", "单测：answerText 为 null 时回退通用显示；标题轮换；submitOnSelect 时作答后自动判分、非 submitOnSelect 不自动"], ui=True)
t(id="R-10", ms="M7", title="学习统计来自本机记录", module=DATA, pkg="learning", pre=["R-03", "R-04"],
  goal="XP、今日学习分钟、连续天数、已学词数、累计学习时长都从本机学习事件实时算出（真机上学完一课数字不变，全是写死的）。",
  ctx=["现状：core/data/learning/DbLearningRepository.progress(courseId) 直接返回 delegate（Mock）的固定快照：xpTotal 2340、streakDays 12……；HUD、首页今日任务、完成页、「我的」页都读这个快照",
       "数据：learning_event 表（LearningEvent.sq 已有 all 查询：全部事件按时间排列；count）；事件里 kind=complete 的 extra 带 xp 与 stars（engine:lesson LessonSession 第 145 行）、kind=answer 带 durationMs、result、knowledge、context.courseId",
       "日期：core:data 已加 kotlinx-datetime；「今天」与连续天数按设备时区的日历日（TimeZone.currentSystemDefault()，单测里注入 TimeZone.UTC），当前时间用注入的 Clock",
       "演示账号从零开始：core/data/mock/MockUser.kt 的演示快照（demoRepositories）改为 xpTotal / xpToday / streakDays / minutesToday / wordsMastered / studyMinutesTotal 全部 0（dailyGoalMinutes、reviewDue、completion 保持）；普通 Mock（单测用的 mockRepositories）不动"],
  reqs=["learning/LocalStats.kt：纯函数 fun computeStats(events: List<LearningEvent>, now: Long, zone: TimeZone, base: ProgressSnapshot): ProgressSnapshot ——",
        "  xpTotal = base.xpTotal + Σ complete.extra.xp；xpToday = 今天的 Σ complete.extra.xp；minutesToday = 今天 Σ durationMs 向上取整到分钟；studyMinutesTotal = base + 全部 Σ durationMs（分钟）",
        "  streakDays：从今天（今天还没学则从昨天）往前数，每天至少 1 条 complete 事件算连续；与 base.streakDays 取较大值",
        "  wordsMastered = base + 答对过的不同 knowledge 标签里以 word: 开头的个数（演示内容会由 U-17 补 word: 标签）",
        "  只统计 context.courseId 等于本课程或为空的事件；其他字段沿用 base",
        "DbLearningRepository.progress(courseId)：combine(delegate.progress(courseId), 本机事件变化) → computeStats；事件写入后 500ms 内新快照可见（SQLDelight 查询通知）；同一 courseId 复用同一个 StateFlow",
        "MockUser 演示快照清零（见背景）"],
  extra_allow=["core/data/src/commonMain/kotlin/com/echinese/core/data/mock/MockUser.kt", "core/data/src/jvmTest/kotlin/com/echinese/core/data/learning/**"],
  accept=["单测：computeStats 的 XP / 今日分钟 / 跨天连续（含今天未学、断一天）/ 时区边界（UTC+7 晚上 23:30 与次日 00:30）/ 只算本课程；DbLearningRepository 记一条 complete 后快照 xpToday 增加"])
t(id="U-17", ms="M7", title="演示课程改成先教后练", module=DATA, pkg="mock", pre=["U-06"],
  goal="演示课时按「生词卡 → 马上考这个词」交替编排，每课 10 步左右；顺带修掉真机走查发现的演示数据问题。",
  ctx=["演示内容由 tools/mock/gen_demo.py 生成到 core/data/mock/demo/*.json（lessons / tree / papers / paper_full / courses），改完运行 `python3 tools/mock/gen_demo.py` 重新生成并提交生成结果",
       "对标：SuperChinese 每个词三步（生词卡 → 例句 → 小测），见 docs/体验对比.md 第五节",
       "插件已有：word_card、sentence、explain_card、single_choice（点选即交）、true_false、reorder、fill_blank、match、char_compose、stroke_trace、record、multi_choice；payload 格式照 core/model/src/commonTest/resources 示例"],
  reqs=["l1 词汇课：每个词「word_card → 一道考这个词的 single_choice（看字选意思 / 听音选字轮换）」，3–4 个词后加一道 match 汇总，共 10–12 步",
        "l2 句子课：sentence（新词在句中）→ reorder → fill_blank，两组，再一道 explain_card 讲句型",
        "l3、l4、l5 保持题型覆盖，但每课 8–12 步；l5 复习课混合本单元所有题型",
        "每个词的 word_card 例句要用含这个词的句子（现在所有词共用「服务员，请给我菜单。」）",
        "所有作答题带 knowledge 标签（word:<汉字>、grammar:<句型 id>），R-10 统计已学词数要用",
        "作答题给 explanation（三语，一句话讲这题的意思，如「米饭 = nasi」），反馈条会显示",
        "试卷修正：fill_blank 的句子翻译不能直接给出答案（考试题去掉中文翻译，只留印尼语 / 英语）；char_compose 题的提示不显示目标字本身（只给拼音和意思）",
        "重新生成 JSON；core:data 现有测试全部通过（如有断言依赖旧步骤数，按新数据更新）"],
  extra_allow=["tools/mock/gen_demo.py", "core/data/mock/demo/**", "core/data/src/jvmTest/kotlin/com/echinese/core/data/mock/**"],
  accept=["生成的 lessons.json 里每个 l1 课时 word_card 与 single_choice 交替、步骤数 10–12", "单测：演示课时都能解析、每个作答题都有 knowledge 和 explanation"])
t(id="U-30", ms="M7", title="课后流程：学到了什么、直接下一课", module=LRN, pkg="lesson", pre=["E-07", "R-10"],
  goal="完成页列出本课学到的词，主按钮直接进入下一课；修掉吸顶单元横幅不随滚动切换的问题。",
  ctx=["现状：feature/learn/lesson/LessonEntry.kt 渲染 engine:lesson 的 LessonDoneScreen（engine/lesson/ui/done/）；「继续」= nav.back() 回路径；streakDays 来自 repos.learning.progress（R-10 后为真实值）",
       "下一课：完成节点后（completeNode 已写入乐观进度）从 repos.courses.tree(courseId) 找下一个 Available 的学习节点（按单元顺序 + 单元内 order，跳过 group），取它的第一个课时；找不到（课程学完或下一个是测验 / 里程碑）就不显示「下一课」",
       "导航：下一课用 nav.back() 后 nav.go(Route.LessonRoute(courseId, nextNodeId, nextLessonId))（不叠两层课时页）",
       "本课学到的词：lesson.steps 里 type = word_card 的 payload.word（hanzi、pinyin、meaning、audio）；完成页拿不到插件，直接在 feature:learn 里解析这几个字段（缺字段的词跳过）",
       "吸顶横幅：feature/learn 路径页顶部的单元横幅（「第 1 部分 · 第 1 单元 你好」），滚到第 2 单元后仍显示第 1 单元；应显示当前可见区域最上方所属的单元"],
  reqs=["engine:lesson 的 LessonDoneScreen 增加可选参数：learnedWords（hanzi / pinyin / meaning 列表，空则不显示）、onNext（null 则不显示）、onPlayWord（点词发音）；主按钮：有 onNext 时为「下一课」，原「继续」变为次按钮「回到学习路径」",
        "「本课学到的词」区块：标题 + 每词一行（汉字、拼音、释义、喇叭图标），最多显示 8 个，列表在完成页内可滚动（LazyColumn）",
        "LessonEntry / LessonEntryModel：算 learnedWords 与下一课；点词用 platform 音频播放 word.audio（参照现有 host 音频用法）",
        "修正吸顶横幅（feature:learn 路径页，按 LazyListState 第一个可见项所属单元切换）",
        "文案写进对应模块的文案表（三语一致）"],
  extra_allow=["engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/ui/done/**", "engine/lesson/src/jvmTest/kotlin/com/echinese/engine/lesson/**",
               "engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/LessonStrings.kt", "feature/learn/src/commonMain/kotlin/com/echinese/feature/learn/**", "feature/learn/src/jvmTest/kotlin/com/echinese/feature/learn/**", "feature/learn/src/commonTest/kotlin/com/echinese/feature/learn/**"],
  accept=["截图：lesson_done_words_next（有学到的词、主按钮下一课）、path_banner_unit2（滚到第 2 单元横幅显示第 2 单元）", "单测：下一课的选择（同单元下一个、跨单元、没有下一个）、learnedWords 解析（缺字段跳过）"], ui=True)
t(id="A-05", ms="M6", title="游客模式与数据合并", module=ACC, pkg="guest", pre=["A-03", "R-03"],
  goal="不登录也能学第一课；登录后把本地学习事件合并到账号。", accept=["单测：合并后事件不重复"])
CLS = ":feature:class"
t(id="B-01", ms="M6", title="班级 Tab", module=CLS, pkg="", pre=["D-05"], proto=["s-class"],
  goal="机构信息、统一考试卡（倒计时、未开始）、作业列表、老师评分和评语、通知。",
  ctx=["Tab 契约（只读）：slot/Slots.kt 的 TabEntry；参考 feature:learn 的 LearnTab；班级 Tab 只对机构学员显示：visible(session) = session?.orgIds?.isNotEmpty() == true（Tab 列表由配置决定是 B-02，本卡只实现 visible）",
       "数据：repos.classes 的 classes()（取第一个班）、scheduledExams(classId)、assignments(classId)（kind、progressDone / Total、dueAtMs、teacherScore / teacherComment 等字段见 core:model classroom）、notices(classId)；Mock 数据在 core/data/mock/classroom.json",
       "日期时间全部用 core:designsystem i18n/Dates.kt：formatShortDate（Sab, 23 Nov）、formatClock（09:00）、formatCountdown（2 hari 14 jam）、formatDate、calendarDaysBetween；当前时间用注入的 Clock",
       "路由：统一考试开放后（opensAtMs ≤ now < closesAtMs）按钮可点 → Route.PaperRoute(paperId, \"exam\")；未开放显示「未开放」禁用；作业行 → assignment.target（为空不可点）"],
  reqs=["ClassTab.kt：class ClassTab(repos: Repositories, clock: Clock) : TabEntry，type = \"class\"，图标 EIcons.Class；在 shell/Plugins.kt 的 tabs(g) 加一行 ClassTab(g.repos, g.platform.clock)",
        "原型 s-class：页标题；机构行（主色 3D 方块 + 机构图标、机构名、「班级名 · 时间 · 老师」）；深蓝统一考试卡（UJIAN BERSAMA 小标、标题、「短日期 · 开始–结束时刻」、时钟图标 + 「N 后开放」、右侧按钮）；「作业」列表（图标按 kind：lesson 学习、writing 笔、speaking 麦克风、paper/section 耳机或试卷；右上胶囊：进度 2/3、老师评分「Nilai guru 85」、已完成；有老师评语时显示灰底评语框「老师名: 评语」）；「通知」列表",
        "整页 LazyColumn；文案写在 ClassStrings（prefix class.），在 Plugins.kt strings 注册；没有班级时显示空态（加入班级入口跳 Route.ScanRoute）"],
  accept=["截图：class_tab", "单测：统一考试按钮状态（未开放 / 进行中 / 已结束）、作业胶囊状态"], ui=True, register=True)
t(id="B-02", ms="M6", title="Tab 由配置决定", module=":shell", pkg="tabs", pre=["H-01"],
  goal="ConfigRepository 的 tabs 决定底部 Tab；机构学员才显示班级。",
  ctx=["现状：shell/App.kt 把 Plugins.tabs(graph) 全部交给 NavHost，NavHost / TabBar 再按 TabEntry.visible(session) 过滤；AppConfig.tabs（core:model config）目前没用上",
       "数据：graph.repos.config.config（StateFlow<AppConfig>，tabs: List<String> 为 Tab type 的顺序）、graph.repos.account.session"],
  reqs=["tabs/TabPlan.kt：纯函数 fun planTabs(registered: List<TabEntry>, configOrder: List<String>, session: Session?): List<TabEntry>——按配置顺序取已注册的 Tab；配置里没注册的 type 忽略；已注册但配置里没有的不显示；再按 visible(session) 过滤；结果为空时退回全部已注册且可见的 Tab（防止配置错误导致没有 Tab）",
        "当前 Tab 不在新列表里（例如退出登录后班级 Tab 消失）时，切到列表第一个 Tab（NavState.switchTab）",
        "在 shell/App.kt 里用 planTabs 的结果交给 NavHost（只改 tabs 那几行）；NavHost / TabBar 里已有的 visible 过滤可以保留"],
  extra_allow=["shell/src/commonMain/kotlin/com/echinese/shell/App.kt", "shell/src/jvmTest/kotlin/com/echinese/shell/tabs/**"],
  accept=["单测：两种配置下的 Tab 列表（含未注册 type、顺序调整、机构学员 / 非机构学员、空配置兜底）；当前 Tab 消失时切到第一个"])
PRF = ":feature:profile"
t(id="M-01", ms="M6", title="我的 Tab", module=PRF, pre=["D-05"], proto=["s-me"],
  goal="头像与目标、四格统计、我的课程与权益、离线下载、我的班级、扫码；界面语言、讲解语言、主题；退出登录。",
  ctx=["Tab 契约（只读）：slot/Slots.kt 的 TabEntry；参考 feature:learn 的 LearnTab 写法",
       "数据：repos.account.session（displayName，取首字母做头像；为空时显示「游客」和登录入口，跳 Route.TabRoute(\"me\") 暂代）、account.goal（targetLevel、examDateMs，日期用 designsystem Dates.kt 的 formatDate）；repos.learning.progress(当前课程)（streakDays、xpTotal、wordsMastered、studyMinutesTotal）；entitlements.entitlements.size；downloads.usedBytes；classes.classes()（第一个班的机构名简称）；settings.settings（uiLang、explainLang、skinId）",
       "设置写回：repos.settings.update { it.copy(uiLang = …) }，整个 App 会立刻换语言 / 换肤（App 根读 settings）；可选项：语言 id / en / zh（显示各自的本地名），主题来自 designsystem tokens 的 Skins.all（显示名用文案键 profile.skin.<skinId>）",
       "数字格式：XP 用千分位（印尼语用点：2.340，英语逗号，中文不分隔）；学习时间按小时取整「18 j」；下载大小 MB"],
  reqs=["ProfileTab.kt：class ProfileTab(repos: Repositories) : TabEntry，type = \"me\"，图标 EIcons.Me；在 shell/Plugins.kt 的 tabs(g) 加一行 ProfileTab(g.repos)",
        "原型 s-me：头像圆（首字母）+ 姓名 + 「Target HSK 4 · ujian 12 Mar 2027」；2×2 统计卡（火焰、闪电、卡片、时钟图标）；分组列表一：我的课程与权益（N 个有效）、离线下载（大小 → Route.DownloadsRoute）、我的班级（机构简称）、扫码（Route.ScanRoute）；分组列表二：界面语言、讲解语言、主题（点开底部选择面板，选中后立即生效）；最后「退出登录」（account.signOut()）",
        "选择面板用 designsystem 的 BottomSheet，页面内状态控制，不走路由",
        "整页 LazyColumn；文案写在 ProfileStrings（prefix profile.），在 Plugins.kt strings 注册"],
  accept=["截图：me_tab、me_language_sheet", "单测：数字千分位格式（三语）、学习时间取整、选语言后 settings 更新"], ui=True, register=True)
t(id="M-02", ms="M6", title="下载管理页", module=PRF, pkg="downloads", pre=["R-05"], proto=["s-downloads"],
  goal="存储用量、仅 Wi-Fi、课程下载列表（完成 / 下载中 / 未下载）、同步状态。", accept=["截图：downloads"], ui=True)
COM = ":feature:commerce"
t(id="M-03", ms="M6", title="解锁面板与兑换码", module=COM, pre=["C-04", "D-06"], proto=["s-unlock"],
  goal="解锁面板、兑换码输入、EntitlementChecker 接入。",
  ctx=["面板式二级页（契约只读）：ScreenEntry.sheet = true，导航宿主先渲染下层页再画本页；用 designsystem 的 BottomSheet，onDismiss 调 nav.back()",
       "入口：Route.UnlockRoute(offerIds)（路径锁定节点、课程切换面板、考试 Tab 都会跳过来）",
       "数据：repos.entitlements.offers(ids)（Offer.title / benefits / providers / priceText）、redeem(code)（RedeemResult.Success / Failed(messageKey)）、entitlements；判断拥有用 core:model commerce 的 covers()",
       "输入框用 designsystem 的 ETextField（components/input），不要自己写 BasicTextField",
       "Mock 兑换码：HSK4-MOCK-2026（模考包）、HSK-ADV-2026（HSK 5–9 课程）"],
  reqs=["unlock/UnlockEntry.kt：class UnlockEntry(repos: Repositories) : ScreenEntry，route = Route.UnlockRoute::class，sheet = true；在 Plugins.kt 的 screens(g) 注册",
        "原型 s-unlock：钥匙图标块、offer 标题（多个 offer 时取第一个，其余以后再做）、权益清单（绿勾）、兑换码输入框（钥匙图标）+「激活」主按钮（输入为空时禁用）、「或」分隔线、「扫描机构二维码」行（nav.go(Route.ScanRoute)）、「联系合作机构」行（暂时只记一个 host 无关的空操作，留 TODO 说明，不要用 TODO()）、底部小字「应用内购买即将开放」",
        "兑换：成功 → 面板内显示成功提示后 nav.back()（权益已写入仓库，下层页面会随 entitlements 刷新）；失败 → 输入框红框 + 文案（messageKey 如 commerce.redeem_invalid 要在文案表里有三语）",
        "entitlement/RepoEntitlementChecker.kt：class RepoEntitlementChecker(entitlements: EntitlementRepository, clock: Clock) : EntitlementChecker（core:model ext 契约），用 covers() 判断，未拥有返回 Access.Locked(offers)；先不处理离线宽限期",
        "文案写在 CommerceStrings（prefix commerce.），在 Plugins.kt strings 注册"],
  accept=["截图：unlock_sheet（空输入）、unlock_error（兑换失败红框）", "单测：兑换成功后权益生效（covers 为 true）；兑换码错误返回 Failed；RepoEntitlementChecker 的 Granted / Locked"], ui=True, register=True)
SH = ":shell"
t(id="H-01", ms="M6", title="导航宿主", module=SH, pkg="nav", pre=["C-01"],
  proto=["s-learn"], ui=True,
  goal="类型安全路由、每个 Tab 独立返回栈、返回规则（二级页回上一级、非学习 Tab 回学习、根页退出），以及底部 Tab 栏。",
  ctx=["契约已定（只读）：core:designsystem 的 slot/Slots.kt 里 TabEntry（底部 Tab）与 ScreenEntry（一种 Route 一个页面，fullScreen 决定是否盖住 Tab 栏）；core:model 的 Navigator（go / back / switchTab）与 route/Route.kt",
       "shell/Plugins.kt 已有 tabs、screens 两个空列表，板块以后各自加一行注册；本卡不注册任何东西，也不改 App.kt（接入由 Claude 做）",
       "不引入导航库，也不用平台 BackHandler；系统返回键由 androidApp 调 NavState.back() 的返回值决定是否退出（接入由 Claude 做）"],
  reqs=["nav/NavState.kt：纯 Kotlin 状态类（不依赖 Compose 运行时以外的东西，可单测）：currentTab、每个 Tab 一个返回栈（List<Route>）；go(route)：TabRoute 等同 switchTab，其他压入当前 Tab 的栈；back(): Boolean（二级页出栈 → 非首个 Tab 的根页回到首个 Tab → 首个 Tab 根页返回 false 表示退出）；switchTab(tab)：切换时保留各 Tab 自己的栈，再次点当前 Tab 时清空到根",
        "NavState 对外暴露不可变快照（StateFlow 或 Compose State 均可），并实现 Navigator 接口",
        "nav/NavHost.kt：@Composable NavHost(tabs: List<TabEntry>, screens: List<ScreenEntry>, state: NavState)：栈顶是 Route 时按 ScreenEntry.route 类型查找页面并渲染，找不到显示「暂不支持」占位页（文案走字符串表）；栈为空时渲染该 Tab 的 Root；fullScreen 的页面隐藏 Tab 栏",
        "nav/TabBar.kt：原型 .tabbar / .tab（高 86dp 含底部安全区留白、顶部 2dp 分隔线、图标 + 11sp 粗体文字，选中用主色），只显示 visible(session) 为 true 的 Tab；文案用 TabEntry.labelKey",
        "nav/NavStrings.kt：前缀 nav.，至少有「暂不支持」占位页文案；三语一致（注册由 Claude 接入时加；截图测试里自己把它传进 Strings）",
        "截图测试放 shell/src/jvmTest/kotlin/com/echinese/shell/nav/，用测试里自建的假 TabEntry（5 个：learn / practice / exam / class / me，图标用 EIcons 已有图标）"],
  accept=["单测：返回规则（二级页回上一级、非学习 Tab 回学习、根页退出）、Tab 切换保留各自返回栈、重复点 Tab 回根、未注册 Route 不崩溃", "截图：nav_tabbar（学习 Tab 选中）、nav_unknown_route"])
t(id="H-02", ms="M6", title="深度链接与扫码路由", module=SH, pkg="links", pre=["H-01"],
  goal="RouteHandler：join / redeem / course / lesson / paper / assignment 链接解析到 Route。",
  ctx=["契约（只读）：core:model ext 的 fun interface RouteHandler { fun match(uri: String): Route? }；Route 见 core:model route/Route.kt",
       "链接格式（与后台、机构二维码约定）：echinese://<路径> 与 https://echinese.app/<路径> 两种前缀等价；路径：join/<班级码> → JoinClassRoute；redeem/<兑换码> → RedeemRoute；course/<courseId> → CourseRoute；lesson/<courseId>/<nodeId>/<lessonId> → LessonRoute；paper/<paperId>[?mode=practice] → PaperRoute；assignment/<id> → AssignmentRoute；码统一转大写并去掉首尾空白",
       "扫码页（H-03）和 Android 的外部链接都会调用本卡的入口；本卡不做界面"],
  reqs=["links/：每种链接一个 RouteHandler 实现；links/LinkRouter.kt：class LinkRouter(handlers: List<RouteHandler>) { fun route(uri: String): Route? }（按顺序第一个命中的为准，非法 / 不认识的链接返回 null，不抛异常）；fun builtInLinkHandlers(): List<RouteHandler>",
        "在 shell/AppGraph.kt 里加一行 val links = LinkRouter(builtInLinkHandlers())（只加这一行和 import）",
        "纯 Kotlin，不依赖平台的 Uri 类；查询参数自己解析"],
  extra_allow=["shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt"],
  accept=["单测：每种链接的解析（两种前缀、大小写、多余斜杠、查询参数）与非法链接（空、未知路径、缺段、别的域名）"])
t(id="H-03", ms="M6", title="扫码页", module=SH, pkg="scan", pre=["H-02", "C-06"], proto=["s-scan"],
  goal="调用系统扫码（Android：Google 码扫描）；手动输入码；结果交给 RouteHandler。",
  ctx=["入口：Route.ScanRoute（「我的」扫码、解锁面板「扫描机构二维码」、班级空态都会跳过来）",
       "扫码：PlatformServices.scanner.scan()（core:platform，返回扫到的字符串或 null；Android 实现用系统 Google 码扫描，由壳提供；Mock 的 FakeScanner 可在测试里设定返回值）；页面不自己开相机",
       "解析：AppGraph.links（H-02 的 LinkRouter.route(uri) → Route?）；扫到的不是链接（例如手动输入的 JAYA-HSK4-2711）时按「码」处理：先 repos.classes.join(code)，失败再 repos.entitlements.redeem(code)，都失败显示「无效的码」",
       "解析出的 Route：JoinClassRoute → classes.join(code)；RedeemRoute → entitlements.redeem(code)；成功后 Toast 提示并 nav.back()，加入班级成功再 nav.switchTab(\"class\")；其他 Route（课程、课时、试卷、作业）→ nav.back() 后 nav.go(route)",
       "输入框用 designsystem 的 ETextField；Mock 码：班级 JAYA-HSK4-2711；兑换 HSK4-MOCK-2026、HSK-ADV-2026"],
  reqs=["scan/ScanEntry.kt：class ScanEntry(repos: Repositories, scanner: Scanner, links: LinkRouter) : ScreenEntry，route = Route.ScanRoute::class，fullScreen = true；在 shell/Plugins.kt 的 screens(g) 注册 ScanEntry(g.repos, g.platform.scanner, g.links)",
        "原型 s-scan：深色背景、关闭按钮、取景框四角（静态，扫描线动画按 MotionLevel，Off 不动）、说明「对准班级、作业或激活码的二维码」；点取景框区域或进入页面时调用 scanner.scan()；底部白色卡片「手动输入」：输入框 + 主按钮「加入」（输入为空时禁用）",
        "处理逻辑写成可单测的类（scan/ScanFlow.kt：输入字符串 → 动作：Go(route) / Joined / Redeemed / Invalid），界面只渲染；处理中按钮显示加载态；文案写在 scan/ScanStrings.kt（prefix scan.）并在 Plugins.kt strings 注册"],
  accept=["截图：scan、scan_invalid", "单测：链接 / 班级码 / 兑换码 / 无效码 / 其他路由的处理结果"], ui=True, register=True)
t(id="P-01", ms="M6", title="崩溃上报与埋点接入", module=":androidApp", pre=["C-06"],
  goal="CrashReporter、Analytics 的 Android 实现（供应商由用户确认后再接，先接本地日志实现）。", accept=["编译通过；事件写入日志"])
t(id="P-04", ms="M6", title="Android 音频播放与录音", module=":androidApp", pkg="platform", pre=["C-06"],
  goal="把 Android 壳里的假音频 / 假录音换成真实现：能放出声音（含文字转语音的演示音频），跟读题能真的录音。",
  ctx=["现状：androidApp 的 MainActivity 用 core:platform 的 fakePlatform()，播放和录音都是空实现，所以 App 没有声音",
       "契约（只读）：core:platform api 的 AudioPlayer（state: StateFlow<AudioState>、play(MediaRef, speed)、pause、stop；AudioState Idle / Loading / Playing / Failed）、Recorder（level 音量流、hasPermission、requestPermission、start、stop → Recording(localPath, durationMs)）；PlatformServices 是 data class，可以 fakePlatform().copy(audio = …, recorder = …)",
       "MediaRef.url 三种：tts:<中文文本>（演示内容用系统中文语音合成朗读，没有音频文件）；http(s)://…（网络音频）；其他相对路径（以后的离线包，先当作找不到文件处理：state = Failed，不崩溃）",
       "只用 Android 系统自带能力（android.speech.tts.TextToSpeech、android.media.MediaPlayer、android.media.MediaRecorder），不加依赖；minSdk 24"],
  reqs=["platform/AndroidAudioPlayer.kt：tts: 用 TextToSpeech（Locale.SIMPLIFIED_CHINESE，speed 映射到 setSpeechRate，0.6 慢速）；网络地址用 MediaPlayer（setPlaybackParams 调速，API 23+）；同时只播一个，新的打断旧的；播放结束回到 Idle；初始化失败或设备没有中文语音时 state = Failed 并给出原因，不崩溃；Activity 销毁时释放",
        "platform/AndroidRecorder.kt：MediaRecorder 录 AAC（m4a）到 cacheDir/recordings/<时间戳>.m4a；level 用 getMaxAmplitude 每 100ms 采样归一化到 0..1；requestPermission 通过 Activity 的 registerForActivityResult(RequestPermission) 挂起等待结果；没有权限时 start 返回 false",
        "AndroidManifest.xml 声明 RECORD_AUDIO 权限；TextToSpeech 在 Android 11+ 需要在 manifest 的 <queries> 里声明 TTS_SERVICE intent",
        "MainActivity：fakePlatform().copy(audio = AndroidAudioPlayer(this), recorder = AndroidRecorder(this)) 传给 AppGraph（其余平台服务暂时仍用 fake）"],
  extra_allow=["androidApp/src/main/AndroidManifest.xml", "androidApp/src/main/kotlin/com/echinese/app/MainActivity.kt"],
  accept=["./ci.sh build 通过（含 Android 编译）", "单测：url 分类（tts / http / 其他）与语速映射的纯函数"])
t(id="P-02", ms="M6", title="最低版本强制升级", module=SH, pkg="update", pre=["H-01"],
  goal="AppConfig.minVersion 高于当前版本时显示升级页。", accept=["单测"])
t(id="P-03", ms="M6", title="性能与包体", module=":", owner="Claude", pre=["L-06", "K-08", "M-01", "B-01"],
  goal="Baseline Profile、启动耗时测量、包体预算（≤10MB）检查加入 ci.sh。", accept=["预算超标时 ./ci.sh size 失败"])

# ---------------- 统一调整 ----------------
for _x in T:
    # 题干块与选项渲染器需要在 shell/Plugins.kt 注册
    if _x["id"].startswith("T-"):
        _x["register"] = True
    # D-01 现在是组件画廊，不再是其他任务的前置
    _x["pre"] = ["S-01" if p == "D-01" else p for p in _x["pre"]]
    _x["pre"] = list(dict.fromkeys(_x["pre"]))
