"""Release 包体预算检查：≤ 10MB（产品设计第 10 章）。"""
import glob, os, sys
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
BUDGET = 10 * 1024 * 1024
apks = glob.glob(os.path.join(ROOT, "androidApp/build/outputs/apk/**/release/*.apk"), recursive=True)
if not apks:
    sys.exit("找不到 Release 包，请先 ./gradlew :androidApp:assembleRelease")
# 推送变体（fcm / jpush）各出一个包：取最近一次构建的那个，避免读到旧变体的过期包
apk = max(apks, key=os.path.getmtime)
size = os.path.getsize(apk)
variant = os.path.basename(os.path.dirname(os.path.dirname(apk)))
print(f"Release 包（{variant}）：{size / 1024:.0f} KB（预算 {BUDGET // 1024} KB，已用 {size * 100 / BUDGET:.1f}%）")
sys.exit(1 if size > BUDGET else 0)
