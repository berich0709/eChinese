"""Release 包体预算检查：产品目标 ≤ 10MB（产品设计第 10 章）。

临时放宽到 20MB（2026-12-17 产品负责人）：投资人演示的视频 Demo 把 7.3MB 视频打进了安装包，
演示结束后移除视频并改回 10MB。
"""
import glob, os, sys
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
BUDGET = 20 * 1024 * 1024  # 临时；演示后改回 10 * 1024 * 1024
apks = glob.glob(os.path.join(ROOT, "androidApp/build/outputs/apk/**/release/*.apk"), recursive=True)
if not apks:
    sys.exit("找不到 Release 包，请先 ./gradlew :androidApp:assembleRelease")
# 推送变体（fcm / jpush）各出一个包：取最近一次构建的那个，避免读到旧变体的过期包
apk = max(apks, key=os.path.getmtime)
size = os.path.getsize(apk)
variant = os.path.basename(os.path.dirname(os.path.dirname(apk)))
print(f"Release 包（{variant}）：{size / 1024:.0f} KB（预算 {BUDGET // 1024} KB，已用 {size * 100 / BUDGET:.1f}%）")
sys.exit(1 if size > BUDGET else 0)
