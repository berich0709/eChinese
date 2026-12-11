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
# ---------------- M8 App 自身优化（讨论记录第 20–22 轮；规范 docs/体感规范.md） ----------------
AIF = ":feature:ai"
APP = ":androidApp"
SPEC = "规范：docs/体感规范.md；数值只从 core:designsystem 的 MotionSpec.of(LocalMotion.current) 读（新增字段 page / stepSwap / select / count / overlay / pressScale），不自己写时长；只用 graphicsLayer 的位移 / 透明度 / 缩放；MotionLevel.Off 时直接终态"
t(id="U-07", ms="M8", owner="Claude", title="体感与 AI 契约", module=":",
  goal="MotionSpec 增加页面 / 换题 / 选中 / 数字 / 面板规格；平台增加 SoundEffects、ReminderScheduler，设置增加 soundOn / hapticsOn；AI 模型与 AiService；Route.WelcomeRoute、AiChatRoute；新模块 feature:ai；音效资源；docs/体感规范.md。",
  accept=["./ci.sh rules 与全部模块编译通过"])
t(id="M-21", ms="M8", title="页面切换动效", module=":shell", pkg="nav", pre=["U-07"],
  goal="推入 / 返回、全屏页、Tab 切换、底部面板都有过渡，不再瞬间替换。",
  ctx=[SPEC, "现状：shell/nav/NavHost.kt 按 NavState 快照直接渲染当前页（page / currentTab / sheet），没有任何过渡；ScreenEntry 有 fullScreen、sheet 两个标记",
       "过渡方向：栈变长 = 推入，变短 = 返回；同层 Tab 切换只淡入淡出；sheet 类页面在原页上方滑入并有遮罩",
       "低端机：AnimatedContent 只保留两层（旧页、新页），过渡结束立即释放旧页"],
  reqs=["NavHost 用 AnimatedContent（compose foundation 自带）按 规格.page 做推入 / 返回 / 全屏上滑 / Tab 淡入淡出；内容 key 用路由 + 栈深度，避免同一路由重复进入时不播放",
        "sheet 页：遮罩淡入（overlay.scrimMillis）+ 页面上滑（overlay.sheetMillis），点遮罩关闭",
        "过渡期间禁止重复点击触发二次导航（过渡中忽略新的 go，或排队到结束后执行）",
        "TabBar 选中指示的底色胶囊在两个 Tab 间平移（page.tabFadeMillis）"],
  accept=["真机录屏：学习 Tab → 课时（上滑）→ 关闭（下滑）；我的 → 离线下载（右侧推入）→ 返回；切换 Tab 淡入淡出", "单测：栈变化 → 过渡方向（推入 / 返回 / Tab / 全屏 / sheet）的纯函数", "MotionLevel.Off 截图与原来一致"], ui=True)
t(id="M-22", ms="M8", title="课时内换题与进度条动效", module=LES, pkg="ui", pre=["U-07", "U-11"],
  goal="换题有滑动过渡，进度条「长」过去并有高光，连对提示放到进度条上方。",
  ctx=[SPEC, "现状：engine/lesson/ui/LessonScreen.kt 按当前步骤直接渲染；ui/LessonProgress.kt 进度条直接跳到新宽度；连对（KOMBO）显示在右上角",
       "对标：多邻国进度条前进时有一道高光扫过；连对显示在进度条上方「4 连对」（docs/research/duolingo-web/19b-combo.jpg）"],
  reqs=["换题：AnimatedContent 按 stepSwap 规格，旧题左滑淡出、新题右侧滑入淡入；反馈条在换题开始时先收起",
        "进度条：宽度过渡 count.durationMillis；前进后在末端做一次 count.highlightMillis 的白色高光（一次性，不循环）",
        "连对 ≥ 3：进度条上方居中显示「N 连对」小标签（金色），出现时 pop 一下；断了就淡出；文案三语",
        "MotionLevel.Off：全部直接终态"],
  extra_allow=["engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/LessonStrings.kt"],
  accept=["真机录屏：连续答对 3 题（连对标签出现）、答错一题（标签消失）", "截图：lesson_combo_label", "单测：连对标签显示规则"], ui=True)
t(id="M-23", ms="M8", title="按压、选中与面板动效（组件层）", module=DS, pkg="components", pre=["U-07"],
  goal="所有可点的按钮和卡片按下有下沉 + 缩放，选中有颜色过渡和轻弹，底部面板有遮罩和上滑。",
  ctx=[SPEC, "组件：components/button（PrimaryButton、LineButton、SmallButton、IconButton、ExamButton）、basic/ECard、basic/Chip、overlay/BottomSheet、ConfirmSheet；engine:step 的 kit/OptionCard.kt（选项卡片，所有选择题共用）",
       "已有：motion/MotionModifiers.kt 里的按压下沉；本卡把它扩展为下沉 + pressScale，并统一用到所有可点组件"],
  reqs=["Modifier.pressable（或扩展现有按压修饰符）：下沉 press.depth + 缩放 pressScale，按下即时、松手按 press.durationMillis 回弹；所有按钮、可点 ECard、Chip、MenuRow 类行统一使用",
        "OptionCard：选中时边框 / 底色按 select.colorMillis 过渡，并做 1 → select.popScale → 1 的轻弹；答对变绿、答错变红同样过渡",
        "BottomSheet / ConfirmSheet：遮罩 overlay.scrimMillis 淡入，面板 overlay.sheetMillis 上滑；关闭反向后再移除",
        "不改任何组件的对外参数（只加可选参数）；现有截图测试在 MotionLevel.Off 下不变"],
  extra_allow=["engine/step/src/commonMain/kotlin/com/echinese/engine/step/kit/OptionCard.kt"],
  accept=["真机录屏：点按钮、选选项、打开关闭面板", "单测：按压 / 选中在三个档位下的目标值", "全部模块截图测试通过"], ui=True)
t(id="M-24", ms="M8", title="去掉白屏闪烁", module=LRN, pkg="lesson", pre=["U-07", "U-30"],
  goal="进课时、完成一课、进考试、进快速测试时不再先闪一屏空白。",
  ctx=[SPEC, "现状：feature/learn/lesson/LessonEntry.kt 加载中和 LessonPhase.Completing 都画整屏背景色 Box；feature:exam 的考试 / 快速测试入口加载时同样",
       "做法：加载很快（< 150ms）时不显示任何占位，直接淡入内容；更慢时显示骨架（进度条 + 题干占位 + 两张选项卡占位，浅灰块）；Completing 阶段继续显示最后一题画面直到完成页就绪，再淡入完成页"],
  reqs=["designsystem 增加 Skeleton 组件（浅灰圆角块，静态不闪烁——不做 shimmer 动画）",
        "课时页、考试页、快速测试页按上面规则处理加载与完成过渡；内容出现用 overlay.contentFadeMillis 淡入",
        "完成页从「最后一题」淡入切换，而不是空白 → 完成页"],
  extra_allow=["core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/components/basic/Skeleton.kt",
               "feature/exam/src/commonMain/kotlin/com/echinese/feature/exam/run/ExamEntry.kt", "feature/exam/src/commonMain/kotlin/com/echinese/feature/exam/quick/**"],
  accept=["真机录屏：进课时、做完最后一题到完成页、进模考，全程无整屏空白帧（逐帧检查）", "截图：lesson_loading_skeleton"], ui=True)
t(id="M-25", ms="M8", title="数字滚动与完成页庆祝", module=LES, pkg="ui/done", pre=["U-07", "U-30"],
  goal="完成页的 XP、正确率、用时从 0 滚到终值，星星依次弹出，连续天数火焰 +1 时跳一下；学习页顶部 XP / 连续天数变化时也滚动。",
  ctx=[SPEC, "完成页：engine/lesson/ui/done/LessonDoneScreen.kt（U-30 已加学到的词和下一课）；学习页 HUD：feature/learn/hud/LearnHud.kt（XP、连续天数，数据来自 R-10 的真实统计）",
       "designsystem 新增通用组件 CountingText（数字从旧值滚到新值，count.durationMillis，支持千分位格式化函数参数）"],
  reqs=["CountingText 放 core:designsystem components/text/；MotionLevel.Off 直接显示终值",
        "完成页：三项统计依次滚动（错开 120ms），星星沿用 pop 规格依次弹出，连续天数卡片的火焰在天数 +1 时 pop 一次",
        "HUD：XP 与连续天数用 CountingText；从课时返回学习页时看到数字涨上去"],
  extra_allow=["core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/components/text/CountingText.kt", "core/designsystem/src/commonTest/kotlin/com/echinese/core/designsystem/components/**",
               "feature/learn/src/commonMain/kotlin/com/echinese/feature/learn/hud/**"],
  accept=["真机录屏：完成一课 → 完成页滚动 → 返回学习页 XP 上涨", "单测：CountingText 的中间值插值与格式化"], ui=True)
t(id="M-26", ms="M8", title="排版与颜色层次", module=DS, pkg="", pre=["U-07"],
  goal="正文降重变灰、标题和数字保持粗体，一屏只有一个饱和色块（圆体字体已由 Claude 接入）。",
  ctx=["规范第 4 节：docs/体感规范.md", "现状：components/text/EText.kt 的 TextStyles 几乎全是 SemiBold / ExtraBold / Black（正文 Body 15sp SemiBold）；考试 Tab、考试页头部是深蓝大色块；完成页四色统计块",
       "字体已接好（Claude）：androidApp/res/font/nunito_500…800（拉丁子集）经 App(fontFamily) → ETheme → LocalUiFont，EText 自动使用；汉字由系统回退。本卡只调字重、颜色与色块；JVM 截图测试仍是系统字体"],
  reqs=["TextStyles：Body / Small 改 Medium，默认颜色用 muted 由调用方决定（不在样式里写颜色）；Title Bold；H1 / H2 / Question ExtraBold；PageTitle 保留 Black；Button ExtraBold",
        "检查全部使用正文样式的地方：说明性文字用 muted，主信息用 ink（逐个模块改调用处的颜色参数）",
        "考试 Tab 头部、考试作答页头部从深蓝块改为白底 + 深色文字 + 细分隔线（ExamButton 主按钮保留深蓝）",
        "完成页统计块改为白卡 + 彩色数字（不再整块填色）"],
  extra_allow=["feature/exam/src/commonMain/kotlin/com/echinese/feature/exam/**", "engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/ui/done/**",
               "feature/learn/src/commonMain/kotlin/com/echinese/feature/learn/**", "feature/profile/src/commonMain/kotlin/com/echinese/feature/profile/**",
               "**/screenshots/**"],
  accept=["截图：学习页、课时页、完成页、考试 Tab、我的 Tab 各一张，与修改前并排对比（build/shots/M-26/before_after_*.png）", "全部模块截图测试按新基准更新并通过"], ui=True)
t(id="M-27", ms="M8", title="音效与震动", module=APP, pkg="platform", pre=["U-07"],
  goal="答对、答错、连对、完成、点选都有声音和轻震；「我的」里可以关。",
  ctx=["规范第 3 节：docs/体感规范.md；资源 androidApp/src/main/res/raw/sfx_tap|correct|wrong|combo|complete.wav（已放入）",
       "契约（只读）：core:platform 的 SoundEffects / Sfx、Haptics；PlatformServices.sounds；UserSettings.soundOn / hapticsOn",
       "触发点：engine:lesson 的 LessonSession / LessonScreen（判分结果、连对、完成）、engine:step 的 OptionCard 与词块点击（Tap）；引擎从 LessonRuntime 的 platform 拿 sounds / haptics，并读设置开关（repos.settings）"],
  reqs=["androidApp/platform/AndroidSounds.kt：SoundPool 预加载五个音效，play 低延迟；AndroidHaptics.kt：Vibrator / VibrationEffect（tap 10ms 轻、success 双击、error 稍长），无振动器时静默；MainActivity 把两者放进 PlatformServices",
        "引擎触发：答对 Correct + success（连对 ≥ 3 用 Combo）；答错 Wrong + error；课时完成 Complete + success；选项 / 词块点击 Tap + tap；soundOn / hapticsOn 为 false 时不触发对应项",
        "「我的」设置分组增加一行「声音与震动」→ 面板里两个开关（三语文案）",
        "考试模式不播答对答错音效（只保留 Tap）"],
  extra_allow=["androidApp/src/main/kotlin/com/echinese/app/MainActivity.kt", "engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/**", "engine/step/src/commonMain/kotlin/com/echinese/engine/step/kit/**",
               "feature/profile/src/commonMain/kotlin/com/echinese/feature/profile/**", "feature/profile/src/commonTest/kotlin/com/echinese/feature/profile/**", "engine/lesson/src/commonTest/kotlin/com/echinese/engine/lesson/**"],
  accept=["真机：做一课能听到五种声音、感到震动；关掉开关后没有", "单测：引擎按结果选择音效（含连对、考试模式、开关关闭）"])
t(id="P-11", ms="M8", title="每日学习提醒", module=APP, pkg="platform", pre=["U-07"],
  goal="每天在设定时间弹一条本机通知提醒学习，点开进入学习 Tab；时间在「我的」里设。",
  ctx=["契约（只读）：core:platform 的 ReminderScheduler（schedule(minuteOfDay)，null 取消）；UserSettings.reminderMinuteOfDay（默认 20:00）",
       "不加依赖：AlarmManager（setInexactRepeating 或每次触发后排下一次）+ BroadcastReceiver + NotificationChannel；Android 13+ 需要 POST_NOTIFICATIONS 运行时权限（在用户开启提醒时请求）；开机后重排（BOOT_COMPLETED）",
       "通知文案三语，按当前界面语言（从 settings 读）；文案放 androidApp 的 strings.xml（values / values-in / values-zh）",
       "调度时机：shell/App.kt 观察 settings.reminderMinuteOfDay 变化调用 graph.platform.reminders.schedule"],
  reqs=["androidApp/platform/AndroidReminders.kt + ReminderReceiver（含开机重排）；AndroidManifest 声明 receiver 与权限",
        "「我的」设置分组增加「学习提醒」行：右侧显示时间或「关闭」→ 面板：开关 + 时间选择（常用时间 07:00 / 12:00 / 19:00 / 20:00 / 21:00 五个选项即可）",
        "shell/App.kt：LaunchedEffect(settings.reminderMinuteOfDay) → reminders.schedule",
        "通知点开：打开 MainActivity 并切到学习 Tab"],
  extra_allow=["androidApp/src/main/AndroidManifest.xml", "androidApp/src/main/res/values*/**", "androidApp/src/main/kotlin/com/echinese/app/MainActivity.kt",
               "shell/src/commonMain/kotlin/com/echinese/shell/App.kt", "feature/profile/src/commonMain/kotlin/com/echinese/feature/profile/**", "feature/profile/src/commonTest/kotlin/com/echinese/feature/profile/**"],
  accept=["真机：把提醒设到 2 分钟后（调试入口或 adb 广播），收到通知，点开进入学习 Tab", "单测：下次触发时间计算（今天已过则明天）"])
t(id="P-12", ms="M8", title="设备档位、网络状态与崩溃记录", module=APP, pkg="platform", pre=["U-07"],
  goal="真实判断设备档位（低端机自动降动效）和网络状态（离线时 AI 置灰、同步暂停），崩溃写本地日志。",
  ctx=["现状：MainActivity 用 fakePlatform 的 FakeDevice（固定 High、永远在线）、Noop 崩溃上报；动效档位 motionLevelFor(tier, dataSaver) 在 shell 里用 DeviceProfile.tier 算",
       "旧卡 P-01（崩溃上报与埋点）、P-03（性能与包体）的设备部分并入本卡；不接 Firebase（不加依赖）"],
  reqs=["AndroidDevice.kt：ramMb 取 ActivityManager.MemoryInfo.totalMem；tier：isLowRamDevice 或 ≤ 3GB → Low，≤ 6GB → Mid，其余 High；online / metered 用 ConnectivityManager.registerDefaultNetworkCallback 实时更新；appVersionCode 取 PackageInfo",
        "AndroidCrashReporter.kt：Thread.setDefaultUncaughtExceptionHandler 把异常栈 + breadcrumbs（最近 30 条）写到 filesDir/crash/<时间>.txt（最多保留 5 个），再交给原 handler；下次启动时 breadcrumb 记录「上次异常退出」",
        "MainActivity 使用以上实现",
        "「我的」页底部版本号长按 5 次打开调试面板：设备档位、内存、网络、动效档位、最近崩溃文件列表（只读）"],
  extra_allow=["androidApp/src/main/kotlin/com/echinese/app/MainActivity.kt", "feature/profile/src/commonMain/kotlin/com/echinese/feature/profile/**"],
  accept=["真机：调试面板显示正确的内存与档位；开飞行模式后网络状态变为离线", "单测（androidApp 的 test）：内存 → 档位映射"])
t(id="O-01", ms="M8", title="新手引导串成一条流程", module=":feature:account", pkg="onboarding", pre=["A-06", "U-07"], proto=["s-welcome"],
  goal="第一次打开：欢迎 → 选界面语言 → 登录 → 学习目的与每日目标 → 5 题快速测试 → 直接进第一课；之后打开直接进学习页。",
  ctx=["旧卡 A-01（欢迎 / 选语言）并入本卡", "契约（只读）：Route.WelcomeRoute；Route.GoalRoute(onboarding = true)（feature:account 已有目标页）；Route.QuickCheckRoute（A-06）；LocalProgress.hasProgress",
       "现状：shell/App.kt 未登录整屏显示登录页；登录成功且没有本机进度时自动进快速测试（QuickCheckLoginGate）",
       "是否看过引导：kv 里记 onboarding/done（通过 SettingsRepository 或新增一个小的 OnboardingStore，放 core:data 的 settings 包，接口写在本卡包内）"],
  reqs=["onboarding/WelcomeEntry.kt（fullScreen）：品牌大字 + 一句价值主张 + 三个语言大按钮（Bahasa Indonesia / English / 中文，选中即写 uiLang 并刷新）+「开始」",
        "shell/App.kt 顺序：没看过引导 → WelcomeRoute；之后未登录 → 登录页；登录后：没有学习目标（account.goal 为空）→ GoalRoute(onboarding = true)；目标页「继续」后若没有本机进度 → QuickCheckRoute；快速测试结果页「开始学习」→ 直接打开起点课时（不是只回到路径）",
        "每一步可返回上一步；引导完成写 onboarding/done",
        "演示账号退出后再登录：不重复欢迎页，但没有进度时仍走目标 → 快速测试"],
  extra_allow=["shell/src/commonMain/kotlin/com/echinese/shell/App.kt", "feature/exam/src/commonMain/kotlin/com/echinese/feature/exam/quick/**",
               "core/data/src/commonMain/kotlin/com/echinese/core/data/settings/**", "shell/src/jvmTest/kotlin/com/echinese/shell/**"],
  accept=["截图：welcome", "整机测试：首次启动依次经过 欢迎 → 登录 → 目标 → 快速测试 → 课时；第二次启动直接进学习页", "真机走查"], ui=True, register=True)
t(id="AI-01", ms="M8", title="AI 老师 Mock 服务", module=DATA, pkg="ai", pre=["U-07"],
  goal="演示用的 AiService：预设回复逐字流出、情景对话、讲解、今日建议、本机对话记录、离线与次数处理。",
  ctx=["契约（只读）：core:data api/AiService.kt；core:model ai/Ai.kt（AiMessage、AiChunk、AiScenario、AiAdvice、AiQuota…）",
       "人设：林老师（Lin Laoshi），亲切、简短；回复以讲解语言（context.lang）为主，中文句子带拼音；每条回复 ≤ 120 字",
       "离线：构造参数 online: StateFlow<Boolean>；离线时所有流式方法第一块就是 Failed(Offline)；quota 构造参数 limit（演示 null 不限）",
       "流式：每 30–50ms 发 2–4 个字符（用 kotlinx.coroutines.delay），最后 Done；测试里用 TestScope 虚拟时间"],
  reqs=["ai/MockAiService.kt：reply 按关键词路由到预设回复（问词义、请造句、纠正句子、问语法、问考试、打招呼、其他 → 通用引导），三语各一套；情景对话线程按 scenarioId 走脚本：AI 先说 opening，用户每说一句，AI 按目标推进，用户句子有常见错误（缺量词、语序）时先发 Correction 再继续",
        "scenarios(courseId)：演示课程两个——u1「自我介绍」（AI 扮新同学：问名字、国家）与 u2「在饭馆」（AI 扮服务员：点一份菜、要一杯茶、问价格），目标三语",
        "explain：用 step.explanation + answerText 生成「为什么」+ 一个类似例句；没有 explanation 时用通用模板",
        "advice：按 ProgressSnapshot（今日分钟 / 目标、到期复习数）给一句建议 + 1–2 个动作（继续学习 → TabRoute(learn)、去复习 → ReviewRoute(due)、情景对话 → AiChatRoute(scenario/...)）",
        "thread / append / clearThread：内存保存（以后换数据库，接口不变）",
        "shell/AppGraph.kt 增加 val ai: AiService = MockAiService(platform.device.online, platform.clock, …)"],
  extra_allow=["shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt", "core/data/src/jvmTest/kotlin/com/echinese/core/data/ai/**"],
  accept=["单测：流式顺序（Delta… Done）、离线首块 Failed、次数用完、情景对话纠正、advice 动作"])
t(id="AI-02", ms="M8", title="AI 老师 Tab 与对话页", module=AIF, pkg="", pre=["AI-01"],
  goal="底部新增「AI 老师」Tab：老师头像与问候、输入框、快捷问题、情景对话卡片、最近对话；对话页流式显示回复。",
  ctx=["契约（只读）：AiService（AppGraph.ai）、Route.AiChatRoute(thread, scenarioId)；Tab 契约 TabEntry（参考 feature:learn 的 LearnTab），type = \"ai\"，图标用 EIcons 里合适的（没有就用 Sparkle / Chat，缺图标在报告里说明）",
       "设计：老师形象暂用圆形头像（品牌色底 + 白色「林」字），后续换插画；对话气泡：老师在左（白卡），用户在右（品牌浅色）；纠正气泡：黄色浅底，显示「原句 → 改正」+ 说明",
       "离线：顶部黄条「AI 老师需要联网」，输入框禁用；次数用完：提示条 + 不可发送",
       "动效：新消息淡入上移（select / overlay 规格）；流式文字逐字出现，期间显示三点「正在输入」"],
  reqs=["AiTab.kt（TabEntry）：顶部问候卡（头像 + 「Halo! Aku Lin Laoshi…」按界面语言）；大输入框（点击进入 AiChatRoute(free) 并聚焦）；快捷问题 4 个 chip（这个词什么意思？/ 帮我造个句 / 帮我改句子 / 我的 HSK 考试怎么准备）点击直接发问；「情景对话」横向卡片（scenarios）；「最近对话」列表",
        "AiChatEntry.kt（ScreenEntry，route = AiChatRoute）：消息列表（LazyColumn，新消息自动滚到底）、输入栏（发送按钮）、流式拼接、纠正气泡、离线 / 次数提示；发送 = append 用户消息 → reply → 拼接 → Done 后 append 老师消息",
        "文案写 AiStrings（ai.，三语一致），在 Plugins.kt 注册：tabs(g) 加 AiTab、screens(g) 加 AiChatEntry、strings 加 AiStrings"],
  accept=["截图：ai_tab、ai_chat_streaming、ai_chat_correction、ai_offline", "单测：发送流程（用户消息 → 流式 → 老师消息入库）、离线禁用"], ui=True, register=True)
t(id="AI-03", ms="M8", title="情景对话", module=AIF, pkg="scenario", pre=["AI-02"],
  goal="按单元话题和 AI 角色扮演（如在饭馆点菜），顶部显示角色和目标清单，完成目标打勾，结束给一句总结。",
  ctx=["契约（只读）：AiScenario（aiRole、userRole、goals、opening）；线程 id scenario/<scenarioId>；对话页 AiChatEntry（AI-02）在 scenarioId 不为空时进入情景模式",
       "目标判定：Mock 回复里带的进度（AI-01 的脚本在完成一个目标时回复以固定标记开头，如 [goal:1]，界面去掉标记并勾选）——标记格式由本卡与 AI-01 实现保持一致（读 MockAiService 源码）"],
  reqs=["情景模式顶部：场景标题、「你：顾客 · 林老师：服务员」、目标清单（未完成灰、完成绿勾 + pop）",
        "输入栏上方提供 2 个「提示我」建议句（点击填入输入框，不直接发送）",
        "全部目标完成：老师发总结 + 显示「完成」卡（用时、说了几句、纠正几处）+「再来一次」（clearThread 后重开）/「回到 AI 老师」",
        "学习完对应单元后（单元里程碑节点 Done），AI 老师 Tab 的情景卡片显示「推荐」角标"],
  accept=["截图：scenario_goals、scenario_done", "单测：目标标记解析、全部完成判定"], ui=True)
t(id="AI-04", ms="M8", title="课时内 AI 讲解", module=LES, pkg="ui", pre=["AI-01", "U-11"],
  goal="答错后点「问 AI 为什么」，底部面板流式显示林老师的讲解，可以接着追问。",
  ctx=["契约（只读）：AiService.explain(step, response, answerText, context) 与 reply（线程 explain/<stepId>）；AiContext(lang = 讲解语言)",
       "现状：engine/lesson/ui/Feedback.kt 有「问 AI 为什么」按钮（lesson.ask_ai），目前没有实际功能",
       "接线已由 Claude 完成（LessonRuntime、LessonSession 是只读文件）：LessonRuntime 带 ai 参数，Player 通过 engine:lesson 的 LocalLessonAi（LessonAi(service, online)）下发，考试模式为 null；界面里读 LocalLessonAi.current，为 null 时隐藏按钮",
       "考试模式不显示；离线时按钮置灰并提示需要联网"],
  reqs=["点击 → BottomSheet：老师头像 + 流式讲解（Markdown 不需要，纯文本分段）+ 两个追问 chip（再举个例子 / 用更简单的话说）+ 输入框；追问走 reply",
        "面板关闭后回到反馈条，不影响「继续」",
        "离线（LessonAi.online 为 false）时按钮置灰并提示需要联网"],
  extra_allow=["engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/LessonStrings.kt"],
  accept=["截图：lesson_ai_explain", "单测：离线时按钮禁用、LocalLessonAi 为 null 时不显示"], ui=True)
t(id="AI-05", ms="M8", title="学习页「AI 今日建议」", module=AIF, pkg="home", pre=["AI-01"],
  goal="学习页顶部一张林老师的卡片：一句今天做什么的建议 + 1–2 个按钮。",
  ctx=["契约（只读）：AiService.advice(courseId, snapshot, context)；首页模块 HomeModule（参考 feature:learn/home/DailyQuestModule.kt），在 Plugins.homeModules(g) 注册",
       "数据：repos.learning.progress(courseId)、repos.settings（当前课程、讲解语言）；离线时 advice 仍返回本地规则建议（AI-01 负责），卡片不显示 AI 标记"],
  reqs=["AdviceModule.kt：头像 + 建议文字（最多 3 行）+ 动作按钮（AiAction.label 按界面语言、点击 nav.go(route)）；加载中显示骨架；同一天只请求一次（按日期缓存在内存）",
        "进度变化（完成一课）后刷新建议",
        "在 Plugins.homeModules(g) 注册在最前面"],
  accept=["截图：learn_ai_advice", "单测：同一天只请求一次、进度变化后刷新"], ui=True, register=True)
t(id="TB-01", ms="M8", title="Tab 调整与内容归位", module=":shell", pkg="tabs", pre=["AI-02"],
  goal="Tab 变成 学习 / AI 老师 / 考试 /（班级）/ 我的；练习 Tab 的内容归位到其他页面。",
  ctx=["讨论记录第 21 轮；Tab 由配置决定（AppConfig.tabs，planTabs 已实现）",
       "归位：今日复习 → 学习页（ReviewDueModule 已有，确认在学习页可见且显眼）；错题本 → 考试 Tab 新增一行「错题本 N 道」→ ReviewRoute(\"wrong\")；生词本、拼音表 → 「我的」新增两行 → ReviewRoute(\"words\")、PinyinChartRoute；定级测试只留考试 Tab；专项练习不再单独出现（由 AI 老师的「针对我的薄弱点出题」承担）",
       "practice 模块保留（复习页、拼音表页仍由它提供），只是不再作为 Tab 出现"],
  reqs=["core:model AppConfig.tabs 默认值、core/data Mock 配置改为 learn, ai, exam, class, me",
        "考试 Tab 加错题本行；「我的」加生词本、拼音表两行（显示数量）",
        "整机测试与截图更新"],
  extra_allow=["core/model/src/commonMain/kotlin/com/echinese/core/model/config/AppConfig.kt", "core/data/mock/**", "core/data/src/commonMain/kotlin/com/echinese/core/data/mock/**",
               "feature/exam/src/commonMain/kotlin/com/echinese/feature/exam/**", "feature/profile/src/commonMain/kotlin/com/echinese/feature/profile/**", "shell/src/jvmTest/kotlin/com/echinese/shell/**"],
  accept=["截图：tabbar_new（五个 Tab）、exam_tab_wrongbook、profile_wordbook", "整机测试：Tab 顺序与可见性（非机构用户无班级）"], ui=True)
# ---------------- M9 学练融合与内容补全（docs/学练融合方案.md、docs/竞品优化报告.md） ----------------
LPDOC = "方案：docs/学练融合方案.md（先读第二、三节）。契约已由 Claude 加好（只读）：core:model 的 Step.tag（review / retry）、TodayPlan / TodayPart、Route.TodayRoute / UnitRoute / TestOutRoute；core:data 的 LearningRepository.practiceLesson 新来源约定（warmup:<lessonId> / unit:<unitNodeId> / weak）、mastery()、todayPlan(courseId)"
t(id="LP-00", ms="M9", owner="Claude", title="学练融合契约", module=":",
  goal="Step.tag、TodayPlan、mastery / todayPlan、practiceLesson 新来源、三个新路由；演示只保留 HSK 1。", accept=["./ci.sh rules 与全部模块编译通过"])
t(id="LP-06", ms="M9", title="本机编排：按来源出题、掌握度、今日计划", module=DATA, pkg="learning", pre=["LP-00", "R-10"],
  goal="演示阶段由本机学习记录代替服务端编排：热身 / 单元复习 / 薄弱点出题，知识点掌握度，「今天的学习」计划。",
  ctx=[LPDOC,
       "现状：shell/AppGraph 用 DbLearningRepository(local, …, delegate = MockLearningRepository)；practiceLesson 目前直接交给 delegate（固定从 ls-u1l5 挑题）；本机错题已有 localWrongItems(events)（learning/LocalStats.kt）",
       "题目定位：作答事件 itemId = step.itemId ?: step.id，context.id = 课时 id；用 CourseRepository.lesson(context.id) 找回原步骤（找不到就跳过）",
       "DbLearningRepository 需要课程仓库：增加可选构造参数 courses: CourseRepository?（shell/AppGraph 传 repos.courses 之前的课程仓库——注意 AppGraph 里 courses 与 learning 在同一个 copy 里构造，先建课程仓库变量再传入）",
       "时间与日期：用注入的 Clock 与 TimeZone（同 R-10）"],
  reqs=["learning/LocalMastery.kt：纯函数 computeMastery(events, zone) → Map<knowledge, Float>：每个知识点从 0 开始，答对 +0.25（与上次答对不在同一天时 +0.35），答错 −0.2，夹在 0..1；只看 kind=answer 且有判分的事件",
        "learning/LocalPractice.kt：按来源挑步骤（返回 Lesson，id = practice-<source>，步骤 tag 设为 review）——warmup:<lessonId>：最多 2 题，错题优先、其次掌握度 < 0.5 的词对应的题，排除本课自己的题；unit:<unitNodeId>：本单元课时里出现过的错题 + 掌握度 < 0.6 的题，最多 8 题；weak：掌握度最低的 knowledge 类别（word / grammar / tone / listening …，按标签前缀或步骤 kind）最多 5 题；due / wrong：本机错题（最多 8 题）；没有可练的返回空步骤",
        "todayPlan(courseId)：review 段（本机错题 + 掌握度 < 0.5 的题，≥1 题才有，最多 3 题，source = due）→ lesson 段（课程树里下一个 Available 的学习节点，title 用节点标题）→ practice 段（weak，≥1 题才有，最多 3 题）；minutes = 复习每题 0.5 分 + 课时 5 分 + 练习每题 0.5 分，向上取整",
        "DbLearningRepository：practiceLesson / mastery / todayPlan 按上面实现（mastery 随事件变化发新值）；其余来源仍交给 delegate",
        "shell/AppGraph：传入课程仓库"],
  extra_allow=["shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt", "core/data/src/jvmTest/kotlin/com/echinese/core/data/learning/**"],
  accept=["单测：掌握度（跨天加成、夹紧）、warmup 排除本课且最多 2 题、unit 只取本单元、weak 选最低类别、todayPlan 三段的有无与分钟数、空数据返回空计划"])
t(id="LP-01", ms="M9", title="课时热身复习与题目来源标签", module=LRN, pkg="lesson", pre=["LP-06"],
  goal="进入新课时在最前面放 1–2 道旧题（标「复习」）；课时里按 Step.tag 显示「复习」「之前的错题」标签。",
  ctx=[LPDOC,
       "课时加载：feature/learn/lesson/LessonEntry.kt 的 loadLessonEntry；断点续学（resumeFrom > 0）时不加热身",
       "标签显示：engine/lesson/ui/LessonScreen.kt 的 StepHeader（题型徽标那一行），tag = review 显示「复习」（品牌浅色），tag = retry 显示「之前的错题」（金色）；文案写 LessonStrings（三语）",
       "热身题来自 repos.learning.practiceLesson(\"warmup:<lessonId>\")；拿不到或为空就不加；进度条总数包含热身题"],
  reqs=["loadLessonEntry：非续学时取热身步骤（最多 2 个，确保 tag = review）放在课时最前",
        "StepHeader 显示来源标签（与题型徽标同一行，题型徽标在前）",
        "热身题答错同样计入错题（事件 context 仍是本课）"],
  extra_allow=["engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/ui/LessonScreen.kt", "engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/LessonStrings.kt", "engine/lesson/src/jvmTest/kotlin/com/echinese/engine/lesson/**"],
  accept=["截图：lesson_warmup_tag（第一题带「复习」标签）", "单测：续学不加热身、热身为空不加、最多 2 题"], ui=True)
t(id="LP-02", ms="M10", title="课末错题自动重做", module=LRN, pkg="lesson", pre=["V-08"],
  goal="本课答错的题在最后自动再出一遍（标「之前的错题」），再进入完成页；完成页去掉「重做错题」入口。",
  ctx=[LPDOC,
       "现状：feature/learn/lesson/LessonFlow.kt 有 Playing → Completing → Done，以及从完成页手动进入的 Retrying；engine:lesson 的 RetryLesson.kt 的 retryLesson(lesson, wrongStepIds) 生成错题小课",
       "对标：多邻国课末「我们把刚才做错的再练一遍」（docs/research/duolingo-web/26-next.jpg），SuperChinese 课末回顾错题",
       "契约 v2 规格：docs/sop/09-一课的详细设计.md 第二节 6 与第四节（过渡屏文案「把刚才错的再练一遍 · 本课有 N 道题答错了，再做一遍就完成这一课」、🔁 图标 pop、重做不加 XP 不计连对）；v2 课时（PlayIds）同样适用"],
  reqs=["Playing 结束且有答错的作答题时：先显示一屏过渡（「把刚才错的再练一遍」+ 继续按钮），然后自动 Retrying（步骤 tag = retry，复习模式不再发 XP）；没有错题直接完成",
        "重做里再答错不卡住：照常继续，结束后进入完成页（错题已在错题本里）",
        "完成页统计仍按第一遍作答（正确率不因重做变化）；完成页去掉「重做 N 道错题」卡",
        "completeNode 只在整个流程（含重做）结束后调用一次"],
  extra_allow=["engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/RetryLesson.kt", "engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/ui/done/**", "engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/LessonStrings.kt"],
  accept=["截图：lesson_retry_intro、lesson_retry_tag", "单测：有错题进入重做、无错题直接完成、重做后只完成一次、正确率按第一遍"], ui=True)
t(id="LP-03", ms="M9", title="个性化单元复习节点", module=LRN, pkg="nodes", pre=["LP-06"],
  goal="路径上的复习节点按「本单元错题 + 快忘的词」出题，节点显示待复习数；完成照常计入路径。",
  ctx=[LPDOC,
       "现状：nodes/ReviewNode.kt 点击打开 payload.lessonId 指向的固定复习课；课时页 LessonEntry 通过 repos.courses.lesson(lessonId) 取课",
       "做法：LessonEntry 支持 lessonId 以 practice: 开头（如 practice:unit:u1）时改用 repos.learning.practiceLesson(去掉前缀后的来源)；为空时退回节点自己的 payload.lessonId（固定复习课）。这样完成、星级、完成页、completeNode 全部复用"],
  reqs=["ReviewNode：打开 Route.LessonRoute(courseId, nodeId, \"practice:unit:<父单元 id>\")；节点上方气泡显示「N 题待复习」（N = 本单元复习题数，进入路径时按单元查询一次并缓存；0 时显示「巩固」）",
        "LessonEntry / loadLessonEntry：识别 practice: 前缀；为空退回固定复习课",
        "文案三语"],
  extra_allow=["feature/learn/src/commonMain/kotlin/com/echinese/feature/learn/lesson/**", "feature/learn/src/commonTest/kotlin/com/echinese/feature/learn/lesson/**"],
  accept=["截图：review_node_badge", "单测：practice 前缀取个性化课、为空退回固定课"], ui=True)
t(id="LP-05", ms="M9", title="掌握度显示", module=LRN, pkg="", pre=["LP-06", "U-30"],
  goal="单元横幅显示「掌握 x / y 个词」，完成页每个学到的词带掌握度小圈，「我的」生词本行显示掌握数。",
  ctx=[LPDOC, "数据：repos.learning.mastery()（word:<汉字> → 0..1；≥ 0.8 算掌握）；单元的词 = 本单元课时里 word_card 的 payload.word.hanzi",
       "位置：路径吸顶单元横幅（layout/path）；完成页 engine:lesson ui/done 的学到的词（LearnedWord 增加可选 mastery）；「我的」生词本行（feature:profile）"],
  reqs=["横幅副标题追加「掌握 x / y」（y 为 0 不显示）", "完成页词行右侧掌握度小圈（0–100%，designsystem 已有进度组件就复用）", "「我的」生词本行值改为「掌握 x · 共 y」", "文案三语"],
  extra_allow=["engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/ui/done/**", "engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/LessonStrings.kt", "feature/profile/src/commonMain/kotlin/com/echinese/feature/profile/**"],
  accept=["截图：path_banner_mastery、lesson_done_mastery", "单测：单元词表提取、掌握阈值"], ui=True)
