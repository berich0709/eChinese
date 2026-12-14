# 评审意见 RB-3 第 1 轮

结论：退回（卡缺口）
A 类 0 条 / B 类 1 条 / C 类 0 条

门禁 6 项全 0。①②③⑤ 完成：DONE 单调且保留最早 completedAt；per_blank max = 空数；OrderRule 两侧丢弃；reload 用版本号快照，不会把新目标覆盖回旧值。

## B 类
| # | 问题 | 处理 |
|---|---|---|
| B1 | ④ 空步骤保护要改 LessonSession.kt，它是只读精确路径，卡里只给了 glob | 卡已单独放开 LessonSession.kt |

## 退回消息
卡 RB-3 已单独放开 engine/lesson 的 LessonSession.kt（工作区已变基到最新 main）。请补做 ④ P1-16：LessonSession 构造时空步骤列表不 resolve(0)，进入「本课暂无可学内容」态（三语文案），上报一次解析问题；feature/learn 课时宿主显示该空态，可返回。补测试：空步骤不崩溃、显示空态。另外确认 ⑤ 的验收：Z1ShotTest 连跑 10 次全过（贴结果）。重跑六项。
