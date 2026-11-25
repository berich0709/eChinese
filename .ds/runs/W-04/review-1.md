# 评审意见 W-04 第 1 轮

结论：通过
A 类 0 条 / B 类 1 条 / C 类 0 条

门禁 gate-1.md 全部 0，整机截图 38 张。13 个文件切到唯一容器；LessonRouteEntry + 旧 LessonEntry 合并为 LessonEntry；V2Completion → LessonCompletion；验收 grep 只剩 AppGraph。+454 / -965。

## B 类

| # | 问题 | 处理 |
|---|---|---|
| B1 | 快速测试 QuickCheckEntry 仍依赖旧定级卷接口（placementPaper / placementOutcome），v2 没有等价物；卡没给出决定 | 认可执行者不自行设计。W-05 决定：新流程的快速测试走「目标页 → 课时播放器播 quick-hsk3 → 结果页」（v0.3 真机已验证），旧 QuickCheckEntry 与 OnboardingGate 的 QuickCheckRoute 分支删除 |

## 执行者的假设（认可）

- 「下一课」只保留新课程路径（nextCourseLesson），旧 NextLesson 删除：认可。
- 完成页连续天数改由学习记录 dailySummaries、副标题改由大纲：认可（新路径以前副标题为空，现在有值）。
- ReviewEntry 暂从旧 learning 取复习课、App.kt 仍读 graph.repos：W-05 收口。

## 退回消息

（无）