t(id="LP-04", ms="M9", title="「今天的学习」一键连续学习", module=LRN, pkg="today", pre=["LP-06", "LP-02"],
  goal="学习页顶部一张计划卡（复习 → 新课 → 针对练习，约 N 分钟）；点开始后连续播放三段，中间不回路径，可退出续学。",
  ctx=[LPDOC,
       "数据：repos.learning.todayPlan(courseId)；review / practice 段用 practiceLesson(part.source)，lesson 段用 Route 同款课时（repos.courses.lesson(part.lessonId)）并在完成后 completeNode",
       "首页模块：HomeModule（参考 home/DailyQuestModule.kt），配置里 slot = top 的放 HUD 下方（LearnScreen 已支持）；在 core:model AppConfig.homeModules 默认值里把 today 放第一个并带 slot=top——AppConfig 只读，改由 Claude 合并时加；本卡在 Plugins.homeModules 注册即可",
       "播放：TodayEntry（ScreenEntry，route = Route.TodayRoute，fullScreen）内部用 LessonRuntime.Player 依次播放；段与段之间一屏过渡（「第 2 段：新课 · 在饭馆」）；全部完成后显示一屏总结（三段用时、正确率、XP）",
       "断点：退出时记下当前段序号（LessonResumeStore，key = today-<日期>）；当天再进从该段开始"],
  reqs=["today/TodayModule.kt：计划卡（标题「今天的学习 · 约 N 分钟」+ 三段列表 + 开始按钮）；计划为空时显示「今天的任务完成了」并给「继续学习」",
        "today/TodayEntry.kt：连续播放、段间过渡、总结、断点", "底部「今日任务」「复习」两张卡保留但不再并排占位：改为计划卡下方的一行小入口（复习 N 个 · 今日 x/10 分钟）——修改 home 下两个模块的布局即可",
        "Plugins 注册 TodayModule 与 TodayEntry、文案表"],
  extra_allow=["feature/learn/src/commonMain/kotlin/com/echinese/feature/learn/home/**", "feature/learn/src/commonMain/kotlin/com/echinese/feature/learn/lesson/**"],
  accept=["截图：learn_today_card、today_part_transition、today_summary", "单测：计划为空、三段顺序、断点续学"], ui=True, register=True)
t(id="U-20", ms="M9", title="单元主题页", module=LRN, pkg="unit", pre=["LP-03"],
  goal="点路径上的单元横幅进入主题页：本单元的各节课（学什么、几分钟、状态）、复习、测验、跳过测试入口。",
  ctx=["对标：SuperChinese 主题页（docs/research/superchinese-app/02-topic-page.jpg）", "契约：Route.UnitRoute(courseId, unitId)；数据：课程树的 group 节点（payload.unitNo / hanzi / title）与子节点；每课「本课内容」= 课时里 word_card 的汉字（最多 4 个，用「，」连接），没有词卡的取 sentence 的句子",
       "时长：步骤数 × 0.5 分钟取整（至少 2 分钟）"],
  reqs=["unit/UnitEntry.kt（ScreenEntry）：顶部单元大卡（单元汉字、标题、掌握 x / y）；课时列表（图标按节点类型、标题、本课内容、时长、状态：完成星级 / 可学 / 锁定原因）；点可学的课进入课时；底部「测一测，跳过本单元」按钮 → Route.TestOutRoute(courseId, unitId)",
        "路径吸顶横幅可点击 → UnitRoute", "Plugins 注册、文案三语"],
  extra_allow=["feature/learn/src/commonMain/kotlin/com/echinese/feature/learn/layout/path/**"],
  accept=["截图：unit_page", "单测：本课内容提取、时长计算"], ui=True, register=True)
t(id="U-23", ms="M9", title="单元跳过测试", module=EXF, pkg="testout", pre=["U-20", "A-06"],
  goal="在单元主题页点「测一测，跳过本单元」，做本单元测验，得分率 ≥ 80% 则把本单元标为完成、从下一单元开始。",
  ctx=["契约：Route.TestOutRoute(courseId, unitId)；LocalProgress.startFrom(courseId, nodeId)（之前的节点标完成）",
       "题目：本单元 checkpoint 节点的 payload.paperId（演示 pp-hsk1-u1 / u2）；作答复用 run/ExamRunScreen（参考 quick/QuickCheckEntry.kt：untimed、free 翻页）",
       "下一单元第一课：课程树里下一个 group 的第一个学习节点；没有下一单元时把本单元最后节点之后视为完成（startFrom 不可用时只提示通过）"],
  reqs=["testout/TestOutEntry.kt：说明页（「通过本单元测验即可跳过，需要 80%」+ 开始 / 取消）→ 作答 → 结果页（通过：「已跳过第 N 单元」+ 去下一单元；未通过：得分与「回去学」）",
        "Plugins 注册、文案三语"],
  accept=["截图：testout_intro、testout_pass、testout_fail", "单测：阈值、下一单元起点选择"], ui=True, register=True)
t(id="U-24", ms="M10", title="汉字部件课题型（S16）", module=OBJ, pkg="componentpick", pre=["V-01"],
  goal="新题型 component_pick：「选出所有含『日』的字」，从 6–8 个字里多选；并在演示内容里用上。",
  ctx=["对标：多邻国 2026 年新增部件课（https://blog.duolingo.com/component-sessions/）", "插件写法照 S-03（single_choice）与 multichoice；判分用已有 set 规则；answerText 返回正确的字用「、」连接；submitOnSelect = false",
       "payload：{component: \"日\", componentPinyin: \"rì\", componentMeaning: {id,en,zh}, options: [{id, char, pinyin}]}；题干由插件自己画：大号部件 + 拼音 + 意思",
       "规格：docs/sop/09-一课的详细设计.md 的 S16（紫色部件卡 + 4×2 字格，需要「检查」）；演示内容已在 V-01 的第 4 课里（core/data/mock/content/lessons/L-3-04.json），本卡不改内容"],
  reqs=["componentpick/ComponentPickPlugin.kt（+ 解析、界面）", "Plugins 注册（steps）、文案表", "core/model/src/commonTest/resources 加一份示例 JSON（只加文件，不改已有）"],
  extra_allow=["core/model/src/commonTest/resources/**"],
  accept=["截图：component_pick_idle、component_pick_checked", "单测：解析、编码往返、answerText"], ui=True, register=True)
t(id="PY-01", ms="M9", title="拼音预备单元", module=DATA, pkg="mock", pre=["U-17"],
  goal="演示课程最前面加一个可选的「拼音入门」单元：四个声调、声母、韵母、拼读，用已有题型。",
  ctx=["对标：SuperChinese 开课前可选拼音课", "内容由 tools/mock/gen_demo.py 生成：新增单元 u0（不影响 u1 / u2 的节点 id）；第一课默认可学，u1l1 也保持可学（拼音单元可选）",
       "题型：word_card（以单字为例）、single_choice 的 tone 选项（render: tone）、听音选拼音、match（拼音 ↔ 汉字）；音频 tts:<汉字>"],
  reqs=["u0 三节课：声调（ā á ǎ à 听辨）、声母韵母（b p m f / a o e i u ü）、拼读（听音选音节）+ 一个复习节点；每课 8–10 步，先教后练",
        "快速测试结果从第 1 单元开始时不受影响（startNodeId 仍为 u1l1）", "重新生成 JSON；core:data 测试全部通过"],
  extra_allow=["tools/mock/gen_demo.py", "core/data/mock/demo/**", "core/data/src/jvmTest/kotlin/com/echinese/core/data/mock/**"],
  accept=["生成的 tree.json 有 u0 单元且 u0l1、u1l1 都可学", "单测：演示课时都能解析"])
t(id="SP-01", ms="M10", title="口语逐字反馈：错在声调还是声母韵母（S18）", module=SPK, pkg="record", pre=["I-09"],
  goal="跟读出分后逐字标色，点开一个字说明错在哪（「应读三声，你读成了二声」「韵母不准」），附标准音和慢速；加「我读对了」申诉。",
  ctx=["竞品：SuperChinese 只标色不说原因，用户抱怨「读对了被判错」（docs/竞品优化报告.md C 节）",
       "评分数据：engine:scoring 的 rules/pending/MockRemoteGrading.kt 给出 chars（index, char, ok）与 issues（index, char, kind = tone / initial / final / fluency）；本卡给 tone 问题再加 expectedTone / heardTone（1–4，heardTone 随机取不同于 expected 的值），并给每个字加 pinyin（取题目 payload 里的拼音，没有就省略）",
       "界面：interactions:speaking 的 record（RecordScoreViews.kt 等）"],
  reqs=["逐字结果：问题字按类型着色（声调红、声母 / 韵母橙、流利度灰），点字弹小面板：拼音、问题说明（三语模板：「应读第 {0} 声，听起来像第 {1} 声」「声母不准」「韵母不准」「这里停顿太长」）、播放标准音、慢速",
        "「我读对了」按钮：记一条学习事件 kind = appeal（itemId、被申诉的字），面板显示「已提交，老师会复核」",
        "文案三语"],
  extra_allow=["engine/scoring/src/commonMain/kotlin/com/echinese/engine/scoring/rules/pending/**", "engine/scoring/src/commonTest/kotlin/com/echinese/engine/scoring/rules/pending/**"],
  accept=["截图：record_char_issue_tone、record_appeal_sent", "单测：问题说明文案选择、tone 字段生成"], ui=True)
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

# ---------------- M10 toC v2：按契约 v2 与产品设计实现 App（SOP 第 10 步） ----------------
V2DOC = ("设计依据：docs/sop/05-产品设计.md（页面编号 Pxx）、docs/sop/09-一课的详细设计.md（课内每一步）、docs/sop/07-数据模型.md、docs/sop/08-接口设计.md、docs/api/openapi.yaml；"
         "可操作原型 design/eChinese原型v2.html（浏览器打开，地址加 #P05 这样的页面 id 直接到该页；#L01 是完整一课）。"
         "契约 v2 已由 Claude 写好（只读）：core:model 的 com.echinese.core.model.v2（Syllabus.kt / Course.kt / Plan.kt / Record.kt / Progress.kt，含 Item.toStep、PlayIds）、"
         "core:data 的 api/ApiV2.kt（远端接口，与 openapi 一一对应）与 api/RepositoriesV2.kt（界面用的仓库：SyllabusRepository / CourseRepositoryV2 / StudyRepository / SpeechRepository / RepositoriesV2）")
V2UI = ("界面只依赖 RepositoriesV2（构造参数传入，AppGraph 上是 g.v2）；日期用 core:designsystem 的 i18n/Dates.kt（按设备时区，yyyy-MM-dd 字符串与契约一致）；"
        "预计分数必须带「估算」字样（ScoreEstimate.isEstimate）；参考图是原型截图，颜色、圆角、字号只从 LocalTokens 取")

t(id="V-00", ms="M10", owner="Claude", title="契约 v2（模型、接口、仓库、路由、作答表）", module=":",
  goal="把 docs/api/openapi.yaml 落成代码契约：core:model v2 模型、core:data 远端接口与仓库接口、v2 页面路由、Step.section / pitfalls、attempt 表与迁移、ShareService。",
  accept=["./ci.sh build 通过；ContractV2Test 通过"])

t(id="V-01", ms="M10", title="演示内容 v2：考纲、HSK 3 课程、第 4 课完整 22 题、试卷", module=DATA, pkg="mock", pre=["V-00"],
  goal="按契约 v2 写演示内容 JSON（内容团队上线前的样板）：考纲概况与考点、HSK 3 课程大纲（3 单元 9 课）、9 节课的题、快速测试卷、分项练习卷、1 套小模考。",
  ctx=[V2DOC,
       "文件放 core/data/mock/content/（构建时由 generateMockJson 生成为 MockJson.files 常量，键是相对路径，如 \"v2/course-hsk3.json\"）；JSON 必须能被 EJson 按 v2 模型解析",
       "考纲数字依据 docs/research/hsk/HSK考纲结构.md 与 新版HSK考试大纲-2025.txt；passLine 官方未公布写 null；totalMax：1–2 级 200，3 级及以上 300（估算）",
       "第 4 课《在饭馆》的 22 步内容照 docs/sop/09-一课的详细设计.md 第三节逐条写（原型源文件里 const LESSON 有同样的数据可以参考）；dialogue 环节 Section.material = Material(kind = dialogue, lines…)；语法环节 Section.grammarPointId = G-3-量词-01",
       "题的 payload / stem / scoring 格式必须和现有插件一致：照 core/model/src/commonTest/resources/steps/*.json 每种题型的示例写（single_choice / true_false / match / fill_blank / reorder / multi_choice / char_compose / stroke_trace / record / single_choice_tone 等）；component_pick 的 payload 见任务卡 U-24",
       "word_card 题 payload 留空：卡片内容由 V-05 的桥接按 primaryPointId 从 WordPoint 填；语法讲解卡也由桥接按 GrammarPoint 生成，语法环节的 items 不要再放 explain_card",
       "音频一律 tts:<中文文本>；图片不用"],
  reqs=["v2/levels.json：List<SyllabusLevel> 1–9 级（wordCount / charCount / grammarCount 为累计数，canDo 三语一句话，examStructure 列该级题型 QuestionType）",
        "v2/points-hsk3.json：List<KnowledgePoint>：本课程与试卷用到的全部考点（词约 60、字约 20、语法约 10、话题 3、题型 = HSK 1–3 级全部题型），每个词有 meaning 三语、pos、至少 1 个例句（Sentence.chars 逐字拼音）；语法点有 explain / localContrast（印尼语对比）/ pitfalls（audience = id）/ examples",
        "v2/courses.json（List<CourseSummary>，只有 hsk3）、v2/course-hsk3.json（CourseOutline：3 个单元，每单元 3 课；单元 guide 有 2–3 个关键句和考点；第 2 单元第 1 课即第 4 课 L-3-04《在饭馆》；每课 newPointIds、scene、estMinutes、sections 概况与 lessons/*.json 一致）",
        "v2/lessons/<lessonId>.json（CourseLesson）：L-3-04 完整 22 题；其余 8 课每课 5 个环节各 2–3 题（课文环节必须有 material），覆盖各种题型；每题都有 primaryPointId、skill、qtypeId（能对上 HSK 题型时）、explanation；听力题 skippable = listening，跟读题 skippable = speaking",
        "v2/papers.json（List<PaperSummary>）与 v2/papers/<paperId>.json（PaperV2）：quick-hsk3（快速测试 5 题，难度由易到难）、section-<qtype>（HSK 3 每个题型 1 套，各 5 题）、mock-hsk3-1（听 / 读 / 写三部分共 20 题，timing = paper_total，durationSec = 1800）",
        "commonTest 加 V2MockContentTest：全部文件能解析；每题 primaryPointId / pointIds / qtypeId、每课 newPointIds、单元 guide.pointIds 都能在 points-hsk3.json 找到；每课 5 个环节齐全；题 id 全局唯一"],
  extra_allow=["core/data/mock/content/**", "core/data/src/commonTest/kotlin/com/echinese/core/data/mock/**"],
  accept=["单测 V2MockContentTest 通过（引用完整性、可解析、id 唯一）"])

t(id="V-02", ms="M10", title="内容仓库 v2：Mock 接口与本地缓存", module=DATA, pkg="content", pre=["V-01"],
  goal="ContentApiV2 的 Mock 实现（读 V-01 的 JSON），以及界面用的 SyllabusRepository、CourseRepositoryV2 实现（按版本缓存到本机 content_blob 表）。",
  ctx=[V2DOC, "现有 v1 的缓存写法参考 content/ContentCache.kt、CachedCourseRepository.kt（content_blob 表按 key + version 存 JSON）",
       "离线规则见 08-接口设计.md 第三节：先用缓存，后台带 knownVersion 校验，有新版本再替换"],
  reqs=["mock/content/MockContentApiV2.kt：implements ContentApiV2，数据来自 MockJson.files 里 v2/ 开头的文件；points 支持 level / kind 过滤与 cursor 分页（cursor 为偏移量字符串）；knownVersion 等于当前版本时返回 null；items(ids) 从全部课时与试卷里按 id 找",
        "content/v2/ContentRepositoriesV2.kt：class CachedSyllabusRepository(api, db?) : SyllabusRepository 与 class CachedCourseRepositoryV2(api, db?) : CourseRepositoryV2；db 为 null 时只用内存缓存；outline / lesson / paper 按 version 缓存，网络失败时用缓存，没有缓存时抛异常；points(level, kind) 是 Flow（先发缓存再发新数据）；pointsByIds 保持传入顺序并跳过找不到的",
        "单测（jvmTest，内存 SQLite）：首读走接口并写缓存、二读命中缓存不再请求、版本变化替换、接口抛异常时退回缓存、pointsByIds 顺序"],
  extra_allow=["core/data/src/jvmTest/kotlin/com/echinese/core/data/content/**", "core/data/src/commonTest/kotlin/com/echinese/core/data/content/**"],
  accept=["单测通过"])

t(id="V-03", ms="M10", title="学习记录 v2：作答、掌握度、课进度、目标、收藏", module=DATA, pkg="study", pre=["V-02"],
  goal="StudyRepository 的本机实现第一部分：作答写入 attempt 表，按考点算 KnowledgeState（借 FSRS 字段的简化算法），课时环节进度、目标、收藏、已熟悉。",
  ctx=[V2DOC, "attempt 表与查询在 core/data/src/commonMain/sqldelight/.../Attempt.sq（Claude 已加，含迁移 1.sqm）；小数据存 kv 表（Kv.sq），值用 JSON",
       "掌握度算法（照此实现，便于以后换成服务端）：按考点把作答按时间排序，只用 correct 不为 null 的；初值 difficulty = 5、stability = 0；答对：stability = 首次 1 天、之后 ×2.5（上限 365），difficulty −0.3；答错：stability = max(0.2, stability × 0.3)，difficulty +1，lapses +1；difficulty 夹在 1–10；reps = 作答次数；lastReview = 最后一次时间；due = lastReview + stability 天；state：没作答 new，最后一次答错且之前到过 review 为 relearning，reps ≥ 2 且最后一次答对为 review，其余 learning；mastery = 0.7 × 最近 5 次正确率 + 0.3 × min(1, stability / 7)；familiar 为 true 时 mastery = 1 且 due = null；lastWrongItemId = 最近一次答错的题",
       "一条作答对它的全部 pointIds（主考点在前）都生效"],
  reqs=["study/StudyStore.kt：interface StudyStore（作答 put / all / since / pending / markSynced；kv get / put）+ DbStudyStore(db) + MemoryStudyStore()（测试与没有数据库时用）",
        "study/KnowledgeCalc.kt：纯函数 knowledgeStates(attempts, familiar: Set<String>, now): Map<String, KnowledgeState>（按上面的算法）",
        "study/LocalStudyRepository.kt：class LocalStudyRepository(store, courses: CourseRepositoryV2, clock) : StudyRepository —— 本卡实现 goal / setGoal（kv）、record（写表，返回受影响考点的新状态，knowledgeStates 流随之更新）、completeSection（kv 存每课 LessonProgress；5 个环节都完成 state = done；stars 用该课 quiz 环节的 correctRate：≥ 0.9 三星、≥ 0.7 两星、其余一星）、lessonProgress（课程大纲里每课一条，没学过的 available）、knowledgeStates、setFamiliar、favorites / setFavorite；其余方法（预计分数、计划、记录、定级、交卷）本卡先返回空结构（不能用 TODO()），由 V-04 实现",
        "study/AttemptBridge.kt：class AttemptBridge(delegate: LearningRepository, study: StudyRepository, clock) : LearningRepository —— 课时播放器记的 v1 LearningEvent 同时转成 v2 Attempt：kind = answer 时 correct 取 ScoreResult.Graded 的 score ≥ max（Pending 为 null）、skip 时 correct = null 且 response = {skipped: 类别}；context.id 用 PlayIds.parse 解析（Lesson → source = lesson、id = lessonId；Today → source = today；Items → source = drill，key 以 placement: 开头时 source = placement）；sectionKind / tag 取事件 extra 的 section / tag；pointIds = event.knowledge；其余方法全部转给 delegate",
        "AttemptBridge 收到 kind = complete 的事件且目标是 Lesson 时：对本次播放涉及的每个环节调用 study.completeSection(lessonId, 环节, 该环节首轮正确率)（首轮 = tag 不是 retry 的作答）",
        "单测：算法各分支（首答对、连对、答错降级、relearning、familiar、due）、record 返回受影响考点、completeSection 星级与 done、AttemptBridge 的转换与 complete 时的环节完成"],
  extra_allow=["core/data/src/jvmTest/kotlin/com/echinese/core/data/study/**", "core/data/src/commonTest/kotlin/com/echinese/core/data/study/**"],
  accept=["单测通过"])

t(id="V-04", ms="M10", title="预计分数、今日计划、周计划、记录与周报、定级、口语 Mock", module=DATA, pkg="study", pre=["V-03"],
  goal="补全 LocalStudyRepository：预计分数（本机估算）、今天的提分清单、本周计划、每日汇总、周报、快速测试定级、交卷成绩；加 MockSpeechRepository。",
  ctx=[V2DOC,
       "预计分数（照此实现）：级别 L = 目标级别；SyllabusLevel(L) 给 totalMax、passLine（null 时用 0.6 × totalMax）、examStructure（题型与 examWeight）；考纲覆盖 coverage = 级别 ≤ L 的词 / 语法 / 字考点中 mastered 的数量 / 总数；先验 prior = 0.25 + 0.65 × 覆盖率（词与语法平均）；每个题型 rate = (该题型最近 20 次作答答对数 + 5 × prior) / (次数 + 5)；每个部分（听 / 读 / 写…）0–100 分 = Σ(examWeight × rate) / Σ examWeight × 100；total = Σ 各部分分数 / 100 × (totalMax / 部分数)，四舍五入到整数；suggestion = examWeight × (1 − rate) 最大的题型，itemCount 10，expectedGain = 该题型 rate 提高 0.1 带来的总分增量；isEstimate = true；at = 今天",
       "每天第一次算出的预计分数存 kv（score:<yyyy-MM-dd>），scoreHistory 读这些快照",
       "今日计划（照此实现）：① review：到期（due ≤ 现在）考点与最近答错的题，题从课程内容里找主考点对应的题（答错的直接用 lastWrongItemId），最多 dailyMinutes / 2 题，至少 1 题才有；② lesson_section：课程里第一个没完成的课的第一个没完成的环节（reason = next_lesson）；③ drill：预计分数 suggestion 的题型，从分项卷（kind = section，按部分各一套）里取 qtypeId 等于该题型的 3 题（reason = weak_qtype）；minutes = 复习与练习每题 0.5 分钟 + 环节 estMinutes，向上取整；expectedGain 按各部分估算；title 三语",
       "周计划：考试日期到今天的周数，剩余课数 / 周数向上取整为本周课数；projectedScoreAtExam = 当前预计分数 + 剩余课数 × 每课约 3 分（不超过 totalMax）；behind = 本周已完成课数 < 本周课数 × 已过天数 / 7",
       "日期按设备时区（kotlinx-datetime 的 TimeZone.currentSystemDefault()，core:data 已依赖），周用 ISO 周（2026-W47）"],
  reqs=["study/ScoreCalc.kt、study/TodayPlanner.kt、study/WeekCalc.kt：纯函数，可单测",
        "LocalStudyRepository：scoreEstimate（随 knowledgeStates 变化重新计算的 Flow；没有目标为 null）、scoreHistory、today、weeklyPlan、dailySummaries（按天汇总作答：分钟 = 当天 durationMs 之和向上取整、lessons = 当天完成的环节所属的课数、attempts、连续天数 streakDays）、weeklyReport（studyDays、minutes、newWords = 本周首次 mastered 的词数、scoreFrom / scoreTo 取本周第一天与最后一天快照、dailyMinutes 7 个、shareUrl = https://echinese.app/share/weekly/<week>）",
        "submitPlacement：写入作答（source = placement），算预计分数；正确率 ≥ 80% 从第 2 单元第一课开始，否则从第一课；setGoal 写入 startLessonId；返回并保存 PlacementResult（含 WeeklyPlan）；lastPlacement 读保存的结果",
        "submitPaper：写入作答，按部分算 PaperResult（各部分得分 = 该部分正确率 × 该部分满分，满分按 totalMax 平均分到试卷的部分），weakPointIds = 答错最多的 3 个考点；按 paperId 保存最近一次成绩（CourseRepositoryV2.papers 的 lastResult 由界面合并，不改内容仓库）",
        "mock/content/MockSpeechRepository.kt：assess 按 referenceText 稳定地给出结果（分数 70–95，第二个字标 tone 问题并给 expectedTone / heardTone，其余 ok），appeal 只记录",
        "单测：预计分数（无作答时为先验、答对后上升、passLine 为 null 用 0.6、suggestion 选最弱题型）、今日计划三段的有无与分钟数、周计划 behind、每日汇总与连续天数（跨时区边界用固定时区测试）、定级起点、交卷分数与薄弱考点"],
  extra_allow=["core/data/src/jvmTest/kotlin/com/echinese/core/data/study/**", "core/data/src/commonTest/kotlin/com/echinese/core/data/study/**", "core/data/src/commonMain/kotlin/com/echinese/core/data/mock/content/**"],
  accept=["单测通过"])

t(id="V-06", ms="M10", title="情景对话题型 dialogue（课文环节 S1）", module=CARDS, pkg="dialogue", pre=["V-00"], proto=["v2-L01-S1", "v2-P09"],
  goal="展示类插件 dialogue：对话气泡逐句点读、点字查词小气泡、拼音 / 翻译开关、全文连播、0.6× 慢速。",
  ctx=[V2DOC, "规格：docs/sop/09-一课的详细设计.md 的 S1；原型 #L01 第 1 步与 #I00 交互演示里的点字查词",
       "payload = v2 的 Material JSON（kind = dialogue，lines[{speaker: LocalizedText, sentence: Sentence{text, chars[{c, pinyin, pointId}], translation, audio}}]），用 kotlinx.serialization 解析 core:model 的 Material；V-05 的桥接会把课文环节的 Material 转成一个 type = dialogue 的步骤",
       "展示类（answerable = false）：引擎显示「继续」；音频用 host.audio.play(MediaRef, speed)；逐字排版与点字查词用 engine:step 的公共能力（stem/text 的 HanziTextRow、LocalLookupController），拼音显示跟随 host.pinyinDisplay，翻译按 host.explainLang"],
  reqs=["dialogue/DialoguePlugin.kt：说话人左右交替的气泡（第一个说话人在左）；每句：说话人名 + 🔊（音频缺失时置灰）、逐字拼音 + 汉字、下方翻译",
        "顶部开关行：拼音 开/关、翻译 开/关、▶ 全文（按顺序连播，正在播的句子高亮品牌浅色描边）、🐢 慢速；开关状态只在本步内保存",
        "点一句播放该句并高亮；点一个字（有 pointId 的词）显示小气泡「字 pinyin · 释义（若有）」，再点空白处收起；动效按 MotionLevel",
        "文案表 DialogueStrings（prefix cards.dialogue.），Plugins.kt 注册插件与文案"],
  accept=["截图：dialogue_idle、dialogue_playing（第 2 句高亮）、dialogue_no_pinyin", "单测：payload 解析（缺字段、未知 kind 不崩溃）"], ui=True, register=True)

t(id="V-07", ms="M10", title="语法讲解卡：印尼语对比与常错（S10）", module=CARDS, pkg="explaincard", pre=["V-00"], proto=["v2-L01-S10", "v2-P11"],
  goal="explain_card 新增块类型：badge（「HSK 3 · 语法」标签）、pattern（大号句型）、contrast（对比印尼语卡）、pitfall（印尼学员常错黄卡），例句块可点击播放。",
  ctx=[V2DOC, "规格：09 文档 S10；原型 #L01 语法环节第一步（参考图 v2-L01-S10）",
       "现有 explain_card 支持 p / em / example 三种块（core/model/src/commonTest/resources/steps/explain_card.json）；未知块跳过不崩溃的行为要保留",
       "新块 JSON：{type: badge, text: LocalizedText}、{type: pattern, text: \"一 + 量词 + 名词\"}、{type: contrast, title: LocalizedText, text: LocalizedText}、{type: pitfall, wrong, right, note: LocalizedText}；example 块可带 audio（MediaRef），有音频时整块可点、前面显示 🔊",
       "V-05 的桥接会按 GrammarPoint 生成这些块（badge ← 等级、pattern ← pattern、p ← explain、contrast ← localContrast、pitfall ← pitfalls、example ← examples）"],
  reqs=["四种新块的渲染（样式见参考图：对比卡白底描边、常错卡浅黄底 + ⚠️ + ✗ / ✓ 两行）", "example 块点击播放（host.audio）", "core/model/src/commonTest/resources/steps/ 加 explain_card_grammar.json 示例（只加文件）"],
  extra_allow=["core/model/src/commonTest/resources/steps/explain_card_grammar.json"],
  accept=["截图：explain_card_grammar", "单测：新块解析、未知块跳过"], ui=True)

t(id="V-05", ms="M10", title="v2 播放桥接与装配：课、今天、题组进现有课时页", module=DATA, pkg="study", pre=["V-04", "V-06", "V-07"],
  goal="把 v2 内容转成 v1 Lesson 交给现有课时页播放（续学、反馈、完成页、错题重做全部复用），并在 AppGraph 装配 RepositoriesV2。",
  ctx=[V2DOC, "播放 id 约定见 core:model v2 的 PlayIds（Route.LessonRoute(courseId, PlayIds.NODE, PlayIds.lesson(...) / today(...) / items(...))）",
       "v1 课程仓库接口 CourseRepository（core:data api/Repositories.kt）：lesson(lessonId) 返回 v1 Lesson；Item.toStep(tag, section) 已提供",
       "word_card payload 格式见 core/model/src/commonTest/resources/steps/word_card.json（payload.word：id、hanzi、pinyin、meaning、partOfSpeech、hskLevel、audio、examples[{chars, translation}]）",
       "AppGraph（shell）现有 repos 是 v1 的 Repositories；LessonRuntime 用 repos.learning 记事件、LessonEntry 用 repos.courses.lesson 取课"],
  reqs=["study/V2PlayBridge.kt：class V2CourseBridge(delegate: CourseRepository, v2: RepositoriesV2, clock) : CourseRepository —— lesson(id) 遇到 PlayIds 时构造 v1 Lesson（id 保持播放 id 不变，title 用课名或「今天的学习」），否则交给 delegate；其余方法转给 delegate",
        "整课 / 单环节：按 Section 顺序；dialogue 环节有 material 时先插一个 type = dialogue 的步骤（payload = Material JSON，knowledge = 课文里出现的 pointId）；grammar 环节有 grammarPointId 时先插一个 explain_card 步骤（块按 V-07 的格式由 GrammarPoint 生成）；word_card 题 payload 为空时按 primaryPointId 的 WordPoint 填 payload.word；所有步骤 section = 环节；作答题的 pitfalls 取其考点里 GrammarPoint 的 pitfalls（audience 为空或 id 的）",
        "今天：StudyRepository.today(日期) 的各段依次展开：review 段按 itemIds 取题（tag = review）、lesson_section 段取该课该环节（同上规则）、drill 段按 itemIds 取题；items：按 itemIds 取题",
        "shell/AppGraph.kt：Demo / Mock 模式组装 val v2: RepositoriesV2（content/v2 的 MockContentApiV2 → CachedSyllabusRepository / CachedCourseRepositoryV2（同包）；LocalStudyRepository(store, courses, syllabus, clock, zone)（V-04 起需要 SyllabusRepository）用 DbStudyStore(db) 或 MemoryStudyStore；MockSpeechRepository），并把 repos 换成 repos.copy(courses = V2CourseBridge(repos.courses, v2, clock), learning = AttemptBridge(repos.learning, v2.study, clock))（只改装配，不动其他行）",
        "单测：整课步骤顺序与 section、语法讲解卡生成、word_card 填充、pitfalls、今天三段展开、非 v2 id 交给 delegate"],
  extra_allow=["shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt", "core/data/src/jvmTest/kotlin/com/echinese/core/data/study/**", "core/data/src/commonTest/kotlin/com/echinese/core/data/study/**"],
  accept=["单测通过；./ci.sh build 通过"])

t(id="V-08", ms="M10", title="课时页按一课设计：环节标签、来源标签、常错、跳过暂停", module=LES, pkg="ui", pre=["V-05"], proto=["v2-L01-S3", "v2-L01-S10"],
  goal="课时页骨架对齐 09 文档第二节：顶部环节标签行、进入新环节显示「环节 k / 5 · 名称」、题目来源标签（复习 / 之前的错题）、答错时反馈条显示「印尼学员常错」。",
  ctx=[V2DOC, "规格：09 文档第二节 1、3、5；原型 #L01（参考图 v2-L01-S3 / v2-L01-S10 的顶部）",
       "数据：Step.section（dialogue / words / grammar / practice / quiz，v1 内容为空时不显示环节行）、Step.tag（review / retry）、Step.pitfalls（答错时显示第一条）",
       "LessonSession.kt / LessonRuntime.kt 只读；界面在 engine/lesson/ui（LessonScreen.kt 顶部、Feedback*.kt 反馈条）；「现在不方便听 / 说」的跳过与同类题自动跳过已由 LessonSession 处理，本卡只把提示条文案改成「听力题暂停 15 分钟，到时自动恢复；不扣分，进度照走」（口语同理）"],
  reqs=["环节标签行：课文 · 生词 · 语法 · 练习 · 小测，只显示本课出现过的环节；当前高亮（品牌浅底），已过的打勾变淡",
        "进入新环节的第一步，题型徽标上方显示「环节 k / n · 名称」",
        "题型徽标同一行显示来源标签：review →「复习」（品牌浅色），retry →「之前的错题」（金色）",
        "答错反馈条：正确答案与讲解之后，有 pitfalls 时显示浅黄块「印尼学员常错」+ ✗ wrong / ✓ right + note（讲解语言）",
        "文案写 LessonStrings 三语",
        "缺陷 B-1（docs/缺陷清单.md）：课文 dialogue 步骤点字时只显示插件自己的小气泡，不要同时打开课时页的查词底部面板（给 engine:step 的 LocalLookupController 加一个只查询不开面板的方法，dialogue 插件改用它；小气泡里的「更多 ›」再打开面板）"],
  extra_allow=["engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/LessonStrings.kt", "engine/lesson/src/jvmTest/kotlin/com/echinese/engine/lesson/**", "engine/step/src/commonMain/kotlin/com/echinese/engine/step/stem/**", "interactions/cards/src/commonMain/kotlin/com/echinese/interactions/cards/dialogue/**"],
  accept=["截图：lesson_section_chips（生词环节第一步，显示「环节 2 / 5 · 生词」）、lesson_tag_retry、lesson_feedback_pitfall", "单测：环节序号计算（只算出现过的环节）"], ui=True)

t(id="V-10", ms="M10", title="学习 Tab 首页 P05：目标条、预计分数、今天、继续学习、本单元", module=LRN, pkg="study", pre=["V-05"], proto=["v2-P05"],
  goal="新的学习 Tab 首页：第一屏回答「今天做什么、做完能涨几分」（设计决定 D1、D2）。",
  ctx=[V2DOC, V2UI, "页面与数据来源：05-产品设计.md 第三节 P05；接口对应 08 第二节 P05",
       "本卡新建 StudyTab（TabEntry，key = learn），先不在 Plugins.kt 的 tabs 注册（Claude 在 V-19 统一切换）；截图测试直接渲染 StudyTab 的 Root"],
  reqs=["study/StudyTab.kt + StudyHomeModel.kt（UiState 不可变，数据来自 v2.study.goal / scoreEstimate / today / lessonProgress / dailySummaries、v2.courses.courseForLevel + outline）",
        "目标条：「HSK L」标签 +「考试还有 N 天」（无考试日期时显示「设置考试日期」→ GoalRoute()）+ 右侧连续天数 🔥",
        "预计分数卡（品牌色）：「预计分数（估算）」、大号 total / totalMax、进度条带及格线标记、「及格约 X · 还差 Y 分」（已过线显示「已超过及格线」）、右上「本周 +n」（与本周第一天快照比较，没有则不显示）；点卡片 → ScoreRoute",
        "今天卡：「今天 · m 分钟」+「预计 +g 分」标签、各段列表（① 复习 n 题… ② 第 k 课 · 环节名 ③ 提分练习 n 题 · 题型名）、主按钮「开始今天的学习」→ LessonRoute(courseId, PlayIds.NODE, PlayIds.today(今天))；计划为空时显示「今天的任务完成了」",
        "继续学习卡：当前课（第一个没完成的课）的封面占位、单元名、课名、5 段环节进度条（完成绿、进行中金、未做灰）→ CourseLessonRoute",
        "本单元卡：单元名 +「单元指南」→ UnitRoute；各课一行（完成 ✓ / 进行中 / 空）→ CourseLessonRoute；「查看全部课程」→ CourseRoute",
        "没有目标：整页显示引导卡「设定目标，开始提分」→ GoalRoute(onboarding = true)；该级还没有课程：显示「HSK L 课程即将上线」",
        "文案 StudyStrings（prefix learn.study.），在 Plugins.kt strings 注册"],
  accept=["截图：study_home（有目标、今天三段、第 4 课进行中）、study_home_no_goal、study_home_done_today", "单测：UiState 计算（还差分数、本周增量、当前课选择）"], ui=True, register=True)

t(id="V-11", ms="M10", title="课程目录 P06 与单元指南 P07", module=LRN, pkg="catalog", pre=["V-10"], proto=["v2-P06", "v2-P07"],
  goal="课程目录：级别 → 单元 → 课，每课显示环节完成点与「掌握 x / y」；单元指南：关键句可点读、本单元考点、跳过测试入口。",
  ctx=[V2DOC, V2UI, "数据：v2.courses.outline、v2.study.lessonProgress、knowledgeStates（课的 newPointIds 中 mastered 的数量）；单元考点 = guide.pointIds（v2.syllabus.pointsByIds）",
       "路由：Route.CourseRoute(courseId) = P06、Route.UnitRoute(courseId, unitId) = P07（只读契约里已有）"],
  reqs=["catalog/CatalogEntry.kt（ScreenEntry，route = CourseRoute）：顶部级别标题与总进度（完成课数 / 总课数）；按单元分组的课列表（LazyColumn），每课：序号、课名、场景、5 个小圆点（环节完成）、「掌握 x / y」、状态（完成 ✓ / 进行中）→ CourseLessonRoute；单元标题行右侧「指南」→ UnitRoute",
        "catalog/UnitGuideEntry.kt（ScreenEntry，route = UnitRoute）：单元标题与话题；关键句卡（逐字拼音、翻译、点击播放 platform audio）；本单元考点分组（词 / 语法，每个显示掌握状态小圈）→ PointRoute；testOutPaperId 不为空时底部「已经会了？做跳过测试」→ PaperRoute(testOutPaperId)",
        "在 Plugins.kt 的 screens 注册两个 Entry；文案 CatalogStrings（prefix learn.catalog.）"],
  accept=["截图：catalog、unit_guide", "单测：掌握 x / y 与完成点计算"], ui=True, register=True)

t(id="V-12", ms="M10", title="课页 P08 与完成页 P14（预计分数变化、学会的考点）", module=LRN, pkg="lessonpage", pre=["V-11"], proto=["v2-P08", "v2-P14"],
  goal="课页：场景、本课学什么（新词、语法）、5 个环节（可单独进入）、从头上这一课；v2 课时完成页加「预计分数 a → b +n」和「学会的考点」，下一课按课程目录。",
  ctx=[V2DOC, V2UI, "规格：05 的 P08 / P14，09 文档第五节（完成页）",
       "播放：整课 LessonRoute(courseId, PlayIds.NODE, PlayIds.lesson(lessonId))，单环节 PlayIds.lesson(lessonId, section)",
       "完成页在 engine/lesson/ui/done（LessonDoneScreen）；课时宿主是 feature/learn/lesson/LessonEntry.kt：播放 id 是 PlayIds 时，开始前记下当时的预计分数，完成后再取一次，把前后分数和学会的考点（本课 newPointIds 中此刻 mastered 的，pointsByIds 取显示名）传给完成页；「下一课」用课程大纲里的下一课（CourseLessonRoute），不再用 v1 课程树"],
  reqs=["lessonpage/CourseLessonEntry.kt（ScreenEntry，route = CourseLessonRoute）：头图区（场景 + 课名 + 预计时长）；「本课学什么」：新词标签（汉字 + 拼音，点 → PointRoute）、语法标签；5 个环节卡（图标、名称、summary、题数 / 分钟、完成 ✓）→ 单环节播放；「掌握 x / y」；主按钮「开始学习」/「继续：<下一个没完成的环节>」/ 全部完成后「从头再上一遍」",
        "LessonDoneScreen 增加可选参数：scoreFrom / scoreTo（有才显示「预计分数 a → b +n（估算）」，数字滚动按 MotionLevel）与 learnedPoints（标签列表），不影响 v1 调用",
        "LessonEntry：PlayIds 课时按上面取数据并传入；小测正确率 < 60% 时完成页次按钮为「再练一遍本课」",
        "在 Plugins.kt 注册 CourseLessonEntry；文案 LessonPageStrings（prefix learn.lessonpage.）",
        "缺陷 B-4（P1，docs/缺陷清单.md）：首轮最后一题完成时就记本课完成（completeNode 与 v2 环节完成，星级按首轮），错题重做只是补练；在过渡屏或重做中退出不丢完成状态，完成页照常按首轮统计"],
  extra_allow=["feature/learn/src/commonMain/kotlin/com/echinese/feature/learn/lesson/**", "engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/ui/done/**", "engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/LessonStrings.kt", "engine/lesson/src/jvmTest/kotlin/com/echinese/engine/lesson/**", "feature/learn/src/commonTest/kotlin/com/echinese/feature/learn/lesson/**"],
  accept=["截图：course_lesson（第 4 课，课文生词已完成）、lesson_done_v2（预计分数变化与学会的考点）", "单测：「继续：环节」按钮选择、下一课计算"], ui=True, register=True)

