# 评审意见 B-6 第 1 轮

结论：退回
A 类 0 条 / B 类 2 条 / C 类 0 条

订正、单元能力标题与要点页、环节时长完成，门禁通过。答题纸缺逐题作答数据——卡没给契约（执行者停下报告正确）。

## B 类
| # | 问题 | 已做 | 执行者要做什么 |
|---|---|---|---|
| B1 | LessonState 没有逐题作答记录，LessonSession.kt 只读 | 卡已精确放开 LessonSession.kt，写明 LessonAnswer 的形状 | 按卡加 answers / LessonAnswer，完成答题纸、截图 lesson_done_sheet 与单测 |
| B2 | 「收进错题本」没有写入接口 | 卡已改：不做收进，改「去错题本」 | 面板底部按钮改为去错题本 |

## 退回消息

卡已更新（B 类）：① 本卡允许改 engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/LessonSession.kt：LessonState 加 answers: List<LessonAnswer>，新类 LessonAnswer(stepId, response: JsonObject?, result: ScoreResult?, skipped: Boolean = false) 放同一文件；check() 判分后追加一条，skipCategory() 给当前题追加 skipped = true；不改其它行为。② 「收进错题本」不做（答错已自动进错题本），面板底部改「去错题本」→ BookRoute("mistakes")。然后完成答题纸、lesson_done_sheet 截图和对 / 错 / 未作答单测。其余已完成部分不要动。跑六项检查并贴真实退出码，额外跑全量 ./ci.sh test。
