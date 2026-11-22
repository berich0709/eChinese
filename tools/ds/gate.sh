#!/usr/bin/env bash
# 独立门禁（docs/sop/11-评审与返工回路.md 第 4 节 ③）：在卡的工作区里跑全部检查，结果写 .ds/runs/<ID>/gate-<N>.md。
# 用法：tools/ds/gate.sh <任务ID> [模块…]   模块用于 shot（截图测试），默认取卡的模块
set -uo pipefail
cd "$(dirname "$0")/../.."
ROOT="$PWD"; ID="$1"; shift || true
WT="$(dirname "$ROOT")/echinese-v2-wt/${ID}"
[ -d "$WT" ] || { echo "没有工作区 $WT"; exit 1; }
DIR="$ROOT/.ds/runs/${ID}"; mkdir -p "$DIR"
N=1; while [ -e "$DIR/gate-$N.md" ]; do N=$((N+1)); done
MODS=("$@")
# 没有界面的卡（任务卡 ui=False）不跑截图检查
UI=$(python3 -c "import sys;sys.path.insert(0,'tools/tasks');from tasks_data import T;print([x for x in T if x['id']=='${ID}'][0]['ui'])" 2>/dev/null || echo True)
if [ ${#MODS[@]} -eq 0 ] && [ "$UI" = "True" ]; then
  m=$(grep -m1 '^- 模块：' "docs/tasks/${ID}.md" | sed -E 's/^[^`]*`([^`]+)`.*/\1/')
  [ -n "$m" ] && [ "$m" != ":" ] && MODS=("$m")
fi
cd "$WT"
row() { local name="$1"; shift; "$@" >"$DIR/gate-$N-$(echo "$name" | tr ' :/' '___').log" 2>&1; local rc=$?; echo "| \`./ci.sh $name\` | $rc |"; [ $rc -eq 0 ]; }
fail=0
{
  echo "# 门禁 ${ID} 第 $N 轮（Claude 独立运行，$(date '+%F %H:%M')）"; echo
  echo "| 命令 | 退出码 |"; echo "|---|---|"
  row "rules" ./ci.sh rules || fail=1
  row "build" ./ci.sh build || fail=1
  row "test" ./ci.sh test || fail=1
  row "lint" ./ci.sh lint || fail=1
  for m in ${MODS[@]+"${MODS[@]}"}; do row "shot $m ${ID}" ./ci.sh shot "$m" "${ID}" || fail=1; done
  row "scope ${ID}" ./ci.sh scope "${ID}" || fail=1
  echo
  echo "截图：$(ls build/shots/${ID} 2>/dev/null | wc -l | tr -d ' ') 张（工作区 build/shots/${ID}）；日志：.ds/runs/${ID}/gate-$N-*.log"
  echo; [ $fail -eq 0 ] && echo "结论：门禁通过" || echo "结论：门禁未通过"
} > "$DIR/gate-$N.md"
cat "$DIR/gate-$N.md"; exit $fail