t(id="V-13", ms="M10", title="练习 Tab P15 与今天完成 P17", module=PRA, pkg="today", pre=["V-12"], proto=["v2-P15", "v2-P17"],
  goal="练习首页：今天的提分清单、复习到期 N、错题 N、知识库入口（词汇 / 汉字 / 语法 掌握 x / y）、收藏；今天播放完成后显示今天完成页。",
  ctx=[V2DOC, V2UI, "数据：v2.study.today / knowledgeStates（到期数 = due ≤ 现在；错题数 = 有 lastWrongItemId 且 mastery < 0.8 的考点）/ favorites；知识库计数 = v2.syllabus.points(目标级别, kind) 与 knowledgeStates",
       "今天的播放走课时页（PlayIds.today）；今天完成页：LessonEntry 遇到 PlayIds.Today 时完成页显示「今天 m 分钟 · 学会 k 个考点 · 预计 a → b」（复用 V-12 加的完成页参数，标题换成「今天的任务完成了」）",
       "本卡新建 PracticeHomeTab（TabEntry，key = practice），先不在 tabs 注册（V-19 切换）"],
  reqs=["today/PracticeHomeTab.kt：今天卡（同首页今天卡的简版 + 开始按钮）；「复习到期 N 题」「错题 N 题」两张入口卡 → 用 PlayIds.items(\"due\" / \"wrong\", 题 id) 播放（题 id：考点对应的题，最多 10 题；0 题时置灰）；知识库三格（词汇 / 汉字 / 语法，掌握 x / y）→ PointsRoute(级别, kind)；收藏 n 个 → PointsRoute(级别, \"favorite\")",
        "LessonEntry 的今天完成页文案（改 feature/learn/lesson，复用 V-12 的参数）",
        "文案 PracticeHomeStrings（prefix practice.home.）"],
  extra_allow=["feature/learn/src/commonMain/kotlin/com/echinese/feature/learn/lesson/**", "feature/learn/src/commonMain/kotlin/com/echinese/feature/learn/LearnStrings.kt"],
  accept=["截图：practice_home、practice_home_empty", "单测：到期数与错题数计算"], ui=True, register=True)

t(id="V-14", ms="M10", title="知识库 P18 与词条详情 P19", module=PRA, pkg="points", pre=["V-13"], proto=["v2-P18", "v2-P19"],
  goal="知识库：词汇 / 汉字 / 语法，按掌握状态 × 等级 × 课筛选，「练这些」；词条详情：拼音、词性、释义、例句、笔顺、发音、掌握度、所属课、收藏、已熟悉。",
  ctx=[V2DOC, V2UI, "流程 F4：知识库 → 筛「薄弱」→ 词条 →「练这些词」→ 练完回来掌握度更新",
       "掌握状态分组：未学（没有状态）/ 薄弱（mastery < 0.5）/ 学习中（0.5–0.8）/ 已掌握（mastered）；所属课 = 课程大纲里 newPointIds 含该考点的课",
       "PointsRoute(level, kind) 的 kind 为 favorite 时显示收藏的考点"],
  reqs=["points/PointsEntry.kt（route = PointsRoute）：顶部类别切换（词汇 / 汉字 / 语法）、筛选条（全部 / 薄弱 / 学习中 / 已掌握 / 未学，带数量）、列表（LazyColumn：汉字、拼音、释义、掌握度小圈）→ PointRoute；底部「练这些（n）」按当前筛选取最多 10 个考点对应的题，PlayIds.items(\"points\", 题 id) 播放",
        "points/PointEntry.kt（route = PointRoute）：词：大字 + 拼音 + 🔊、词性与等级、释义（讲解语言）、例句（逐字拼音，点击播放）、搭配、构成的字（→ 字详情）、掌握度条与「下次复习 x 天后」、所属课 → CourseLessonRoute、☆ 收藏、「已熟悉」开关（setFamiliar）；字：拼音、读写等级、部件；语法：句型、讲解、印尼语对比、常错、例句",
        "文案 PointsStrings（prefix practice.points.）"],
  accept=["截图：points_words、points_weak_filter、point_word、point_grammar", "单测：分组与筛选计数、所属课查找"], ui=True, register=True)

t(id="V-15", ms="M10", title="备考 Tab P20 与预计分数详情 P21", module=EXF, pkg="prep", pre=["V-14"], proto=["v2-P20", "v2-P21"],
  goal="备考首页：预计分数（分项）、考纲覆盖、分项练习入口、模考；预计分数详情：听 / 读 / 写分项、各题型正确率、考纲覆盖、最快提分建议。",
  ctx=[V2DOC, V2UI, "数据：v2.study.scoreEstimate / scoreHistory；题型名称与权重来自 v2.syllabus.questionTypes(级别)；模考与分项卷来自 v2.courses.papers(级别, kind)",
       "本卡新建 PrepTab（TabEntry，key = exam），先不在 tabs 注册（V-19 切换）；路由 ScoreRoute（P21）"],
  reqs=["prep/PrepTab.kt：预计分数卡（total / totalMax、及格线、估算标签、各部分小条）；考纲覆盖（词 x / y、语法 x / y、字 x / y 三条进度）；「分项练习」→ DrillsRoute(级别)；模考卡（最近一次成绩或「还没做过」，考前 4 周内显示「建议每两周一次」）→ PaperRoute(mock 卷 id)；「最快提分」建议卡 → 用分项卷里 qtypeId 等于 suggestion 题型的题开始练（PlayIds.items）",
        "prep/ScoreEntry.kt（route = ScoreRoute）：大号分数与及格线；分项（听 / 读 / 写 0–100 条形）；题型正确率列表（名称、rate %、权重）；考纲覆盖；提分建议；近 4 周曲线（scoreHistory，简单折线用 Canvas，按 MotionLevel 不做动画也可）；底部说明「新版 HSK 官方分值未公布，预计分数为估算」",
        "文案 PrepStrings（prefix exam.prep.）"],
  accept=["截图：prep_home、score_detail", "单测：覆盖率与分项显示数据"], ui=True, register=True)

t(id="V-16", ms="M10", title="分项练习 P22、模考报告 P23 与 v2 试卷桥接", module=EXF, pkg="prep", pre=["V-15"], proto=["v2-P22", "v2-P23"],
  goal="分项练习：按 HSK 题型列出可练的卷；v2 试卷交给现有考试引擎；交卷后写 v2 成绩并显示报告（总分、分项、和上次比、薄弱考点 → 加入今天）。",
  ctx=[V2DOC, V2UI, "现有考试：Route.PaperRoute → feature/exam 的 ExamEntry，引擎 engine:exam（只读 api / runtime）用 v1 PaperRepository.paper(id) 取 v1 Paper（sections → groups → items 为 Step）",
       "v2 试卷 PaperV2(parts → groups → items: Item) 与 v1 结构相同、字段改名（08 文档第四节），Item.toStep 可直接用",
       "交卷：ExamEntry 拿到作答后，对 v2 试卷调用 v2.study.submitPaper（作答转 Attempt，source = paper），然后打开 PaperReportRoute(paperId)"],
  reqs=["core/data study/V2PaperBridge.kt：class V2PaperBridge(delegate: PaperRepository, v2) : PaperRepository —— paper(id) 先找 v2 卷并转成 v1 Paper，找不到交给 delegate；在 AppGraph 的 repos.copy 里加 papers = V2PaperBridge(...)",
        "prep/DrillsEntry.kt（route = DrillsRoute）：按部分（听力 / 阅读 / 书写）分组的题型列表：题型名、题数、该题型 rate；点题型 → 用该部分分项卷里 qtypeId 等于该题型的题 PlayIds.items(\"drill:<qtypeId>\", …) 练；每个部分底部「整套练习」→ PaperRoute(该部分 section 卷, mode = practice)（演示内容的分项卷按部分各一套）",
        "prep/PaperReportEntry.kt（route = PaperReportRoute）：总分 / 满分（估算）、各部分得分条、和上次比（↑↓）、薄弱考点列表（pointsByIds，点 → PointRoute）、「加入今天」（把薄弱考点对应的题用 PlayIds.items(\"weak\", …) 立刻练）",
        "ExamEntry 交卷后对 v2 卷写成绩并跳报告（v1 卷行为不变）",
        "文案加到 PrepStrings"],
  extra_allow=["feature/exam/src/commonMain/kotlin/com/echinese/feature/exam/**", "core/data/src/commonMain/kotlin/com/echinese/core/data/study/**", "core/data/src/jvmTest/kotlin/com/echinese/core/data/study/**", "shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt"],
  accept=["截图：drills、paper_report", "单测：PaperV2 → v1 Paper 转换、报告的上次比较"], ui=True, register=True)

t(id="V-17", ms="M10", title="我的 Tab P24 与周报 P25（分享给家长）", module=PRF, pkg="me", pre=["V-16"], proto=["v2-P24", "v2-P25"],
  goal="我的：目标（可改）、本周记录、提分曲线、周报入口、收藏、设置；周报：学习天数、分钟、学会的词、预计分数变化，可分享到 WhatsApp。",
  ctx=[V2DOC, V2UI, "数据：v2.study.goal / dailySummaries / scoreHistory / weeklyReport / favorites；账号信息仍用 v1 repos.account（登录状态、昵称）",
       "分享：PlatformServices.share.shareText(文本)（core:platform 新契约 ShareService，返回 false 时改为复制链接并 Toast）；分享文本模板：「<名字> 本周学了 x 天、y 分钟，学会 z 个词，HSK L 预计分数 a → b（估算）<shareUrl>」",
       "本卡新建 MeTab（TabEntry，key = me），先不在 tabs 注册（V-19 切换）；androidApp 实现 ShareService 在本卡做（ACTION_SEND 文本，Intent.createChooser）"],
  reqs=["me/MeTab.kt：头部（头像占位、昵称或「游客」+ 登录按钮 → LoginRoute）；目标卡（HSK L、考试日期、每天 n 分钟 → GoalRoute()）；本周记录（7 天柱状：每天分钟，今天高亮；连续天数）；提分曲线（近 8 周 scoreHistory）；「本周周报」→ WeeklyReportRoute(本周)；收藏 n 个 → PointsRoute(级别, favorite)；设置行（界面语言、讲解语言、拼音显示、音效、提醒时间，沿用 v1 设置页的入口）",
        "me/WeeklyReportEntry.kt（route = WeeklyReportRoute）：分享卡样式（适合截图）：周次、学习天数、分钟、新学的词、预计分数 a → b、7 天分钟条；底部「分享给家长（WhatsApp）」主按钮",
        "androidApp：platform/AndroidShare.kt 实现 ShareService，MainActivity 里 copy(share = AndroidShare(this))",
        "文案 MeStrings（prefix profile.me.）"],
  extra_allow=["androidApp/src/main/kotlin/com/echinese/app/**"],
  accept=["截图：me_home、weekly_report", "单测：分享文本拼装、7 天柱状数据"], ui=True, register=True)

t(id="V-18", ms="M10", title="首次使用 P02–P04：目标、快速测试、结果与计划", module=ACC, pkg="onboard", pre=["V-17"], proto=["v2-P02", "v2-P03", "v2-P04"],
  goal="流程 F1：目标（要考 HSK 几级 · 考试日期 · 每天几分钟）→ 快速测试 5 题 → 结果「预计 a / 满分，及格约 b，还差 c 分；从第 k 课开始，每周 n 课」→ 首页。",
  ctx=[V2DOC, V2UI, "目标页各级描述来自 v2.syllabus.levels（「约 x 词 + y 语法」+ canDo）；保存 v2.study.setGoal",
       "快速测试走课时页播放：LessonRoute(courseId, PlayIds.NODE, PlayIds.items(\"placement:<paperId>\", 卷里全部题 id))；AttemptBridge 已把 placement: 前缀记为 source = placement；LessonEntry 遇到 placement 题组时完成后不显示完成页，改为调用 v2.study.submitPlacement(paperId, 本次作答) 并打开 PlanResultRoute",
       "现有 v1 的 GoalEntry（GoalRoute）与 WelcomeEntry 保留；本卡新建 GoalPlanEntry（route = GoalRoute），注册由 Claude 在 V-19 替换"],
  reqs=["onboard/GoalPlanEntry.kt：级别选择（1–9 卡片，显示 x 词 + y 语法 + canDo；默认 3）、考试日期（可选：近两次考试日期快捷项 + 「还不确定」；日期选择用 designsystem 已有组件，没有就用年 / 月 / 日三个步进器）、每天 5 / 10 / 15 / 20 分钟；「继续」：onboarding 时 → 快速测试，否则保存后返回",
        "onboard/PlanResultEntry.kt（route = PlanResultRoute）：读 lastPlacement：大号「预计 a / totalMax（估算）」、及格线与差距、起点课（课名）、本周计划（n 课、分项练习、按计划考前预计 projectedScoreAtExam）；主按钮「开始第一课」→ TabRoute(learn) 后打开 CourseLessonRoute(起点课)",
        "LessonEntry：placement 题组完成后的处理（改 feature/learn/lesson）",
        "文案 OnboardStrings（prefix account.onboard.）"],
  extra_allow=["feature/learn/src/commonMain/kotlin/com/echinese/feature/learn/lesson/**"],
  accept=["截图：goal_plan、plan_result", "单测：还差分数、每周课数显示数据"], ui=True, register=True)

t(id="V-19", ms="M10", owner="Claude", title="切换到 v2：4 个 Tab、引导流程、真机走查", module=":", pre=["V-18", "LP-02", "U-24", "SP-01", "V-08"],
  goal="Plugins.kt 换成 学习 / 练习 / 备考 / 我的 四个 v2 Tab（去掉班级 Tab），新用户引导接 GoalPlanEntry，真机走完 F1–F6 并记录问题（按 SOP 三点五分类）。",
  accept=["真机：F1 首次使用、F2 今天、F3 学一课（含错题重做）、F4 知识库练薄弱、F5 分项与模考、F6 周报分享 全部走通"])

t(id="V-20", ms="M10", title="shell 端到端测试按 v2 的 4 个 Tab 重写", module=SH, pkg="", pre=["V-19"],
  goal="V-19 已把底部 Tab 换成 学习 / 练习 / 备考 / 我的（v2），shell 里按 v1（路径、班级、v1 考试与我的）写的 3 个测试文件现在失败；按 v2 重写，恢复 ./ci.sh test 全绿。",
  ctx=[V2DOC, "当前失败：shell/src/commonTest/.../tabs/TabPlanTest.kt（默认配置断言仍是 learn / exam / class / me，应为 learn / practice / exam / me；「练习不作为 Tab」等用例已过时）、shell/src/jvmTest/.../tabs/TabsShotTest.kt（v1 Tab 内容：错题本、生词本、复习卡、班级隐藏）、shell/src/jvmTest/.../AppFlowShotTest.kt（全 App 流程：欢迎 → 登录 → 目标 → 快速测试 → 学习页 → 开课等，按 v1 文案找按钮）",
       "现在的接线（只读，不要改）：shell/Plugins.kt 的 tabs = StudyTab / PracticeHomeTab / PrepTab / MeTab；GoalRoute → GoalPlanEntry（目标 → 快速测试 → PlanResultRoute）；App.kt 里设定过 v2 目标即视为已开始，引导只自动进目标页",
       "运行 ./ci.sh test :shell 先看全部失败用例再改；数据用 mockRepositories / demoRepositories 与 AppGraph 的 v2（演示内容 HSK 3）"],
  reqs=["TabPlanTest：保留纯逻辑用例（排序、去重、未注册忽略、兜底、当前 Tab 回退），把默认配置相关断言改为 learn / practice / exam / me，删除「练习不作为 Tab」「班级 Tab」这类过时用例",
        "TabsShotTest：改为 v2：tabBar（4 个 Tab 文案与顺序，截图 tabs_v2）、学习 Tab 首页有预计分数卡与今天卡、练习 Tab 有复习到期 / 知识库、备考 Tab 有预计分数与分项、我的 Tab 有目标卡与周报入口（每个 Tab 一张截图）",
        "AppFlowShotTest：改为 v2 流程：首次启动 欢迎 → 登录（演示账号）→ 目标页 → 「下一步：快速测试」进入课时页（快速测试题）；已设目标的再次启动直接到学习首页；学习首页「开始今天的学习」或继续学习卡能打开课时页；4 个 Tab 都能切换；语言切换后 Tab 文案变化。截图名沿用原测试名能对上的就沿用",
        "只改这 3 个测试文件（及其同目录的测试辅助文件）；若发现产品代码有真实 bug（例如按钮点不到、页面空白），不要改产品代码，在报告里写清复现步骤"],
  extra_allow=["shell/src/commonTest/kotlin/com/echinese/shell/**", "shell/src/jvmTest/kotlin/com/echinese/shell/**"],
  accept=["./ci.sh test :shell 全部通过；截图：tabs_v2 及 4 个 Tab 各一张"], ui=True)

# ---------------- M11 v0.3（投资人演示版）：v2 第 1 轮真机走查问题（docs/sop/迭代记录.md「v2-第 1 轮」） ----------------
V3DOC = ("v0.3 目标：给投资人演示，6 条主流程（docs/sop/05-产品设计.md F1–F6）在真机上顺、看起来像真产品。"
         "问题来源：docs/sop/迭代记录.md「v2-第 1 轮」与 docs/缺陷清单.md；契约 v2 见 core:model v2、core:data api/ApiV2.kt、api/RepositoriesV2.kt（只读）")

t(id="Q-01", ms="M11", title="演示数据：一键载入「已学 3 周」与清空", module=DATA, pkg="study", pre=["V-20"],
  goal="实现 RepositoriesV2.demo（DemoDataTools，契约已加）：载入约 3 周的学习记录让首页、曲线、周报、模考报告有真实感的数据；清空回到新用户状态。",
  ctx=[V3DOC, "现状：演示时账号是全新的，周报「+0 分」、曲线为空、掌握 0 / 60，投资人看不到产品价值；学习记录是整台设备一份（StudyStore，不分账号），所以用显式按钮",
       "数据写入走 study/StudyStore（作答表 + kv），kv 键见 study/StudyStorage.kt（目标、课进度、收藏、已熟悉、score:<日期> 快照、section_log、成绩历史 PaperHistory）",
       "演示内容：core/data/mock/content（HSK 3，9 课；题 id 与考点见各课 JSON）；时间用注入的 Clock，日期按设备时区"],
  reqs=["study/DemoSeed.kt：class DemoSeed(store, courses: CourseRepositoryV2, syllabus: SyllabusRepository, clock, zone) : DemoDataTools",
        "clearAll：清空作答表与全部 study.* / score:* / 成绩历史 kv（StudyStore 加 clear 能力，Db 与 Memory 两个实现都要）",
        "loadDemoHistory：先 clearAll；目标 Goal(level = 3, examDate = 今天 + 111 天, dailyMinutes = 15, startLessonId = L-3-01)；过去 21 天里 17 天有学习（最近 6 天连续）：第 1–3 课 5 个环节全部完成（小测正确率 0.9 / 0.8 / 0.85）、第 4 课完成课文与生词；每次学习写真实的 Attempt（用课程内容里真实的题 id 与 pointIds，正确率 70%–85% 随天数缓慢上升，durationMs 合理，每天 8–20 分钟）；每天一份预计分数快照，从 96 平滑升到约 142（按日期写 score:<yyyy-MM-dd>，内容用当时的掌握度重新计算或线性插值都可，但当天快照必须与 scoreEstimate() 当前值一致）；收藏 5 个词；模考 mock-hsk3-1 两次成绩（14 天前约 121、3 天前约 138，分项合理）",
        "写完后 goal / knowledgeStates / scoreEstimate / lessonProgress 等 Flow 立即更新（不需要重启）",
        "单测：载入后首页需要的数据都有（目标、连续天数 ≥ 6、本周分钟 > 0、快照 ≥ 15 天且单调不降为主、第 1–3 课 done、收藏 5、模考两次）；clearAll 后全部为空、goal 为 null；重复载入结果一致（幂等）"],
  extra_allow=["core/data/src/commonTest/kotlin/com/echinese/core/data/study/**", "core/data/src/jvmTest/kotlin/com/echinese/core/data/study/**"],
  accept=["单测通过"])

t(id="Q-02", ms="M11", title="「我的」演示专区 + 接线", module=PRF, pkg="me", pre=["Q-01"],
  goal="「我的」页底部加演示专区（只在 RepositoriesV2.demo 不为 null 时显示）：「载入 3 周学习记录」「清空记录，体验新用户」；AppGraph 的 Demo 数据源装上 DemoSeed。",
  ctx=[V3DOC, "MeTab（feature/profile/me）；确认用 designsystem 的 BottomSheet / 对话框组件：「将清空本机学习记录，确定吗？」；完成后 Toast「已载入」/「已清空」",
       "清空后应回到新用户流程：清空后切回学习 Tab，学习首页显示「设定目标」引导卡（V-10 已有）"],
  reqs=["me/DemoSection.kt：两行操作 + 说明小字「仅演示版：学习记录保存在本机」；执行中按钮显示加载态",
        "shell/AppGraph.kt：Demo 模式 v2 = RepositoriesV2(…, demo = DemoSeed(…))（Mock / Real 为 null）",
        "文案加到 MeStrings 三语"],
  extra_allow=["shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt"],
  accept=["截图：me_demo_section", "单测：demo 为 null 时不显示演示专区"], ui=True)

t(id="Q-03", ms="M11", title="演示内容：HSK 3 八个真实题型与更多听力题", module=DATA, pkg="mock", pre=["V-20"],
  goal="把演示内容的题型从「听力 / 阅读 / 书写」三大类改成新版 HSK 3 的 8 个题型，补足听力题，让备考页、分项练习、模考像真的。",
  ctx=[V3DOC, "新版 HSK 3 结构（docs/research/hsk/HSK考纲结构.md 第 4 节）：听力 30 题（3 部分 × 10）、阅读 30 题（3 × 10）、书写 10 题（2 × 5），共约 83 分钟",
       "现状：points-hsk3.json 每级只有 Q-<级>-listening / reading / writing 三个题型；全部题只有 12 道听力题；分项练习每部分只有 1 个题型、可练 2–5 题",
       "题型命名（考点 id 用 Q-3-L1 / Q-3-L2 / Q-3-L3 / Q-3-R1 / Q-3-R2 / Q-3-R3 / Q-3-W1 / Q-3-W2，三语名称），建议：L1 听句子看图判断、L2 听对话选答案、L3 听长对话回答问题；R1 选词填空、R2 句子排序 / 匹配、R3 短文阅读理解；W1 连词成句、W2 看拼音写汉字；examWeight = 该题型题数 / 70（同部分加总等于部分占比）",
       "题 payload 格式照 core/model/src/commonTest/resources/steps/*.json；听力题 skippable = listening，音频 tts:<文本>",
       "翻译 / 排序题的题干原句用 stem type = text（data.text 只写学习者语言 id / en，不要写 zh——zh 就是答案；渲染器由 Q-04 加）"],
  reqs=["points-hsk3.json：去掉 Q-3-listening / reading / writing，换成上面 8 个 HSK 3 题型（HSK 1、2 级的三大类题型可以保留）；levels.json 的 examStructure 同步",
        "所有题的 qtypeId 改成 8 个题型之一（按题的实际形式归类）；新增听力题使每个听力题型 ≥ 6 题（课内小测与试卷都可放）",
        "papers：section 卷改为每个题型一套（section-Q-3-L1 … section-Q-3-W2，各 6–8 题，papers.json 同步）；mock-hsk3-1 三部分覆盖全部 8 个题型（总题数 20–30）；quick-hsk3 仍 5 题",
        "排序 / 翻译题的 stem.text 去掉 zh",
        "更新 V2MockContentTest：8 个题型都有题、每个听力题型 ≥ 6 题、section 卷与题型一一对应、stem text 不含 zh；core:data 现有测试同步修正"],
  extra_allow=["core/data/mock/content/**", "core/data/src/commonTest/kotlin/com/echinese/core/data/**", "core/data/src/jvmTest/kotlin/com/echinese/core/data/**", "feature/exam/src/commonTest/kotlin/com/echinese/feature/exam/**"],
  accept=["单测通过（含 V2MockContentTest 新断言）"])

t(id="Q-04", ms="M11", title="题干块 text：翻译题原句气泡", module=":engine:step", pkg="stem/text", pre=["V-20"],
  goal="新增题干渲染器 type = text：显示一句学习者语言的原句（翻译 / 排序题「Saya naik MRT ke sekolah.」），现在这种题干没有渲染器被静默丢掉，用户看不到要翻译什么。",
  ctx=[V3DOC, "现状：builtInStems()（engine/step/.../stem/TextOption.kt）只有 AudioStem；内容里的 {type: text, data: {text: LocalizedText, audio?, bubble?}} 没有渲染器；参考原型 #L01 的 S13 排序题题干",
       "取文：按 host.explainLang 取，没有就 id → en；永远不取 zh（zh 通常就是答案）；有 audio 时左侧 🔊 可点播放；bubble = true 时用说话气泡样式（品牌浅底圆角），否则普通段落"],
  reqs=["stem/text/PromptTextStem.kt（object，type = \"text\"），在 shell/Plugins.kt 的 stems 列表追加一行注册（只增行，不改 builtInStems()）",
        "解析容错：data.text 缺失 / 只有 zh 时不渲染、不崩溃"],
  accept=["截图：stem_text_bubble、stem_text_audio", "单测：取文顺序（explainLang → id → en，不取 zh）、缺字段"], ui=True, register=True)

t(id="Q-05", ms="M11", title="反馈条：判断题答案文字、答对不重复列答案", module=LES, pkg="ui", pre=["V-20"],
  goal="答错判断题时「正确答案：false」改成「正确答案：错」；答对时反馈条不再列「正确答案」（和讲解重复）。",
  ctx=[V3DOC, "现状：TrueFalsePlugin 没实现 answerText，引擎直接显示原始 JSON（false）；答对时 Feedback 也显示正确答案行",
       "判断题答案文字由引擎按插件类型兜底：answerText 为 null 且期望值是布尔时，用文案 lesson.answer.true / lesson.answer.false（三语：Benar / Salah、True / False、对 / 错）"],
  reqs=["engine/lesson/ui/Feedback*.kt：答对时隐藏正确答案行（讲解照常显示）；答错且 answerText 为 null、期望值为 JSON 布尔时用上面的文案",
        "文案加到 LessonStrings 三语"],
  extra_allow=["engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/LessonStrings.kt", "engine/lesson/src/jvmTest/kotlin/com/echinese/engine/lesson/**", "engine/lesson/src/commonTest/kotlin/com/echinese/engine/lesson/**"],
  accept=["截图：feedback_true_false_wrong（显示「错」）、feedback_correct_no_answer", "单测：布尔答案文案"], ui=True)

t(id="Q-06", ms="M11", title="预计分数、计划倒推、周报与成绩的数据修正", module=DATA, pkg="study", pre=["Q-01"],
  goal="修 5 个数据问题：考纲覆盖分母、当天快照不更新、计划不按及格线倒推、备考页模考成绩不显示、交卷与定级作答统计。",
  ctx=[V3DOC,
       "① 考纲覆盖：现在分母是演示考点数（词 60），与目标页「约 1000 词」矛盾 → total 用 SyllabusLevel 的 wordCount / grammarCount / charCount（累计到目标级），mastered 仍按考点算",
       "①b 预计分数不能只看答对率（Q-01 验收发现）：现在作答一多，rate ≈ 最近正确率，学了 3 课、答对率 80% 就会被估到约 240 分，与考纲学了多少无关 → 每个题型 rate = w × 观察正确率 + (1 − w) × prior，其中 w = n / (n + 20) 且 w ≤ 0.6（n 为该题型最近作答数，最多 20）；prior 仍 = 0.25 + 0.65 × 覆盖率。这样覆盖率至少占 40%，没学到的考纲不会被高正确率掩盖",
       "①c Q-01 的演示数据（study/DemoSeed.kt）为绕开旧公式只保留了少量判分作答：改完公式后把演示数据改回「每次学习有多道判分题、正确率 70%–85%」的真实样子，并重新校准到「今天约 140–150 分，3 周前约 95 分」（DemoSeedTest 的精确断言改为区间）",
       "② 快照：现在 score:<日期> 只存当天第一次，周报显示「119 → 119」而首页已是 128 → 每次 scoreEstimate 重算都覆盖当天快照；周报 scoreTo 用本周最后一天快照（即最新）",
       "③ 计划倒推（WeekCalc / weeklyPlan）：lessonsPerWeek = 剩余课数 / 剩余周数 向上取整，但受时间上限约束：上限 = floor(dailyMinutes × 7 × 0.6 / 平均每课分钟)（至少 1）；完成比例 f = min(1, lessonsPerWeek × 周数 / 剩余课数)；projectedScoreAtExam = 当前 + (0.85 × totalMax − 当前) × f，取整且 ≤ totalMax；若 projected < 及格线（passLine，null 用 0.6 × totalMax），requiredDailyMinutes = 让 projected ≥ 及格线所需的每天分钟（向上取到 5 的倍数，上限 60），否则 null；删掉 POINTS_PER_LESSON",
       "④ 备考页 P20 模考行「还没做过」：CourseRepositoryV2.papers() 的 lastResult 只来自内容 → 在 study 包加 class PaperResultOverlay(courses: CourseRepositoryV2, history: PaperHistory) : CourseRepositoryV2，papers() 合并本机最近成绩；AppGraph 的 v2.courses 换成它",
       "⑥ 试卷分部标题（Q-03 验收发现）：study/V2PaperBridge.kt 现在用「该部分第一个题型的名称」当分部标题，拆成 8 个题型后模考三部分显示成「听句子判断对错 / 选词填空 / 连词成句」→ 分部标题按 PaperPart.part 用通用名称（listening / reading / writing / speaking / translation → 三语：Mendengar / Listening / 听力，Membaca / Reading / 阅读，Menulis / Writing / 书写，Berbicara / Speaking / 口语，Menerjemahkan / Translation / 翻译），写成 LocalizedText 常量",
       "⑤ 交卷：未作答的题记 correct = false 的 Attempt（模考漏答不再虚高）；定级：AttemptBridge 已按事件写了 placement 作答，submitPlacement 不再重复写（按 id 去重或不写），只做计算"],
  reqs=["按 ①–⑤（含 ①b、①c）实现；改动集中在 study/ScoreCalc.kt、WeekCalc.kt、LocalStudyRepository.kt、PaperCalc.kt、DemoSeed.kt、新增 PaperResultOverlay.kt",
        "shell/AppGraph.kt 只改 v2.courses 的装配一行",
        "单测：w 上限（高正确率 + 低覆盖不超过约 0.6×正确率 + 0.4×prior）、覆盖率分母、快照覆盖、倒推（够时间 / 不够时间给 requiredDailyMinutes / 已过线为 null）、overlay 合并、漏答计错、定级不重复"],
  extra_allow=["shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt", "core/data/src/commonTest/kotlin/com/echinese/core/data/study/**", "core/data/src/jvmTest/kotlin/com/echinese/core/data/study/**", "feature/*/src/commonTest/**", "feature/*/src/jvmTest/**"],
  accept=["单测通过；./ci.sh test 全绿"])

t(id="Q-07", ms="M11", title="结果页与计划提示：达不到及格时告诉用户怎么办", module=ACC, pkg="onboard", pre=["Q-06"], proto=["v2-P04"],
  goal="P04 结果页：按计划到不了及格线时显示「按每天 15 分钟，考前约 X 分；每天 Y 分钟可到及格线」并给「改成每天 Y 分钟」按钮；结果页是终态（返回不回目标页）。",
  ctx=[V3DOC, "数据：WeeklyPlan.requiredDailyMinutes（契约新增，Q-06 计算）；改每天分钟用 v2.study.setGoal(goal.copy(dailyMinutes = Y))，之后重新取 lastPlacement / weeklyPlan 刷新",
       "缺陷 B-12：结果页按系统返回回到目标页 → 结果页拦截返回，等同「开始第一课」之外的「去首页」（TabRoute(learn)）"],
  reqs=["PlanResultEntry：计划卡按上面显示；按钮「改成每天 Y 分钟」（不超过 60）",
        "目标页 P02 每天分钟（评审第 1 轮补充）：选项改为 5 / 10 / 15 / 20 / 30 / 45 / 60（OnboardLogic.DAILY_MINUTES_OPTIONS，两行 4 + 3 不截断）；已保存的目标分钟不在选项里（例如 25）时额外显示一个选中的「25′」，不回退成 10、保存时不覆盖",
        "首页 P05 的今天卡不变（V-10）",
        "文案三语加到 OnboardStrings"],
  accept=["截图：plan_result_behind（显示需要每天 Y 分钟）、plan_result_ok", "单测：提示显示条件"], ui=True)

t(id="Q-08", ms="M11", title="备考 Tab 文案与模考页细节", module=EXF, pkg="", pre=["V-20"],
  goal="底部第三个 Tab 显示「备考」（设计 D4），模考页「第 1 部分」随部分变化、标题不重复「HSK 3」。",
  ctx=[V3DOC, "Tab：PrepTab.labelKey 现为 exam.tab（考试 / Ujian）→ 新键 exam.prep.tab：备考 / Persiapan / Prep",
       "部分序号：ExamRunScreen.kt 第 268 行用 position.group + 1（v2 试卷每部分只有 1 组，所以永远是「第 1 部分」）→ 用部分（section）序号",
       "标题：ExamRunLogic 的标题拼接在已有「HSK 3」时又加了一次级别 → 标题已含级别时不再拼"],
  reqs=["按上面改；shell 的 TabsShotTest / AppFlowShotTest 里对第三个 Tab 文案的断言同步改",
        "分项练习 P22（Q-03 验收发现）：prep/DrillsModel.kt 用 sections.associateBy { it.part } 按部分去重，一个部分有 3 张分项卷（Q-3-L1/L2/L3 各一套）时只剩最后一张，其余题型显示 0 题 → 每个题型一行，题数 = 该题型分项卷（qtypeId 对应 section-<qtypeId>）的题数，点击播放该卷的题；部分底部「整套练习」= 该部分所有分项卷的题合起来用 PlayIds.items(\"drill:<part>\", …) 播放",
        "最快提分建议的题数：按实际可练题数显示（min(suggestion.itemCount, 该题型可练题数)），不要固定显示 10"],
  extra_allow=["shell/src/jvmTest/kotlin/com/echinese/shell/**", "shell/src/commonTest/kotlin/com/echinese/shell/**"],
  accept=["截图：exam_run_part2（显示第 2 部分）", "单测：标题拼接、部分序号"], ui=True)

t(id="Q-09", ms="M11", title="首次打开跟随系统语言", module=APP, pkg="platform", pre=["V-20"],
  goal="手机系统是中文时，首次打开 App 界面就是中文（现在固定印尼语）；不支持的语言用印尼语。",
  ctx=[V3DOC, "契约已加：core:platform DeviceProfile.languageTag（默认 id）；Android 用 Locale.getDefault().language（zh / id / in→id / en），其余返回 id",
       "首次默认界面语言在设置仓库初始化处（core/data/settings/DbSettingsRepository.kt 与 mock 的初始 UserSettings(uiLang = \"id\")）：只在本机还没有保存过设置时用 languageTag；讲解语言默认同界面语言，中文界面时讲解语言用 id（学习者是印尼人）"],
  reqs=["androidApp：DeviceProfile 实现加 languageTag", "settings：首次初始化用 languageTag（AppGraph 把 platform.device.languageTag 传进去）", "单测：zh / en / id / in / 其他 的映射与「已保存设置不覆盖」"],
  extra_allow=["androidApp/src/main/kotlin/com/echinese/app/**", "core/data/src/commonMain/kotlin/com/echinese/core/data/settings/**", "core/data/src/commonMain/kotlin/com/echinese/core/data/mock/MockUser.kt", "core/data/src/jvmTest/kotlin/com/echinese/core/data/settings/**", "core/data/src/commonTest/kotlin/com/echinese/core/data/settings/**", "shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt"],
  accept=["单测通过；./ci.sh build 通过"])

t(id="Q-10", ms="M11", title="课页「本课学什么」词与字去重", module=LRN, pkg="lessonpage", pre=["V-20"], proto=["v2-P08"],
  goal="课页「本课学什么」里「杯」出现两次（词考点 W- 和字考点 C- 各一个）→ 词一行、汉字单独一行，同一个字是词时不在汉字行重复。",
  ctx=[V3DOC, "数据：LessonOutline.newPointIds 含 W- / C- / G-；pointKindOf(id) 判断类别"],
  reqs=["词标签行（汉字 + 拼音）、「汉字」行（只列不是本课单字词的字）、语法行", "文案（「汉字」小标题）加到 LessonPageStrings 三语"],
  accept=["截图：course_lesson_dedup", "单测：分组与去重"], ui=True)

t(id="Q-11", ms="M11", owner="Claude", title="v0.3 集成走查与演示脚本", module=":", pre=["Q-02", "Q-03", "Q-04", "Q-05", "Q-07", "Q-08", "Q-09", "Q-10"],
  goal="真机走 F1–F6（新用户 + 载入演示数据两种状态），写 docs/演示脚本-v0.3.md（投资人演示 5 分钟路线），发版 v0.3。",
  accept=["真机 F1–F6 通过；演示脚本完成；标签 v0.3"])


# ---------------- M12 v0.4 缺陷修复：v0.3 走查遗留（docs/缺陷清单.md B-2/3/5/7/8/18/19–22；契约部分 Claude 已改，见各卡 ctx） ----------------
V4DOC = ("v0.4 目标：修掉 docs/缺陷清单.md 里的 10 个待修缺陷，不加新功能。每张卡先读缺陷行和 docs/sop/迭代记录.md「v0.3 集成走查」。"
         "契约（core/model、core/data/api、LessonSession / LessonRuntime / LessonScreen、ETheme）已由 Claude 改好，卡里写了签名，不要再动。")

