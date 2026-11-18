"""把各模块截图测试生成的图片汇总到 build/shots/<任务ID>/。用法：collect_shots.py <任务ID> [:模块]"""
import glob, os, shutil, sys
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
task_id = sys.argv[1]
mod = sys.argv[2] if len(sys.argv) > 2 else None
base = os.path.join(ROOT, *mod.strip(":").split(":")) if mod else ROOT
out = os.path.join(ROOT, "build", "shots", task_id)
os.makedirs(out, exist_ok=True)
found = glob.glob(os.path.join(base, "**", "build", "outputs", "roborazzi", "*.png"), recursive=True)
for f in found:
    shutil.copy(f, out)
print(f"截图 {len(found)} 张 → {os.path.relpath(out, ROOT)}")
sys.exit(0 if found else 1)
