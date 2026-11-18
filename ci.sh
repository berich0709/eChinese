#!/usr/bin/env bash
# eChinese v2 门禁脚本。每个子命令失败时退出码非 0。
#   ./ci.sh rules                  模块依赖规则（R1–R7）
#   ./ci.sh build [模块]           编译（默认：全部 JVM 目标 + Android Debug 包）
#   ./ci.sh test  [模块]           JVM 单测
#   ./ci.sh lint  [模块]           代码规范检查（硬编码颜色、硬编码文案等）
#   ./ci.sh shot  [模块] [任务ID]  截图测试，输出到 build/shots/<任务ID>/
#   ./ci.sh size                   Release 包体预算检查（≤ 10MB）
#   ./ci.sh scope <任务ID>         改动是否只在任务卡「允许修改的路径」内
#   ./ci.sh all                    rules + build + test + lint
set -euo pipefail
cd "$(dirname "$0")"
G="./gradlew --console=plain -q"
cmd="${1:-all}"; shift || true
mod="${1:-}"

task_for() { # 模块路径 + 任务名 → gradle 任务；不传模块就是全部
  if [ -n "$mod" ]; then echo "${mod}:$1"; else echo "$1"; fi
}

case "$cmd" in
  rules) $G checkModuleRules ;;
  build)
    if [ "$mod" = ":androidApp" ]; then $G :androidApp:assembleDebug
    elif [ -n "$mod" ]; then $G "$(task_for compileKotlinJvm)" "$(task_for compileAndroidMain)"
    else $G jvmMainClasses :androidApp:assembleDebug; fi ;;
  test) $G "$(task_for jvmTest)" ;;
  lint) python3 tools/ci/lint.py ${mod:+"$mod"} ;;
  shot)
    id="${2:-adhoc}"
    $G "$(task_for jvmTest)" -Proborazzi.test.record=true -Pechinese.shotId="$id"
    python3 tools/ci/collect_shots.py "$id" ${mod:+"$mod"} ;;
  size) $G :androidApp:assembleRelease && python3 tools/ci/size.py ;;
  scope) python3 tools/ci/scope.py "${mod:?用法：./ci.sh scope <任务ID>}" ;;
  all) "$0" rules && "$0" build && "$0" test && "$0" lint ;;
  *) echo "未知子命令：$cmd" >&2; exit 2 ;;
esac
