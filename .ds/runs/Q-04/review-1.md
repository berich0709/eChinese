# 评审意见 Q-04 第 1 轮

结论：退回
A 类 0 条 / B 类 1 条 / C 类 0 条

PromptTextStem 实现、取文顺序（explainLang → id → en，不取 zh）、容错与截图都符合卡；执行者遇到允许路径不足时停下报告、没有越界，正确。

## B 类（卡缺陷 → Claude 已改卡，执行者按新版继续）

| # | 问题 | 已做 | 执行者要做什么 |
|---|---|---|---|
| B1 | 卡要求「加进 builtInStems()」，但注册文件不在允许路径 | 卡已改：register = True，允许在 shell/Plugins.kt 只增行注册（执行者建议的方案 2）；不改 builtInStems() | 在 Plugins.stems 追加一行注册 |

## C 类计数 / 模板改进

「卡要求注册但没给注册文件路径」在 sop/11 统计里已出现 4 次（注册表路径），本次第 5 次 → 升级处理：tools/ds/preflight.sh 新增检查——卡的要求提到注册而没有注册权限时判为「不可派单」。

## 退回消息

返工（第 1 轮，B 类：卡已更新）。任务卡 Q-04 已改为允许在 `shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt` 新增注册行（只增行，不改已有行），按你建议的方案 2 继续，其余不要动：

B1 在 `Plugins.kt` 的 `stems` 列表（`builtInStems() + listOf(` 那一段）末尾追加一行 `PromptTextStem,`，并加 `import com.echinese.engine.step.stem.text.PromptTextStem`；不要改 `builtInStems()`，`TextOption.kt` 不动。

改完照旧跑 `./ci.sh rules`、`build`、`test`、`lint`、`shot :engine:step Q-04`、`scope Q-04`，贴真实退出码；报告仍按 ## 结论 / ## 改动 / ## 检查 / ## 未完成 / ## 假设。
