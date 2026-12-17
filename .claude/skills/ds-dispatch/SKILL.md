---
name: ds-dispatch
description: 在 echinese-v2 里给 DeepSeek 写任务卡、派卡、验收、合并时用。规定卡号前缀（本会话 / Claude 派的卡一律 XLG- 开头），避免和其它终端派的卡撞工作区。
---

# 派卡规则（echinese-v2）

## 卡号前缀（必须遵守）

派卡脚本按卡号建工作区：`../echinese-v2-wt/<卡号>`、分支 `ds/<卡号>`；目录已存在就直接复用（`tools/ds/run.sh:15`）。多个终端同时派卡时，**同名卡号会进同一个工作区，互相覆盖**。

- **Claude（本终端）写的卡，卡号一律以 `XLG-` 开头**，例如 `XLG-FX-4`、`XLG-CC-0`。前置依赖写全名（`pre=["XLG-FX-4"]`）。
- 其它终端用自己的前缀或无前缀；不要派、不要验收别人前缀的卡，也不要动他们的工作区 / 分支（如 `echinese-v2-cc`、`cc`、`ds/<无前缀>`）。
- 新卡写之前先查重：`ls ../echinese-v2-wt/` 与 `git branch --list 'ds/*'`，卡号不能已存在。

## 流程

1. 契约 / 只读文件由 Claude 改；卡里需要放开的只读精确路径要**逐个列文件**（glob 不放开 `.ds/readonly.txt` 里的精确路径）。
1b. 改动后端内容转换（`core/data/.../learn/` 的适配器 / 转换输出）的卡，要求里必须写「LEARN_CONVERSION_REV 加 1」：否则真机已有的转换缓存不失效，新逻辑不生效（XLG-FX-7 第 1 轮）。
2. 写卡：`tools/tasks/tasks_data.py` → `python3 tools/tasks/gen_tasks.py docs/tasks` → 只提交卡相关文件。
3. 预检：`tools/ds/preflight.sh <卡号>`（要求主分支干净、基线四项全绿）。
4. 派卡：`nohup tools/ds/chain.sh <卡号…> > /tmp/ds-chain-<名>.log &`，用 Monitor 盯 `start|end|exit|FAIL|ALL DONE|wait merge`；重开监控前先看日志尾。
5. 验收：工作区变基 main → `tools/ds/gate.sh <卡号>` → 看截图 → 后端 / 性能 / 媒体 / 界面相关的卡**上真机** → 写 `.ds/runs/<卡号>/review-N.md`（A/B/C 类）→ 通过 `tools/ds/accept.sh <卡号> "<提交信息>"`，不通过 `tools/ds/fix.sh <卡号> N` 退回同一会话。
6. 提交信息结尾带 `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`，提交身份 `berich0709 <xupangpang0709@gmail.com>`；推送只在用户要求时做（`git push origin main`）。
