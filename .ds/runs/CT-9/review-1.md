# 评审意见 CT-9 第 1 轮（真机，连预发）

结论：退回
A 类 1 条 / B 类 1 条 / C 类 1 条

门禁 6 项全 0。真机（OPPO，覆盖安装，连预发 v5）：
- 预发课程 cr_acgu4s58pdeq 正常打开，内容 259ms；清单 / 课程内容从安装包读（EchinesePerf：manifest bundle 19ms、entry bundle 152ms）；旧 v4 缓存没有导致报错。
- 注册预发测试账号，学完第 1 课（讲解、字词卡、单选、判断，100%）。队列里的事件格式正确：activity_answered 带 points[{pointId: ci_h1l1q1a00000, outcome: correct, score 1, maxScore 1}] 与 durationMs；lesson_started / lesson_completed 各一条。

## A 类
| # | 问题 | 证据 |
|---|---|---|
| A1 | 课时结束后没有上传：学完 1 分钟后 learn_event 表仍有 4 条；切后台再回前台后才清空 | 真机 learn_event 表：完成后 4 行 → 回前台后 0 行 |

## B 类
| # | 问题 | 处理 |
|---|---|---|
| B1 | 上传结果没有任何日志：accepted / duplicates / rejected 都从队列删除，真机上无法区分「后端收下了」还是「后端拒收被丢弃」 | 加调试日志（见退回消息） |

## C 类
| # | 问题 | 处理 |
|---|---|---|
| C1 | 仓库层 EchinesePerf 把「从安装包读到」记成 outline … network（下层日志是 bundle） | 本卡顺手改：仓库层按下层实际来源记 |

## 退回消息
真机连预发验证：课程能打开，事件格式正确（points、durationMs 都对）。两个问题：

1. **课时结束没有触发上传**：学完第 1 课后 1 分钟，learn_event 表仍有 4 条（lesson_started、2 条 activity_answered、lesson_completed），切到后台再回前台才被清空。请查 AttemptRecorder → LearnEventReporter.uploadAfterLesson 这条路径（例如上传在 lesson_completed 入队之前就启动了、或者课时结束事件没有走到这里），修好并补一个单测：课时完成后（虚拟时间）队列被上传、为空。
2. **上传结果加调试日志**：debug 包每次上传打一行 `EchinesePerf: learn upload sent=N accepted=A duplicates=D rejected=R`；被拒的再逐条打 eventId 与后端给的 code（如 point_not_found、question_not_found）；网络 / 401 等异常打 `learn upload failed <异常类名>`。release 不打。
3. 顺手：仓库层 EchinesePerf 的 outline / lesson 来源按下层实际来源记（安装包读到的记 bundle，不要记 network）。

改完重跑六项（test 全量）。Claude 会再上真机学一节，看日志里 accepted 是否等于发送条数、rejected=0。
