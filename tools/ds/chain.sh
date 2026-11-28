#!/usr/bin/env bash
# 逐张派单（sop/11）：上一张卡合并（工作区删除）后，对下一张先预检，可派单才派。
# 用法：tools/ds/chain.sh <ID> [<ID> …] > /tmp/ds-chain-xxx.log 2>&1 &
# 日志行：=== <ID> start / end / wait merge / PREFLIGHT FAIL / ALL DONE（监控按这些行触发）。
cd "$(dirname "$0")/../.."
AUTHOR=(-c user.name=berich0709 -c user.email=xupangpang0709@gmail.com)
prev=""
for id in "$@"; do
  if [ -n "$prev" ]; then
    echo "=== wait merge $prev $(date +%H:%M)"
    while [ -d "../echinese-v2-wt/$prev" ]; do sleep 30; done
  fi
  if [ ! -f ".ds/runs/$id/preflight.md" ] || ! grep -q "可派单" ".ds/runs/$id/preflight.md" || [ -n "$prev" ]; then
    tools/ds/preflight.sh "$id" >/dev/null 2>&1
    grep -q "结论：可派单" ".ds/runs/$id/preflight.md" || { echo "=== PREFLIGHT FAIL $id $(date +%H:%M)"; exit 1; }
    git add -A ".ds/runs/$id/preflight.md" && git "${AUTHOR[@]}" commit -qm "预检 $id" -q
  fi
  echo "=== $id start $(date +%H:%M)"
  tools/ds/run.sh "$id" --transport gui > "/tmp/ds-$id.out" 2>&1
  echo "=== $id end $(date +%H:%M) exit $?"
  grep -m1 "exit_code" "$(ls -td .ds/runs/$id/2*/ | head -1)report.md"
  ./gradlew --stop >/dev/null 2>&1
  prev=$id
done
echo "=== ALL DONE"
