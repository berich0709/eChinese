"""Release 包体预算检查：≤ 10MB（产品设计第 10 章）。"""
import glob, os, sys
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
BUDGET = 10 * 1024 * 1024
apks = glob.glob(os.path.join(ROOT, "androidApp/build/outputs/apk/**/release/*.apk"), recursive=True)
if not apks:
    sys.exit("找不到 Release 包，请先 ./gradlew :androidApp:assembleRelease")
size = os.path.getsize(apks[0])
print(f"Release 包：{size / 1024:.0f} KB（预算 {BUDGET // 1024} KB，已用 {size * 100 / BUDGET:.1f}%）")
sys.exit(1 if size > BUDGET else 0)
