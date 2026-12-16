#!/usr/bin/env bash
# 返工（docs/sop/11-评审与返工回路.md 第 2、3 节）：把 .ds/runs/<ID>/review-<N>.md 里的「退回消息」追加到同一个 DeepSeek 会话继续实现。
# 用法：tools/ds/fix.sh <任务ID> [轮次N，默认最新的 review]
# review-N.md 里用「## 退回消息」一节写给执行者的话（模板 tools/ds/review-template.md）。
set -euo pipefail
cd "$(dirname "$0")/../.."
ROOT="$PWD"; ID="$1"; N="${2:-}"
DIR="$ROOT/.ds/runs/${ID}"
[ -n "$N" ] || N=$(ls "$DIR"/review-*.md 2>/dev/null | sed -E 's/.*review-([0-9]+)\.md/\1/' | sort -n | tail -1)
REVIEW="$DIR/review-$N.md"; [ -f "$REVIEW" ] || { echo "没有 $REVIEW"; exit 1; }
FIRST=$(ls -d "$DIR"/2*/ | sort | head -1)
SID=$(grep -m1 'session_id' "$FIRST/report.md" | sed -E 's/.*`([^`]+)`.*/\1/')
[ -n "$SID" ] || { echo "找不到首轮 session_id"; exit 1; }
LOG="$DIR/fix$N"; mkdir -p "$LOG"
awk '/^## 退回消息/{f=1;next} /^## /{f=0} f' "$REVIEW" > "$LOG/task.md"
[ -s "$LOG/task.md" ] || { echo "$REVIEW 没有「## 退回消息」"; exit 1; }
WT0="$(dirname "$ROOT")/echinese-v2-wt/${ID}"
# 卡或契约可能在评审时更新过（B 类）：先把工作区变基到最新 main，执行者才能看到新版卡、scope 才按新卡检查
( cd "$WT0" && git add -A && git -c user.name=berich0709 -c user.email=xupangpang0709@gmail.com commit -q --allow-empty -m "wip: ${ID} 返工前" && git rebase -q "${DS_BASE:-main}" && git reset -q --soft HEAD~1 && git restore --staged . ) || { echo "工作区变基失败，请手动处理"; exit 1; }
BRIDGE="${DSH_BRIDGE:-$HOME/Documents/deepseek-harness/default-workspace/dsh-bridge/claude-plugin/mcp/dsh-bridge-server.py}"
WT="$(dirname "$ROOT")/echinese-v2-wt/${ID}"
env DS_SANDBOX=1 "ORG_GRADLE_PROJECT_kotlin.compiler.execution.strategy=in-process" python3 "$BRIDGE" run --task-file "$LOG/task.md" --cwd "$WT" --log-dir "$LOG" \
  --session-id "$SID" --permission-mode workspace-write --approval-policy never --timeout-ms "${DS_TIMEOUT_MS:-3600000}" --transport gui
