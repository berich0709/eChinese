#!/usr/bin/env bash
# 导出原型某一页的 2 倍截图（与截图测试同尺寸）。用法：tools/proto-shot.sh <页面id> [输出路径]
set -euo pipefail
cd "$(dirname "$0")/.."
id="$1"; out="${2:-docs/tasks/assets/$id.png}"
chrome="/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
"$chrome" --headless=new --disable-gpu --hide-scrollbars --window-size=1440,960 --force-device-scale-factor=2 \
  --virtual-time-budget=1500 --screenshot="$out" "file://$PWD/design/eChinese原型.html#s=$id" >/dev/null 2>&1
# 裁掉原型外壳，只留手机（与 docs/tasks/assets 相同的裁切）
sips -c 1760 860 --cropOffset 148 920 "$out" >/dev/null
echo "$out"