t(id="Z-01", ms="M12", title="B-19 收藏页跨级别：按收藏 id 取考点", module=PRA, pkg="points", pre=["Q-11"], proto=["v2-P18"],
  goal="收藏页（PointsRoute kind=favorite）现在只取目标级别的考点再按收藏过滤，收藏的低级别词不显示（「我的」页计 5 个、收藏页 0 个）。改成按收藏 id 取 pointsByIds，跨级别。",
  ctx=[V4DOC,
       "现状：PointsModel.kt pointFlow(FAVORITE_KIND) 用 repos.syllabus.points(level, WORD/CHAR/GRAMMAR) 三条流合并；PointsDomain.kt pointsView 再按 favorites 过滤",
       "接口已有：SyllabusRepositoryV2.pointsByIds(ids)（core/data/api/RepositoriesV2.kt，找不到的跳过、顺序同 ids）；测试假仓库 PointsFixtures.kt 已实现",
       "改法：FAVORITE_KIND -> pointsFlowOf { repos.study.favorites() }.distinctUntilChanged().mapLatest { ids -> pointsByIds(ids.toList()) }；pointsView 的收藏过滤保留（取消收藏即时剔除）",
       "界面：state.favorite 时不显示「HSK {level}」级别标签（PointsScreen LessonFilters），课筛选只列目标级别课程里查得到的课（低级别收藏不参与课筛选，可接受）",
       "已知限制（写进报告即可）：「练这些」只在目标级别课程里找题，低级别收藏找不到题时跳过；收藏全是低级别时 practice() 为 null → 按钮应禁用（practiceEnabled 按 itemIds 非空算）"],
  reqs=["按上面改 PointsModel.pointFlow 与 PointsScreen 的级别标签", "practiceEnabled 改为「能找到至少一道题」，不再只看 rows 非空",
        "单测：fixture 加一个 level=2 的词并收藏，断言收藏页 rows 含它；收藏页不显示级别标签"],
  accept=["截图：points_favorites（含一个低级别收藏）", "单测通过；./ci.sh 六项 0"], ui=True)

t(id="Z-02", ms="M12", title="B-20 备考页模考行加「看报告」", module=EXF, pkg="prep", pre=["Q-11"], proto=["v2-P20"],
  goal="备考页模考行「上次 138 分 · 11月20日」只能整行点进去重新开考，没有入口看上次报告（P23 页面已有）。做过的卷在行里加「看报告」小按钮 → PaperReportRoute(paperId)。",
  ctx=[V4DOC,
       "现状：PrepPracticeCards.kt MockListCard / MockRow 只有整行 clickable → onOpen；PrepHomeScreen.kt 接 nav.go(Route.PaperRoute(paperId))",
       "报告页：PaperReportEntry / PaperReportModel 按 paperId 读 PaperHistory.results(paperId, 2)；没有本机记录时显示 report_empty（可接受：taken 来自 PaperResultOverlay，内容自带成绩但本机无记录时会进空报告，报告里写明）",
       "改法：MockListCard 加 onReport: (String) -> Unit；MockRow 在 mock.taken 时于副标题与 ChevR 之间放 designsystem 的 Chip(text = s[\"exam.prep.mock_report\"], tone = ChipTone.Brand, onClick = { onReport(mock.id) })，整行点击照旧开考；不要把副标题做成可点（命中区域太小）",
       "PrepHomeScreen：MockListCard(state.mocks, onOpen = { nav.go(Route.PaperRoute(it)) }, onReport = { nav.go(Route.PaperReportRoute(it)) })",
       "PrepStrings 三语：exam.prep.mock_report = Laporan / Report / 报告（短标签；评审第 1 轮：Lihat laporan 会把副标题挤掉）；副标题 maxLines = 2，保证「上次 138 分 · 日期」完整"],
  reqs=["按上面改 3 个文件", "单测：只有 taken 的行有报告入口（抽成纯函数 showReport(mock)）；三语键一致", "重录 prep_home 截图（mock-hsk3-1 是做过的卷）"],
  accept=["截图：prep_home（模考行带「看报告」）", "单测通过；./ci.sh 六项 0"], ui=True)

t(id="Z-03", ms="M12", title="B-22 周报与首页「本周 +x」用周一前一天的快照做基线", module=DATA, pkg="study", pre=["Q-11"],
  goal="周一时周初快照就是今天的快照（同一天后写覆盖先写），所以「本周 +0」、周报「0 分」——真实用户和演示数据都受影响，整周还少算周一的提分。基线改为「上周日（周一前一天）的快照」，没有时退回周一快照。",
  ctx=[V4DOC,
       "现状：StudyStorage.saveScoreSnapshot 按日期键覆盖；LocalStudyRepository.currentEstimate 每次重算覆盖当天；weeklyReport 只加载周一到周日 7 天（LocalStudyRepository ~306-318）；WeekCalc.buildWeeklyReport scoreFrom = weekSnapshots[start] ?: 本周第一条 ?: 0（~320-326）",
       "首页：feature/learn/.../study/StudyHomeModel.kt ~157-171 scoreHistory(weekStart, today) 后 weeklyGain(score, history.firstOrNull { it.at == weekStart })",
       "改法：① LocalStudyRepository 加载范围改为 start-1 天 … start+6 天；② WeekCalc scoreFrom = snapshots[start-1 天] ?: weekSnapshots[start] ?: 本周第一条 ?: 0（scoreTo 不变，只从本周取），更新注释；③ StudyHomeModel 取 scoreHistory(weekStart-1 天, today)，基线抽成纯函数 weekBaseline(history, weekStart)：前一天优先，没有退回周一；日期运算用 kotlinx.datetime，不用 java",
       "DemoSeed 不用改：它已写了今天之前 20 天的快照"],
  reqs=["按 ①②③ 改；MeLogic 的周报只消费 scoreFrom/scoreTo，自动跟着对",
        "单测：WeekCalcTest 加「只有周日 100 和周一 120 的快照 → scoreFrom 100、scoreTo 120」和「没有前一天快照退回周一」；DemoSeedTest 加周一（FakeClock 2026-11-23 21:00）载入后 weeklyReport(2026-W48) scoreTo > scoreFrom；StudyHomeModelTest 加 weekBaseline 两条"],
  extra_allow=["feature/learn/src/commonMain/kotlin/com/echinese/feature/learn/study/StudyHomeModel.kt", "feature/learn/src/commonTest/kotlin/com/echinese/feature/learn/study/**"],
  accept=["单测通过；./ci.sh 六项 0", "报告里写出周一场景的 scoreFrom/scoreTo 实际值"])

t(id="Z-04", ms="M12", title="B-21 演示内容：环节 summary 不再重复题数；「口」释义字段修正", module=DATA, pkg="mock", pre=["Q-11"],
  goal="课页环节行显示「课文 / 课文 · 2 题 / 2 题 · 约 4 分钟」：拼文案的代码没错，是 course-hsk3.json 45 个环节的 summary 都是「环节名 · N 题」占位文本。把 summary 改成真正的内容描述；顺带修 L-3-04.json「口」的 meaning id/zh 放反。",
  ctx=[V4DOC,
       "现状：CourseLessonScreen 三行 = sectionLabel(kind) / section.summary[lang] / sectionMeta(items, minutes)；summary 为空时第二行不显示",
       "改法（只改数据）：core/data/mock/content/course-hsk3.json 每个环节 summary 改成一句内容描述，三语，例如课文「情景对话 4 句 · 理解判断」/ \"4 kalimat dialog · pemahaman\" / \"4-line dialogue · comprehension\"；生词写本环节的词（「菜单、米饭、面条 …」）；语法写语法点名；练习 / 小测写题型（「填空、排序」）。不要再出现题数",
       "tools/mock/gen_demo.py 不生成 summary，直接改 JSON",
       "数据守护：core/data/src/commonTest/.../mock/V2MockContentTest.kt 加断言：没有 summary 匹配 ^\\S+ · \\d+ (题|soal|tasks)$",
       "顺带：core/data/mock/content/lessons/L-3-04.json 「口」的 meaning 现在是 {id:口, en:mouth, zh:mulut} → id:mulut, zh:口（嘴）"],
  reqs=["45 个环节 summary 全部改掉（三语都改）", "守护断言", "「口」释义修正"],
  extra_allow=["core/data/mock/content/**"],
  accept=["单测通过；./ci.sh 六项 0", "报告贴 3 个环节改前 / 改后的 summary"])

t(id="Z-05", ms="M12", title="B-2 / B-3 课时页：环节标签按整课、重做进度条「总数 + N」、重做不计连对（宿主接线）", module=LRN, pkg="lesson", pre=["Q-11"],
  goal="契约已改：LessonSession 有 sections / progressBefore / retry，LessonRuntime.Player 多了 sections / progressBefore / retry 参数，LessonState.progress 含 progressBefore，retry 时 combo 不增，课时页读 session.sections。本卡把宿主接上，并清掉旧的「按播放 id 推断环节」。",
  ctx=[V4DOC,
       "契约：LessonRuntime.Player(lesson, onClose, onFinished, mode, context, key, sections: List<String>? = null, progressBefore: Int = 0, retry: Boolean = false)；engine/lesson 根包 lessonSections(steps) / orderSections(kinds) 为 public",
       "宿主 LessonEntry.kt（~162-203）：Playing（含续播）传 sections = lessonSections(data.fullLesson.steps)、progressBefore = data.resumeFrom；Retrying 传 sections = 整课的（同上）、progressBefore = data.fullLesson.steps.size、retry = true；LocalLessonProgressOffset 不再需要提供（lessonProgress 以 state.progressBefore 优先）",
       "LessonSnapshot.kt snapshotProgress（~88、137-141）改用 state.progress 或传入 progressBefore，重做结束的冻结帧进度条不跳回",
       "engine/lesson/ui/LessonSections.kt：删掉 sectionsForPlayId / sectionsForLesson（LessonScreen 已不用）；stepSourceTag 可保留按 #retry 后缀判断。LessonSectionsTest 里对应用例改成按步骤推断（例如只有 dialogue/words/quiz 的整课 → 3 个环节）",
       "设计：docs/sop/09-一课的详细设计.md 第四节——重做「进度条总数 + N」「不计连对」；重做阶段标签行沿用整课环节"],
  reqs=["LessonEntry / LessonSnapshot 接线", "LessonSections.kt 清理 + 测试更新",
        "单测：LessonFlowTest 重做流程断言 progressBefore / retry；LessonSessionTest 加 retry=true 连对 3 题 combo 仍 0、progressBefore=10 且 N=3 时进度 10/13 → 11/13；LessonResumeTest 的 lessonProgress 断言同步"],
  extra_allow=["engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/ui/LessonSections.kt", "engine/lesson/src/commonTest/**", "engine/lesson/src/jvmTest/**"],
  accept=["截图：lesson_retry（进度条分母 = 首轮 + N、无连对标签、标签行完整）", "单测通过；./ci.sh 六项 0"], ui=True)

t(id="Z-06", ms="M12", title="B-18 Navigator.replaceAll / popTo 的 shell 实现 + 结果页清栈", module=SH, pkg="nav", pre=["Q-11"],
  goal="契约已加 Navigator.replaceAll(tab, routes) / popTo(inclusive, predicate)（core/model ext/Extensions.kt，有默认实现）。shell 的 NavState 要原子实现并清掉所有 Tab 的栈；快速测试结果页用它回首页 / 开第一课。",
  ctx=[V4DOC,
       "NavState.kt：NavSnapshot(currentTab, stacks)，go / back / switchTab 都经 update；replaceAll = update { NavSnapshot(currentTab = tab, stacks = mapOf(tab to routes.filterNot { it is Route.TabRoute })) }（其他 Tab 的栈一起清）；popTo：当前栈 indexOfLast(predicate) 截断，找不到清为空",
       "NavHost.kt NavGate（~218-232）必须显式转发两个方法并带 if (!locked)；App.kt loginNav / welcomeNav（~92-111）也转发给 graph.nav",
       "结果页 feature/account/.../onboard/PlanResultEntry.kt：InterceptBack → nav.replaceAll(LEARN_TAB)；onStart → nav.replaceAll(LEARN_TAB, listOfNotNull(起点课 CourseLessonRoute))",
       "过渡：NavTransition navFrameOf 按快照差异算，一次 update 只播一次"],
  reqs=["NavState / NavGate / loginNav / welcomeNav 实现", "PlanResultEntry 改用 replaceAll",
        "单测：NavStateTest 加 replaceAll 清空所有 Tab 并压入 routes、popTo inclusive / 找不到、TabRoute 被过滤；NavTransitionTest replaceAll 只一次过渡；PlanResultShotTest 加记录导航调用的桩，断言 replaceAll(learn, [CourseLessonRoute])"],
  extra_allow=["shell/src/commonMain/kotlin/com/echinese/shell/App.kt", "feature/account/src/commonMain/kotlin/com/echinese/feature/account/onboard/PlanResultEntry.kt", "feature/account/src/commonTest/**", "feature/account/src/jvmTest/**"],
  accept=["单测通过；./ci.sh 六项 0", "报告写明：从「我的」Tab 进快速测试 → 结果页 → 开始第一课后，「我的」Tab 的栈为空"])

t(id="Z-07", ms="M12", title="B-5 跟读申诉落库：LessonHost 转发事件 + 注入 SpeechRepository", module=LES, pkg="", pre=["Q-11"],
  goal="跟读「我读对了」只改界面状态：LessonHost 没有重写 StepHost.event，事件被丢掉。契约已加 LessonSession.event(kind, extra)（appeal 时调 SpeechRepository.appeal(评测 id, [index])，评测 id 取 extra.assessmentId 或本题待出分票据）和 LessonRuntime(speech)。本卡接线。",
  ctx=[V4DOC,
       "LessonHost.kt（engine/lesson 根包，不在只读）：加 override fun event(kind: String, extra: Map<String, String>) = session.event(kind, extra)",
       "shell/AppGraph.kt ~164：LessonRuntime(...) 加 speech = v2.speech（MockSpeechRepository）",
       "副作用（预期内）：lookup / add_word / ask_ai / image_unavailable / unknown_stem 事件从此也会记进 DbLearningRepository 并参与同步——这是设计要的学习事件，不要过滤",
       "插件侧不改：RecordContent 的 appealExtra 已带 index；assessmentId 由待出分票据兜底（Mock 评分 ticket）"],
  reqs=["LessonHost.event 转发；AppGraph 注入",
        "单测：LessonSessionTest 加——record 题 check() → Pending(ticket) → 回填 Graded → event(\"appeal\", {index=3}) → MockSpeechRepository.appeals == [(ticket, [3])] 且 learning 收到 kind=appeal 的事件；Preview 模式不调用；换题后票据清空（appeal 不调用）"],
  extra_allow=["shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt", "engine/lesson/src/commonTest/**"],
  accept=["单测通过；./ci.sh 六项 0"])

t(id="Z-08", ms="M12", title="B-8 释义按讲解语言：页面改用 LocalExplainLang", module=PRA, pkg="points", pre=["Q-11"],
  goal="设置已分 uiLang / explainLang，题目引擎走 StepHost.explainLang 是对的；但词条、知识库列表、课完成页生词、单元指南例句、考试宿主都按界面语言取内容翻译。契约已加 core:designsystem i18n/LocalExplainLang（ETheme 提供，App 传 settings.explainLang）。把下面调用点换成 LocalExplainLang.current。",
  ctx=[V4DOC,
       "要改的点：feature/practice points/PointDetailCards.kt ~64（PointTextCard）/ ~90（例句译文）/ ~232（常错说明）；PointDetailScreen.kt ~111 的 lang（含 ~128/154/157 显隐判断，~213/221 语法标题也按讲解语言）；PointsScreen.kt ~238-240 row.meaning；engine/lesson/ui/done/LessonDoneWords.kt ~69；feature/learn catalog/UnitGuideScreen.kt ~139；feature/exam run/ExamRunScreen.kt ~105-106 ExamHost(..., s.lang, ...) → LocalExplainLang.current（remember 的 key 一起换）",
       "不改：题目说明 instruction、课程 / 单元 / 课标题、界面文案——仍按界面语言",
       "截图测试里用 ETheme(strings = Strings(\"en\", …), explainLang = \"id\") 复现"],
  reqs=["上面 6 处全部换掉", "单测 / 截图：PointsShotTest 加 uiLang=en、explainLang=id 的词条截图，断言释义是印尼语；ExamRunShotTest 断言插件收到的 explainLang 来自 LocalExplainLang"],
  extra_allow=["engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/ui/done/LessonDoneWords.kt", "engine/lesson/src/jvmTest/**",
               "feature/learn/src/commonMain/kotlin/com/echinese/feature/learn/catalog/UnitGuideScreen.kt", "feature/learn/src/jvmTest/**",
               "feature/exam/src/commonMain/kotlin/com/echinese/feature/exam/run/ExamRunScreen.kt", "feature/exam/src/jvmTest/**"],
  accept=["截图：point_detail_explain_id（界面英文、释义印尼语）", "单测通过；./ci.sh 六项 0"], ui=True)

t(id="Z-09", ms="M12", title="B-7 字详情笔顺：StrokeOrderView 组件 + 笔顺卡 + 演示数据", module=DS, pkg="components/hanzi", pre=["Q-11"], proto=["v2-P19"],
  goal="契约已加 core/model StrokeShape(name, path, median) 与 KnowledgePoint.Char.strokeOrder（openapi 同步）。做一个静态笔顺播放组件放 designsystem，字详情页显示笔顺卡，演示数据给若干字补笔顺。",
  ctx=[V4DOC,
       "组件 StrokeOrderView(strokes: List<StrokeShape>, modifier)：田字格 + 灰色全字模板 + 「播放」按钮逐笔上色（每笔 550ms，走 MotionSpec；MotionLevel.Off 直接显示全部）；绘制照搬 interactions/objective stroketrace/StrokeTraceCanvas.kt 的 drawGrid / strokeStyle / toRenderPath（path 解析失败退回 median 折线），去掉手势和墨迹。不要让 designsystem 依赖 interactions（R1 规则）",
       "字详情：feature/practice points/PointDetailModel.kt 状态加 strokes: List<StrokeShape>（映射 point.strokeOrder）；PointDetailCards.kt 加 PointStrokeOrderCard；PointDetailScreen.kt 字分支在 levels 前插 item(key = \"strokes\")，strokes 为空不显示；PointsStrings 加 practice.points.detail.strokes 三语（Urutan goresan / Stroke order / 笔顺）",
       "数据：core/data/mock/content/points-hsk3.json 给 口 / 吃 / 茶 / 钱 等至少 6 个字补 strokeOrder，格式从 lessons/L-3-04.json「口」的 stroke_trace payload 拷贝（median 为 [[x,y],…]）",
       "描红插件本次不改用新组件"],
  reqs=["组件 + 字详情卡 + 文案 + 数据", "单测：PointDetailModelTest 字考点带 strokes；core/model commonTest：Char 带 / 不带 strokeOrder 都能解析；designsystem 截图：stroke_order（Motion Off 全部笔画）"],
  extra_allow=["feature/practice/src/commonMain/kotlin/com/echinese/feature/practice/points/**", "feature/practice/src/commonTest/**", "feature/practice/src/jvmTest/**",
               "core/data/mock/content/points-hsk3.json", "core/model/src/commonTest/**"],
  accept=["截图：stroke_order、point_detail_char（带笔顺卡）", "单测通过；./ci.sh 六项 0"], ui=True)


# ---------------- M13 v0.5 平台弹性与渠道（需求池 13–18；契约 Claude 已改：AppConfig.langNames / skinThemes / support、StringBundle、ConfigApi、UiStringsRepository、AppConfigRepository、StringTable.extra、ShareService.shareImage、Links） ----------------
V5DOC = ("v0.5 目标：换国家 / 加语言 / 换皮肤 / 分享 / 登录渠道不发版（需求池 13–18）。契约已由 Claude 改好（见卡 ctx 的签名），不要再动只读文件；"
         "Mock 阶段一切数据来自 core/data mock，真实后端按 docs/api/openapi.yaml 联调。")

t(id="Y-01", ms="M13", title="多语言弹性：服务端文案覆盖 / 新增语言 + 语言列表由配置驱动", module=DATA, pkg="config", pre=["Z-09"],
  goal="界面文案内置三语；服务端可按语言下发覆盖表（也可以是内置没有的新语言，如 th），设置页语言列表来自 AppConfig.uiLangs / explainLangs 与 langNames。做完后加一种语言 = 后端上传一张表 + 内容补字段，不发版。",
  ctx=[V5DOC,
       "契约：core/data/api/ApiV2.kt ConfigApi { appConfig(): AppConfig; uiStrings(lang, knownVersion): StringBundle? }；RepositoriesV2.kt UiStringsRepository { strings(lang): Flow<Map<String,String>> }、AppConfigRepository { config: Flow<AppConfig>; refresh() }；core/model config/AppConfig.kt 新增 langNames / skinThemes / support，StringBundle(lang, version, entries)；designsystem Strings(lang, tables, overrides) 的 overrides 叠在内置之上，StringTable.forLang 对未知语言返回空表（回退 id → en）",
       "实现（core/data config 包，新建）：① MockConfigApi : ConfigApi——appConfig() 返回 AppConfig()（mock 加 support = SupportContact(whatsapp = \"+6281234567890\")），uiStrings(\"th\") 返回一张约 30 键的泰语示例表（Tab 名、学习首页主要文案、设置页语言项），其他语言返回 null；② CachedUiStrings(api, store: StudyStore, scope) : UiStringsRepository——先发 store 里缓存（键 ui.strings.<lang>，值 StringBundle JSON），再拉远端（knownVersion = 缓存 version），成功就写回并再发；失败只用缓存；没有缓存也失败时发空表；③ CachedAppConfig(api, store) : AppConfigRepository 同样先缓存后远端（键 app.config）",
       "shell/AppGraph.kt：建 configApi（Mock）、uiStrings、appConfig；v1 的 repos.config（ConfigRepository，StateFlow）改为由 appConfig.config stateIn(appScope) 适配（保留现有 MockConfigRepository 给测试）；App.kt：val overrides by graph.uiStrings.strings(settings.uiLang).collectAsState(emptyMap())，Strings(settings.uiLang, Plugins.strings, overrides) 用 remember(settings.uiLang, overrides)",
       "设置页：feature/profile LanguageMenuSheet.kt 的 LANGUAGES 常量去掉，界面语言 / 讲解语言两页分别用 config.uiLangs / explainLangs（ProfileModel / MeModel 从 repos.config.config 取），显示名 config.langNames[lang] ?: lang；首次启动语言匹配（core/data settings/FirstRunSettings）改为只接受 uiLangs 里的语言",
       "Mock 的 AppConfig.uiLangs 保持 id / en / zh（演示不露泰语）；th 只在单测和截图测试里出现"],
  reqs=["MockConfigApi、CachedUiStrings、CachedAppConfig + AppGraph / App 接线", "语言列表配置化（两处设置页）",
        "单测：缓存优先再远端、远端失败只用缓存、knownVersion 相同不覆盖；Strings(\"th\", tables, overrides) 覆盖键取泰语、缺键回退印尼语；语言列表随 AppConfig 变化",
        "截图：settings_lang_th（AppConfig.uiLangs 含 th 时设置页出现「ไทย」项，选中后首页 Tab 为泰语）"],
  extra_allow=["core/data/src/commonMain/kotlin/com/echinese/core/data/mock/content/MockConfigApi.kt", "shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt", "shell/src/commonMain/kotlin/com/echinese/shell/App.kt", "shell/src/commonTest/**", "shell/src/jvmTest/**",
               "feature/profile/src/commonMain/kotlin/com/echinese/feature/profile/**", "feature/profile/src/commonTest/**", "feature/profile/src/jvmTest/**",
               "core/data/src/commonMain/kotlin/com/echinese/core/data/settings/FirstRunSettings.kt", "core/data/src/commonTest/**", "core/data/src/jvmTest/**"],
  accept=["截图：settings_lang_th", "单测通过；./ci.sh 六项 0"], ui=True)

t(id="Y-02", ms="M13", title="皮肤数据化：AppConfig.skinThemes → Tokens，设置页可选服务端皮肤", module=DS, pkg="tokens", pre=["Y-01"],
  goal="皮肤颜色不再只能写在 Skins.kt：服务端下发 SkinSpec(id, name, colors) 即可成为可选皮肤（或覆盖内置），换国家不发版。",
  ctx=[V5DOC,
       "契约：core/model config/AppConfig.kt SkinSpec(id, name, colors: Map<String,String>)，AppConfig.skinThemes；Palette 字段名就是 colors 的键（brand / brandDark / brandSoft / brandInk / gold / goldDark / goldSoft / flame / blue / blueDark / blueSoft / bg / card / ink / ink2 / muted / line / ok / okDark / okBg / bad / badDark / badBg / exam / exam2 / examSoft / lock / lockDark / lockInk / gridBorder / gridLine / gridPaper / onBrand / scrim）",
       "designsystem tokens：Skins.fromSpec(spec, base = default): Tokens?——解析 #RRGGBB / #AARRGGBB（不合法的键跳过并忽略，整张一个都解析不出返回 null）；Skins.resolve(id, specs): Tokens = specs.firstOrNull { it.id == id }?.let { fromSpec(it) } ?: byId(id)；Skins.available(config): List<Pair<id, 显示名或 null>> = config.skins 里内置或 specs 有的",
       "App.kt：ETheme(tokens = Skins.resolve(settings.skinId, config.skinThemes), …)；ProfileScreen / ProfileSheets 的皮肤选择面板选项来自 Skins.available(config)，显示名：内置用文案键 profile.skin.<id>，服务端皮肤用 SkinSpec.name（空则 id）",
       "Mock：MockConfigApi.appConfig() 的 skins 加 \"sunset\"、skinThemes 加 SkinSpec(\"sunset\", \"Sunset\", brand=#E8702A, brandDark=#C2541A, brandSoft=#FDEBDF, brandInk=#A3461A)，演示里能切到一套「服务端皮肤」"],
  reqs=["fromSpec / resolve / available + App 与设置页接线 + Mock 示例皮肤",
        "单测：合法 / 非法颜色、缺字段沿用 base、未知 id 回默认、覆盖内置 id；截图：skin_sunset（首页或设置页用 sunset 皮肤）"],
  extra_allow=["shell/src/commonMain/kotlin/com/echinese/shell/App.kt", "shell/src/jvmTest/**", "core/data/src/commonMain/kotlin/com/echinese/core/data/mock/content/MockConfigApi.kt",
               "feature/profile/src/commonMain/kotlin/com/echinese/feature/profile/**", "feature/profile/src/commonTest/**", "feature/profile/src/jvmTest/**"],
  accept=["截图：skin_sunset", "单测通过；./ci.sh 六项 0"], ui=True)

t(id="Y-03", ms="M13", title="分享图片卡：周报卡渲染成图分享 + Android 图片分享 / 打开链接", module=PRF, pkg="me", pre=["Y-01"], proto=["v2-P25"],
  goal="周报现在分享的是一段文字；改成分享一张图（周报卡），系统分享面板发到 WhatsApp / LINE / Instagram 等；没有图片分享能力时退回文字。顺带把 Links（打开外部链接）的 Android 实现接上，给后面的「问老师」深链用。",
  ctx=[V5DOC,
       "契约：core/platform api/Platform.kt ShareService.shareImage(width, height, argb: IntArray, text: String?): Boolean（默认 false）；Links.open(url): Boolean；PlatformServices.links",
       "Compose 侧（feature/profile me）：WeeklyShareCard 组合函数——固定 360×450dp（4:5，Instagram 友好），品牌色底，内容：昵称 + 「HSK 3 学习周报 · 第 N 周」、本周提分大字、学习天数 / 分钟 / 学会词、每天分钟柱、底部 eChinese 字样与链接短文案；放在 WeeklyReportScreen 顶部替代 ReportHero（用户看到的就是要分享的卡）；用 rememberGraphicsLayer() + Modifier.drawWithContent { layer.record { this@drawWithContent.drawContent() }; drawLayer(layer) } 记录，点分享时 layer.toImageBitmap() → readPixels(IntArray) → share.shareImage(w, h, px, 分享文本)；返回 false 再退回 shareText；像素读取在协程里做，不阻塞点击",
       "Android（androidApp platform）：AndroidShare.shareImage——Bitmap.createBitmap(argb, w, h, ARGB_8888) → compress PNG 到 cacheDir/share/weekly.png → FileProvider（authority ${applicationId}.files，res/xml/file_paths.xml 指向 cache/share）→ ACTION_SEND image/png + EXTRA_STREAM + EXTRA_TEXT + FLAG_GRANT_READ_URI_PERMISSION → createChooser；新建 AndroidLinks : Links（ACTION_VIEW，捕获 ActivityNotFoundException 返回 false）；MainActivity 的 PlatformServices 加 links = AndroidLinks(this)；AndroidManifest 加 <provider>",
       "Instagram Stories 直达（可选，不做也行）：需要 Facebook App ID，本卡不做，只走系统面板"],
  reqs=["WeeklyShareCard + 记录 / 导出 / 分享接线（失败退回文字）", "AndroidShare.shareImage、AndroidLinks、FileProvider 配置、MainActivity 接线",
        "单测：分享文本与卡片数据映射；shareImage 返回 false 时调用 shareText；截图：weekly_share_card（卡本身）、weekly_report（新版页面）"],
  extra_allow=["androidApp/src/main/kotlin/com/echinese/app/platform/AndroidShare.kt", "androidApp/src/main/kotlin/com/echinese/app/platform/AndroidLinks.kt", "androidApp/src/main/kotlin/com/echinese/app/MainActivity.kt", "androidApp/src/main/AndroidManifest.xml", "androidApp/src/main/res/xml/**", "androidApp/src/test/**"],
  accept=["截图：weekly_share_card、weekly_report", "单测通过；./ci.sh 六项 0；./ci.sh build 全仓（含 androidApp）0"], ui=True)


t(id="Y-04", ms="M13", title="Google 登录：AuthProvider 插件 + Android Credential Manager + idToken 换会话", module=ACC, pkg="login/providers", pre=["W-09"], proto=["v2-P02"],
  goal="登录页加「用 Google 继续」：Android 用 Credential Manager 拿 idToken，交给 AuthApi.exchangeExternal 换会话；没配 GOOGLE_WEB_CLIENT_ID 或设备没有 Play 服务时按钮不显示。Apple（iOS 壳）、Facebook、LINE 以后按同一模式各加一个 Provider。",
  ctx=[V5DOC, "v0.6 重构后的名字：唯一容器 Repositories（core/data api/Repositories.kt），远端接口在 api/Api.kt，AppGraph 的容器字段叫 repos（g.repos），没有 v1 / v2 之分；Mock 放 core/data mock/ 包（不再有 mock/v2）",
       "契约：core/platform api/Platform.kt SocialSignIn { available(provider): Boolean; signIn(provider): SocialCredential? }（SocialCredential(provider, idToken, email?, displayName?)），PlatformServices.social；core/data api/Api.kt AuthApi { exchangeExternal(provider, idToken): Session; registerPushToken(token, platform) }；core/model AuthProvider.enabled（默认 true，false 时登录页不显示）；AuthKind.External 已有，LoginFlow.externalSignIn(provider) 已有",
       "依赖已加（androidApp）：androidx.credentials、credentials-play-services-auth、googleid；BuildConfig.GOOGLE_WEB_CLIENT_ID 来自 local.properties / 环境变量（没有则空串）",
       "feature/account providers：GoogleProvider(social: SocialSignIn, auth: AuthApi) : AuthProvider——type = \"google\"，kind = External，labelKey = account.provider.google（三语：Lanjutkan dengan Google / Continue with Google / 用 Google 继续），icon = \"google\"（EIcons 没有就用通用 \"globe\" 并在报告里说明），enabled = social.available(\"google\")；start：social.signIn(\"google\") 为 null → AuthStep.Failed(account.error.cancelled)，否则 auth.exchangeExternal 成功 → 由 complete 返回 AuthResult.Success(session)（照 LoginFlow.externalSignIn 的调用顺序实现，先读它）",
       "登录页 LoginScreen / LoginFlow：providers.filter { it.enabled }",
       "core/data mock：MockAuthApi : AuthApi——exchangeExternal 返回 Session(userId = \"u-google-<idToken 哈希前 8 位>\", displayName = 凭据里的 email 前缀或 \"Google user\", accessToken = \"mock-google-access\")；registerPushToken 记到一个 list 供测试断言",
       "androidApp platform：AndroidSocialSignIn(activity) : SocialSignIn——available(\"google\") = BuildConfig.GOOGLE_WEB_CLIENT_ID 非空 && GoogleApiAvailability 可用（没有 play-services-base 依赖就只判 client id 非空 + 捕获 NoCredentialException）；signIn：CredentialManager.getCredential(GetCredentialRequest(GetGoogleIdOption(serverClientId = …, filterByAuthorizedAccounts = false)))，GoogleIdTokenCredential.createFrom(data) 取 idToken / id / displayName；GetCredentialCancellationException → null；其他异常 → null 并 crash.report；MainActivity 的 PlatformServices 加 social = AndroidSocialSignIn(this)",
       "shell：AppGraph 建 authApi（Mock）并暴露；Plugins.authProviders 加一行 GoogleProvider(g.platform.social, g.authApi)（只增行）",
       "本机没有 client id：真机上按钮不显示；截图测试用 FakeSocialSignIn(available = true) 让按钮出现"],
  reqs=["GoogleProvider + 登录页按 enabled 过滤 + 三语文案", "MockAuthApi + AppGraph / Plugins 接线", "AndroidSocialSignIn + MainActivity 接线",
        "单测：enabled 跟随 available；取消 → Failed(cancelled)；成功 → Session 来自 exchangeExternal；截图：login_google（按钮出现）"],
  extra_allow=["feature/account/src/commonMain/kotlin/com/echinese/feature/account/login/**", "core/data/src/commonMain/kotlin/com/echinese/core/data/mock/content/MockAuthApi.kt", "core/data/src/commonTest/**",
               "shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt", "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt", "shell/src/commonTest/**",
               "androidApp/src/main/kotlin/com/echinese/app/platform/AndroidSocialSignIn.kt", "androidApp/src/main/kotlin/com/echinese/app/MainActivity.kt", "androidApp/src/test/**"],
  accept=["截图：login_google", "单测通过；./ci.sh 六项 0；./ci.sh build 全仓 0；./ci.sh size 0"], ui=True, register=True)

t(id="Y-05", ms="M13", title="「问老师」深链：首页模块 + 我的页入口 → WhatsApp / LINE（IM 一期）", module=LRN, pkg="home", pre=["W-09"],
  goal="IM 一期不内置聊天：AppConfig.support 有 WhatsApp / LINE 时，学习首页出现「问老师」模块、「我的」页出现「联系老师」行，点了用 Links 打开 wa.me / line.me 深链；没有配置时两处都不出现。",
  ctx=[V5DOC, "v0.6 重构后的名字：唯一容器 Repositories（core/data api/Repositories.kt），远端接口在 api/Api.kt，AppGraph 的容器字段叫 repos（g.repos），没有 v1 / v2 之分；Mock 放 core/data mock/ 包（不再有 mock/v2）",
       "契约：AppConfig.support = SupportContact(whatsapp?, line?, email?)（any 为 true 才显示）；core/platform Links.open(url)（Y-03 已接 Android 实现）；HomeModule 插件接口（照 feature/learn home/DailyQuestModule.kt）；Mock 配置 support.whatsapp = \"+6281234567890\"（Y-01 已加，在 core/data mock/MockConfigApi.kt）",
       "深链：WhatsApp https://wa.me/<去掉 + 和空格的数字>?text=<URL 编码的问候语>；LINE https://line.me/R/ti/p/@<id>；邮箱 mailto:<email>；open 返回 false 时 Toast「没有安装 WhatsApp」(三语)",
       "首页模块 AskTeacherModule(config: ConfigRepository, links: Links) : HomeModule，type = \"ask_teacher\"：一张小卡——头像占位 + 「有问题？问老师」+ 两个按钮（WhatsApp / LINE，按配置显示）；Plugins.homeModules 加一行。注意：v2 学习首页（StudyTab / StudyHomeScreen）以前不渲染 HomeModule（只有已停用的 v1 LearnTab 渲染）——StudyTab 已有 homeModules / config 两个参数，Plugins 已传入 homeModules(g) 与 g.repos.config；本卡在 StudyHomeList 末尾按 config.homeModules 顺序渲染「已注册且在配置里」的模块（Registry 按 type 查找，照 LearnScreen.kt 的 TopHomeModules 写法）；AppConfig 默认 homeModules 已改为只有 ask_teacher",
       "我的页 MeScreen：收藏行下面加「联系老师」MenuRow（icon 用 EIcons 的聊天 / 消息图标），点开底部面板列渠道（复用 designsystem BottomSheet）；文案三语加到 MeStrings / LearnStrings",
       "问候语模板（三语，含学员昵称与当前级别）：\"Halo, saya {0} (HSK {1}) dari eChinese, mau tanya…\""],
  reqs=["AskTeacherModule + Plugins 注册行", "MeScreen 入口 + 渠道面板", "文案三语",
        "单测：深链 URL 构造（号码清洗、URL 编码）；support 为空不显示；截图：home_ask_teacher、me_contact_sheet"],
  extra_allow=["shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt", "feature/learn/src/commonMain/kotlin/com/echinese/feature/learn/study/**", "feature/learn/src/commonTest/**", "feature/learn/src/jvmTest/**", "feature/profile/src/commonMain/kotlin/com/echinese/feature/profile/me/**", "feature/profile/src/commonTest/**", "feature/profile/src/jvmTest/**"],
  accept=["截图：home_ask_teacher、me_contact_sheet", "单测通过；./ci.sh 六项 0"], ui=True, register=True)

t(id="Y-06", ms="M13", title="推送：FCM 接入（手动初始化）、token 登记、前台消息", module=APP, pkg="platform", pre=["Y-04"],
  goal="接 Firebase Cloud Messaging 但不用 google-services 插件：Firebase 参数来自 BuildConfig（local.properties），为空时整个推送关闭；登录后把 token 登记到服务端；前台收到数据消息转成应用内 Toast / 通知。",
  ctx=[V5DOC, "v0.6 重构后的名字：唯一容器 Repositories（core/data api/Repositories.kt），远端接口在 api/Api.kt，AppGraph 的容器字段叫 repos（g.repos），没有 v1 / v2 之分；Mock 放 core/data mock/ 包（不再有 mock/v2）",
       "契约：core/platform PushService { token(): String?; messages: Flow<Map<String,String>>; requestPermission(): Boolean }；AuthApi.registerPushToken(token, platform)；依赖 firebase-messaging 已加；BuildConfig.FIREBASE_PROJECT_ID / FIREBASE_APP_ID / FIREBASE_API_KEY / FIREBASE_SENDER_ID",
       "androidApp platform：FcmPushService(context) : PushService——init 时若四个参数都非空则 FirebaseApp.initializeApp(context, FirebaseOptions.Builder().setProjectId().setApplicationId().setApiKey().setGcmSenderId().build())，否则 enabled = false；token() = enabled 时 FirebaseMessaging.getInstance().token.await()（捕获异常返回 null）；messages = MutableSharedFlow，由 EchineseMessagingService : FirebaseMessagingService 的 onMessageReceived(data) 投递、onNewToken 发到 tokenChanges；requestPermission：Android 13+ 用 ActivityResultContracts.RequestPermission(POST_NOTIFICATIONS)；AndroidManifest 注册 service（intent-filter com.google.firebase.MESSAGING_EVENT）；MainActivity 的 PlatformServices 加 push = FcmPushService(this)",
       "shell AppGraph：appScope 里 combine(account.session, pushTokenChanges) → 有会话且 token 非空时 authApi.registerPushToken(token, \"android\")（去重：同一 token 只登记一次）；platform.push.messages 收到 { \"type\": \"review_due\" | \"weekly_report\" | \"notice\", \"title\", \"body\", \"route\"? } → 前台用 designsystem Toast 显示 title，带 route 的点击后 nav.go(Route 解析)（没有 RouteHandler 就只 Toast）",
       "首页进入后（有会话）调用一次 requestPermission（Android 13+ 弹系统权限框；拒绝不再问）",
       "本机没有 Firebase 参数：所有路径都走 enabled = false；用假 PushService 写 AppGraph 的登记 / 消息单测"],
  reqs=["FcmPushService + MessagingService + Manifest + MainActivity 接线", "AppGraph token 登记与前台消息分发", "权限请求",
        "单测：参数为空时 token() 为 null 且不调用 Firebase；登记去重；消息 → Toast 文案映射"],
  extra_allow=["androidApp/src/main/AndroidManifest.xml", "androidApp/src/main/kotlin/com/echinese/app/MainActivity.kt", "androidApp/src/test/**",
               "shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt", "shell/src/commonMain/kotlin/com/echinese/shell/App.kt", "shell/src/commonTest/**"],
  accept=["单测通过；./ci.sh 六项 0；./ci.sh build 全仓 0；./ci.sh size 0（预算 10 MB）"])


