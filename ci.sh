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
# 多个工作区并行构建时，Gradle 偶尔会因为抢 ~/.gradle 的锁而启动失败（与代码无关）：遇到这类错误自动重试。
G="gradle_retry"
# DeepSeek 在沙箱里运行（DS_SANDBOX=1）时用独立的 Gradle 守护进程池：
# 沙箱里启动的守护进程只能写沙箱工作区，被主仓库复用会出现 "Operation not permitted"。
# 不能依赖环境变量（DSH 沙箱会清理环境），直接探测：沙箱里写不了 ~/.skiko（~/Library/Caches 反而可写，不能用来判断）。
SANDBOX_ARGS=()
in_sandbox() {
  local probe="$HOME/.skiko/.echinese-sandbox-probe"
  if ( mkdir -p "$HOME/.skiko" && : > "$probe" ) 2>/dev/null; then rm -f "$probe"; return 1; fi
  return 0
}
# DeepSeek 只在 ../echinese-v2-wt/<卡号> 工作区里干活：工作区一律用沙箱守护进程池，主仓库用普通池，
# 两边永远不共用 Gradle 守护进程（否则在沙箱里启动的守护进程会让主仓库构建报 Operation not permitted）
case "$PWD" in */echinese-v2-wt/*) IN_WORKTREE=1 ;; *) IN_WORKTREE=0 ;; esac
if [ "${DS_SANDBOX:-}" = "1" ] || [ "$IN_WORKTREE" = "1" ] || in_sandbox; then
  SANDBOX_ARGS=("-Dorg.gradle.jvmargs=-Xmx2g -Dfile.encoding=UTF-8 -Decho.sandbox=1")
fi
gradle_retry() {
  local out rc
  for attempt in 1 2 3; do
    # 注意 set -e：命令替换失败会直接退出脚本，必须用 || 接住退出码，否则错误输出会丢失
    rc=0; out="$(./gradlew --console=plain -q ${SANDBOX_ARGS[@]+"${SANDBOX_ARGS[@]}"} "$@" 2>&1)" || rc=$?
    if [ $rc -ne 0 ] && grep -qE "Could not create service of type|Timeout waiting to lock|could not start your build" <<<"$out" && [ $attempt -lt 3 ]; then
      echo "Gradle 启动失败（锁竞争），${attempt} 秒后重试……" >&2; sleep $((attempt * 5)); continue
    fi
    if [ -n "$out" ]; then printf '%s\n' "$out"; fi
    return $rc
  done
}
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
  test)
    # Android 壳没有 jvm 目标，单测任务是 testDebugUnitTest
    if [ "$mod" = ":androidApp" ]; then $G :androidApp:testDebugUnitTest; else $G "$(task_for jvmTest)"; fi ;;
  lint) python3 tools/ci/lint.py ${mod:+"$mod"} ;;
  shot)
    id="${2:-adhoc}"
    # --rerun：测试任务可能已是最新（先跑过 test），截图测试必须真正重跑才会生成新图
    $G "$(task_for jvmTest)" --rerun -Proborazzi.test.record=true -Pechinese.shotId="$id"
    python3 tools/ci/collect_shots.py "$id" ${mod:+"$mod"} ;;
  size) $G :androidApp:assembleRelease && python3 tools/ci/size.py ;;
  scope) python3 tools/ci/scope.py "${mod:?用法：./ci.sh scope <任务ID>}" ;;
  all) "$0" rules && "$0" build && "$0" test && "$0" lint ;;
  *) echo "未知子命令：$cmd" >&2; exit 2 ;;
esac
