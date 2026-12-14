# 评审意见 RB-5 第 1 轮

结论：退回（契约缺口，Claude 已补）
A 类 0 条 / B 类 2 条 / C 类 0 条

③ P1-15 计时按 Clock 截止点完成，3 个回归测试，质量好。执行者正确停在契约边界。

## B 类（已补契约）
| # | 阻塞 | 处理 |
|---|---|---|
| B1 | ④ 预检：ExamRuntime 只读、open 没有失败返回 | 契约加 ExamRuntime.preflight(paper)，宿主先调；不改 open |
| B2 | ①② 草稿 / 待提交：feature 层没有存储入口 | StudyRepository 加默认方法 paperDraft / putPaperDraft / pendingPaperResults / putPendingPaperResult；LocalStudyRepository 实现 |

## 退回消息
卡 RB-5 已补 ⑥（docs/tasks/RB-5.md），工作区已变基到最新 main（含新契约）。请在现有改动上继续：

1. ④：PaperEntry 开考前调 runtime.preflight(paper)，非空 → 显示预检失败态（exam.preflight.title，可返回），不 open。截图 exam_preflight_failed。
2. ①：草稿 JSON（作答、当前位置、开考时刻墙钟）经 repos.study.paperDraft / putPaperDraft 存取；作答变化时保存（合并写入，不要每次按键都写）；重进恢复，剩余时间 = 时限 −（现在 − 开考时刻），已超时直接自动交卷；交卷后删草稿。练习模式不存。
3. ②：交卷写成绩失败 → 显示 exam.result.save_failed + exam.result.retry；同时 putPendingPaperResult 存一份，备考页打开时 pendingPaperResults 逐条补写，成功后删除。截图 exam_result_save_failed。
4. core/data study 里 LocalStudyRepository 实现四个方法（kv，按 owner 前缀）。
5. 补 ⑤ 的测试；重跑六项。
