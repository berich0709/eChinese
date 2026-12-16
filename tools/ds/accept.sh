#!/usr/bin/env bash
# 合并一张已验收的卡（docs/sop/11-评审与返工回路.md）：
# 前提：.ds/runs/<ID>/ 下最新的 gate-N.md 结论为「门禁通过」，最新的 review-N.md 结论为「通过」。
# 用法：tools/ds/accept.sh <任务ID> "<提交说明>"
set -euo pipefail
cd "$(dirname "$0")/../.."
ROOT="$PWD"; ID="$1"; MSG="$2"
DIR="$ROOT/.ds/runs/${ID}"
G=$(ls "$DIR"/gate-[0-9]*.md 2>/dev/null | grep -E 'gate-[0-9]+\.md$' | sort -V | tail -1 || true)
R=$(ls "$DIR"/review-*.md 2>/dev/null | sort -V | tail -1 || true)
[ -n "$G" ] && grep -q "结论：门禁通过" "$G" || { echo "缺少通过的门禁记录（tools/ds/gate.sh ${ID}）"; exit 1; }
[ -n "$R" ] && grep -q "^结论：通过" "$R" || { echo "缺少结论为「通过」的评审意见（$DIR/review-N.md）"; exit 1; }
WT="$(dirname "$ROOT")/echinese-v2-wt/${ID}"
AUTHOR=(-c user.name=berich0709 -c user.email=xupangpang0709@gmail.com)
TRAILER="Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
( cd "$WT" && git add -A && { git diff --cached --quiet || git "${AUTHOR[@]}" commit -qm "$MSG

$TRAILER"; } )
# 主分支在验收期间可能前进了（Claude 的契约 / 卡片提交）：先把卡的分支变基到最新 main
( cd "$WT" && git rebase -q "${DS_BASE:-main}" )
git merge -q --ff-only "ds/${ID}"
# 执行者在沙箱里把 Gradle 用户目录放在工作区内（.gradle/user-home），守护进程会把目录写回来：先停掉再删
pkill -f "$WT/.gradle" 2>/dev/null || true; sleep 1
git worktree remove --force "$WT" 2>/dev/null || true
if [ -d "$WT" ] && git merge-base --is-ancestor "ds/${ID}" "${DS_BASE:-main}"; then rm -rf "$WT"; git worktree prune; fi
python3 - "${ID}" <<'PY'
import json,sys;p='tools/tasks/status.json';d=json.load(open(p));d[sys.argv[1]]='done';json.dump(d,open(p,'w'),ensure_ascii=False,indent=1)
PY
python3 tools/tasks/gen_tasks.py docs/tasks >/dev/null
git add -A tools/tasks docs/tasks && git "${AUTHOR[@]}" commit -qm "看板：${ID} 完成（gate $(basename "$G")、review $(basename "$R")）

$TRAILER"
git log --oneline -2
