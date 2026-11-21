# 成熟语言学习产品的内容与数据模型（公开资料，2026-11-21）

> 调研助手整理。外网页面多数打不开，事实来自搜索结果原文摘要，重要字段落地前需逐条打开链接核对。

## 1. 多邻国

### 内容层级
- 旧版 skill tree（2018–2022）：课程 → unit（以 Checkpoint 结束）→ skill（主题）→ 5 个 crown level + Legendary → 每级若干 lesson → challenge。每 unit 25–30 skill、每 skill 5 级、每级 5–6 课。https://research.duolingo.com/papers/portnoff.edm21.pdf 、https://blog.duolingo.com/new-duolingo-home-screen-design
- 新版 path（2022-11-01）：section（标 CEFR）→ unit（主题，tips 改名 guidebook 挂在 unit 上）→ level（路径圆点 ≈ 旧 skill 的一个 crown level）→ 若干 lesson。不同 skill 的 level 按间隔重复交错排列。level 类型：普通课、个性化练习、单元复习、Story、Radio、Roleplay（前两种含多节课）。线性解锁，可用「Jump here」测试跳级。https://duoplanet.com/duolingo-levels/ 、https://duolingo.fandom.com/wiki/Jump_here%3F
- session = 一次课（接口 POST /2017-06-30/sessions，type 如 SKILL_PRACTICE），不是内容层级。

### 题目（challenge）
- 早期 6 种：name、listen、translate、form、speak、judge。贡献者文档：Select、Translate、Reverse translate、Translate(tap)、Assist、Form、Match、Judge、Name、Character intro/match/select、Select pronunciation、Listen、Listen tap、Speak。
- 非官方字段：type、prompt、choices、correctIndex(es)、correctSolutions、correctTokens、displayTokens、pairs；session 顶层：id、learningLanguage、fromLanguage、type、challenges[]。

### 词实体（lexeme）
- 旧 /vocabulary/overview：lexeme_id、word_string、normalized_string、infinitive、pos、gender、skill、strength（0–1）、strength_bars（0–4）、last_practiced(_ms)、related_lexemes[]。https://github.com/KartikTalwar/Duolingo
- HLR 数据集（Settles & Meeder 2016）：每条 = 一个用户一次练习对一个词：p_recall、timestamp、delta、user_id、learning_language、ui_language、lexeme_id、lexeme_string、history_seen/correct、session_seen/correct。p = 2^(−Δ/h)，h = 2^(Θ·x)；误差降 45%+、日活参与 +12%。https://github.com/duolingo/halflife-regression

### 用户学习数据
- xp_summaries 每天一条：date、gainedXp、dailyGoalXp、streakExtended、frozen、repaired。

### Birdbrain（个性化选题）
- IRT 式逻辑回归预测答对概率；题目难度 = 组成特征（题型、词汇）难度之和；每题 SGD 更新（类 Elo）；从约 200 道候选题挑 14 道，偏好中等难度。https://blog.duolingo.com/learning-how-to-help-you-learn-introducing-birdbrain

### 内容生产
- 设计师定学习目标顺序（对齐 CEFR）与场景 → 内容开发者写「原始内容」→ 算法生成练习、AI 补全可接受答案；每节课一个固定题池，出题再个性化；LLM 用模板提示词生成、人工审核。https://blog.duolingo.com/how-duolingo-experts-work-with-ai/

## 2. 其他产品
- SuperChinese：8 级 × 24 单元覆盖 HSK1–5，单元按场景；课内顺序 词汇语法 → 对话 → 复习测验 → 口语；按遗忘曲线复习；备考拆到 SuperTest。知识点是否独立实体未查到。
- HelloChinese：Main Course 2.0 按新 HSK 重建，2500+ 词、430+ 语法点，固定顺序 + Pit Stop；SRS 复习。
- Anki：notes（id、guid、mid、tags、flds、sfld、csum）、笔记类型（字段 + 卡片模板，一条笔记按模板生成多张卡）、cards（nid、did、ord、type、queue、due、ivl、factor、reps、lapses）、revlog（id、cid、ease 1–4、ivl、lastIvl、factor、time、type）。https://github.com/ankidroid/Anki-Android/wiki/Database-Structure
- FSRS：due、stability、difficulty（1–10）、elapsed_days、scheduled_days、reps、lapses、state（New / Learning / Review / Relearning）、last_review。
- Memrise：新版一门语言一个课程，拆成 scenario（学习 + 复习）；同一个词全局只学一次（词是全局实体）。
- Busuu：CEFR 级别 → chapter → lesson（语法 / 词汇 / 听说读写）→ 活动；新词进 SRS。
- LingoDeer：unit → 2–5 lesson + 语法 Learning Tips、Knowledge Cards、SRS 词卡。

## 3. 可借鉴的模式

| 维度 | 常见做法 | 对 HSK App 的建议 |
|---|---|---|
| 内容层级 | 等级（对标 CEFR）→ 单元（主题）→ level / lesson → session → 题 | HSK 级别 → 单元 → 课 → 题 |
| 知识点实体 | lexeme、全局词、Anki note 独立于课程 | 词、语法点、汉字、考点做成独立实体，课程只引用 |
| 题和知识点 | 题目包含词，词作为难度特征；一条内容按模板生成多张卡 | 每道题必须挂考点（多对多，主 / 辅），题型、技能为字段；「知识点 × 题型模板」批量生成 |
| 内容生产 | 原始内容 + 模板 / LLM 生成 + 人工审核；每课一个题池 | 课程定顺序，题池供个性化抽题 |
| 学习记录 | 题级事件 + 每次对每个词一条 + 每日汇总 | 三层：作答事件、用户 × 知识点状态、用户 × 日汇总 |
| 掌握度 | strength 0–1；HLR 半衰期；能力值 + 题目难度 | 用户 × 知识点存 strength / stability；题目存难度 |
| 复习调度 | SM-2 / FSRS 字段 + revlog | FSRS 字段作用在知识点上，保留 revlog |