# ---------------- M14 v0.6 重构：彻底合并、按领域命名（docs/sop/12-v1合并方案.md、13-重构目标结构.md） ----------------
WDOC = ("v0.6 重构：在现有代码上合并成一套、按领域命名，行为不变。目标结构见 docs/sop/13-重构目标结构.md（必读），删除依据见 docs/sop/12-v1合并方案.md 第 5 节。"
        "回归基线：现有单测与截图测试；被删页面的测试随页面一起删，其他截图不得出现非预期差异。")

t(id="W-01", ms="M14", title="删除未注册的旧界面与只服务旧路径的插件", module=LRN, pkg="", pre=["Y-03"], registry_edit=True,
  goal="删掉已经没有入口的旧页面、旧 Tab、路径布局与节点插件、旧定级 / 选课页、旧试卷入口，只保留线上在用的一套。删除后编译、测试、截图全绿，线上页面行为不变。",
  ctx=[WDOC,
       "已核对的引用关系（删之前再用编译器确认一遍）：",
       "feature:learn 删：LearnTab.kt、LearnScreen.kt、LearnModel.kt（已从只读清单移除）、layout/（PathLayout）、nodes/（含 kit/）、home/ 的 DailyQuestModule / ReviewDueModule（home 目录若只剩它们就整目录删）、hud/（只被 LearnScreen 用）、courses/（CoursePickerEntry / Model，只被旧路径与旧定级页用）",
       "feature:exam 删：ExamTab.kt、ExamScreen.kt、ExamModel.kt、ExamLogic.kt、ExamPaperRow.kt、placement/（PlacementEntry，旧定级；新流程是 account 的快速测试）、result/（ExamResultScreen，只被旧 ExamEntry 用）；run/ExamEntry.kt 与 run/PaperEntryV2.kt 合并为一个 run/PaperEntry.kt（只保留新试卷路径：交卷写学习记录 → PaperReportRoute；ExamRunScreen 里对 ExamEntry 的引用一并改掉），类名 PaperEntry",
       "feature:practice 删：PracticeTab.kt、PracticeScreen.kt、PracticeModel.kt、PracticeCards.kt、PracticeStrings.kt（先确认文案键没有被 today/ points/ session/ 用到；用到的键挪进对应模块的 Strings）、tools/（PracticeToolsSlot 只被旧 PracticeScreen 用）",
       "feature:profile 删：ProfileTab.kt、ProfileScreen.kt、ProfileModel.kt、ProfileParts.kt、ProfileSheets.kt；仍被「我的」页用的 LanguageMenuSheet、ReminderSheet、DemoLogoutLogic、ConfigLocal、皮肤显示名逻辑保留，若它们引用了被删文件里的东西就把那部分挪进 me/ 或这些文件自身",
       "feature:account 删：goal/GoalEntry.kt（GoalPlanEntry 若用了 goal/ 里的 GoalLogic 等，保留那些文件，只删 Entry）",
       "shell/Plugins.kt：删除 layouts / nodes 两个列表及其注册行、homeModules 里的 DailyQuestModule / ReviewDueModule（列表可以为空）、screens 里的旧 LessonEntry、CoursePickerEntry、ExamEntry、PlacementEntry 行，PaperEntryV2 改为 PaperEntry；LessonRouteEntry 暂不改名（W-04 再统一）；被删页面的文案表注册行一起删",
       "shell/AppGraph.kt 与 App.kt：去掉只被被删代码用到的字段（若有）",
       "路由（core/model route，只读）本卡不改：死路由在 W-03 由 Claude 删"],
  reqs=["按上面删除并修好编译", "被删代码对应的测试一起删；保留代码的测试全过",
        "报告列出：删除的文件清单与行数、挪动的代码、仍引用旧概念但本卡没动的地方（留给 W-04 / W-05）"],
  extra_allow=["feature/exam/src/**", "feature/practice/src/**", "feature/profile/src/**", "feature/account/src/**", "feature/learn/src/**",
               "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt", "shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt", "shell/src/commonMain/kotlin/com/echinese/shell/App.kt", "shell/src/commonTest/**", "shell/src/jvmTest/**"],
  accept=["./ci.sh rules / build / test / lint / scope 全 0；./ci.sh shot :shell W-01 0（整机截图不回退）", "报告里的删除清单"])


t(id="W-04", ms="M14", title="页面与 shell 切到唯一容器：不再引用旧 Repositories", module=LRN, pkg="lesson", pre=["W-01"], registry_edit=True,
  goal="W-03 已把账号、设置、权益、配置、学习事件、查词、播放收进唯一容器（RepositoriesV2 的 account / settings / entitlements / config / strings / events / lookup / play）。本卡让所有页面、Entry、Tab、shell 只用它；两个课时入口合成一个 LessonEntry。做完后除 AppGraph 外没有任何文件 import com.echinese.core.data.api.Repositories。",
  ctx=[WDOC,
       "契约（core/data api/RepositoriesV2.kt，只读）：RepositoriesV2(syllabus, courses, study, speech, demo, play: PlayRepository, events: LearningEvents, lookup: DictionaryRepository, account, settings, entitlements, config: ConfigRepository, strings)；PlayRepository { lesson(playId): Lesson?; paper(paperId): Paper? }（取不到返回 null）。AppGraph 的 g.v2 已是完整容器（暂时由旧容器的实例与桥接填充）",
       "现在仍 import 旧容器的 13 个文件：feature/account login/LoginEntry；feature/commerce unlock/UnlockEntry；feature/exam quick/QuickCheckEntry、QuickCheckLogic、run/PaperEntry；feature/learn lesson/LessonEntry、LessonEntryModel、LessonRouteEntry、V2Completion；feature/practice session/ReviewEntry；shell scan/ScanEntry、ScanFlow（+ ScanFlowTest）",
       "改法：构造参数改收 RepositoriesV2（或其中单个仓库，优先单个——更好测）；repos.courses.lesson(id) → repos.play.lesson(id)（null 时显示现有的错误 / 空态）；repos.papers.paper(id) → repos.play.paper(id)；repos.account / settings / entitlements / config → 容器同名字段；repos.learning.record → repos.events.record；旧 completeNode（路径节点完成）删掉——课进度已经由完成页写学习记录",
       "课时入口：LessonRouteEntry + LessonEntry（旧）合成一个 lesson/LessonEntry.kt（类名 LessonEntry，路由仍是 Route.LessonRoute，播放 id 在 lessonId 字段；W-06 再改成 PlayRoute）；LessonEntryModel、V2Completion 并入或改名为 LessonCompletion（文件名、类名里不出现 V2）",
       "ReviewEntry：现在没有入口（W-01 删了旧练习 Tab）。本卡先切到新容器：repos.learning.practiceLesson(source) 改为 repos.play.lesson(PlayIds 的复习来源)——如果 PlayIds 没有复习来源，就保持调用旧 practiceLesson 但从 g.repos.learning 取（只此一处，报告里写明，W-05 收口）",
       "shell/Plugins.kt：所有 g.repos.xxx 改为 g.v2.xxx；LessonRouteEntry 行改为 LessonEntry；构造签名跟着各 Entry 改；Tab 的 StudyTab(…, g.repos.config) → g.v2.config，MeTab(g.v2, g.repos.account, g.repos.settings, …) → 只传 g.v2 或其字段",
       "不要改 core/data、core/model、engine（只读或属 W-05）；AppGraph 只改 Plugins 需要的暴露字段（如有）"],
  reqs=["13 个文件切到唯一容器；Plugins 全部改用 g.v2", "两个课时入口合并为 LessonEntry；去掉 V2 字样的类名 / 文件名（本卡涉及的）",
        "测试跟着改；行为不变（整机截图与基线一致）",
        "验收：grep -rln 'import com.echinese.core.data.api.Repositories$' feature shell/src/commonMain 只剩 shell/AppGraph.kt"],
  extra_allow=["feature/*/src/**", "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt", "shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt", "shell/src/commonMain/kotlin/com/echinese/shell/scan/**", "shell/src/commonTest/**", "shell/src/jvmTest/**"],
  accept=["./ci.sh rules / build / test / lint / scope 全 0；./ci.sh shot :shell W-04 0（整机截图不回退）", "grep 验收结果贴在报告里"])


t(id="W-05", ms="M14", title="数据层直接实现唯一容器：播放、学习事件、查词、复习不再经过旧仓库", module=DATA, pkg="study", pre=["W-04"], registry_edit=True,
  goal="把唯一容器里现在还靠旧容器填充的字段换成直接实现，做完后 AppGraph 构造 g.v2 不再读 repos（旧容器），旧容器只剩给 W-08 删除。行为不变。",
  ctx=[WDOC,
       "① play（PlayRepository）：新建 study/LessonAssembler.kt + study/PaperAssembler.kt，把 V2PlayBridge.kt（V2CourseBridge 里「播放 id → Lesson」的展开）和 V2PaperBridge.kt（PaperV2 → 播放协议 Paper 的 toV1Paper 转换）的逻辑搬过去，去掉对旧 CourseRepository / PaperRepository 的委托；一个类 ContentPlayRepository(courses: CourseRepositoryV2, syllabus, study, clock) : PlayRepository 实现 lesson(playId) / paper(paperId)；不认识的播放 id 返回 null。复习：PlayIds 加复习来源由 Claude 在契约里做——本卡用现有 PlayIds.items(\"review:due\" | \"review:wrong\", itemIds)：itemIds 从学习记录算（wrong = 最近一次答错且之后没答对的题；due = 掌握状态到期的考点对应的题，算法照 LocalStudyRepository.today() 里复习部分的取题），ReviewEntry 改为先算 itemIds 再 play.lesson(PlayIds.items(...))",
       "② events（LearningEvents）：AttemptBridge 改名 AttemptRecorder，去掉旧 LearningRepository 委托，直接 : LearningEvents，把事件写成 Attempt 交给 study.record（现有转换逻辑不变）；查词 / 加入生词本等非作答事件：add_word 改成 study.setFavorite(考点 id)，其余只丢弃（后端联调时再定上报）",
       "③ lookup（DictionaryRepository）：新建 syllabus/SyllabusLookup.kt : DictionaryRepository——lookup(char)：找 KnowledgePoint.Char（char 相同）给 pinyin / 释义（字考点没有释义时用以该字开头的最短词的释义），words = 含这个字的 Word 考点（最多 6 个，按级别、长度排序）；都没有返回 null",
       "④ 快速测试：删 feature/exam quick/（QuickCheckEntry、QuickCheckLogic 及测试）和 Plugins 注册行；OnboardingGate 里 QuickCheckRoute 分支改为去目标页 GoalRoute(onboarding = true)（新流程：目标 → 课时播放器播快速测试卷 → 结果页，已在 v0.3 真机验证）；App.kt 注释同步",
       "⑤ App.kt 里仍读 graph.repos.settings / account / config 的地方改为 graph.v2；DemoLogoutLogic 的 localProgress.clear() 改为 v2.demo?.clearAll() 或 study 的清空（看现有 DemoDataTools），AppGraph.localProgress 若无人再用就删",
       "⑥ AppGraph：g.v2 改为直接构造（不再 contentRepos.copy(... repos.xxx)）：play = ContentPlayRepository(...)、events = AttemptRecorder(...)、lookup = SyllabusLookup(...)、account / settings / entitlements 直接 new 现在旧容器里用的实现（PersistentAccountRepository、DbSettingsRepository、MockEntitlementRepository，Mock 模式用 Mock 版）、config / strings 不变；LessonRuntime / ExamRuntime 照旧取 g.v2 字段；旧容器 repos 暂时保留（W-08 删），但不能再被 g.v2 引用",
       "数据库与旧仓库实现、Mock 的删除不在本卡（W-08）"],
  reqs=["①–⑥ 全部完成", "单测：ContentPlayRepository（整课 / 单环节 / 今日 / 题组 / 复习 / 试卷 / 未知 id）、AttemptRecorder（作答 → Attempt、add_word → 收藏）、SyllabusLookup（字、无字考点、无结果）、复习取题（due / wrong）",
        "整机截图与基线一致；报告写明旧容器 repos 剩下谁在用（应只剩 AppGraph 自身构造与测试）"],
  extra_allow=["core/data/src/**", "core/data/mock/**", "feature/*/src/**", "shell/src/**"],
  accept=["./ci.sh rules / build / test / lint / scope 全 0；./ci.sh shot :shell W-05 0"], ui=False)

t(id="W-08", ms="M14", title="删除旧容器与旧仓库实现、旧表（加迁移）、旧 Mock", module=DATA, pkg="", pre=["W-05"], registry_edit=True,
  goal="W-05 之后旧容器 Repositories 已无人用。本卡删掉它和只服务它的接口、实现、Mock、数据库表，并为已安装的设备写迁移。",
  ctx=[WDOC,
       "删除接口（core/data api/Repositories.kt 只读，本卡显式允许）：data class Repositories、CourseRepository、PaperRepository、旧 LearningRepository（LearningEvents 保留，移到 RepositoriesV2.kt 已有）、DownloadRepository；保留并移动到 RepositoriesV2.kt：AccountRepository、SettingsRepository、EntitlementRepository、RedeemResult、ConfigRepository、DictionaryRepository；Repositories.kt 删空后删除文件",
       "删除实现：content/CachedCourseRepository、CachedPaperRepository；progress/OverlayCourseRepository、DbLocalProgress（及 LocalProgress 接口若无人用）；learning/DbLearningRepository、LocalPractice、同步相关（MockSyncApi 等，若只服务旧事件）；study/V2PlayBridge.kt、V2PaperBridge.kt（逻辑已在 W-05 搬到 Assembler）；mock/MockContent.kt（旧课程 / 试卷 / 词典 Mock）、MockRemote.kt、MockLocalProgress、mockRepositories / demoRepositories；DownloadsRoute 若无页面就删（core/model route 只读，本卡显式允许）",
       "数据库（sqldelight）：删除 ContentBlob.sq（若只缓存旧课程 / 试卷）、Download.sq、LearningEvent.sq、Outbox.sq（若只同步旧事件）、ProgressOverlay.sq；新增迁移 2.sqm（DROP TABLE IF EXISTS 对应表）；Kv.sq、Attempt.sq、License.sq（若仍用于权益）保留。先确认每张表的使用者再删",
       "Mock 生成（core/data build.gradle.kts 的 generateMockJson，只读——不要改；Claude 会在 W-06 改成只编 core/data/mock）：本卡不动构建脚本",
       "测试：删除只测旧实现的测试；MockRepositoriesTest 等改为测新容器或删除",
       "AppGraph 删 repos 字段与旧装配；shell 测试里 mockRepositories(...) 的用法改为新容器",
       "W-05 评审补充：App.kt 新手引导用 AppGraph.localProgress（旧本机进度）判断「是否已开始学习」——改为看学习记录：study.goal() 非空或已有作答即视为老用户；然后删 localProgress / LocalProgress / DbLocalProgress / MockLocalProgress；feature/account demo/QuickCheckLoginGate.kt 已无引用，一并删除"],
  reqs=["删除并修好编译", "迁移：旧版本库升级后应用正常启动、学习记录（Attempt / kv）还在——写一个 sqldelight 迁移测试或 JVM 驱动的升级测试",
        "验收：grep -rn 'data class Repositories\\b\\|CourseRepository\\b\\|PaperRepository\\b\\|DbLearningRepository\\|OverlayCourseRepository' --include='*.kt' 只剩 CourseRepositoryV2 相关命中；报告列删除清单与行数"],
  extra_allow=["core/data/src/**", "core/data/mock/**", "core/data/src/commonMain/kotlin/com/echinese/core/data/api/Repositories.kt", "core/data/src/commonMain/kotlin/com/echinese/core/data/api/RepositoriesV2.kt",
               "core/model/src/commonMain/kotlin/com/echinese/core/model/route/Route.kt", "feature/*/src/**", "shell/src/**", "androidApp/src/main/kotlin/**"],
  accept=["./ci.sh rules / build / test / lint / scope / size 全 0；./ci.sh shot :shell W-08 0"])


t(id="W-09", ms="M14", title="收尾清理：引擎测试夹具、兼容壳、无人使用的旧模型 / 接口 / 路由", module=DATA, pkg="", pre=["W-08"], registry_edit=True,
  goal="W-08 为了不越界保留了几处兼容壳；另外 core:model 里还有只服务旧路径的模型。本卡全部清掉，为 Claude 的改名（W-06）留一个干净的底子。行为不变。",
  ctx=[WDOC,
       "① 引擎测试夹具：engine/exam commonTest session/ExamFixtures.kt 改用 core/data mock/ProtocolSamples.kt 的 samplePaper(...)；engine/lesson 与 engine/exam 的测试（LessonSessionTest、LessonExitShotTest、LessonScreenShotTest、FeedbackUiTest、LessonComboShotTest、LessonSectionsShotTest、Q05FeedbackShotTest、LessonAiShotTest）以及 feature/exam jvmTest（ExamRunShotTest、AnswerSheetShotTest）、feature/profile MeTestFixtures 里的 MockLearningRepository / mockRepositories(...) 改为测试内的小 fake（RecordingEvents : LearningEvents 记录事件即可）；然后删除 core/data 的 mockRepositories 兼容壳与 MockLearningRepository、MockContainerTest 里只测兼容壳的部分",
       "② core/data api/Remote.kt（ContentApi / SyncApi / SyncAck 已无实现与使用者）删除",
       "③ core:model 旧模型删除（先用编译器确认无正式引用，测试引用随测试一起改或删）：content/Course.kt（Subject / Course / Node / NodeTree / NodeListSerializer）、content/NodeState.kt；learning/Learning.kt 里的 ItemRef、ReviewQueue、ProgressSnapshot、TodayPlan、TodayPart（LearningEvent、EventContext 保留）；exam/Paper.kt 里的 PaperSummary、PlacementOutcome（Paper / Section / Group / PaperScoring 是考试播放协议，保留）",
       "④ 路由：CoursePickerRoute、DownloadsRoute（若还在）——只被测试当作随便一个路由用的，测试改用现役路由（如 PointsRoute / ScoreRoute）后删除；AiChatRoute 与 core/data ai/AiAdvice（旧 AI Tab 的建议卡）若正式代码无人用就一起删（课时内「问 AI」用的 AiService / LessonAi 保留）",
       "⑤ License.sq：确认无正式使用者后删除并在 2.sqm 之后新增 3.sqm DROP TABLE IF EXISTS license（或其真实表名）；若权益实现准备用它就保留并在报告说明"],
  reqs=["①–⑤", "报告列删除清单与行数；grep 验收：mockRepositories、MockLearningRepository、NodeTree、ReviewQueue、PlacementOutcome、CoursePickerRoute 全仓 0 命中"],
  extra_allow=["core/data/src/**", "core/model/src/**", "engine/*/src/commonTest/**", "engine/*/src/jvmTest/**", "feature/*/src/**", "shell/src/**"],
  accept=["./ci.sh rules / build / test / lint / scope 全 0；./ci.sh shot :shell W-09 0"])


t(id="Z-10", ms="M13", title="B-24 点字查词：组词不列字本身", module=DATA, pkg="syllabus", pre=["W-09"],
  goal="查「菜」时组词第一项是「菜」本身。SyllabusLookup（core/data syllabus/SyllabusLookup.kt）组词排除与查询字完全相同的词考点。",
  ctx=[V5DOC, "改法：words 过滤掉 hanzi == char 的 Word；若该单字词有释义而字考点没有，仍用它做字的释义（现有逻辑不变）"],
  reqs=["过滤 + 单测（查「菜」组词不含「菜」、含「菜单」「点菜」）"],
  accept=["单测通过；./ci.sh 六项 0"])


# ---------------- M15 平台与细节（后端联调前可做的事；按 sop/11 第 9 节写卡：精确路径、契约先补） ----------------
APPMAIN = "androidApp/src/main/"
PDOC = ("现在的名字：唯一容器 Repositories（core/data api/Repositories.kt），AppGraph 字段 repos；平台能力接口在 core/platform api/Platform.kt。"
        "遇到卡的限制只能绕路时停下报告（preamble 第 5 条）。")

t(id="Z-11", ms="M15", title="接入腾讯 Bugly 崩溃上报（Android 壳）", module=APP, pkg="platform", pre=["Y-06"],
  goal="崩溃与已捕获异常上报到腾讯 Bugly；BUGLY_APP_ID 为空（本机开发、演示包没配）时不初始化，只保留现有的本地崩溃记录。属于 Android 壳（第三方 SDK 只能在 androidApp，规则 R6），业务代码通过 core/platform 的 CrashReporter 接口使用，不感知 Bugly。",
  ctx=[PDOC,
       "契约与依赖已由 Claude 加好：com.tencent.bugly:crashreport:4.1.9.7（libs.tencent.bugly，已在 androidApp 依赖）、BuildConfig.BUGLY_APP_ID（local.properties / 环境变量，空串表示不启用）、androidApp/proguard-rules.pro 的 Bugly 规则、ABI 只打 arm64-v8a / armeabi-v7a / x86_64。不要再改构建脚本",
       "接口（只读）：CrashReporter { record(t, context); breadcrumb(message); setUser(id) }",
       "实现：① 新建 EchineseApp : Application（androidApp/src/main/kotlin/com/echinese/app/EchineseApp.kt），onCreate 里尽早初始化：BUGLY_APP_ID 非空时 CrashReport.initCrashReport(context, appId, BuildConfig.DEBUG, UserStrategy(context).apply { appVersion = versionName; appChannel = if (DEBUG) \"dev\" else \"release\"; isUploadProcess = 仅主进程 })；AndroidManifest 的 <application> 加 android:name=\".EchineseApp\"",
       "② 新建 BuglyCrashReporter(local: AndroidCrashReporter, enabled: Boolean) : CrashReporter——record：本地照写 + enabled 时 context 逐项 CrashReport.putUserData（键只用字母数字，最多 50 个）后 CrashReport.postCatchedException(t)；breadcrumb：本地照写 + enabled 时 CrashReport.setUserSceneTag 不用，用 putUserData(\"last_step\", message 截断 200)；setUser：本地照写 + CrashReport.setUserId(id ?: \"guest\")",
       "③ MainActivity 的 PlatformServices.crash 换成 BuglyCrashReporter(AndroidCrashReporter(this), enabled = BuildConfig.BUGLY_APP_ID.isNotBlank())；AppGraph（shell）里在会话变化时调用 platform.crash.setUser(session?.userId)——若已有就不动，没有就加（shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt 已列入允许）",
       "④ 隐私：不要上报手机号、验证码、token；putUserData 的值里出现这些键名（phone / code / token）时丢弃",
       "⑤ 调试入口：debug 包「我的 → 演示专区」不改；如需验证，用 adb 触发：本卡不加测试崩溃按钮"],
  reqs=["①–④", "单测（androidApp/src/test）：BuglyCrashReporter 在 enabled = false 时不调用 Bugly（用可替换的上报函数接口包一层，单测注入假实现）；敏感键过滤；userId 为空时写 guest"],
  extra_allow=[APPMAIN+"kotlin/com/echinese/app/EchineseApp.kt", APPMAIN+"kotlin/com/echinese/app/MainActivity.kt", APPMAIN+"kotlin/com/echinese/app/platform/**", APPMAIN+"AndroidManifest.xml", "androidApp/src/test/**",
               "shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt", "shell/src/commonTest/**"],
  accept=["./ci.sh rules / build / test / lint / scope / size 全 0（size 预算 10 MB）", "报告写明：BUGLY_APP_ID 为空时启动日志里没有 Bugly 初始化"])

t(id="Z-12", ms="M15", title="首次启动皮肤取 AppConfig.defaultSkin（需求池 22）", module=DATA, pkg="settings", pre=["Y-06"],
  goal="首次启动（本机没保存过设置）时皮肤用服务端配置的 defaultSkin，而不是固定 jade；保存过设置后以本机为准。换国家默认皮肤不发版。",
  ctx=[PDOC,
       "core/data settings/FirstRunSettings.kt 的 firstRunSettings(languageTag, base, uiLangs)：加参数 defaultSkin: String = AppConfig().defaultSkin，返回 base.copy(..., skinId = defaultSkin)；DbSettingsRepository 与 AppGraph 里调用 firstRunSettings 的地方把 AppConfig 的 defaultSkin 传进去（AppGraph 用缓存里的 AppConfig：repos.config.config.value）",
       "若 defaultSkin 既不是内置皮肤也不在 skinThemes 里，Skins.resolve 会回默认皮肤（已有），这里不用判断",
       "评审第 1 轮更正（B 类，卡的取数方式不对）：AppGraph 构造时 repos 还没赋值、appConfigState 的初值是内置 AppConfig()，读不到缓存。改为方案 a：core/data config/CachedAppConfig.kt 暴露构造时已同步从 kv 读出的值 val cached: AppConfig（get() = current.value）；AppGraph 里 appConfigState 的初值用 appConfig.cached（appConfig 的声明类型改成 CachedAppConfig 或在 AppGraph 里保留一个 CachedAppConfig 引用），settingsRepository 构造时用 appConfig.cached.defaultSkin。首次安装没有缓存时仍是内置默认（jade），第二次启动起用服务端值——这是预期"],
  reqs=["改 firstRunSettings 与两处调用", "单测：首次启动取 defaultSkin；已保存设置不被覆盖"],
  extra_allow=["core/data/src/commonMain/kotlin/com/echinese/core/data/settings/**", "core/data/src/commonMain/kotlin/com/echinese/core/data/config/CachedAppConfig.kt", "core/data/src/commonTest/**", "shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt", "shell/src/commonTest/**"],
  accept=["单测通过；./ci.sh 六项 0"])

t(id="Z-13", ms="M15", title="推送消息可点击：带 route 的前台推送点了跳转（需求池 24）", module=DS, pkg="components/overlay", pre=["Y-06"],
  goal="前台推送现在只显示一条 Toast；消息带 route（如 echinese://lesson/...、/points/...）时，点 Toast 跳到对应页面。",
  ctx=[PDOC,
       "designsystem components/overlay/Toast.kt：加可选参数 onClick: (() -> Unit)? = null；为 null 时行为与现在完全一样（不拦截下面的点击）；不为 null 时只有提示条本身可点（Box 的 clickable 只加在深色条上，不加在整屏），点后先 onClick 再 onDismiss；文案由调用方传",
       "shell App.kt：前台推送 Toast 处（pushToast）传 onClick = toast.route?.let { r -> { graph.links.route(r)?.let(graph.nav::go) } }（LinkRouter.route 已有；解析不了就不传 onClick）；PushMessage.route 已由 Y-06 解析",
       "可点的提示条右侧加一个小箭头图标（EIcons 的 ChevR），提示可点",
       "评审第 1 轮更正（B 类）：AppGraph 构造 PushToast 时丢了 route——PushToast 加 val route: String? = null，collector 传 message.route（AppGraph.kt 已加入允许路径）"],
  reqs=["Toast onClick + App 接线", "截图：toast_clickable（designsystem 截图测试）；单测：route 解析失败时不可点"],
  extra_allow=["shell/src/commonMain/kotlin/com/echinese/shell/App.kt", "shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt", "shell/src/commonTest/**", "shell/src/jvmTest/**"],
  accept=["截图：toast_clickable", "./ci.sh 六项 0"], ui=True)

t(id="Z-14", ms="M15", title="LINE 图标（问老师 / 联系老师面板）", module=DS, pkg="icons", pre=["Y-06"],
  goal="「问老师」卡和「我的 → 联系老师」面板的 LINE 按钮现在借用 WhatsApp 图标。新增单色 LINE 图标（与现有线性图标同风格：24dp 视框、描边、圆角端点），两处换上。",
  ctx=[PDOC,
       "图标写在 core/designsystem icons/（照 LineIcons4.kt 里 IconWhatsApp 的写法，用 IconBuilder），EIcons 里加 val Line；不要用 LINE 官方带底色的商标图，只画对话气泡里写 LINE 字样的单色线稿（品牌合规：单色、不变形）",
       "替换：feature/learn home/AskTeacherModule（或其所在文件）里 LINE 按钮的图标；feature/profile me/MeContactSheet.kt 的 channelIcon(LINE) 由 EIcons.Wa 改为 EIcons.Line",
       "图标画廊（designsystem 截图测试里的图标总览）若有列表，把 Line 加进去"],
  reqs=["图标 + 两处替换", "截图：icon_line（designsystem）、home_ask_teacher、me_contact_sheet 重录"],
  extra_allow=["feature/learn/src/commonMain/kotlin/com/echinese/feature/learn/home/**", "feature/learn/src/jvmTest/**", "feature/profile/src/commonMain/kotlin/com/echinese/feature/profile/me/MeContactSheet.kt", "feature/profile/src/jvmTest/**"],
  accept=["截图：icon_line、home_ask_teacher、me_contact_sheet", "./ci.sh 六项 0"], ui=True)


t(id="Z-15", ms="M15", title="「我的」页恢复「退出登录」（W-01 回归）", module=PRF, pkg="me", pre=["Z-14"],
  goal="退出登录的入口原来在旧设置页 ProfileScreen，W-01 删旧页面时一起没了，现在 App 里无法退出账户。在「我的」页底部加回「退出登录」。",
  ctx=[PDOC,
       "已核对的数据链路（Claude 派卡前在代码里走过）：退出逻辑还在 feature/profile DemoLogoutLogic.kt——isDemoAccount(session)、signOutDemo(demo, account, saveProgress)；MeTab 构造已收 repos（含 repos.demo）和 account；文案键已在 ProfileStrings：profile.logout（退出登录）、profile.logout.demo.title / message / save / discard / cancel，三语齐全，直接用",
       "退出后的去向：shell App.kt 在 requireLogin 且 session == null 时自动显示登录页（gated），不需要页面自己跳；页面只需在 signOut 后调用 nav.replaceAll(\"learn\") 清掉各 Tab 的返回栈，避免重新登录后回到旧页面",
       "界面：MeScreen 菜单（学习提醒那组）下面、演示专区上面，加一行红字的「退出登录」（designsystem 的 MenuRow 或 OutlineButton，文字色用 tokens 的 bad）；没有会话时不显示",
       "点击：演示账号 → 底部面板（designsystem BottomSheet）：标题、说明、两个按钮「保存进度并退出」「不保存，清空进度」+ 取消；其他账号 → 确认面板一个按钮「退出登录」+ 取消（文案复用 profile.logout 与 profile.logout.demo.cancel，不新增键）",
       "MeScreen.kt 已 389 行（上限 400）：面板和按钮写在新文件 me/MeLogout.kt，MeScreen 只加一行调用；MeTab 把 account 与 repos.demo 传进去并在协程里执行 signOutDemo / account.signOut"],
  reqs=["入口 + 两种面板 + 退出后清栈", "单测：演示账号选保存 → 只 signOut；选清空 → clearAll 后 signOut；普通账号直接 signOut；无会话不显示入口",
        "截图：me_logout_row、me_logout_demo_sheet"],
  extra_allow=["feature/profile/src/commonMain/kotlin/com/echinese/feature/profile/DemoLogoutLogic.kt", "feature/profile/src/commonTest/**", "feature/profile/src/jvmTest/**"],
  accept=["截图：me_logout_row、me_logout_demo_sheet", "./ci.sh 六项 0"], ui=True)


# ---------------- M16 产品革新：学 / 练 / 考（docs/sop/16-产品革新-学练考.md，11-29 产品负责人：「可以先这么修改，问卷加上，3 类人不同内容、底层模块一样、后端按人群给课程」） ----------------
RVDOC = ("产品革新（sop/16，必读第 2、3、7 节）：Tab 改为 学习 / 口语 / 探索 / 考试 / 我的；一件事只在一个地方——分数只在考试，复习进学习路径，"
         "词汇 / 拼音 / 汉字在探索，题型练习在考试；三类学习目的（考级 exam / 职场 work / 华裔 heritage）共用底层模块，由后端按目的给不同课程。"
         "契约已由 Claude 加好：Goal.purposes + Purpose（core/model study/Plan.kt）、CourseSummary.track、CourseRepository.courseForLevel(level, purpose)、"
         "Word.topicIds、AppConfig.tabs / tabsByPurpose。遇到卡的限制只能绕路时停下报告（preamble 第 5 条）。")

t(id="RV-01", ms="M16", title="首次问卷：学习目的（最多 3 项）→ 目标；按目的取课程与 Tab 顺序", module=ACC, pkg="onboard", pre=["Z-15"], registry_edit=True,
  goal="引导第一步问「为什么学中文？」（考级 / 留学、职场、华裔家庭，最多选 3 项，第一项为主），存进 Goal.purposes；之后的课程选择、学习首页、Tab 顺序都按主目的走。",
  ctx=[RVDOC,
       "已核对的数据链路：目标页 feature/account onboard/GoalPlanEntry → GoalPlanScreen → OnboardModel.save → repos.study.setGoal(Goal)；Goal 已有 purposes 字段。课程：所有页面用 repos.courses.courseForLevel(level) 取课（OnboardModel:62/73、StudyHomeModel:132、PrepModel:145、DrillsModel:155、ScoreModel:71、PaperReportModel:156、PracticeHomeModel:118、PointsModel:79/121、PointDetailModel:118）——本卡把它们都改成 courseForLevel(goal.level, Purpose.primary(goal.purposes))（goal 在这些 Model 里都已取到，没有 goal 的地方传 Purpose.EXAM）。Tab：shell App.kt:74 planTabs(registered, config.tabs, session)——改为 config.tabsByPurpose[Purpose.primary(goal?.purposes ?: emptyList())] ?: config.tabs（goal 在 App.kt:64 studyGoal 已有）",
       "问卷页：新建 onboard/PurposeScreen.kt + PurposeEntry（路由 Route.GoalRoute(onboarding = true) 的第一步，不新增路由：GoalPlanScreen 顶部加步骤状态 step = purpose | goal，先显示问卷再显示目标；进度条 2 段）。三张卡片（图标 + 标题 + 一句说明），可多选最多 3，选第 4 个时提示；「继续」在没选时不可点。文案三语加到 OnboardStrings（onboard.purpose.title / subtitle / exam / exam_hint / work / work_hint / heritage / heritage_hint / limit）",
       "「我的」页：目标行下面加「学习目的」行（显示主目的），点开同一个问卷（底部面板或复用页面），保存后 setGoal(goal.copy(purposes = …))",
       "Mock 内容：core/data/mock/content/courses.json 现有 hsk3（track 空 = 通用）。本卡给它加 track: \"exam\"，并新增两门演示课 hsk3-work（track work，标题「HSK 3 职场中文」）、hsk3-heritage（track heritage，标题「HSK 3 华裔读写」），先复用 hsk3 的大纲文件（course-hsk3-work.json / course-hsk3-heritage.json 拷贝 course-hsk3.json，只改 id 与 title，课 id 不变）——真实差异化内容由后端 / 内容团队提供",
       "老用户（goal.purposes 为空）：按 exam 处理，不强制补问卷；学习首页顶部给一个一次性提示「选择学习目的，获得更合适的课程」→ 问卷"],
  reqs=["问卷 + 目标两步、「我的」里修改目的", "所有 courseForLevel 调用传主目的；Tab 顺序按目的", "Mock 三门课",
        "单测：Purpose.primary；问卷最多 3 项；courseForLevel 按 track 选课与回退；tabsByPurpose 选择",
        "截图：onboard_purpose（中文、印尼语各一张）、me_purpose_row"],
  extra_allow=["feature/account/src/**", "feature/learn/src/**", "feature/exam/src/**", "feature/practice/src/**", "feature/profile/src/**",
               "shell/src/commonMain/kotlin/com/echinese/shell/App.kt", "shell/src/commonTest/**", "shell/src/jvmTest/**", "core/data/mock/content/**", "core/data/src/commonTest/**"],
  accept=["截图：onboard_purpose_zh、onboard_purpose_id、me_purpose_row", "./ci.sh 六项 0"], ui=True)

t(id="RV-02", ms="M16", title="新 Tab「探索」：词汇（考纲，按级别 → 主题组，带进度）/ 拼音 / 汉字", module=PRA, pkg="explore", pre=["RV-01"], registry_edit=True,
  goal="照 Chinesia 的 Explore：顶部三个子页「词汇 / 拼音 / 汉字」。词汇来自 HSK 考纲（已定），按级别 → 主题组（Word.topicIds → Topic），每组显示已掌握 / 总数，点组进词列表，点词进词条（现有 PointRoute）。拼音：恢复 W-01 删掉的拼音表（git 历史 d75c1ed 的 feature/practice tools/pinyin/ 三个文件，按现在的名字搬回 explore/pinyin/）。汉字：按级别的字表（KnowledgePoint.Char），点字进字详情（已有笔顺卡）。",
  ctx=[RVDOC,
       "数据：repos.syllabus.points(level, PointKind.WORD / CHAR / TOPIC)、repos.study.knowledgeStates()（掌握状态，已有 pointStatus 逻辑在 practice points/PointsDomain.kt，可复用）；词没有 topicIds 时归入「其他」组（文案键 explore.words.other）",
       "页头：级别切换（⇄，默认目标级别，可切 1–9 中有数据的级别）+ 本级进度「已掌握 x / 总 y」；Tab 图标用 EIcons 的 Book（没有就选最接近的并在报告说明）",
       "注册：shell Plugins.tabs 加 ExploreTab(g.repos, g.platform.audio)，type = \"explore\"（AppConfig 默认已含）；PinyinChartEntry 作为 ScreenEntry 不需要——拼音是子页，不是独立页面",
       "Mock：core/data/mock/content/points-hsk3.json 现有 3 个 Topic（T-3-自我介绍 等）；给 HSK 3 的 13 个词按语义补 topicIds（吃饭 / 购物 / 交通 / 自我介绍；没有的 Topic 在文件里补，id 形如 T-3-xxx，三语标题）",
       "文案表 ExploreStrings（prefix explore.），三语；注册行加到 Plugins.strings"],
  reqs=["ExploreTab + 三个子页 + 词汇分组与进度 + 拼音表搬回 + 汉字表", "Mock topicIds", "单测：分组（含「其他」）、进度计数、级别切换", "截图：explore_words、explore_words_group、explore_pinyin、explore_hanzi"],
  extra_allow=["feature/practice/src/**", "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt", "shell/src/jvmTest/**", "core/data/mock/content/points-hsk3.json", "core/data/src/commonTest/**", "core/data/src/jvmTest/**"],
  accept=["截图：explore_words、explore_words_group、explore_pinyin、explore_hanzi", "./ci.sh 六项 0"], ui=True)

