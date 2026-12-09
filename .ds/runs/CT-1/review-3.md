# 评审意见 CT-1 第 3 轮（真机回归）

结论：退回
A 类 1 条 / B 类 1 条 / C 类 0 条

真机（OPPO，Android）连本机后端：课程列表、课程包都拉到了，学习页出现「HSK 1 · 问候与自我介绍」，进课正常；但**每一步都显示「需要更新 App / 这种题型需要新版本 App」**。

## 根因
StepCatalog 判断 `candidate.version > plugin.version` 即 unsupported。转换时把课程包 contentVersion（0.1.0 → 1_000_000）写进了 Item.version，而插件只支持 version 1。

## B 类（卡写错了，已改）
卡 ④ 原文要求「Item 的 version 用课程包版本」，是错的：Item.version 是题型 payload 版本。卡已改为「Item.version = ComponentInstance.version；课程包版本只给 CourseOutline / CourseLesson，并另存供上报」。

## 退回消息
卡 CT-1 已更新（④ 那一句），工作区已变基到最新 main（含 CT-2..CT-5）。请修：

1. `LearnAdapterContext.version` 与构造 Item 时的 `version` 改用后端组件的 `ComponentInstance.version`（当前都是 1），并把注释改对（这是 payload 版本，不是课程包版本）。
2. 课程包的 contentVersion 继续给 CourseOutline / CourseLesson 的 version（那两处保留）；另外确保上报（CT-3 的事件）拿到的仍是课程包 semver 原文，不受影响。
3. 补单测：用 resources/learn 真实样例转换后，断言**每个 Item 的 version 都等于该组件在后端文档里的 version**（且 ≤ 各插件支持的最高版本），不是 1000000；再加一条回归断言：所有步骤的 type 都能被现有插件注册表识别。
4. 重跑六项，报告里贴真机修复后的验证方式（若有）。
