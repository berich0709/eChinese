#!/usr/bin/env bash
# 把一张任务卡派给 DeepSeek 执行。用法：tools/ds/run.sh <任务ID> [--transport gui]
# - 从 main 新建工作区 ../echinese-v2-wt/<ID>（分支 ds/<ID>）
# - 提示词 = 固定前言 + AGENTS.md + 任务卡
# - 通过 dsh-bridge 命令行模式执行，完整日志写到 .ds/runs/<ID>/
set -euo pipefail
cd "$(dirname "$0")/../.."
ROOT="$PWD"
# 基线分支：默认 main；在集成工作区（如 echinese-v2-cc，分支 cc）里派卡时设 DS_BASE=cc
ID="$1"; shift || true
BRIDGE="${DSH_BRIDGE:-$HOME/Documents/deepseek-harness/default-workspace/dsh-bridge/claude-plugin/mcp/dsh-bridge-server.py}"
WT="$(dirname "$ROOT")/echinese-v2-wt/$ID"
LOG="$ROOT/.ds/runs/$ID/$(date +%Y%m%d-%H%M%S)"
mkdir -p "$LOG"

if [ ! -d "$WT" ]; then
  git worktree add -q -b "ds/$ID" "$WT" "${DS_BASE:-main}"
  cp local.properties "$WT/" 2>/dev/null || true
fi

{
  cat tools/ds/preamble.md
  printf '\n\n---\n\n# 附：AGENTS.md（编码规范）\n\n'
  cat AGENTS.md
  printf '\n\n---\n\n# 任务卡\n\n'
  cat "docs/tasks/$ID.md"
} > "$LOG/task.md"

# Gradle / Android 的缓存目录在工作区之外，需要额外授权写入
ADD_DIRS=(--add-dir "$HOME/.gradle" --add-dir "$HOME/.android" --add-dir "$HOME/.kotlin")
mkdir -p "$HOME/.kotlin"
# 界面模式（DSH 桌面端侧边栏可实时观看）不支持额外授权目录；Gradle 检查由验收方补跑
case " $* " in *" gui "*|*"--transport=gui"*) ADD_DIRS=() ;; esac

# Kotlin 编译放在 Gradle 进程内，避免守护进程写沙箱外的临时目录（变量名带点号，只能用 env 传）
env DS_SANDBOX=1 "ORG_GRADLE_PROJECT_kotlin.compiler.execution.strategy=in-process" python3 "$BRIDGE" run --task-file "$LOG/task.md" --cwd "$WT" --log-dir "$LOG" \
  --permission-mode workspace-write --approval-policy never --timeout-ms "${DS_TIMEOUT_MS:-3600000}" ${ADD_DIRS[@]+"${ADD_DIRS[@]}"} "$@"