t(id="RV-03", ms="M16", title="新 Tab「口语」：跟读与情景对话（按话题），AI 自由对话预留入口", module=LRN, pkg="speak", pre=["RV-01"], registry_edit=True,
  goal="照 Chinesia 的 AI Talk：顶部一张卡「AI 陪练」两个按钮（自由对话 / 情景对话）；下面按话题分组的情景对话列表（Teaching：话题 1 自我介绍 → 打招呼、介绍国籍……），按级别筛选。一期：情景对话 = 课里的对话课文 + 跟读（复用课时播放器，播放 id 用 PlayIds.lesson(lessonId, \"dialogue\")）；AI 自由对话按钮显示「即将上线」（AiService 接好后再开）。",
  ctx=[RVDOC,
       "数据：话题 = KnowledgePoint.Topic（repos.syllabus.points(level, TOPIC)）；话题下的对话 = 课程大纲里 dialogue 环节所属的课（CourseOutline → 单元 CourseUnit.topicIds（已有字段）→ 该单元里 sections 含 kind = dialogue 的课；单元没有 topicIds 时用单元标题当话题）",
       "点对话 → nav.go(Route.LessonRoute(courseId, PlayIds.NODE, PlayIds.lesson(lessonId, \"dialogue\")))（与课页环节入口同一种写法，见 feature/learn lessonpage/CourseLessonEntry.kt:41）",
       "AI 卡：两个按钮；自由对话 → Toast「即将上线」；情景对话 → 滚到列表",
       "注册：Plugins.tabs 加 SpeakTab(g.repos, g.platform.clock)，type = \"speak\"；文案 SpeakStrings（prefix speak.）三语"],
  reqs=["SpeakTab + 话题分组列表 + 级别筛选 + AI 卡", "单测：话题分组；截图：speak_home"],
  extra_allow=["feature/learn/src/**", "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt", "shell/src/jvmTest/**"],
  accept=["截图：speak_home", "./ci.sh 六项 0"], ui=True)

t(id="RV-04", ms="M16", title="学习首页：去掉分数大卡；复习进入学习主线；课显示环节图标", module=LRN, pkg="study", pre=["RV-02", "RV-03"], registry_edit=True,
  goal="学习首页只回答「下一步学什么」：顶部「级别 · 单元 ⇄」头（同 Chinesia）；「继续学习」；「今天」（复习 + 新课 + 题型练习三段，第三段只在考级目的且考期 8 周内出现）；单元课列表，**每课一行显示环节图标**（课文 / 生词 / 语法 / 练习 / 小测，已完成的变实心），复习作为单元末尾的一个节点（到期 + 错题合计 > 0 时显示「复习 n 题」）。分数大卡删掉，换成顶部一个小入口「预计 145 分 ›」→ 考试 Tab 的分数页。",
  ctx=[RVDOC,
       "现状：StudyHomeScreen.StudyHomeList 依次是 GoalBar、ScoreCard、TodayCard、ContinueCard、UnitCard、home-modules（feature/learn study/StudyHomeScreen.kt:108-131）；ScoreCard 在 StudyScoreTodayCards.kt",
       "复习节点：数据用现有 ReviewItemSource（core/data study/ContentPlayRepository.kt 的 itemIds(\"due\" | \"wrong\")，ReviewEntry 已在用）；接线：StudyTab 构造加参数 reviewItems: ReviewItemSource，shell Plugins.kt 里 StudyTab 注册行改为传 g.reviewItems（本卡允许改这一行）；点了 → Route.ReviewRoute(\"due\")（ReviewEntry 已注册）",
       "环节图标：LessonOutline.sections 的 kind → EIcons（与课页 CourseLessonScreen 的环节图标同一套，抽一个共享函数放 study/ 里，不要跨包引用 lessonpage 的私有函数——需要时把那个函数改成 internal 并挪到 study/ 或 learn 根包）",
       "今天的第三段：TodayPlan 已有 drill 段；按 Purpose.primary(goal.purposes) != exam 或考期 > 8 周时在客户端过滤掉（后端以后按目的下发）"],
  reqs=["按上述改 StudyHomeList", "单测：第三段出现条件；复习节点显示条件", "截图：study_home（考级）、study_home_work（职场：无题型段）"],
  extra_allow=["feature/learn/src/**", "shell/src/jvmTest/**", "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt"],
  accept=["截图：study_home、study_home_work", "./ci.sh 六项 0"], ui=True)

t(id="RV-05", ms="M16", title="去掉「练习」Tab；考试 Tab 只管分数、题型练习、模考", module=EXF, pkg="prep", pre=["RV-04"], registry_edit=True,
  goal="练习 Tab 的内容都有了新位置（今天 → 学习首页；复习 → 学习路径；知识库 / 收藏 → 探索与我的；词条页保留），本卡把它从注册表删掉；考试 Tab 去掉「最快提分 → 加入今天」和「考纲覆盖」（覆盖率属于学习进度，放到探索页头），只留：预计分数与分项、题型练习（按听 / 读 / 写分组）、模拟考试与报告；模考报告的「把这些加入今天」删掉（失分考点已自动进复习）。",
  ctx=[RVDOC,
       "PracticeHomeTab 的注册行已在 RV-03 删除（不用再动）；Plugins.kt 里若还有 PracticeStrings 等只给练习 Tab 用的注册行一并删；feature/practice today/ 包里只被练习 Tab 用的文件删掉（PracticeHomeTab / Screen / Model / Strings 及测试）；points/（知识库、词条、收藏）保留——收藏入口在「我的」已有，词条从探索进",
       "考试：feature/exam prep/PrepHomeScreen.kt 删 coverage 与 suggestion 两段、PrepPracticeCards 里对应卡片；PaperReportScreen 删「加入今天」按钮与 PaperReportModel 里的 weak 播放 id",
       "AppConfig 默认 tabs 里的 practice 由 Claude 在合并后删除（契约），本卡不动 core/model"],
  reqs=["删练习 Tab 与只属于它的代码", "考试页与报告页精简", "单测 / 截图随之更新：prep_home、paper_report"],
  extra_allow=["feature/practice/src/**", "feature/exam/src/**", "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt", "shell/src/commonTest/**", "shell/src/jvmTest/**"],
  accept=["截图：prep_home、paper_report", "./ci.sh 六项 0"], ui=True)

# ---------------- 统一调整 ----------------

# ---------------- M17 产品设计 v1（docs/sop/19、20） ----------------
PDDOC = ("产品设计 v1：docs/sop/19-产品设计-v1.html（必读，视觉数值以其中 CSS 为准，px = dp；手机线框里的结构就是验收标准），"
         "实施计划 docs/sop/20-产品设计v1-实施计划.md。四个 Tab：学习（课程表）/ 书房（积累 · 资料 · 训练）/ 探索（AI + 内容流）/ 我的（学习足迹 + 设置）。"
         "调性：严肃的教材感，纸、墨绿、朱红印章；不用吉祥物、庆祝动画；AI 内容一律用 AI 蓝紫卡片。遇到卡的限制只能绕路时停下报告（preamble 第 5 条）。")
DSC = "core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/"
t(id="A-1", ms="M17", title="设计系统：纸墨组件（书、书架、书桌、印章、AI 卡片、下一步卡、设置行、离线横幅）", module=DS, pkg="components/shelf",
  goal="按 sop/19 第 02 节做出新视觉的基础组件，供后面所有页面复用；组件画廊截图作为验收基准。",
  ctx=[PDDOC,
       "契约已由 Claude 加好：Palette 新字段 ai / aiSoft / shelf / coverRed / coverGreen / coverInk / coverOchre / onCover（tokens/Tokens.kt）；新皮肤 Skins.paper（本卡合并后 Claude 再把它设为默认）；TextStyles.SerifDisplay / SerifTitle / SerifSmall，Hanzi* 改为宋体（components/text/EText.kt）。本卡不改这些文件",
       "设置页的皮肤名用 ProfileStrings 的 profile.skin.<id>；本卡补上 profile.skin.paper（三语：id「Kertas & tinta」/ en「Paper & ink」/ zh「纸墨」），否则默认改成 paper 后设置页会显示键名",
       "组件只用 LocalTokens 的颜色、TextStyles 的字号；文案键放 i18n/DesignStrings.kt（前缀 design.）；不依赖任何 feature"],
  reqs=["components/shelf/：BookCover(title, caption, tone: CoverTone {Red, Green, Ink, Ochre}, progress: Float? = null, bookmark: Boolean = false, onClick)（3:4、左侧书脊阴影、右上金色书签、底部细进度条）；ShelfRow(title, moreLabel?, onMore?, books: List<@Composable () -> Unit>)（一行最多 3 本，底部书架横板 colors.shelf 7dp）；DeskCard(kicker, title, reason, aiHint: String?, actionLabel, onAction, onAiHint)",
        "components/seal/Seal.kt：Seal(text, size = 64.dp)：朱红（colors.bad）方框、宋体字、旋转 -6°",
        "components/ai/AiCard.kt：AiCard(title, state: AiCardState, onEntry, onAction: (String) -> Unit, onFeedback: (Boolean) -> Unit, onClose?)；AiCardState = Entry(label) / Loading / Result(text, actions: List<Pair<String,String>>) / Failed(message)；✦ 标记、aiSoft 底、左侧 3dp ai 色竖线；Loading 用静态省略号（不要持续动画）",
        "components/basic/NextCard.kt：NextCard(kicker, title, subtitle)（金色虚线框）；components/basic/OfflineBanner.kt：OfflineBanner(text)（墨色底条）",
        "components/settings/：SettingsGroup(title?) { … }、SettingsRow(label, value?, onClick)、SettingsToggle(label, checked, onChange)",
        "单测：AiCardState 各状态的可点击项；BookCover progress 夹在 0..1",
        "截图（paper 皮肤）：paper_kit_shelf（书桌 + 三层书架，内容照 sop/19 第 05 节书房首页）、paper_kit_misc（AI 卡片四种状态、印章、下一步卡、设置组含开关、离线横幅）"],
  extra_allow=[DSC + "components/seal/**", DSC + "components/ai/**", DSC + "components/settings/**",
               DSC + "components/basic/NextCard.kt", DSC + "components/basic/OfflineBanner.kt", DSC + "i18n/DesignStrings.kt",
               "core/designsystem/src/commonTest/**", "core/designsystem/src/jvmTest/**",
               "feature/profile/src/commonMain/kotlin/com/echinese/feature/profile/ProfileStrings.kt"],
  accept=["截图：paper_kit_shelf、paper_kit_misc", "./ci.sh 六项 0"], ui=True)



t(id="B-1", ms="M17", title="书房：首页（书桌 + 三层书架）、书的统一模板、积累三本书", module=PRA, pkg="studyroom", pre=["A-1"], registry_edit=True,
  goal="新增「书房」Tab（type = studyroom）：顶部书桌推荐一件事，下面积累 / 资料 / 训练三层书架；点书进统一模板页。本卡实现积累层的错题本、生词本、收藏三本书。",
  ctx=[PDDOC,
       "契约（只读）：core/model studyroom/StudyRoom.kt（ShelfKind、BookSpec、StudyRoomConfig.booksFor、DEFAULT 书架）；Repositories.studyRoom（StudyRoomRepository.config()）；designsystem slot/Slots.kt 的 BookType（type / status / Content）与 BookStatus；Route.BookRoute(bookId)；AppConfig.tabs 已含 studyroom",
       "组件用 A-1 做好的：components/shelf（BookCover、ShelfRow、DeskCard）、components/ai（AiCard，书桌的「为什么推荐」先只显示入口）；书房首页与书内页的结构照 sop/19 第 05 节两张手机图",
       "书的统一模板写在 core:designsystem components/shelf/BookTemplate.kt（纯界面、不取数，本卡新写；feature:exam 的书也要用，所以不能放在 feature:practice）：书名 + 小封面 + 一句说明 + 进度条 → 章节 Tab（可无）→ 筛选胶囊 → 列表行（汉字宋体、拼音 · 释义、小字「第 n 课学过 / 第 n 课会学」、四点掌握度，薄弱用朱红）→ 底部固定「练这些 · n」",
       "数据：错题本 = repos.study.knowledgeStates() 里 lastWrongItemId != null 且 mastery < 0.8 的考点（按最近更新时间倒序），练这些 → Route.ReviewRoute(\"wrong\")；生词本 = 已有作答（reps > 0）的 word 类考点，章节按级别，筛选 没学 / 薄弱 / 已掌握，练这些 → Route.ReviewRoute(\"due\")；收藏 = repos.study.favorites()，练这些照现有 PointsEntry 的「练这些」写法（feature/practice points/PointsEntry.kt:47）",
       "「第 n 课学过」：考点所在课 = 课程大纲 LessonOutline.newPointIds 含该考点的课（repos.courses 当前课程）；找不到就不显示",
       "书桌规则（本地兜底，后端以后下发）：到期 + 错题 > 0 → 「复习 n 题」→ ReviewRoute(\"due\")；否则学习目的为 exam → 最弱题型的专项（现有 Route.DrillsRoute(level)）；否则 → 打开生词本",
       "学习目的和级别：repos.study 的当前 Goal（Purpose.primary(goal.purposes)、goal.level）；没有目标时用 exam / 当前课程级别",
       "注册（Plugins.kt，本卡允许改注册行）：tabs 加 StudyRoomTab(g.repos, g.reviewItems, books(g)) 放在 StudyTab 之后；新增 fun books(g): List<BookType>（本卡注册 mistakes / words / favorites 三个）；screens 加 BookEntry(g.repos, books(g))；strings 加 StudyRoomStrings（前缀 studyroom.）"],
  reqs=["StudyRoomTab、StudyRoomScreen（书桌 + ShelfRow×3，每层最多 3 本，多的进「全部」页——本卡「全部」先做成同页展开）、BookEntry（BookRoute → 找 BookSpec 与 BookType，找不到显示「暂不支持」）、BookTemplate、MistakesBook / WordsBook / FavoritesBook",
        "单测：booksFor 结果分层；书桌规则三个分支；错题本、生词本的筛选",
        "截图：studyroom_home（考试目的，有到期题）、studyroom_book_words（生词本）、studyroom_book_mistakes"],
  extra_allow=["feature/practice/src/**", DSC + "components/shelf/BookTemplate.kt", "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt", "shell/src/jvmTest/**"],
  accept=["截图：studyroom_home、studyroom_book_words、studyroom_book_mistakes", "./ci.sh 六项 0"], ui=True)

t(id="B-4", ms="M17", title="学习：首页改成课程表；课完成页（印章、学会了、下一课）", module=LRN, pkg="study", pre=["A-1"], registry_edit=True,
  goal="学习 Tab 只有课程表（sop/19 第 04 节第 1、3 张图）：顶部「课程名 ▾」+ 连续天数；「今天这一课」卡片（课名、目标、环节进度、继续上课）；下面按单元列出课（完成打勾、当前朱红、选修课）。课完成页换成印章 + 学会了 + 下一课卡。",
  ctx=[PDDOC,
       "现状：StudyHomeScreen.StudyHomeList（feature/learn study/StudyHomeScreen.kt）有考试倒计时、分数小入口、今天卡（StudyTodayCard.kt）、单元卡和复习节点（StudyLessonCards.kt）、homeModules。按新设计：删掉分数入口、考试倒计时、今天卡、复习节点（复习归书房）；homeModules（问老师）挪到课程表最底部，保留",
       "选修课（从探索加入课程表的视频课）不在本卡，放到 C 阶段（契约到时再加）；课程名 ▾ → 现有 Route.CourseRoute(courseId)（切换课程）；连续天数取现有 streak 数据；「今天这一课」= 当前课程里第一节没学完的课（现有 continue 逻辑），环节进度用 LessonOutline.sections 完成情况",
       "课完成页在 engine/lesson ui/done/LessonDoneScreen.kt 与 LessonDoneBottom.kt：换成 A-1 的 Seal（「完」）+ 课名 + 用时 · 正确率 + 「这节课学会了」（新考点标签 + 语法一句）+ AI 小结位（AiCard，先 Entry 状态；AI 插槽接入在 C-3）+ NextCard（下一课：kicker「下一课 · n 分钟」、标题、副标题取 LessonOutline.teaser，空时用 scene）+ 主按钮「继续下一课」+ 次按钮「今天先到这里」。不要庆祝动画、宝箱、XP 跳动",
       "LessonOutline.teaser 是新契约字段（core/model course/Course.kt）；Mock 课程 JSON（core/data/mock/content/course-*.json）可以给前 6 课补 teaser（三语）",
       "学习首页单测（StudyHomeModelTest）里关于今天卡第三段、复习节点、分数的用例随功能删除；shell jvmTest 里等待「learn.study.today.start」的截图测试改为等课程表的文案"],
  reqs=["StudyHomeList 改为课程表结构；StudyTab 不再需要 reviewItems（Plugins.kt 注册行同步改）",
        "LessonDoneScreen 按新设计改",
        "单测：「今天这一课」选课规则；下一课文字 teaser → scene 回退",
        "截图：study_home（考试目的，第 2 单元进行中）、lesson_done（第 5 课完成，下一课第 6 课）"],
  extra_allow=["feature/learn/src/**", "engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/ui/done/**", "engine/lesson/src/commonTest/**", "engine/lesson/src/jvmTest/**",
               "core/data/mock/content/course-hsk3.json", "core/data/mock/content/course-hsk3-work.json", "core/data/mock/content/course-hsk3-heritage.json",
               "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt", "shell/src/jvmTest/**", "feature/practice/src/jvmTest/**"],
  accept=["截图：study_home、lesson_done", "./ci.sh 六项 0"], ui=True)

t(id="B-5", ms="M17", title="我的：学习足迹 + 我的学习；设置页（7 组）", module=PRF, pkg="me", pre=["A-1"], registry_edit=True,
  goal="我的 Tab 照 sop/19 第 07 节：头部（头像、名字、目的 · 相当于 HSK x）→ 学习足迹卡（连续天数、本周分钟、学会的词、14 天日历、周报入口）→ 我的学习组（学习目的、当前课程、每天目标、考试日期、成绩单与证书）→ 兑换码 / 机构、联系老师、设置。设置页按 7 组（学习、AI、提醒、离线与存储、外观、账号与安全、关于与帮助）。",
  ctx=[PDDOC,
       "契约（只读）：Route.SettingsRoute、Route.StorageRoute；UserSettings 新字段 script / audioRate / autoplayAudio / aiEnabled / aiExpanded / reviewReminder / fontScale / darkMode / autoDownloadNextUnit / videoQuality（core/model account/Account.kt），读写用 repos.settings",
       "现状：MeScreen / MeMenu / MeSheets（feature/profile me/），语言、皮肤、声音、提醒是底部面板（MeSheet 枚举）。新设计：我的页只留上述结构，语言 / 皮肤 / 声音 / 提醒都挪进设置页（面板可以复用，从设置行打开）；提分曲线卡（MeCurveCard）删掉（分数不放我的）",
       "设置页新文件 me/SettingsEntry.kt（ScreenEntry，route = SettingsRoute）+ SettingsScreen；组件用 A-1 的 SettingsGroup / SettingsRow / SettingsToggle；「离线与存储」行先显示占用占位「—」并导航到 StorageRoute（页面在 E-1 做，本卡不注册 StorageRoute 的页面，点了显示宿主的「暂不支持」即可）",
       "账号与安全：显示登录方式、退出登录（现有 MeLogout）、注销账号（本卡只做确认弹窗 + 调 repos.account.signOut 并提示「已提交注销申请」，真实接口等后端）；关于与帮助：联系老师（现有 MeContactSheet）、隐私政策 / 用户协议（链接走 platform.links，地址先用 AppConfig.support 里已有的字段，没有就隐藏）、版本号",
       "注册（Plugins.kt）：screens 加 SettingsEntry(...)"],
  reqs=["MeScreen 改结构；SettingsScreen 7 组，每个开关读写 UserSettings 对应字段",
        "单测：设置开关写回 UserSettings；学习足迹 14 天日历的数据",
        "截图：me_home、settings"],
  extra_allow=["feature/profile/src/**", "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt", "shell/src/jvmTest/**"],
  accept=["截图：me_home、settings", "./ci.sh 六项 0"], ui=True)


t(id="B-2", ms="M17", title="书房：资料层四本书（考纲、词典、拼音表、汉字表）；旧探索 Tab 下线", module=PRA, pkg="studyroom", pre=["B-1"], registry_edit=True,
  goal="把资料类内容做成书房里的书，全部用 B-1 的 BookTemplate：HSK 考纲、词典、拼音表、汉字表。旧的探索 Tab（RV-02 的 ExploreTab）不再注册，它的拼音、汉字页面搬进书里。",
  ctx=[PDDOC,
       "契约同 B-1（BookType / BookSpec / StudyRoomConfig.DEFAULT 里 syllabus / dictionary / pinyin / hanzi 四本）",
       "考纲（type = syllabus）：BookSpec.params 里可有 level，没有就用当前目标级别；章节 = 词汇 / 汉字 / 语法 / 题型（repos.syllabus.points(level, kind)）；每行带掌握度与「第 n 课学过 / 会学」（B-1 已有算法）；封面进度 = 已掌握比例；练这些 → 现有 PointsEntry 的「练这些」写法",
       "词典（type = dictionary）：顶部搜索框（汉字 / 拼音不带声调 / 印尼语释义），在 repos.syllabus 所有级别的 word / char 考点里查；空搜索时按级别列出；点一行进现有词条页 Route.PointRoute(pointId)；封面说明「考纲 n 词」",
       "拼音表（type = pinyin）：复用 feature/practice explore/pinyin/PinyinChartPage（声调 / 声母 / 韵母），外面套 BookTemplate 的书名头；汉字表（type = hanzi）：复用 explore/ExploreHanzi.kt 的字表",
       "Plugins.kt：books(g) 加四个；tabs 去掉 ExploreTab 注册行（explore 位置在 C-1 由新探索页接上）；ExploreStrings 若只剩这些书在用就并入 StudyRoomStrings，不再用的 explore 文件删掉"],
  reqs=["BookTemplate 扩展（core/designsystem components/shelf/BookTemplate.kt，本卡允许改，只加可选参数，B-1 的调用不变）：顶部可选搜索框槽位、可选自定义主体（替代列表）、底部「练这些」可选（拼音表、汉字表不显示）；书名头可以公开成 BookHeader 供复用",
        "SyllabusBook、DictionaryBook、PinyinBook、HanziBook", "单测：词典搜索（汉字、拼音无声调、印尼语）；考纲进度", "截图：studyroom_book_syllabus、studyroom_book_dictionary、studyroom_book_pinyin"],
  extra_allow=["feature/practice/src/**", DSC + "components/shelf/BookTemplate.kt", "core/designsystem/src/jvmTest/**", "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt", "shell/src/jvmTest/**"],
  accept=["截图：studyroom_book_syllabus、studyroom_book_dictionary、studyroom_book_pinyin", "./ci.sh 六项 0"], ui=True)

t(id="B-3", ms="M17", title="书房：训练层（题型专项、模考）；考试 Tab 下线", module=EXF, pkg="books", pre=["B-2"], registry_edit=True,
  goal="题型专项、模考做成书房训练层的两本书（feature:exam 实现 BookType，注册到 books(g)）。考试 Tab（PrepTab）不再注册；预计分数、分项分从模考书的书名头进入（现有 ScoreRoute）。",
  ctx=[PDDOC,
       "书的统一模板用 core:designsystem components/shelf/BookTemplate.kt（B-1 写好）；feature:exam 不能依赖 feature:practice（规则 R1），需要的列表行若在 feature:practice 里，挪进 BookTemplate.kt",
       "题型专项（type = drills）：章节 = 听 / 读 / 写；每行一个题型（repos.syllabus.questionTypes(level)），带正确率和「最弱」标记；练这些 → 现有 DrillsScreen 里的进入写法（feature/exam prep/DrillsScreen.kt:118）",
       "模考（type = papers）：书名头下显示「预计 n / 300 ›」→ Route.ScoreRoute；列表每行一套试卷（上次分数、时长），点 → Route.PaperRoute(paperId)，有报告的行加「报告」→ Route.PaperReportRoute；封面说明「n 套 · 最高 m」",
       "数据和现有 PrepModel（feature/exam prep/PrepModel.kt）一致，能复用就复用；PrepHomeScreen / PrepTab 不再注册后，只被它们使用的文件删掉，ScoreEntry / DrillsEntry / PaperEntry / PaperReportEntry 保留",
       "Plugins.kt：books(g) 加 DrillsBook、PapersBook；tabs 去掉 PrepTab"],
  reqs=["DrillsBook、PapersBook", "单测：题型最弱标记；模考封面说明", "截图：studyroom_book_drills、studyroom_book_papers"],
  extra_allow=["feature/exam/src/**", "feature/practice/src/**", DSC + "components/shelf/**", "core/designsystem/src/jvmTest/**",
               "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt", "shell/src/jvmTest/**"],
  accept=["截图：studyroom_book_drills、studyroom_book_papers", "./ci.sh 六项 0"], ui=True)


t(id="C-1", ms="M17", title="探索：首页（AI 老师 + 小工具 + 内容流）、AI 对话、内容详情；口语 Tab 下线", module=PRA, pkg="discover", pre=["B-3"], registry_edit=True,
  goal="新探索 Tab（type = explore）照 sop/19 第 06 节第 1、2 张图：顶部 AI 老师大卡（开始对话）+ 三个小工具（AI 课文 / 情景对话 / 问一个问题）+ 内容流（推荐 / 视频 / 阅读 / 文化 / 考试 筛选）。口语 Tab（SpeakTab）不再注册，它的情景对话从探索的「情景对话」进入。",
  ctx=[PDDOC,
       "契约（只读）：Repositories.explore（ExploreRepository.feed()，ExploreFeed.itemsFor(purpose, level, kind)，DEFAULT 5 条示例）；Route.AiChatRoute(thread, scenarioId)、Route.AiTextRoute、Route.ExploreItemRoute(itemId)；AiService（core/data api/AiService.kt：reply 流式、scenarios(courseId)、thread / append；AppGraph 的 g.ai 是 MockAiService）",
       "AI 对话页（AiChatRoute）：消息气泡（AI 蓝紫底 / 我墨绿浅底），用户句子下显示 AiChunk.Correction（朱红「✎ 改：…」，说对显示绿色「✓ 很地道」），底部输入框；情景对话（scenarioId 不为空）顶部显示角色与目标清单；离线 / 次数用完时用 AiFailure 显示对应提示，不崩溃。thread 约定：free / ask / scenario/<id>",
       "情景对话列表：AiService.scenarios(当前课程 id)；现有 feature/learn speak/ 的话题分组可以参考，但新代码写在 feature/practice discover/，不跨模块引用（R1）",
       "内容详情（ExploreItemRoute）：书名头式标题 + 作者 · 分钟 + 正文段落；视频类显示封面占位与「联网后观看」（播放器以后接）；schedulable 的条目显示「加入课程表」按钮但先置灰（选修课以后做）",
       "「AI 课文」小工具本卡只导航到 Route.AiTextRoute（页面在 C-2）；「问一个问题」= AiChatRoute(thread = \"ask\")",
       "学习目的与级别取当前 Goal（Purpose.primary 已把旧值 heritage 归为 daily）",
       "Plugins.kt：tabs 加新 ExploreTab（type explore），去掉 SpeakTab 注册行；screens 加 AiChatEntry、ExploreItemEntry；strings 加 DiscoverStrings（前缀 discover.）。feature/learn speak/ 不再被引用的文件删掉"],
  reqs=["ExploreTab / DiscoverScreen、AiChatEntry、ExploreItemEntry、情景对话列表（底部面板或子页）", "单测：内容流按目的 / 级别 / 类型过滤；对话页处理 Correction 与 Failed", "截图：discover_home、ai_chat_scenario、explore_item_culture"],
  extra_allow=["feature/practice/src/**", "feature/learn/src/**", "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt", "shell/src/jvmTest/**"],
  accept=["截图：discover_home、ai_chat_scenario、explore_item_culture", "./ci.sh 六项 0"], ui=True)

t(id="C-2", ms="M17", title="探索：AI 课文（按学过的词生成、朗读、跟读、读后题）", module=PRA, pkg="discover", pre=["C-1"], registry_edit=True,
  goal="AI 课文页（AiTextRoute）照 sop/19 第 06 节第 3 张图：标题、标签（AI 课文 · HSK n · 用了你学过的 n 个词 · 新词 n 个）、正文（宋体大字，新词金色下划线，点句子显示拼音和翻译）、朗读全文 / 逐句跟读 / 显示拼音、读完做题（单选，判对错）、「换一篇」。",
  ctx=[PDDOC,
       "契约（只读）：AiText / AiTextSentence / AiTextQuestion（core/model ai/Ai.kt）；AiService.readingText(context, knownWords) 默认返回 null",
       "MockAiService（core/data/src/commonMain/kotlin/com/echinese/core/data/ai/MockAiService.kt）本卡实现 readingText：从内置 3 篇示例里按级别挑一篇（中文、拼音、三语翻译按 context.lang 给），离线返回 null；knownWordCount = knownWords 与课文用词的交集大小",
       "学过的词 = repos.study.knowledgeStates() 里 reps > 0 的 word 考点的汉字；readingText 返回 null 时显示「需要联网」+ 内置精选课文入口（用 Mock 的第一篇）",
       "朗读用 platform.audio 的 TTS（若无 TTS 能力就隐藏朗读按钮，不要新增依赖）",
       "Plugins.kt：screens 加 AiTextEntry"],
  reqs=["AiTextEntry / AiTextScreen；MockAiService.readingText", "单测：readingText 选篇与 knownWordCount；读后题判分", "截图：ai_text、ai_text_quiz"],
  extra_allow=["feature/practice/src/**", "core/data/src/commonMain/kotlin/com/echinese/core/data/ai/MockAiService.kt", "core/data/src/commonTest/**", "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt", "shell/src/jvmTest/**"],
  accept=["截图：ai_text、ai_text_quiz", "./ci.sh 六项 0"], ui=True)

t(id="D-1", ms="M17", title="第一次打开：学习目的（考级 / 职场 / 日常生活）→ 只有考级设 HSK 目标 → 定级测试 → 结果与推荐课程", module=ACC, pkg="onboard", pre=["C-2"], registry_edit=True,
  goal="首次使用照 sop/19 第 03 节：选讲解语言 → 学习目的（可多选，第一个为主）→（只有主目的是考级时）HSK 目标级别 + 考试日期 + 每天分钟 → 定级测试（约 8 分钟，可跳过）→ 结果页（印章样式「相当于 HSK n」、听读写说四条、推荐课程与起点）→ 开始第一课。",
  ctx=[PDDOC,
       "12-01 产品负责人：职场和日常生活不需要设定 HSK 目标，只有考级需要；「华裔家庭」改为「日常生活」。契约已改：Purpose.DAILY（旧值 heritage 读到时按 daily）、Purpose.needsHskGoal(purposes)、Goal.level 对非考级目的表示当前水平（core/model study/Plan.kt）；Mock 课程 hsk3-heritage 的 track 已改为 daily（「日常中文 3」）",
       "现状：feature/account onboard/（PurposeScreen 三张卡、GoalPlanEntry 两步、PlanResultEntry）；PurposeScreen / MePurposeSheet（feature/profile me/）里「华裔」的文案和图标改为日常生活（三语：Kehidupan sehari-hari / Daily life / 日常生活，说明「点餐、购物、出行等日常交流」）",
       "非考级目的：跳过级别 / 日期页，只问每天分钟；Goal.level 先按定级结果写，跳过定级时写 1；examDate = null",
       "定级测试：复用现有快速测试题组（feature/learn lesson/PlacementPlay.kt：PlayIds.items(\"placement:<paperId>\", …) 与 submitPlacementPlay；Route.QuickCheckRoute 现在没有页面）——本卡在 feature/account onboard/ 新做 PlacementIntro（说明 + 开始 / 跳过）和 PlacementResult 页（Seal 样式级别、四项条、推荐课程 = repos.courses.courseForLevel(level, Purpose.primary(purposes)) 与起点课），中间作答走 LessonRoute；跨模块只用 Route 导航",
       "书房训练层的「定级测试」书（type = placement）也在本卡注册：BookType 实现放 feature/account，封面「8 分钟」，打开直接进 PlacementIntro",
       "学习页顶部旧的黄色「选择学习目的」横幅（feature/learn study/StudyStrings.kt 里的 purpose 横幅及 StudyHomeScreen 的调用）删掉：老用户没选目的时首次打开直接进学习目的页（只问一次，可跳过）",
       "整个流程用纸墨组件与宋体标题，不要旧的金色卡片样式"],
  reqs=["PurposeScreen 改为考级 / 职场 / 日常生活；GoalPlan 只在考级时问级别和日期；PlacementIntro / PlacementResult；PlacementBook；老用户补问目的；删旧横幅",
        "单测：needsHskGoal 分支；推荐课程按目的；跳过定级时 level = 1",
        "截图：onboard_purpose、onboard_goal_exam、placement_result"],
  extra_allow=["feature/account/src/**", "feature/learn/src/**", "feature/profile/src/**", "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt", "shell/src/commonMain/kotlin/com/echinese/shell/App.kt", "shell/src/jvmTest/**", "shell/src/commonTest/**"],
  accept=["截图：onboard_purpose、onboard_goal_exam、placement_result", "./ci.sh 六项 0"], ui=True)


t(id="Z-1", ms="M17", title="产品设计 v1 收尾：宋体生效、老用户换纸墨、导航返回、各卡评审遗留的小问题", module=SH, pkg="", pre=["D-1"], registry_edit=True,
  goal="把 A-1…D-1 评审里记下的 C 类问题一次收掉，并让宋体在真机上生效。逐条做，做完每条在报告里打勾。",
  ctx=[PDDOC,
       "契约已由 Claude 加好（只读）：LocalSerifFont 与 ETheme(serifFontFamily)（core/designsystem theme/ETheme.kt），EText 已按样式把 FontFamily.Serif 换成它；字体文件 androidApp/src/main/res/font/noto_serif_sc_semibold.otf、noto_serif_sc_black.otf；SupportContact.privacyUrl / termsUrl；AiService.curatedTexts(context)",
       "1 宋体：androidApp MainActivity 照 nunito 的写法建 FontFamily（SemiBold → noto_serif_sc_semibold，Black / ExtraBold / Bold → noto_serif_sc_black），传给 shell App（App.kt 加参数 serifFontFamily，转给 ETheme）",
       "2 老用户皮肤：本机设置里 skinId 是 jade / sky / batik 且没迁移过的，一次性改成 paper（core/data settings/DbSettingsRepository.kt 读设置时做，kv 记一个迁移标记，只做一次；用户之后自己改回别的皮肤不再改）",
       "3 导航：App 从上次停留的二级页（如书页 BookRoute）恢复后按返回直接退出 App——应回到该页所属 Tab 的根页（shell nav/NavState.kt 恢复逻辑）；补单测",
       "4 书房：生词本筛选「没学」改名「生疏」（掌握度 < 0.5）；书桌只有错题、没有到期题时跳 ReviewRoute(\"wrong\")；BookCover 书名右侧留出书签宽度（不被压住）；小封面（BookHeader 里的）只显示书名首两字；题型专项行题数为 0 时不显示正确率",
       "5 词典：同形的字和词各一行时，行尾加小标签「字 / 词」，字那一行释义取 char 考点的 meaning",
       "6 学习：单元头「2 / 3」改为本单元进度「已学 n / m 课」；Mock 课程 JSON 里同一课的时长与 teaser 卡一致（以 estMinutes 为准）",
       "7 图标：designsystem 补齐 Gear（设置）、Search（搜索）、Compass（探索 Tab）三个线性图标，替换我的页右上角的 Grid、探索 Tab 的 Spark；书房、探索页头右上加搜索入口（打开书房的词典书）",
       "8 设置 → 关于与帮助：隐私政策 / 用户协议读 SupportContact.privacyUrl / termsUrl，有值才显示，用 platform.links 打开；Mock 配置给两个示例地址",
       "9 AI：MockAiService 纠错的 note 按 context.lang 给（印尼语 / 英语 / 中文）；AI 课文离线时改用 AiService.curatedTexts（MockAiService 实现），页面不再直接引用 core:data 的 MockReadingTexts；designsystem 加 EText(AnnotatedString) 重载，AI 课文的金线改用它"],
  reqs=["按 1–9 逐条完成；每条有对应单测或截图", "本卡跨多个模块：除下面的六项外，必须再跑全量 ./ci.sh build 与 ./ci.sh test 并贴真实退出码", "截图：studyroom_home、study_home、me_home、settings_about、ai_chat_scenario（印尼语纠错）"],
  extra_allow=["androidApp/src/main/kotlin/**", "shell/src/**", "core/designsystem/src/**", "core/data/src/commonMain/kotlin/com/echinese/core/data/settings/**",
               "core/data/src/commonMain/kotlin/com/echinese/core/data/ai/**", "core/data/src/commonMain/kotlin/com/echinese/core/data/mock/**", "core/data/mock/**",
               "core/data/src/commonTest/**", "core/data/src/jvmTest/**",
               "feature/practice/src/**", "feature/learn/src/**", "feature/profile/src/**", "feature/exam/src/**", "feature/account/src/**"],
  accept=["截图：studyroom_home、study_home、me_home、settings_about、ai_chat_scenario", "./ci.sh 六项 0", "./ci.sh build 含 Android 编译（字体资源可用）"], ui=True)


SUP21 = "竞品借鉴：docs/sop/21-竞品借鉴.html（必读对应小节；产品负责人 12-02 同意按其第 08 节排期）"
t(id="C-3", ms="M17", title="AI 插槽接入：宿主、答题后纠错与「这题不懂」、课文句子、完成页小结、错题讲解、情景对话结束小结", module=SH, pkg="ai", pre=["Z-1"], registry_edit=True,
  goal="实现 sop/19 第 08 节的 AI 插槽：shell 提供统一宿主，页面只放 AiSlot(slot, payload)。本卡接入 4 个插槽 + 情景对话结束小结 + 情景按 6 大类分组。",
  ctx=[PDDOC, SUP21,
       "契约（只读）：core/model ai/Ai.kt 的 AiSlots / AiCapabilities / AiSlotConfig、AiScenario.category；AppConfig.aiSlots（默认开 step.after_answer、text.sentence、session.complete、notebook.item）；AiService.slot(slot, capability, context, payload)；designsystem slot/Slots.kt 的 AiSlotHost、LocalAiSlotHost、AiSlot()；UserSettings.aiEnabled / aiExpanded",
       "宿主（shell/src/commonMain/kotlin/com/echinese/shell/ai/）：读 aiSlots 与设置——aiEnabled = false 或插槽 enabled = false 或客户端不认识 → 不画；aiExpanded = false 时先显示 AiCard 入口（点了才请求），true 时直接请求；结果用 A-1 的 AiCard，Result 文本底部加一行「AI 生成 · 有误请反馈」，👍👎 先只记本地事件；失败（Offline / QuotaExceeded / Unavailable）显示 AiCard.Failed 的对应文案；在 App.kt 用 LocalAiSlotHost 提供",
       "MockAiService.slot（core/data ai/MockAiService.kt）：按 capability 给预设文本，explain 用固定三栏「对的地方 / 错的地方 / 例句」（竞品借鉴 06），summary 给两三句；文本按 context.lang；逐字流出",
       "接入点：① step.after_answer —— engine/lesson ui/Feedback.kt 的反馈面板，标准讲解下方放 AiSlot；反馈条加两个小按钮「报错」「这题不懂」（「这题不懂」= 直接展开这个插槽；「报错」先记一个本地事件）；现有 AiExplainSheet 若与之重复，改为由插槽替代并删除不再使用的代码 ② text.sentence —— interactions/cards dialogue 与 sentence 的句子长按菜单加「解释这句」→ 底部面板里放 AiSlot ③ session.complete —— engine/lesson ui/done/LessonDoneScreen.kt 的 AI 小结位换成 AiSlot ④ notebook.item —— 书房错题本行展开后放 AiSlot",
       "情景对话：结束（用户点「结束」或目标全部完成）时在对话页底部放 session.complete 插槽做小结；情景列表按 AiScenario.category 分 6 组（自我介绍、餐饮、购物、出行、家庭日常、职场沟通），主目的 work 时职场沟通置顶、daily 时家庭日常置顶；MockAiService.scenarios 给 6 类各至少 1 个",
       "Plugins.kt / App.kt 按需改注册与提供"],
  reqs=["宿主 + 4 个接入点 + 情景结束小结 + 情景分组", "单测：宿主的显示规则（总开关 / 插槽开关 / 未知插槽 / 展开设置）；MockAiService.slot 三栏格式", "截图：ai_slot_feedback（答错后标准讲解 + AI 三栏）、ai_slot_done（完成页小结）、scenario_groups"],
  extra_allow=["shell/src/**", "engine/lesson/src/**", "interactions/cards/src/**", "feature/practice/src/**", "feature/learn/src/**",
               "core/data/src/commonMain/kotlin/com/echinese/core/data/ai/**", "core/data/src/commonTest/**", "core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/components/ai/**"],
  accept=["截图：ai_slot_feedback、ai_slot_done、scenario_groups", "./ci.sh 六项 0", "额外跑全量 ./ci.sh test 并贴退出码"], ui=True)

