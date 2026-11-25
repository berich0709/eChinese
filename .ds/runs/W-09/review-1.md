# 评审意见 W-09 第 1 轮

结论：通过（部分；剩余项由 Claude 在 W-06 做）
A 类 0 条 / B 类 1 条 / C 类 0 条

门禁 gate-1.md 全部 0；整机截图 37/37 与 main 一致。① 引擎夹具改用 samplePaper + 测试内 fake，删 mockRepositories 兼容壳与 MockLearningRepository；⑤ 删 License.sq + 3.sqm。

## B 类（卡的问题）

| # | 问题 | 处理 |
|---|---|---|
| B1 | ②③④ 要删的文件在只读清单里，卡只给了 glob；③ 还牵涉只读的 designsystem slot（NodePlugin / CourseLayout）和 AiService.advice | 执行者正确停下并给出证据。这些都是契约层改动，转由 Claude 在 W-06 一并处理 |

## 退回消息

（无）
