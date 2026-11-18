"""把实现截图和原型参考图并排拼在一起，方便验收。用法：side_by_side.py <实现.png> <原型.png> <输出.png>"""
import sys
from PIL import Image, ImageDraw, ImageFont
impl, proto, out = sys.argv[1:4]
a, b = Image.open(impl).convert("RGB"), Image.open(proto).convert("RGB")
h = max(a.height, b.height)
a = a.resize((a.width * h // a.height, h)); b = b.resize((b.width * h // b.height, h))
canvas = Image.new("RGB", (a.width + b.width + 24, h + 36), "white")
canvas.paste(a, (0, 36)); canvas.paste(b, (a.width + 24, 36))
d = ImageDraw.Draw(canvas)
try:
    font = ImageFont.truetype("/System/Library/Fonts/PingFang.ttc", 22)
except OSError:
    font = None
d.text((8, 6), "实现", fill="black", font=font); d.text((a.width + 32, 6), "原型", fill="black", font=font)
canvas.save(out); print(out)