t(id="B-6", ms="M17", title="学习细节：答题纸、订正、单元能力标题与要点页、环节时长", module=LRN, pkg="", pre=["C-3"], registry_edit=True,
  goal="照 sop/21 第 01 节把一节课做得更像课堂：完成页加答题纸；课末错题重做改叫「订正」，做对才盖「完」；单元标题写能力并有要点页；课页环节标时长。",
  ctx=[PDDOC, SUP21,
       "答题纸：完成页「学会了」下方一块网格，一格一题（墨绿勾 / 朱红圈），点格子弹出底部面板：题干、你的答案、正确答案、听力可重听、「收进错题本」；数据来自本次课的作答（LessonCompletionData / 引擎的作答记录）",
       "答题纸的数据（12-02 补，B 类）：本卡允许改只读文件 engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/LessonSession.kt——LessonState 加 answers: List<LessonAnswer>（新类 LessonAnswer(stepId, response: JsonObject?, result: ScoreResult?, skipped: Boolean = false)，放同一文件），check() 判分后追加一条，skipCategory() 给当前题追加 skipped = true；完成页用 answers + Lesson.steps 取题干与正确答案。只加这些，不改其它行为",
       "「收进错题本」不做：答错的题已经自动进书房错题本（错题本由 knowledgeStates 的 lastWrongItemId 派生）；面板底部改为「去错题本」→ Route.BookRoute(\"mistakes\")",
       "订正：现有课末错题重做（feature/learn lesson/LessonRetryIntro.kt 及引擎的 retry 段）文案改为「订正」，过渡屏说明「把刚才做错的再做一遍，做对才算完成这一课」；不扣任何东西",
       "单元标题：Mock 课程 JSON（core/data/mock/content/course-*.json）的单元标题改成能力句（例：「能在饭馆点菜」），三种课程都改；单元头右侧加「要点」入口 → 现有 Route.UnitRoute（UnitGuideEntry，feature/learn catalog/），要点页改为纸墨样式：关键句（拼音、印尼语、发音）、语法、生词，可收藏",
       "环节时长：课页（feature/learn lessonpage/）每个环节一行显示预计分钟（按 SectionOutline 的条目数估，或用内容里已有的字段）"],
  reqs=["答题纸、订正、单元能力标题与要点页、环节时长", "单测：答题纸数据（对 / 错 / 未作答）", "截图：lesson_done_sheet、unit_guide、course_lesson_minutes"],
  extra_allow=["feature/learn/src/**", "engine/lesson/src/**", "engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/LessonSession.kt", "core/data/mock/content/**", "core/data/src/commonTest/**", "core/data/src/jvmTest/**", "shell/src/jvmTest/**", "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt"],
  accept=["截图：lesson_done_sheet、unit_guide、course_lesson_minutes", "./ci.sh 六项 0", "额外跑全量 ./ci.sh test 并贴退出码"], ui=True)

t(id="B-7", ms="M17", title="书房细节：错题本分组、考纲主题分组与级别扉页、汉字描红默写、模考正式模式", module=PRA, pkg="studyroom", pre=["B-6"], registry_edit=True,
  goal="照 sop/21 第 02 节补书房：错题本按「课 / 题型」两种章节；考纲词汇可按主题分组并在书名头显示级别扉页；汉字表每个字可以笔顺 → 描红 → 默写；模考分练习 / 正式两种模式。",
  ctx=[PDDOC, SUP21,
       "契约（只读）：core/model syllabus/LevelProfile.kt（LevelProfiles.of(level)：词数、语法点数、canDo）",
       "错题本：章节「按课 / 按题型」切换；状态只有「待复习 / 已复习」；不给分数或 XP",
       "考纲：词汇章节加分组切换「按课 / 按主题」（主题来自 Word.topicIds 与 Topic 考点，每组显示已掌握数，Chinesia 式）；书名头下方显示 LevelProfiles 的「约 n 词 · m 个语法点 · 能做什么」",
       "汉字表：点一个字进字页：笔顺动画（designsystem components/hanzi 已有）→ 描红 → 默写，三步一屏切换；数据用现有考纲 Char 的 strokeOrder",
       "AI 插槽（C-3 遗留）：BookTemplate 的列表行加可选「展开」槽位；错题本行展开后放 AiSlot(AiSlots.NOTEBOOK_ITEM, payload 含 pointId / lastWrongItemId)，宿主已支持",
       "模考：试卷行点开先选「练习模式（可暂停、交卷前可看提示）/ 正式模式（计时不停、不能暂停）」；正式模式退出时提示「已作答的部分会保存，计时不会停」；PaperRoute.mode 已有（\"exam\" / 新增 \"practice\" 值由本卡约定）"],
  reqs=["四项", "单测：主题分组计数；模考模式选择", "截图：studyroom_book_mistakes_bytype、studyroom_book_syllabus_topics、hanzi_trace、paper_mode"],
  extra_allow=["feature/practice/src/**", "feature/exam/src/**", "engine/exam/src/commonMain/kotlin/com/echinese/engine/exam/ui/**", DSC + "components/shelf/**", DSC + "components/hanzi/**", "core/designsystem/src/jvmTest/**", "shell/src/jvmTest/**", "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt"],
  accept=["截图：studyroom_book_mistakes_bytype、studyroom_book_syllabus_topics、hanzi_trace、paper_mode", "./ci.sh 六项 0", "额外跑全量 ./ci.sh test 并贴退出码"], ui=True)

t(id="B-8", ms="M17", title="足迹与口语：相当于 HSK x 的能力描述、跟读逐字批注、全局长按查词；首次使用加「零基础」分流", module=PRF, pkg="me", pre=["B-7"], registry_edit=True,
  goal="照 sop/21 第 04、05、06 节：我的页顶部显示「相当于 HSK x · 本级完成 y%」和这一级能做什么；跟读结果逐字批注错在声调 / 声母 / 韵母；AI 回复、内容详情、AI 课文里的字都能长按查词；首次使用选完目的后问一句「完全零基础吗」。",
  ctx=[PDDOC, SUP21,
       "契约（只读）：LevelProfiles（core/model syllabus/LevelProfile.kt）；SpeechChar.issue（tone / initial / final / fluency）与 expectedTone / heardTone（core/model study/Progress.kt）",
       "我的：头部下方一行「相当于 HSK x · 本级完成 y%」（y = 当前级别考纲已掌握比例）+ canDo 一句",
       "跟读批注：interactions/speaking 的跟读结果——错字朱红下划线，字下小字写「声调 3→2」「声母」「韵母」；整体分数保留，不用红绿灯配色",
       "长按查词：探索的 AI 对话气泡、内容详情正文、AI 课文正文里的汉字长按 → 现有查词小气泡（课文里的点字查词组件，repos.lookup），可「加入生词本」",
       "零基础分流：feature/account onboard/ 目的页之后加一页二选一「我完全零基础 / 我学过一些」：零基础 → 跳过定级，Goal.level = 1，并在结果页推荐先翻书房的「拼音表」（BookRoute(\"pinyin\")）再开始第一课；学过 → 进定级说明"],
  reqs=["四项", "单测：本级完成比例；零基础分流", "截图：me_level、speech_marks、ai_chat_lookup、onboard_zero"],
  extra_allow=["feature/profile/src/**", "interactions/speaking/src/**", "feature/practice/src/**", "feature/account/src/**", "shell/src/jvmTest/**", "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt"],
  accept=["截图：me_level、speech_marks、ai_chat_lookup、onboard_zero", "./ci.sh 六项 0", "额外跑全量 ./ci.sh test 并贴退出码"], ui=True)


AUTH22 = ("邮箱登录接入自有后端：docs/sop/22-邮箱登录接入.md（必读，含后端实测的请求 / 响应 / 错误格式）。后端代码不改。"
          "契约已由 Claude 加好（只读）：core/data api/Api.kt 的 AuthApi 邮箱方法（signInEmail / signUpEmail / currentSession / signOut / requestPasswordReset / deleteAccount）、AuthError、AuthException、ApiConfig；"
          "core/model account/Account.kt 的 Session.email / expiresAtMs 与 accessToken 的约定（存 Cookie 的「名=值」）；依赖 ktor-client-core / content-negotiation / kotlinx-json（commonMain）、okhttp（androidMain、jvmMain）、ktor-client-mock（commonTest）；"
          "BuildConfig.API_BASE_URL / API_ORIGIN。不新增依赖，不改构建脚本。")
t(id="AU-1", ms="M18", title="网络层与 HttpAuthApi：Cookie 凭证、可信 Origin、错误映射", module=DATA, pkg="net", pre=["Z-1"],
  goal="在 core:data 新建 net/ 包：一个 HttpClient 工厂 + HttpAuthApi（实现 AuthApi 的邮箱方法），按 sop/22 的后端实测行为收发。",
  ctx=[AUTH22,
       "HttpClient：Ktor + ContentNegotiation(json，ignoreUnknownKeys)；默认 15 秒超时；引擎由调用方传入（生产 OkHttp、单测 MockEngine），工厂签名例：fun apiClient(config: ApiConfig, engine: HttpClientEngine): HttpClient",
       "Cookie：登录 / 注册响应里取 Set-Cookie 中名字为 learn.session_token 或 __Secure-learn.session_token 的那一项，存成「名=值」放进 Session.accessToken；之后带凭证的请求加 Cookie 头。不要用 Ktor 的 HttpCookies 插件的内存存储（进程重启会丢）",
       "Origin：所有非 GET 请求加 Origin: config.origin（为空就不加）",
       "响应映射：sign-in / sign-up 的 user → Session(userId = user.id, displayName = user.name, email = user.email, accessToken = 「名=值」)；get-session 的 session.expiresAt（ISO 8601）→ expiresAtMs，返回 null 表示失效；deletion-request 返回 dueAt",
       "错误映射：/v1/auth/* 的 {code,message}：INVALID_EMAIL_OR_PASSWORD → InvalidCredentials；USER_ALREADY_EXISTS / USER_ALREADY_EXISTS_USE_ANOTHER_EMAIL → EmailTaken；PASSWORD_TOO_SHORT / PASSWORD_TOO_LONG → WeakPassword；INVALID_EMAIL → InvalidEmail；其余 → Server(code)。Problem Details 的 code：invalid_current_password → WrongCurrentPassword；unauthenticated / account_disabled → Unauthenticated；HTTP 429 → TooFrequent；IO 异常 / 超时 → Network",
       "日志：不打印 Cookie、密码、邮箱全文"],
  reqs=["net/ApiClient.kt、net/HttpAuthApi.kt（及需要的 DTO）", "MockEngine 单测：sign-up / sign-in 成功取 Cookie、续期返回 null、带 Cookie 与 Origin、每种错误映射、网络异常"],
  extra_allow=["core/data/src/commonMain/kotlin/com/echinese/core/data/net/**", "core/data/src/commonTest/kotlin/com/echinese/core/data/net/**"],
  accept=["./ci.sh 六项 0"])

t(id="AU-2", ms="M18", title="邮箱登录接线与界面：登录 / 注册 / 忘记密码、启动续期、退出与注销", module=ACC, pkg="login", pre=["AU-1"], registry_edit=True,
  goal="API_BASE_URL 配了就走真后端：邮箱登录和注册真实可用，重开 App 保持登录并续期，退出登录和注销账号调后端；没配时一切照旧（Mock）。",
  ctx=[AUTH22,
       "引擎：壳模块看不到 Ktor 类型（core:data 的 Ktor 是 implementation 依赖），所以在 core/data net/ 加 expect fun defaultApiEngine(): HttpClientEngine（androidMain / jvmMain 的 actual 用 OkHttp）和 fun createAuthApi(config: ApiConfig): AuthApi（用 AU-1 的 apiClient + HttpAuthApi），壳只调 createAuthApi，不碰 Ktor",
       "AppGraph（shell AppGraph.kt:204 现在是 MockAuthApi()）：构造参数加 apiConfig: ApiConfig = ApiConfig()；enabled 时 authApi = createAuthApi(apiConfig)，否则 Mock。androidApp MainActivity 用 BuildConfig.API_BASE_URL / API_ORIGIN 传入",
       "EmailProvider（feature/account login/providers/EmailProvider.kt，现在是 object Mock）改成 class EmailProvider(authApi: AuthApi)：表单分「登录 / 注册」两种模式（注册多一个昵称字段）；密码最少 12 位（与后端一致）；AuthException 的每种 AuthError 映射到 account.error.* 文案（三语）；「忘记密码」→ requestPasswordReset，成功提示「重置邮件已发送，请在电脑或手机浏览器打开」",
       "启动续期：shell App 启动后，若当前会话有 accessToken 且 apiConfig.enabled，调 authApi.currentSession(session)：返回新会话 → repos.account.signIn(新会话)；返回 null → signOut 并 Toast「登录已过期，请重新登录」；抛 Network → 保持不变",
       "退出登录（我的 → 设置 → 账号与安全）：先 authApi.signOut(session)（失败忽略）再本地 signOut；注销账号：弹窗输入当前密码 → deleteAccount → 成功后本地登出并提示计划删除日期；WrongCurrentPassword 提示密码不对",
       "Android 调试包允许明文 http 访问联调地址：androidApp/src/debug/res/xml/network_security_config.xml（cleartextTrafficPermitted=true）+ debug manifest 引用；release 不放开",
       "12-02 产品负责人：登录接入后去掉演示的默认登录。① Plugins.authProviders 只留 EmailProvider(g.authApi) 和 GoogleProvider（没配 client id 时它自己隐藏）；删 DemoAccountProvider、PhoneOtpProvider（whatsapp / sms）、OrgAccountProvider 的注册行和不再被引用的文件 / 测试（后端没有这些登录方式，以后接时再加回）② AppGraph（shell AppGraph.kt:147-154）不再默认登录原型用户 Rina（u-demo）：所有模式启动都是未登录（游客学习、需要时去登录页）；feature/profile DemoLogoutLogic.kt 等只为演示账号存在的逻辑删掉，退出登录统一走 AuthApi.signOut + 本地登出 ③ 「我的」页的演示专区（载入 3 周学习记录 / 清空）是学习数据工具，不是登录，保留",
       "Plugins.kt：authProviders(g) 里 EmailProvider 改为 EmailProvider(g.authApi)"],
  reqs=["上述接线与界面；去掉演示默认登录", "单测：EmailProvider 两种模式与错误映射（假 AuthApi）；启动续期三个分支；启动默认未登录", "截图：login_email_signin、login_email_signup_error"],
  extra_allow=["feature/account/src/**", "feature/profile/src/**", "shell/src/**", "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt", "androidApp/src/main/kotlin/**", "androidApp/src/debug/**", "core/data/src/commonMain/kotlin/com/echinese/core/data/net/**", "core/data/src/androidMain/kotlin/com/echinese/core/data/net/**", "core/data/src/jvmMain/kotlin/com/echinese/core/data/net/**", "core/data/src/commonTest/kotlin/com/echinese/core/data/net/**"],
  accept=["截图：login_email_signin、login_email_signup_error", "./ci.sh 六项 0", "额外跑全量 ./ci.sh build 与 ./ci.sh test 并贴退出码"], ui=True)


t(id="Z-2", ms="M18", title="收尾 2：Mock 邮箱登录、查词加生词本落库、零基础结果页路由、词典字义、Mock 考纲主题", module=DATA, pkg="", pre=["B-8"], registry_edit=True,
  goal="把 AU-2、B-7、B-8、Z-1 评审遗留的 C 类问题收掉。逐条做，报告里逐条打勾。",
  ctx=[PDDOC,
       "契约已由 Claude 加好（只读）：DictEntry.pointId（core/model play/Dictionary.kt）、Route.ZeroStartRoute（core/model route/Route.kt）、KnowledgePoint.Char.meaning（core/model syllabus/Syllabus.kt）",
       "1 MockAuthApi（core/data mock/MockAuthApi.kt）实现邮箱方法：本机内存里记账号；signUpEmail 校验密码 ≥ 12 位、邮箱重复抛 EmailTaken；signInEmail 错误抛 InvalidCredentials；currentSession 原样返回；deleteAccount 校验密码；requestPasswordReset 什么都不做。演示包（不配 API_BASE_URL）邮箱登录可用",
       "2 查词「加入生词本」落库：DictionaryRepository 的实现（core/data 里查词用的那个）在构造 DictEntry 时填 pointId（考纲里同形的 word / char 考点）；查词面板点「加入生词本」→ repos.study.setFavorite(pointId, true)；pointId 为 null 时按钮不显示",
       "3 零基础结果页：feature/account 里零基础分支改为导航到 Route.ZeroStartRoute（新 ScreenEntry 注册在 Plugins.kt），不再用「无定级且 level = 1」推断；PlanResultRoute 只给定级结果用",
       "4 词典「字」一行释义取 KnowledgePoint.Char.meaning；Mock 考纲（core/data/mock/content/points-hsk*.json）给出现的字补 meaning（三语）",
       "5 Mock 考纲补 Word.topicIds：菜、点菜、菜单、服务员 等归饮食主题，考纲主题分组里不再落到「其他」"],
  reqs=["1–5 逐条完成，各有单测", "额外跑全量 ./ci.sh build 与 ./ci.sh test 并贴退出码"],
  extra_allow=["core/data/src/**", "core/data/mock/**", "feature/account/src/**", "feature/practice/src/**", "feature/learn/src/**", "interactions/cards/src/**", "engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/ui/**",
               "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt", "shell/src/jvmTest/**", "shell/src/commonTest/**", "engine/step/src/commonMain/kotlin/com/echinese/engine/step/stem/lookup/**", "engine/step/src/commonTest/**", "engine/step/src/jvmTest/**"],
  accept=["./ci.sh 六项 0"])


t(id="AU-3", ms="M18", title="调试包连预发服务器：信任自签名证书、预发地址配置", module=APP, pkg="", pre=["Z-2"],
  goal="调试包（applicationIdSuffix .v2dev）能连预发服务器 https://14.103.84.225 做邮箱开户（sign-up）、登录；正式包不放开任何证书。",
  ctx=[AUTH22,
       "预发服务器：https://14.103.84.225（自签名证书，CN 与 SAN 都是 IP 14.103.84.225，有效期到 2029-02-12）。Claude 已用 curl 实测：Origin 用 https://14.103.84.225 时 sign-up、登录、/v1/me、续期、注销全部成功，服务器不用改",
       "证书：用 `echo | openssl s_client -connect 14.103.84.225:443 -servername 14.103.84.225 2>/dev/null | openssl x509 -outform PEM` 取出，存为 androidApp/src/debug/res/raw/staging_ca.pem（公钥证书，可以进仓库）",
       "androidApp/src/debug/res/xml/network_security_config.xml（AU-2 已建，现在只放开明文 http）：加 <domain-config> 针对 14.103.84.225，trust-anchors 用 @raw/staging_ca 加 system；保留现有的明文 http 放开（本机联调还要用）。main / release 不动",
       "OkHttp 走系统的 network security config，一般不用改代码；如果发现 Ktor OkHttp 引擎不认，停下报告",
       "local.properties 不进仓库：在 docs/sop/22-邮箱登录接入.md 末尾加一节「连预发服务器」：API_BASE_URL=https://14.103.84.225、API_ORIGIN=https://14.103.84.225"],
  reqs=["证书文件 + debug network security config + sop/22 补一节", "单测或 Android 构建检查：debug 合并后的 manifest 引用 network_security_config；release 不引用"],
  extra_allow=["androidApp/src/debug/**", "docs/sop/22-邮箱登录接入.md"],
  accept=["./ci.sh 六项 0", "./ci.sh build 含 Android debug 与 release"])


t(id="Z-3", ms="M18", title="去掉「我的」页演示专区（载入 3 周学习记录 / 清空记录）", module=PRF, pkg="me", pre=["AU-3"], registry_edit=True,
  goal="12-04 产品负责人：邮箱注册已接通预发服务器，演示专区不再需要。「我的」页底部的演示专区整块去掉，相关代码和测试一起删。",
  ctx=[PDDOC,
       "现状：feature/profile me/DemoSection.kt（演示专区界面）、MeScreen.kt 里的 demo 参数与 onLoadDemo / onClearDemo、commonTest 的 DemoSectionTest.kt、MeTestFixtures.kt 与 jvmTest MeShotTest.kt 里的演示相关部分；shell AppGraph.kt 里 DataSourceMode.Demo 时构造的 DemoSeed（core/data study/DemoSeed.kt）",
       "删：DemoSection.kt、DemoSectionTest.kt、MeScreen / MeTab 的 demo 参数与相关状态、对应文案键（三语一起删）；AppGraph 不再构造 DemoSeed，repos.demo 保持 null；DemoSeed.kt 没有别处引用就删掉（含它的测试）",
       "不动：契约 Repositories.demo / DemoDataTools（只读，保留默认 null，Claude 以后统一清理）；其它演示用的 Mock 课程数据保留（不配 API_BASE_URL 时 App 仍用 Mock 内容）",
       "Plugins.kt 里 MeTab 的注册行按新参数改"],
  reqs=["删除演示专区及其代码、文案、测试", "截图：me_home（底部没有演示专区）"],
  extra_allow=["feature/profile/src/**", "shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt", "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt", "shell/src/commonTest/**", "shell/src/jvmTest/**",
               "core/data/src/commonMain/kotlin/com/echinese/core/data/study/DemoSeed.kt", "core/data/src/commonTest/**", "core/data/src/jvmTest/**"],
  accept=["截图：me_home", "./ci.sh 六项 0", "额外跑全量 ./ci.sh test 并贴退出码"], ui=True)


t(id="AU-4", ms="M18", title="本机学习数据按账号分开；退出登录回欢迎页；新账号走首次流程", module=DATA, pkg="study", pre=["Z-3"], registry_edit=True,
  goal="12-07 产品负责人：退出登录后回到欢迎（你好）页；游客期间的进度存在本机、归游客。现在本机只有一份学习数据，换账号或退出后都看到同一份——改成游客与每个账号各一份。",
  ctx=[PDDOC,
       "契约（只读）：core/model account/Account.kt 的 LocalOwner（GUEST、of(session)）",
       "数据现状：学习数据全部经 StudyStore（core/data study/StudyStore.kt）：attempt 表（作答，也是上传队列）+ kv 表里 study.* 与 score:* 键（StudyStorage.kt：目标、课进度、熟悉、收藏、环节日志、定级、模考成绩、分数快照）；课时断点在 settings/DbResumeStore.kt；account/PersistentAccountRepository.kt 还有一个 goal 键。设置（语言、皮肤等）、会话、内容缓存是整机共用，不分账号",
       "做法：① 迁移 core/data/src/commonMain/sqldelight/…/db/4.sqm：attempt 加列 owner TEXT NOT NULL DEFAULT 'guest' 并建索引；Attempt.sq 的查询都按 owner 过滤 ② DbStudyStore / MemoryStudyStore 构造时传 owner: () -> String，attempt 读写带 owner；kv 里的学习键对非游客加前缀 u/<owner>/（游客沿用现有不带前缀的键，老数据自然归游客）③ DbResumeStore 与 account 的 goal 键同样按 owner 区分 ④ AppGraph 用 LocalOwner.of(repos.account.session.value) 作为 owner；会话变化时调用 store 的 notifyChanged，让依赖 observe 的仓库和页面刷新（LocalStudyRepository / AttemptRecorder 若有内存缓存，owner 变了要作废）",
       "退出登录：本地登出后清掉「首次欢迎已完成」标记（core/data settings/OnboardingStore.kt），App 回到欢迎页（shell App.kt 的 showWelcome 门）；退出确认文案改为「退出后回到欢迎页；这个账号的学习进度保留在本机，下次登录可以继续」（三语）",
       "登录 / 开户（sign-up）后：如果这个账号在本机没有目标（study.goal），走首次流程（学习目的 → 考级设目标 → 定级可跳过 → 结果），否则直接进学习页",
       "DemoSeed.kt（Z-3 遗留，只剩测试在用）：挪到测试夹具或删掉，测试改用直接写 StudyStore"],
  reqs=["按上述实现；老数据升级后归游客，不丢",
        "单测：A 账号作答后切到 B 账号看不到、切回 A 还在；游客数据不受账号影响；迁移后老作答归 guest；退出后显示欢迎页",
        "额外跑全量 ./ci.sh build 与 ./ci.sh test 并贴退出码"],
  extra_allow=["core/data/src/**", "shell/src/**", "feature/account/src/**", "feature/profile/src/**", "feature/learn/src/**", "feature/practice/src/**"],
  accept=["./ci.sh 六项 0"])


PUSH23 = ("推送方案：docs/sop/23-推送方案.md（必读）。国内测试用极光（JPush），印尼正式用 FCM；客户端只认 PushService，换通道只换实现。"
          "已由 Claude 做好（只读）：core/platform api/Platform.kt 的 PushService.provider；core/data api/Api.kt 的 registerPushToken(token, platform, provider)；"
          "androidApp/build.gradle.kts 的产品变体 push = fcm | jpush（只启用 PUSH_PROVIDER 选中的一个，默认 fcm；assembleDebug 仍只出一个包，路径 build/outputs/apk/<变体>/…）；"
          "依赖：fcmImplementation firebase-messaging，jpushImplementation jpush 6.3.1 + jcore 5.6.0；manifest 占位符 JPUSH_PKGNAME / JPUSH_APPKEY / JPUSH_CHANNEL（AppKey 来自 local.properties 的 JPUSH_APPKEY）。不改构建脚本、不加依赖。")
t(id="PU-1", ms="M18", title="推送通道可替换：FCM 实现挪进 fcm 变体，新增极光实现（jpush 变体）", module=APP, pkg="", pre=["AU-4"], registry_edit=True,
  goal="按 sop/23 把客户端推送做成可替换：两个变体各有一个 createPushService()，壳只认 PushService；极光变体在国内真机能收到推送、点通知能跳到 route。",
  ctx=[PUSH23,
       "现状：androidApp/src/main/kotlin/com/echinese/app/platform/FcmPushService.kt、EchineseMessagingService.kt（引用 firebase）在 main；MainActivity.kt:85 直接 new FcmPushService；FCM 的 service 声明在 src/main/AndroidManifest.xml",
       "① 挪：两个 FCM 文件挪到 androidApp/src/fcm/kotlin/com/echinese/app/push/，FCM service 声明挪到 androidApp/src/fcm/AndroidManifest.xml；FcmPushService.provider = \"fcm\"",
       "② 新：androidApp/src/jpush/kotlin/com/echinese/app/push/：JPushService（PushService，provider = \"jpush\"）——token() = JPushInterface.getRegistrationID（为空时等 onRegister 回调）；tokenChanges 在注册成功 / 变化时发；messages：自定义消息（onMessage）的 extras 与通知的 extras 都转成 Map（type / title / body / route，与 shell parsePushMessage 一致）；requestPermission：Android 13+ POST_NOTIFICATIONS。接收器：继承 JPushMessageService 的类（以极光官方 Android 集成文档为准，注册在 androidApp/src/jpush/AndroidManifest.xml）；用户点通知 → 用 extras 里的 route 打开 MainActivity 并交给现有深链处理（shell links）",
       "③ 合规初始化：极光要求用户同意隐私政策后才开始采集——App 里调用 JCollectionAuth.setAuth(context, true) 再 JPushInterface.init；本卡先在应用启动时调用（测试包），并在代码注释标明上线前要接隐私同意弹窗；debug 包 setDebugMode(true)",
       "④ 两个变体各提供 fun createPushService(activity: ComponentActivity): PushService（同包同名），MainActivity 改为调用它；AppGraph 登记设备时调 registerPushToken(token, platform, push.provider)",
       "⑤ 未配置 JPUSH_APPKEY（为空）时 JPushService.token() 返回 null、不 init（与 FCM 没参数时的行为一致）",
       "⑥ 构建两个变体都要过：在工作区先默认（fcm）跑六项，再用 PUSH_PROVIDER=jpush 环境变量跑 ./gradlew :androidApp:assembleDebug :androidApp:assembleRelease（工作区没有 local.properties，环境变量生效）"],
  reqs=["①–⑥", "单测：极光消息 extras → Map 的转换；未配置 AppKey 时 token 为 null"],
  extra_allow=["androidApp/src/main/**", "androidApp/src/fcm/**", "androidApp/src/jpush/**", "androidApp/src/test/**", "shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt", "shell/src/commonTest/**"],
  accept=["./ci.sh 六项 0", "PUSH_PROVIDER=jpush 时 assembleDebug 与 assembleRelease 也通过（贴退出码）"])


t(id="PU-2", ms="M18", title="极光推送真机修复：通知小图标、前台提示、调试日志输出设备 ID", module=APP, pkg="", pre=["PU-1"],
  goal="12-08 真机联调：极光两条推送都到达手机，但极光日志报「build small icon failed, will not notify this notification」，通知栏没有显示；App 前台时也没看到提示。修好这两处，并让调试包打印设备 ID 便于定向测试。",
  ctx=[PUSH23,
       "证据（OPPO 真机 logcat，08:15:01 与 08:17:13 各一条，对应两次广播）：W/JIGUANG-JPush [NotificationHelper-pushcore] build small icon failed,will not notify this notification",
       "① 通知小图标：按极光官方 Android 集成文档的约定提供通知小图标资源（单色、透明底的白色图形；用一本打开的书或「中」字剪影，矢量 drawable 即可），放在 androidApp/src/jpush/res/ 下；如文档另有图标或通知渠道的要求一并满足。FCM 变体同样需要通知小图标（firebase 的 default_notification_icon meta-data），放 androidApp/src/fcm/ 下",
       "② 前台提示：App 在前台收到通知或自定义消息时，EchineseJPushMessageReceiver（PU-1 写的）应把 extras 转成统一 Map 交给 JPushService.messages，shell 现有逻辑会弹前台提示；本次真机没看到任何 EchineseJPush 日志，先确认回调是否被调用（onNotifyMessageArrived / onMessage）并修通",
       "③ 调试日志：debug 包在拿到 registrationId 时打一行 Log.i(\"EchinesePush\", \"jpush registrationId=...\")（release 不打）",
       "④ 单测覆盖 ② 的 extras 转换；构建两个变体（默认 fcm 跑六项，PUSH_PROVIDER=jpush 跑 assembleDebug / assembleRelease）"],
  reqs=["①–④"],
  extra_allow=["androidApp/src/main/**", "androidApp/src/fcm/**", "androidApp/src/jpush/**", "androidApp/src/test/**"],
  accept=["./ci.sh 六项 0", "PUSH_PROVIDER=jpush 时 assembleDebug 与 assembleRelease 也通过（贴退出码）"])


LEARN24 = ("方案：docs/sop/24-拉取后端内容方案.md（必读第 2、3 节）。后端 ~/code/learn 只读、不改；本地演示内容与 MockContentApi 不改。"
           "所有课走同一条管道：选课（级别 × 目的 → courseId）→ 拉课程包 → 转成现有题型插件的步骤 → 现有课时播放器播放 → 上报。题型插件、判分规则、课时页面不重写。"
           "契约已由 Claude 加好（只读）：core/data api/Api.kt 的 LearnContentApi / LearnProgressApi；core/model learn/LearnBackend.kt（LearnCatalogCourse / LearnEvent / LearnEventType / LearnEventResult / LearnLessonProgress）；"
           "core/model config/AppConfig.kt 的 courseSlots 与 CourseSlots（key / parse）；Repositories.courseForLevel 已改为不退回别的目的；BuildConfig 新键 COURSE_SLOTS（local.properties，例：1/exam=cr_a,2/exam=cr_b）。"
           "后端接口细节以后端代码为准：~/code/learn/apps/api/openapi.json、packages/edu/model/src/document.ts（课程文档）、packages/edu/specs/src/specs/*.ts（组件 payload 与判分）、packages/modules/teaching/server/src/delivery/routes.ts、packages/modules/learning/contracts/src/learning.ts。"
           "真实数据样例（预发服务器 2026-12-09 拉取）：core/data/src/jvmTest/resources/learn/（catalog.json、pack-*-manifest/entry/knowledge.json，两门课，覆盖 text / image / entry-card / choice(single/multiple/binary) / match / order / cloze / input）。")
t(id="CT-1", ms="M19", title="后端内容管道：拉取、缓存、选课表、课程结构转换、讲解与选择题适配", module=DATA, pkg="", pre=[],
  goal="配置了服务器地址时，学习页按「HSK 级别 × 学习目的」查选课表拿到后端课程，能打开课程大纲并播放其中的讲解卡、字词卡和选择题（单选 / 多选 / 判断）；其他组件本卡先走现有降级。",
  ctx=[LEARN24,
       "① HTTP：在 core/data/net 新增 LearnContentApi 实现（复用 apiClient(config, defaultApiEngine()) 的写法与工厂风格，如 createLearnContentApi(config)）；catalog 翻完 cursor；entry 校验 sha256 = manifest.entryHash，不一致抛异常；mediaUrl 拼 {baseUrl}/v1/delivery/packs/{packId}/versions/{v}/media/{assetId}",
       "② 后端课程文档解析模型放 core/data 内部（新包 com.echinese.core.data.learn，internal）：CourseDocument → outline（Unit 可选：没有单元的课按顺序归成一个单元）→ Lesson → Section → Card / Question / Group → ComponentInstance{id,type,version,payload: JsonObject}。未知字段忽略（ignoreUnknownKeys）",
       "③ 课程来源：新类 LearnCourseContent（实现现有 ContentApi，内部用 LearnContentApi）。courses()：读选课表 courseSlots（AppConfig 远程值与 BuildConfig COURSE_SLOTS 合并，本地值优先，便于测试包挂课），每个格子产出一个 CourseSummary(id=courseId, level, track=目的, title=后端标题)；同一 courseId 可出现在多个格子。course(courseId)→CourseOutline；lesson(lessonId)→CourseLesson；items(ids)。levels / points / papers / paper / questionTypes / packageManifest 后端没有：委托给构造时传入的另一个 ContentApi（壳传现有 MockContentApi，考纲 / 试卷继续用本地数据）",
       "④ 版本：**Item.version 是题型 payload 的版本，不是课程包版本**——必须用后端组件自己的 ComponentInstance.version（当前都是 1），否则引擎按 unsupported 把每一步降级成「需要更新 App」（1_000_000 > 插件支持版本 1）。CourseOutline / CourseLesson 的 version 才用课程包 contentVersion（semver 转 Int：major*1_000_000 + minor*1_000 + patch）；contentVersion 原文另外保存，上报事件时用它。缓存：课程包按「packId@contentVersion」不可变，存 content_blob（新 kind，如 learn_entry / learn_manifest / learn_knowledge）；启动后首次用到时查 catalogCourse 比较 contentHash，变了才重拉；没网用缓存；没缓存抛异常（现有仓库会显示错误态）",
       "⑤ 结构转换：课程 / 单元 / 课 / 环节的标题、顺序全部照后端；SectionOutline.kind / LessonSection.kind 用后端环节 id（se_…），summary 用环节标题（没有标题时用「第 N 部分」三语）。lessonId→courseId 索引：lesson(lessonId) 找不到时加载选课表里所有课再查",
       "⑥ 步骤展开（与后端网页端一致，docs/modules/learning/learning-engine.md）：讲解卡 = 一步；题 = 一步；题组 = 每道题一步，共享材料放进每道题的题干。Item.id = 后端 cd_ / q_ id；primaryPointId = lessonId（后端没有考点）；instruction 取 stem.instruction.text（instruction.key 形式的标准指令在本卡新增一张 key→三语文案表，key 清单见 ~/code/learn 的 player-helpers.ts / i18n）；explanation、hints 照搬",
       "⑦ 组件适配器（插件化）：新接口 internal interface LearnComponentAdapter { val type: String; val maxVersion: Int; fun toItem(...): Item? } + 注册表 LearnComponentAdapters（一种组件一个适配器，只允许新增行）。本卡实现：text / image / audio（讲解卡 → 现有 explain 卡类插件，媒体 URL 用 mediaUrl）、entry-card（→ word_card，数据取 knowledge.json 对应条目）、choice（single→single_choice，multiple→multi_choice，binary→true_false；正确答案写成现有 scoring：exact / set；optionsLanguage=translatable 时按界面语言取）。payload 形状照抄 core/data/mock/content/lessons/*.json 里同类型题的写法。不认识或版本过高的组件 → 返回 null，按现有降级只跳过这一步",
       "⑧ 接线：shell AppGraph 在 ApiConfig.baseUrl 非空时用 LearnCourseContent(createLearnContentApi(config), fallback = MockContentApi()) 作为 content；为空时保持现状。androidApp 把 BuildConfig.COURSE_SLOTS 传进去（照 API_BASE_URL 的传法）",
       "⑨ 学习页：环节 kind 不再是固定五种，StudyHomeModel 里「整课完成时把环节全部标成完成」改用本课实际的环节列表；空格子（courseForLevel 返回 null）时学习页给出「这门课正在制作中」的空状态（三语文案，不崩溃）",
       "⑪（评审补充）环节不再是固定五种：课程页（feature/learn 的 CourseLessonModel 等）与播放页（engine/lesson 的 sectionLabel 等）对不认识的 kind 用该环节的 summary 作标签、按实际环节列表显示，不显示 se_ id、不显示固定五个空行；本地演示课（固定五种）显示不变",
       "⑫（评审补充）学习页取课失败（配了服务器、无网且无缓存）显示错误态（三语「课程加载失败，检查网络后重试」+ 重试按钮），不向上抛",
       "⑩ 单测（jvmTest，用 resources/learn 下的真实样例，MockEngine 回放）：两门课解析与转换；每种已适配组件的 payload 与 scoring；未知组件降级；hash 不一致报错；选课表解析与格子查找；缓存命中不重复请求"],
  reqs=["①–⑩"],
  extra_allow=["core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**", "core/data/src/commonMain/kotlin/com/echinese/core/data/net/**", "core/data/src/commonTest/**", "core/data/src/jvmTest/**",
               "shell/src/commonMain/kotlin/com/echinese/shell/**", "shell/src/commonTest/**", "androidApp/src/main/**", "feature/learn/src/commonMain/**", "feature/learn/src/commonTest/**", "feature/learn/src/jvmTest/**",
               "engine/lesson/src/commonMain/**", "engine/lesson/src/commonTest/**", "engine/lesson/src/jvmTest/**"],
  accept=["./ci.sh 六项 0", "单测覆盖⑩各项"])

