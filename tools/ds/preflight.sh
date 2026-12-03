#!/usr/bin/env bash
# 派单前预检（docs/sop/11-评审与返工回路.md 第 4 节 ①）：主分支干净、基线 rules / build / test / lint 全绿、卡的前置都已完成。
# 用法：tools/ds/preflight.sh <任务ID…>   结果写 .ds/runs/<ID>/preflight.md（基线只跑一次，多张卡共用）
set -uo pipefail
cd "$(dirname "$0")/../.."
dirty=$(git status --porcelain --untracked-files=no)
[ -z "$dirty" ] || { echo "主分支有未提交改动，先提交：$dirty"; exit 1; }
base=""
for c in rules build test lint; do ./ci.sh $c >/tmp/preflight-$c.log 2>&1; rc=$?
  # Kotlin 增量编译缓存损坏（"FqNames can't be derived"）与代码无关：清掉出错模块后重试一次
  if [ $rc -ne 0 ] && grep -q "FqNames can't be derived" /tmp/preflight-$c.log; then
    for t in $(grep -o "Execution failed for task ':[^']*'" /tmp/preflight-$c.log | sed -E "s/.*'(:[^']*):[^:']*'/\1/" | sort -u); do ./gradlew -q "$t:clean" >/dev/null 2>&1; done
    ./ci.sh $c >/tmp/preflight-$c.log 2>&1; rc=$?
  fi
  base+="| \`./ci.sh $c\` | $rc |"$'\n'; [ $rc -eq 0 ] || fail=1; done
for ID in "$@"; do
  mkdir -p ".ds/runs/${ID}"
  pre=$(python3 - "${ID}" <<'PY'
import json,sys,re
sys.path.insert(0,'tools/tasks'); from tasks_data import T
st=json.load(open('tools/tasks/status.json')); card=[x for x in T if x['id']==sys.argv[1]][0]
pre=", ".join(f"{p}:{st.get(p,'todo')}" for p in card['pre']) or "无"
# 卡的要求提到注册（Plugins.kt / 注册表 / builtIn…），但没有注册权限也没把注册文件放进允许路径 → B 类卡缺陷（sop/11：注册表路径缺失已重复出现，改为预检拦截）
text=" ".join(card['reqs']+card['accept']+[card['goal']])
needs=any(k in text for k in ["Plugins.kt","注册一行","注册行","注册表","builtIn"])
allowed=card['register'] or any("Plugins.kt" in a or "builtIn" in a or "TextOption.kt" in a for a in card['extra_allow'])
if needs and not allowed: pre+=" | 注册权限缺失:todo"
print(pre)
PY
)
  { echo "# 预检 ${ID}（$(date '+%F %H:%M')，main $(git rev-parse --short HEAD)）"; echo; echo "| 基线 | 退出码 |"; echo "|---|---|"; printf "%s" "$base"; echo; echo "前置：$pre"
    if [ -n "${fail:-}" ] || echo "$pre" | grep -q ":todo\|:running"; then echo; echo "结论：不可派单"; else echo; echo "结论：可派单"; fi; } > ".ds/runs/${ID}/preflight.md"
  tail -1 ".ds/runs/${ID}/preflight.md" | sed "s/^/${ID} /"
done
