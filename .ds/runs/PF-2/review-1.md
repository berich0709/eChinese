# 评审意见 PF-2 第 1 轮

结论：退回
A 类 1 条 / B 类 0 条 / C 类 0 条

门禁：rules / build / lint / scope = 0，**test = 1**（Claude 全量运行）。

## A 类
| # | 问题 | 证据 |
|---|---|---|
| A1 | 新增的结构版本校验（supportsLearnClient）让既有测试 `shell` 的 `LearnStepRegistryTest` 失败：它的假远端 `manifest()` 返回空 JsonObject，被判为 unsupported pack schema | `LearnContentException: unsupported pack schema for pack-registry@1.0.0`（LearnPackStore.kt:64 ← LearnStepRegistryTest.kt:45）；报告里只跑了 core:data 与部分模块，没跑全量 `./ci.sh test` |

## 退回消息
`./ci.sh test` 全量失败：shell/src/commonTest/kotlin/com/echinese/shell/LearnStepRegistryTest.kt 的假远端 `manifest()`（第 96 行）返回空 JsonObject，被你新加的 `supportsLearnClient()` 拒绝（LearnContentException: unsupported pack schema for pack-registry@1.0.0）。

校验逻辑本身是对的，不要放宽。请修测试：让假远端返回合法清单（schemaVersion=4、contentSchemaVersion=1，以及 entryHash 等测试用到的字段，和该文件第 150 行附近的写法一致）。然后**全量**跑 `./ci.sh test`（不是只跑 core:data），连同另外五项一起贴退出码。