t(id="CT-2", ms="M19", title="后端内容管道：配对、排序、填空、输入题适配，填空补打字作答与文本归一化", module=DATA, pkg="", pre=["CT-1"],
  goal="后端课程里的 match / order / cloze / input 都能用现有题型插件播放，判出的对错与后端网页端一致。",
  ctx=[LEARN24,
       "在 CT-1 的 LearnComponentAdapters 注册表里新增：match → match（pairs 写成现有 match 的判分）；order → reorder（correctOrder → order 规则）；cloze → fill_blank（{{blankId}} 拆成句子与空槽；select 空 → 候选词；input 空 → 打字作答）；input → fill_blank 的单空打字形态",
       "现有 fill_blank 只能点选候选词：给 fill_blank 插件增加「打字作答」空（payload 里空槽声明 input:true；UI 是一个文本输入框；作答仍编码为 {\"blanks\": [...]}，打字空存文本），不影响现有候选词形态（现有演示题回归不变）",
       "判分：per_blank（及 exact）增加文本归一化参数 normalization：trim / trim-lower / trim-lower-stripPunct / collapse-space，并支持每空多个可接受答案（acceptedAnswers）；实现逐条对照 ~/code/learn/packages/edu/specs/src/common.ts 的归一化与 cloze.ts / input.ts / match.ts / order.ts 的 evaluate（含 partialCredit：none / proportional / position）",
       "对照测试：从后端 specs 的单测里摘出样例（输入 + 期望 outcome / score），写成本仓库的单测，App 判分结果必须一致；另用 resources/learn 真实样例跑一遍转换"],
  reqs=["四个适配器", "fill_blank 打字形态", "判分归一化与部分得分", "对照测试"],
  extra_allow=["core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**", "core/data/src/jvmTest/**", "core/data/src/commonTest/**",
               "interactions/objective/src/commonMain/kotlin/com/echinese/interactions/objective/fillblank/**", "interactions/objective/src/commonTest/**",
               "engine/scoring/src/commonMain/kotlin/com/echinese/engine/scoring/rules/**", "engine/scoring/src/commonTest/**"],
  accept=["./ci.sh 六项 0", "对照测试列出样例数量与全部通过"])

t(id="CT-3", ms="M19", title="后端内容管道：学习记录上报与课级进度", module=DATA, pkg="", pre=["CT-2"],
  goal="登录账号学后端的课时，开始课、每题作答、完成课会上报到后端；换手机登录后课程表能显示哪些课学过。",
  ctx=[LEARN24,
       "① HTTP：core/data/net 新增 LearnProgressApi 实现：会话 Cookie 与 Origin 的带法完全照 HttpAuthApi（从当前会话取 Cookie；没有登录时抛异常）；409 / 422 解析 problem+json 的 errors[].eventId 放进 rejected；401、网络错误抛异常",
       "② 事件来源：AttemptRecorder 收到的引擎事件里，只处理后端课程（courseId 来自选课表 / LearnCourseContent 的索引，id 以 cr_ 开头）。课开始 → lesson_started；每题判分（Q-… 题，后端 q_ id）→ activity_answered（outcome：满分 correct、0 分 incorrect、其余 partial）；课完成 → lesson_completed。讲解卡、字词卡不上报。contentVersion 用这节课所用课程包的版本（semver 原文）；occurredAt 用 UTC ISO（带 Z）；eventId 用随机 UUID",
       "③ 队列：事件先落本地（新表或现有 attempt 表的 synced 机制，按 LocalOwner 隔离；游客不入队）。上传时机：登录后、App 回到前台、每节课结束；一批 ≤ 100；accepted + duplicates 删除；rejected 丢弃；异常保留下次重试；队列上限 2000 条，超出丢最旧",
       "④ 进度：登录后（及切换账号后）对选课表里的每门课调 progress(courseId)，把 completedAt 合并进本地课程进度（只补「已完成」，不覆盖本地更新的记录），课程表显示正确",
       "⑤ 单测：MockEngine 回放 200 / 409 / 422 / 401；事件映射（三类事件、只报后端课、游客不报）；队列重试与丢弃；进度合并"],
  reqs=["①–⑤"],
  extra_allow=["core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**", "core/data/src/commonMain/kotlin/com/echinese/core/data/net/**", "core/data/src/commonMain/kotlin/com/echinese/core/data/study/**",
               "core/data/src/commonMain/sqldelight/**", "core/data/src/commonTest/**", "core/data/src/jvmTest/**", "shell/src/commonMain/kotlin/com/echinese/shell/**", "shell/src/commonTest/**"],
  accept=["./ci.sh 六项 0"])


t(id="AU-5", ms="M17", title="我的页：游客点头像 / 名字直接进登录，并给一句登录理由", module=PRF, pkg="", pre=["AU-4"], ui=True,
  goal="12-07 跟进项：登录入口太深（只在设置页里）。游客在「我的」页点头像或名字就能进登录页；登录完成回到「我的」页（LoginEntry 已是 nav.back，不改）。",
  ctx=["现状：feature/profile/src/commonMain/kotlin/com/echinese/feature/profile/me/MeScreen.kt 的 MeHeader 只显示头像首字母与名字（游客显示 profile.me.guest），不可点；登录入口在 SettingsGroups.kt:224/232（Route.LoginRoute(\"save_progress\")）",
       "① 游客（当前会话为空或 guest）时：头像与名字整块可点 → nav.go(Route.LoginRoute(\"save_progress\"))；名字下方加一行小字链接色文案「登录 / 注册 · 换手机进度也在」（三语，键 profile.me.guest.login_hint；印尼语 Masuk / Daftar · progres tetap ada di HP baru；英语 Sign in / Sign up · keep progress on any phone）；已登录时保持现状不可点",
       "② 游客判断用现有 MeUiState / 账号仓库已有的数据（如 session 或 isGuest），不新增契约；没有现成字段时在 MeLogic 里从 AccountRepository 当前会话推导",
       "③ 截图测试：游客态与登录态各一张（沿用该模块现有截图测试写法）；单测：游客点击发出 LoginRoute"],
  reqs=["①–③"],
  extra_allow=["feature/profile/src/commonMain/**", "feature/profile/src/commonTest/**", "feature/profile/src/jvmTest/**"],
  accept=["./ci.sh 六项 0", "截图两张"])


t(id="CT-4", ms="M19", title="后端课程离线：图片 / 音频提前下载，没网也能学", module=APP, pkg="", pre=["CT-3"],
  goal="学后端的课时，当前课和下一课的图片 / 音频提前下好；「自动下载下一单元」打开时在 Wi-Fi 下把下一单元也下好；断网后已下载的课能完整学（文字、图片、音频都在）。",
  ctx=[LEARN24,
       "契约（Claude 已加，只读）：core/platform api/Platform.kt 的 MediaCache（prefetch / cachedCount / clear）与 PlatformServices.media（默认 NoopMediaCache）",
       "① Android 实现 androidApp/src/main/kotlin/com/echinese/app/platform/AndroidMediaCache.kt：图片用 Coil 的 ImageLoader 预取进它的磁盘缓存（与界面 SubcomposeAsyncImage 用同一个 ImageLoader / 磁盘缓存，确保界面能命中）；音频下载到 cacheDir/media/（文件名用 URL 的哈希），AndroidAudioPlayer 播放网络音频前先查这个目录，有就播本地文件；wifiOnly 用 ConnectivityManager 判断；并发 ≤ 3；总上限 300MB，超出删最旧",
       "② 课程里的媒体清单：core/data 的 LearnCourseContent 新增 fun mediaUrls(lessonId): List<String> 与 fun unitMediaUrls(courseId, unitId)（从已转换的步骤 / 课程包 manifest 取图片与音频 URL，去重）",
       "③ 触发（shell AppGraph / 课时宿主）：打开一节后端课时 → prefetch(本课 + 下一课)；设置 autoDownloadNextUnit=true 时，完成一课后 prefetch(下一单元, wifiOnly=true)。设置页「存储」里的清除缓存同时调 media.clear()",
       "④ 课程包本身（entry / manifest / knowledge）CT-1 已缓存在 content_blob；本卡确认断网时 LearnCourseContent 走缓存（补单测：断网 + 有缓存 → 能取大纲和课）",
       "⑤ 单测：mediaUrls 从真实样例取到图片 / 音频；prefetch 只下载未缓存的；超上限删最旧（JVM 可测的部分放纯逻辑类）"],
  reqs=["①–⑤"],
  extra_allow=["androidApp/src/main/**", "androidApp/src/test/**", "core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**", "core/data/src/jvmTest/**", "core/data/src/commonTest/**",
               "shell/src/commonMain/kotlin/com/echinese/shell/**", "shell/src/commonTest/**", "feature/profile/src/commonMain/**", "feature/profile/src/commonTest/**"],
  accept=["./ci.sh 六项 0"])


t(id="CT-5", ms="M19", title="修复真机闪退：填空占位正则 \{\{…}} 在安卓上非法，改成不用正则的解析", module=DATA, pkg="", pre=["CT-3"],
  goal="OPPO 真机（Android，ICU 正则）打开「我的」页崩溃：java.lang.ExceptionInInitializerError ← java.util.regex.PatternSyntaxException: Syntax error in regexp pattern near index 13，模式 \{\{([^{}]+)}}。桌面 JVM 的 java.util.regex 允许未配对的 }，安卓的 ICU 不允许，所以单测全过、真机必崩。",
  ctx=["证据（真机 logcat 2026-12-10 00:13）：LearnComponentAdapters.<clinit>(LearnComponentAdapter.kt:64) ← needsKnowledge ← indexAllItems ← items ← StudyContentLoader.qtypeIndex ← LocalStudyRepository.weeklyPlan ← MeModel.load。Caused by: PatternSyntaxException \{\{([^{}]+)}} near index 13",
       "① core/data/src/commonMain/kotlin/com/echinese/core/data/learn/LearnClozeAdapter.kt:31 的 Regex(\"\\\\{\\\\{([^{}]+)}}\") 改成**不用正则**的解析：按 \"{{\" 与 \"}}\" 切分题干，取出空位 id 与顺序；未闭合的 \"{{\" 当普通文字；不引入任何 Regex / Pattern",
       "② 单测：用 core/data/src/jvmTest/resources/learn 里的真实 cloze 题干解析，断言空位 id 顺序与数量；再补『未闭合占位』『嵌套大括号』『空题干』三个边界用例，断言不抛异常",
       "③ 全仓检查（只报告，不改其它模块）：grep -rn \"toRegex()\\|Regex(\" 看有没有别的正则可能在 ICU 上非法（未配对的 }、\{、\} 之类）；有就写进报告，不自己改",
       "④ 六项门禁 + PUSH_PROVIDER=jpush / fcm 两个变体 assembleDebug 都要过"],
  reqs=["①–④"],
  extra_allow=["core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**", "core/data/src/commonTest/**", "core/data/src/jvmTest/**"],
  accept=["./ci.sh 六项 0", "报告里列出③的检查结果"])


t(id="CT-6", ms="M19", title="修复真机「需要更新 App」：步骤的 version 误用了课程包版本", module=DATA, pkg="", pre=["CT-5"],
  goal="真机连本机后端：课程拉到了、能进课，但每一步都显示「需要更新 App / 这种题型需要新版本 App」。原因是转换时把课程包 contentVersion（0.1.0 → 1_000_000）写进了 Item.version，而 Step.version 是题型 payload 版本、插件只支持 1，StepCatalog 判定 unsupported。",
  ctx=[LEARN24,
       "根因证据：engine/step api/StepCatalog.kt:42 `candidate.version > plugin.version -> reasons += ...`；core/data learn/LearnComponentAdapter.kt:40 注释与构造 Item 的 version 参数被赋成课程包版本（LearnCourseContent 的 versionInt）。",
       "① `LearnAdapterContext.version` 与所有构造 Item 的地方改用后端组件的 `ComponentInstance.version`（当前都是 1）；注释改成「组件 payload 版本」，不再写「课程包内容版本」。`LearnComponentAdapters.find(type, version)` 也用组件版本。",
       "② CourseOutline / CourseLesson 的 version 保持用课程包 contentVersion（semver → Int）不变；CT-3 上报事件用的 contentVersion 必须是 semver 原文，不能被这次改动影响（跑一遍 CT-3 的既有单测确认）。",
       "③ 单测：用 core/data/src/jvmTest/resources/learn 的真实样例转换后断言——每个 Item.version 等于该组件在后端文档里的 version（且 1..各插件支持的 maxVersion），不是 1000000；所有步骤的 type 都能被现有插件注册表（shell Plugins.kt 的 StepPlugin 集合）识别。",
       "④ 六项门禁，并确认 CT-1..CT-3 既有单测不回归"],
  reqs=["①–④"],
  extra_allow=["core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**", "core/data/src/commonTest/**", "core/data/src/jvmTest/**", "shell/src/commonTest/**"],
  accept=["./ci.sh 六项 0", "③ 的断言通过"])


t(id="CT-7", ms="M19", title="后端课程缓存带转换器版本：App 升级后旧缓存自动失效", module=DATA, pkg="", pre=["CT-6"],
  goal="真机回归发现：修好转换逻辑后直接覆盖安装，仍显示「需要更新 App」——因为 v2_lesson / v2_outline 缓存按课程版本号校验，而转换逻辑变了、课程版本没变，旧缓存（步骤 version=1000000）继续被使用；卸载重装才恢复。生产上这会让升级用户卡在旧数据上。",
  ctx=["现状：core/data content/ContentRepositories.kt 的 CachedCourseRepository 用 CourseOutline/CourseLesson 的 version 与缓存比对；LearnCourseContent 给的 version 只来自课程包 contentVersion。",
       "① 在 core/data learn 包加 `internal const val LEARN_CONVERSION_REV = 2`（转换逻辑变更时 +1；注释写清「改了组件适配器 / 结构转换就加一」）。",
       "② LearnCourseContent 返回的 CourseOutline.version / CourseLesson.version 改为 `LEARN_CONVERSION_REV * 1_000_000_000L + contentVersionInt`（Int 会溢出：用能容纳的方式，例如 1_000_000_000 * rev 已超 Int，改成 rev*100_000 + contentVersionInt 并保证 contentVersionInt < 100_000，或把 conversion rev 单独作为缓存键前缀——由你按现有缓存键结构选最简单且不溢出的做法，并在报告里说明）。",
       "③ 保证：升级前写入的缓存（没有 rev 或 rev 不同的）不会被命中；同一 rev 内版本比对逻辑与现在一致（不重复下载）。",
       "④ 单测：模拟「旧缓存 + 新 rev」不命中、同 rev 命中；rev 变化时 outline 与 lesson 都会重新转换。"],
  reqs=["①–④"],
  extra_allow=["core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**", "core/data/src/commonMain/kotlin/com/echinese/core/data/content/**", "core/data/src/commonTest/**", "core/data/src/jvmTest/**"],
  accept=["./ci.sh 六项 0"])


t(id="CT-8", ms="M19", title="网络图片显示 + 媒体离线预取（图片进 Coil 磁盘缓存，音频落本地文件）", module=APP, pkg="", pre=["CT-7"],
  goal="后端课程里的图片能直接显示；打开课时预取本课和下一课的图片 / 音频，「自动下载下一单元」在 Wi-Fi 下预取下一单元；断网后已预取的图片和音频照常可用。",
  ctx=[LEARN24,
       "12-10 产品决定方案一：用网络库直接加载媒体（以后还要接音视频）。Claude 已做（只读）：engine/step 依赖 coil-compose（api）+ coil-network-ktor3（安卓复用已有 Ktor + OkHttp，正式包 +16KB）；androidApp 依赖 coil-compose；core/platform 的 MediaCache.prefetchAssets(assets, wifiOnly) 与 MediaAsset(url, kind: image / audio / video)。",
       "① 图片显示：engine/step stem/image/ImageContent.kt 的 SubcomposeAsyncImage 现在可以加载 http(s) 地址；把文件里「不引入网络模块 / 由下载管理器缓存到本地后再加载」的过时注释改正；确认 StepHost.resolve 对 http(s) 地址原样返回；加载失败仍走现有占位图 + image_unavailable 事件。图片选项（engine/step stem/image/ImageOption.kt 等）同样能显示网络图片。",
       "② core/data learn/LearnMediaUrls.kt：mediaUrls / unitMediaUrls 改为返回 List<MediaAsset>（图片 / 音频分类型；来源是题干图片、图片选项 → image；题干音频、字词卡读音 / 例句读音 → audio），shell MediaPrefetch 改调 prefetchAssets。",
       "③ androidApp 新增 platform/AndroidMediaCache.kt 实现 MediaCache 并接进 PlatformServices.media：image → coil3 的 SingletonImageLoader.get(context).execute(ImageRequest)（与界面同一个单例，命中同一磁盘缓存）；audio / video → 下载到 cacheDir/media/<url 的 sha256>.<扩展名>（HttpURLConnection，走 network_security_config，预发自签名证书在 debug 可用），先写 .part 再改名；已存在的跳过；并发 ≤ 3；wifiOnly 用 ConnectivityManager 判断当前是否非计费网络；audio/video 目录总上限 300MB，超出按最后修改时间删最旧。prefetch(urls) 旧方法按扩展名猜类型后转 prefetchAssets。clear() 清空 media 目录与 Coil 磁盘缓存。",
       "④ AndroidAudioPlayer 播放网络音频前先查 cacheDir/media 对应文件，有就播本地文件。",
       "⑤ 单测：LearnMediaUrls 分类型（真实样例）；AndroidMediaCache 的纯逻辑（文件名、已存在跳过、超上限删最旧）抽成可在 androidApp/src/test 跑的类。",
       "⑥ 截图测试：engine/step 现有图片截图测试不能联网，保持用本地 / 内置图片；不要新增会访问网络的测试。"],
  reqs=["①–⑥"],
  extra_allow=["engine/step/src/commonMain/kotlin/com/echinese/engine/step/stem/image/**", "engine/step/src/commonMain/kotlin/com/echinese/engine/step/api/StepHost.kt", "engine/step/src/commonTest/**", "engine/step/src/jvmTest/**",
               "core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**", "core/data/src/jvmTest/**", "core/data/src/commonTest/**",
               "shell/src/commonMain/kotlin/com/echinese/shell/**", "shell/src/commonTest/**", "androidApp/src/main/**", "androidApp/src/test/**"],
  accept=["./ci.sh 六项 0", "PUSH_PROVIDER=jpush 与 fcm 两个变体 assembleDebug 通过"])


t(id="PF-1", ms="M19", title="点「学习」白屏很久：页面先画本地框架，缓存先显示，网络只在后台校验", module=LRN, pkg="", pre=["CT-7"], ui=True,
  goal="12-10 产品负责人真机反馈：点学习页白屏很久才有画面。页面框架是本地的，必须立刻显示；有缓存时内容也立刻显示；网络只用来在后台更新。",
  ctx=["根因（Claude 已查实）：",
       "A. feature/learn study/StudyHomeScreen.kt:78 `!state.loaded -> Unit`：数据没齐时整屏什么都不画（同样写法：lessonpage/CourseLessonScreen.kt:62、catalog/UnitGuideScreen.kt:64）。",
       "B. study/StudyTab.kt:41 `remember(repos, clock) { StudyHomeModel(...) }` 在 Tab 内容里：每次切回学习 Tab 模型重建，state 回到初始 StudyHomeUiState()（loaded=false），又白屏一次。",
       "C. core/data content/ContentRepositories.kt:194/223 的 outline / lesson 缓存：冷启动读到 content_blob 后先带 knownVersion 调接口校验，**校验完才返回**——网络在显示路径上。",
       "D. core/data learn/LearnCourseContent.kt：所有方法共用一把 Mutex（access.withLock），网络请求（catalog、catalogCourse 哈希校验、manifest / entry 下载）在锁里做；其它页面触发的长任务（indexAllItems 转换全部课、进度同步）会让学习页排队。",
       "① 学习页立刻有画面：!loaded 时画本地框架（顶部课程标题位 + 「今天这一课」卡片骨架 + 课程表 3 行骨架，骨架用 designsystem 现有颜色 token，不加动画或用 MotionLevel 分级）；CourseLessonScreen、UnitGuideScreen 同样处理。",
       "② 学习 Tab 的模型提到 Tab 外（随 graph / 导航宿主存活，或用 rememberSaveable + 在模型里缓存上一次状态），切回学习 Tab 立刻显示上一次的内容，再静默刷新。",
       "③ 缓存先显示：CachedCourseRepository 的 outline / lesson 有缓存（内存或 content_blob）时**立即返回缓存**，同时在后台协程（appScope）带 knownVersion 校验；版本变了更新缓存并让下次读取 / 观察者拿到新值。没有缓存时才等网络。保持现有「网络失败退回缓存」语义。",
       "④ LearnCourseContent：网络请求移出全局锁（锁只保护内存表的读写）；catalogCourse 哈希校验在后台做、不阻塞已有缓存的读取；按课程分锁或用 single-flight（同一个 courseId 的并发加载合并成一次），不同课程、不同页面互不排队。",
       "⑤ 调试包打一行耗时日志（Log 标签 EchinesePerf，release 不打）：学习页从进入到出现框架、到出现内容各多少毫秒；outline / lesson 取数是命中内存 / 命中本地缓存 / 走网络、各多少毫秒。",
       "⑥ 单测：假远端每个请求延迟 10 秒（虚拟时间）+ 已有本地缓存 → StudyHomeModel 在 100ms（虚拟时间）内给出含课程的状态；无缓存时先给 loaded=false 的框架态；同一课程并发 5 次 outline 只发 1 次网络；切 Tab 重进时立即拿到上一次状态。截图：学习页骨架态一张。"],
  reqs=["①–⑥"],
  extra_allow=["feature/learn/src/commonMain/**", "feature/learn/src/commonTest/**", "feature/learn/src/jvmTest/**",
               "core/data/src/commonMain/kotlin/com/echinese/core/data/content/**", "core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**", "core/data/src/commonTest/**", "core/data/src/jvmTest/**",
               "shell/src/commonMain/kotlin/com/echinese/shell/**", "shell/src/commonTest/**", "androidApp/src/main/**"],
  accept=["./ci.sh 六项 0", "截图：学习页骨架态", "⑥ 的单测全部通过"])


t(id="PF-2", ms="M19", title="第一次打开不用先下载：读安装包里的课程，后台更新；首次流程里提前加载", module=DATA, pkg="", pre=["PF-1"],
  goal="12-10 产品负责人：「没有哪个 App 开始进入就是要下载的」。第一次打开 App（或清数据后）进学习页，课程直接从安装包读出，立即显示；网络只在后台检查新版本；用户在首次流程里选完级别 / 目的，后台就开始准备那门课。",
  ctx=[LEARN24,
       "Claude 已做（只读）：tools/content/bundle.py（构建时把选课表里的课打进 androidApp/src/main/assets/learn-bundle/：catalog.json、<packId>@<contentVersion>/manifest.json、entry.json、knowledge.json、index.json；androidApp preBuild 自动执行）；契约 core/data api/Api.kt 的 fun interface LearnBundle { fun read(path): String? }。",
       "① core/data learn：新增 BundledLearnContentApi（实现 LearnContentApi，读 LearnBundle；catalog / catalogCourse / manifest / entry / knowledge 从包里读；mediaUrl 照常拼服务器地址）。",
       "② LearnCourseContent 取数顺序：内存 → content_blob 缓存 → 安装包 → 网络。有前三者之一就立即返回，同时在后台（appScope）问网络有没有新版本（catalog 的 contentHash 不同才下载新包），新包写进 content_blob，下次读取 / 观察者拿到新内容。安装包里的版本比缓存旧时用缓存。网络失败不影响已显示的内容。",
       "③ 安装包读取要在 IO 线程，不阻塞主线程；首屏只读需要的那门课（不要一次解析全部课）。",
       "④ 首次流程预热：shell 在学习目标（goal）的级别 / 目的确定或变化时，后台调用一次 courseForLevel + outline（不等结果、不阻塞导航），让走到学习页时内容已在内存。",
       "⑤ androidApp：MainActivity 把 LearnBundle { path -> assets 读取（不存在返回 null）} 传进 AppGraph（新增参数，默认 null）；AppGraph 有 bundle 时给 LearnCourseContent。",
       "⑦（sop/25 更新时机）后台检查新版本只在：冷启动；回到前台且距上次检查 ≥ 30 分钟；登录 / 切换账号后。新版本下载完**下一次进入页面**才显示，不在当前屏幕跳变；**正在上的课用旧版本学完**（课时会话持有自己那份 CourseLesson，不被替换），上报带旧 contentVersion。新包的结构版本不支持（manifest.contentSchemaVersion ≠ 1 或 schemaVersion ≠ 4）时继续用旧版本。下载的新包哈希 / 解析失败：丢弃，继续用当前版本。",
       "⑥ 单测（jvmTest 用 resources/learn 下的真实样例当安装包）：无缓存 + 网络每个请求延迟 10 秒（虚拟时间）→ courseForLevel 与 outline 在 100ms 内从安装包返回；网络上有新版本 → 后台下载后下次读取是新版本；网络失败 → 仍返回安装包内容；EchinesePerf 日志里标出命中「bundle」。"],
  reqs=["①–⑥"],
  extra_allow=["core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**", "core/data/src/commonMain/kotlin/com/echinese/core/data/content/**", "core/data/src/commonTest/**", "core/data/src/jvmTest/**",
               "shell/src/commonMain/kotlin/com/echinese/shell/**", "shell/src/commonTest/**", "androidApp/src/main/kotlin/**"],
  accept=["./ci.sh 六项 0", "⑥ 单测全部通过"])


t(id="PF-3", ms="M19", title="课程加载动画：毛笔按笔顺写「学」字（纸墨风格，按动效分级）", module=DS, pkg="", pre=["PF-1"], ui=True,
  goal="12-10 产品负责人：「课程可以设计个加载动画之类的吧」「可以加一下」。课程真要等（第一次下载新课、网络慢）时，骨架中间用墨色按笔顺写出「学」字，并配一句提示；快的时候（150ms 内）什么都不出，直接淡入内容。",
  ctx=["设计依据：design/动效规格-v2.md O2「加载 → 内容：保留上一屏或静态骨架（不做闪光扫动），内容 alpha 180」；docs/体感规范.md 低端机约束；动效只能走 MotionSpec.of(LocalMotion.current) 与 MotionLevel，不写 infiniteTransition。",
       "现有可复用：core/designsystem components/basic/Skeleton.kt 的 SkeletonBlock（静态骨架）；feature/learn lesson/LessonLoading.kt 的 LessonLoadingReveal（150ms 内不出骨架、到达后淡入）。",
       "① 新组件 core/designsystem components/hanzi/InkWriting.kt：`@Composable fun InkWritingLoader(modifier, caption: String?)`。72dp 见方的田字格（线用 colors.line，虚线中线），墨色（colors.ink）按笔顺逐笔描出「学」：每笔沿 median 从起点画到终点（Path + PathMeasure 截取长度，笔宽 7dp、圆头圆角），一笔 140ms、笔间停 40ms，写完整字停 400ms 后淡出重写；**最多写 3 遍**，之后停在写好的字上。用 LaunchedEffect + Animatable 驱动有限次数，不用 infiniteTransition。",
       "② 「学」的笔顺数据（Claude 提供，0–100 坐标，按书写顺序；放在组件同文件的 private 常量里）：1 点 [[30,12],[36,22]]；2 点 [[47,9],[51,19]]；3 撇 [[70,6],[61,20]]；4 点 [[18,30],[22,41]]；5 横钩 [[22,32],[80,32],[75,42]]；6 横撇 [[33,48],[64,48],[51,60]]；7 弯钩 [[51,60],[53,90],[45,88]]；8 横 [[15,72],[85,72]]。",
       "③ 动效分级：Full 按①；Reduced 整字直接淡入（110ms）不逐笔；Off 直接显示完整字。",
       "④ 文案（DesignStrings，三语）：ds.loading.preparing「正在准备课程…」/ Menyiapkan kursus… / Preparing your course…；ds.loading.slow「网络较慢，请稍候」/ Jaringan lambat, mohon tunggu / Slow network, please wait。caption 由调用方决定；组件内部：显示超过 3 秒后在 caption 下方加 ds.loading.slow。",
       "⑤ 接入：学习页（StudyHomeScreen）、课程页（CourseLessonScreen）、单元页（UnitGuideScreen）、课时加载（LessonLoadingReveal 的 skeleton 区域）。规则：数据没到时先显示 PF-1 的静态骨架；**等待超过 400ms 仍没到**才在骨架中央叠加 InkWritingLoader（caption = ds.loading.preparing）；内容到达后骨架与写字一起淡出、内容淡入（contentFadeMillis）。超时与失败仍用现有错误态（学习页 CourseLoadFailed）。",
       "⑥ 截图测试（jvmTest）：写字进行中第 4 笔、写完整字、Reduced 静态、学习页骨架 + 写字叠加 共 4 张；单测：最多 3 遍后停止（虚拟时间）、400ms 内到达不显示写字、Off 档直接终态。"],
  reqs=["①–⑥"],
  extra_allow=["core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/components/hanzi/**", "core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/i18n/DesignStrings.kt",
               "core/designsystem/src/commonTest/**", "core/designsystem/src/jvmTest/**",
               "feature/learn/src/commonMain/**", "feature/learn/src/commonTest/**", "feature/learn/src/jvmTest/**"],
  accept=["./ci.sh 六项 0", "截图 4 张"])


MEDIA26 = ("方案：docs/sop/26-音视频方案.md（必读，第 2 节是验收标准）。Claude 已做（只读）：androidApp 依赖 media3-exoplayer / -hls / -datasource-okhttp / -ui-compose 1.11.1（只用 foundation，不带 Material）；"
           "契约 core/designsystem slot/Video.kt（平台只实现 VideoEngine：VideoSession 内核 + Surface 画面 + preload；共享层用 VideoState / VideoSource / VideoCaption / VideoEvent / VideoOptions / VideoPositions，LocalVideoEngine / LocalVideoPositions 注入）；core/platform 的 AudioPlayer 与 MediaCache 接口不变。"
           "为以后 iOS（AVPlayer）着想：控制条、封面、加载圈、字幕、全屏、续播一律写在共享层，平台层只做播放器内核与画面。")
t(id="MD-1", ms="M20", title="音视频基础：ExoPlayer 播音频、共享缓存、离线预取写进同一个缓存", module=APP, pkg="", pre=["FX-2"],
  goal="音频播放从 MediaPlayer 换成 ExoPlayer；音频 / 视频共用一个磁盘缓存，播放时边播边存，离线预取也写进这个缓存，断网照常播；网络统一走 OkHttp。",
  ctx=[MEDIA26,
       "① androidApp/platform 新增 MediaInfra（单例，随 Application / MainActivity 创建一次）：一个 OkHttpClient（连接 / 读超时 15 秒）；Media3 SimpleCache（目录 cacheDir/media3，LeastRecentlyUsedCacheEvictor 500MB，StandaloneDatabaseProvider）；CacheDataSource.Factory（上游 OkHttpDataSource.Factory，FLAG_IGNORE_CACHE_ON_ERROR）。",
       "② AndroidAudioPlayer 改用 ExoPlayer（用 ①的数据源）：保留现有 AudioPlayer 接口与 AudioState 语义（Loading / Playing(position,duration) / Failed / Idle）、TTS 分支、倍速（PlaybackParameters）、「同时只播一个」；音频焦点（AudioAttributes USAGE_MEDIA + handleAudioFocus=true）；Activity 销毁时 release。",
       "③ AndroidMediaCache：audio / video 预取改用 Media3 CacheWriter 写进 ①的 SimpleCache（删除 HttpURLConnection 下载与 cacheDir/media 目录逻辑，启动时把旧目录删掉）；图片仍走 Coil。cachedCount 用 cache.isCached；clear() 清 SimpleCache 与 Coil 磁盘缓存。并发 ≤ 3，wifiOnly 逻辑保留。",
       "④ 单测：androidApp/src/test 里可测的纯逻辑（缓存键、并发与 wifiOnly 判断）；保留 CT-8 既有用例并改到新实现。",
       "⑤ 两个推送变体 assembleDebug / assembleRelease 通过；报告里贴两个变体的 release 包大小。"],
  reqs=["①–⑤"],
  extra_allow=["androidApp/src/main/**", "androidApp/src/test/**"],
  accept=["./ci.sh 六项 0", "报告列出包大小"])

t(id="MD-2", ms="M20", title="视频播放器：平台层 ExoPlayer 内核 + 共享层控制条（iOS 可复用），按 sop/26 体验标准；后端 video 组件接入课时", module=DS, pkg="", pre=["MD-1"], ui=True,
  goal="课时里的视频（后端 video 组件）用我们自己的播放器播放，达到 sop/26 第 2 节全部体验标准；控制条等界面全部在共享层，iOS 以后只需实现 VideoEngine。",
  ctx=[MEDIA26,
       "① 平台层 androidApp/platform/AndroidVideoEngine.kt 实现 VideoEngine：create() 返回基于 ExoPlayer 的 VideoSession（MD-1 的 CacheDataSource；mp4 与 HLS；state 每 200ms 更新 position / buffered；onRenderedFirstFrame → firstFrameRendered；PlaybackParameters 倍速；音频焦点 handleAudioFocus=true；clipStart/End 用 ClippingConfiguration）；Surface() 用 media3-ui-compose 的 PlayerSurface（SURFACE_TYPE_SURFACE_VIEW）；**同一时间只有一个 session 在播**（新的 play 时暂停其它）；preload() 用 CacheWriter 缓存开头 3 秒。MainActivity 经 CompositionLocalProvider(LocalVideoEngine provides …) 注入（或经 shell App 参数传入，选改动最小的）。切后台（Activity onStop）时暂停所有 session。",
       "② 共享层 core/designsystem components/video/VideoPlayer.kt：`@Composable fun VideoPlayer(source: VideoSource, modifier: Modifier = Modifier, options: VideoOptions = VideoOptions(), onEvent: (VideoEvent) -> Unit = {})`。用 LocalVideoEngine 创建 / 释放 session（DisposableEffect），用 engine.Surface 画面；控制条用 designsystem 现有组件与 Tokens（不用 Material）：播放 / 暂停、进度条（含缓冲段，可拖，拖动时显示目标时间）、已播 / 总时长、双击左右半屏 ±10 秒、倍速、字幕开关（中文 / 拼音 / 界面语言）、全屏；3 秒无操作自动隐藏、点画面显示。没有引擎时只画封面占位（16:9，colors 取 Tokens）。",
       "③ 体验细节（逐条对照 sop/26 第 2 节）：firstFrameRendered 前一直盖着封面（posterUrl 或纯色），**不出现黑屏**；Buffering 持续 > 300ms 才显示加载圈；全屏 = 共享层的全屏层（同一个 session 换一个 Surface，不重新加载）+ 平台隐藏系统栏 / 横屏（经 VideoEvent.Fullscreen 让 androidApp 处理，或在 VideoEngine 的 Android 实现里处理），返回键先退出全屏（designsystem 的 LocalBackInterceptors）；续播：LocalVideoPositions 按 source.id 读写，看完 ≥ 95% 下次从头；失败显示「视频加载失败」+ 重试（三语，DesignStrings）。",
       "④ 续播存储：shell 用本机 kv（StudyStore 或 settings 的 kv 表，按 LocalOwner 区分）实现 VideoPositions 并注入 LocalVideoPositions。",
       "⑤ 后端 video 组件：core/data learn 新增 LearnVideoAdapter（type=video；payload：media → mediaUrl、startSeconds / endSeconds → clip、captions LocalizedText → 字幕整段文本作为单条 cue），转成讲解卡里的视频块；讲解卡插件（interactions/cards explaincard）遇到视频块调用 designsystem 的 VideoPlayer。课时里「继续」不强制看完；VideoEvent.Progress / Completed 经 host.event(\"video_progress\") 发出。下一步含视频时调用 LocalVideoEngine.current?.preload。MediaPrefetch 把视频以 MediaAsset.Kind.VIDEO 预取（只在 wifiOnly 满足时整段）。",
       "⑥ 测试：共享层 VideoPlayer 用假的 VideoEngine / VideoSession 做单测与截图（未开始：封面；加载中：封面 + 加载圈；播放中控制条；失败态；全屏层）；续播「≥95% 从头」的纯逻辑单测；LearnVideoAdapter 单测（构造含 video 组件的课程文档样例）。真机体验由 Claude 验收。"],
  reqs=["①–⑥"],
  extra_allow=["androidApp/src/main/**", "androidApp/src/test/**", "shell/src/commonMain/kotlin/com/echinese/shell/**", "shell/src/commonTest/**",
               "core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/components/video/**", "core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/i18n/DesignStrings.kt",
               "core/designsystem/src/commonTest/**", "core/designsystem/src/jvmTest/**",
               "core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**", "core/data/src/jvmTest/**", "core/data/src/commonTest/**",
               "interactions/cards/src/commonMain/kotlin/com/echinese/interactions/cards/explaincard/**", "interactions/cards/src/commonTest/**", "interactions/cards/src/jvmTest/**"],
  accept=["./ci.sh 六项 0", "截图 5 张（封面 / 加载 / 控制条 / 失败 / 全屏层）"])


t(id="FX-1", ms="M19", title="稳定 AppFlowShotTest：等待文字超时 3 秒在高负载下偶发失败", module=SH, pkg="", pre=[],
  goal="shell 的 AppFlowShotTest.waitForText（第 228 行附近）用 3000ms 超时，机器负载高（并行构建）时已两次偶发 ComposeTimeoutException，单独重跑全部通过。让它在高负载下也稳定。",
  ctx=["证据：2026-12-10 01:32 与 2026-12-11 09:17 两次预检 `:shell:jvmTest` 失败，均为 AppFlowShotTest.waitForText 的 ComposeTimeoutException: Condition still not satisfied after 3000 ms；单独重跑 3/3 通过。",
       "① waitForText 的超时改为 10_000ms（用一个具名常量，注释写明原因）；同文件其它 waitUntil 如果也是 3000ms 一并改用该常量。",
       "② 不改被测代码，不删断言，不加 sleep。",
       "③ 连跑 `./gradlew :shell:jvmTest --tests \"*AppFlowShotTest*\"` 3 次，贴退出码。"],
  reqs=["①–③"],
  extra_allow=["shell/src/jvmTest/**"],
  accept=["./ci.sh 六项 0"])


t(id="FX-2", ms="M19", title="稳定 shell 全部截图测试：等待超时统一 10 秒（高负载下偶发失败）", module=SH, pkg="", pre=["FX-1"],
  goal="FX-1 只修了 AppFlowShotTest，12-11 09:50 预检又在 Z1ShotTest.waitForText（5000ms）偶发超时，单独重跑 3/3 通过。shell/src/jvmTest 里还有多处 waitUntil(timeoutMillis = 5_000)。一次统一修好。",
  ctx=["现有短超时：AppFlowShotTest.kt:186、SkinSunsetShotTest.kt:39/55/66、SettingsLanguageShotTest.kt:66/97/101/113、Z1ShotTest.kt:71/143 等（grep -rn \"timeoutMillis = \" shell/src/jvmTest）。",
       "① 在 shell/src/jvmTest 新增一个共享常量文件（如 ShotTestTiming.kt：`internal const val SHOT_WAIT_TIMEOUT_MILLIS = 10_000L`，注释写明：并行构建时 CPU 繁忙，5 秒偶发不够）；所有 waitUntil / waitForText 改用它；AppFlowShotTest 的 WAIT_TIMEOUT_MILLIS 也改为引用它。",
       "② 不改被测代码，不删断言，不加 sleep。",
       "③ `./gradlew :shell:jvmTest` 连跑 3 次，贴退出码。"],
  reqs=["①–③"],
  extra_allow=["shell/src/jvmTest/**"],
  accept=["./ci.sh 六项 0"])

for _x in T:
    # 题干块与选项渲染器需要在 shell/Plugins.kt 注册
    if _x["id"].startswith("T-"):
        _x["register"] = True
    # D-01 现在是组件画廊，不再是其他任务的前置
    _x["pre"] = ["S-01" if p == "D-01" else p for p in _x["pre"]]
    _x["pre"] = list(dict.fromkeys(_x["pre"]))
