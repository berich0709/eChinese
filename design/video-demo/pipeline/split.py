"""第 1 步：语音识别结果 → 校对 → 按标点切句（用字级时间戳算每句起止）→ sentences.json。"""
import json
import re
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent

# 按画面里的字幕和常识校对识别错误（左：识别结果，右：正确）
FIX = {
    "鱼康码": "渝康码",
    "这么一个多月两个月没吃火锅": "就是说一两个月没吃火锅",
    "最低就要吃": "最低都要吃",
    "现在一个月没吃火锅了": "现在一个月没有吃火锅了",
    "我们也做好了很多预防工作": "我们也是做好了很多预防工作",
    ",": "，",
}

asr = json.loads((ROOT / "asr.json").read_text(encoding="utf-8"))
sentences = []
for seg in asr:
    # 字级时间：把每个识别词拆成单字，平均分配该词的时长
    chars = []
    for w in seg["words"]:
        t = w["w"].strip()
        if not t:
            continue
        step = (w["e"] - w["s"]) / max(len(t), 1)
        for i, c in enumerate(t):
            chars.append((c, w["s"] + i * step, w["s"] + (i + 1) * step))
    raw = "".join(c for c, _, _ in chars)
    text = raw
    for a, b in FIX.items():
        text = text.replace(a, b)
    # 校对后长度可能变化：按比例把位置映射回原始字的时间
    def t_at(pos, end=False):
        k = min(int(pos * len(chars) / max(len(text), 1)), len(chars) - 1)
        return chars[k][2] if end else chars[k][1]

    start = 0
    for m in re.finditer(r"[，。！？]", text + "。"):
        piece = text[start:m.end()].strip()
        core = piece.rstrip("，。！？")
        if len(core) >= 4 or not sentences:
            sentences.append({
                "text": piece if piece[-1] in "，。！？" else piece + "。",
                "start": round(t_at(start), 2),
                "end": round(t_at(m.end() - 2, end=True), 2),
            })
        elif core:  # 太短的半句并到上一句
            sentences[-1]["text"] += piece
            sentences[-1]["end"] = round(t_at(m.end() - 2, end=True), 2)
        start = m.end()

# 句子之间不留空隙：每句延到下一句开始，方便「当前句」查找
for a, b in zip(sentences, sentences[1:]):
    a["end"] = max(a["end"], b["start"] - 0.05)
for i, s in enumerate(sentences):
    s["i"] = i
    s["text"] = s["text"].replace("，。", "。").rstrip("，") + ("" if s["text"][-1] in "。！？" else "")

(HERE / "sentences.json").write_text(json.dumps(sentences, ensure_ascii=False, indent=1), encoding="utf-8")
for s in sentences:
    print(f'{s["i"]:2d} {s["start"]:6.2f}-{s["end"]:6.2f} {s["text"]}')
