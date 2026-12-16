"""第 2 步：content.py → 分词、拼音、HSK 等级 → ../data.js（播放页直接读取，file:// 也能打开）。

依赖：jieba、pypinyin；HSK 词表取自 docs/research/hsk/新版HSK考试大纲-2025.txt；
词表外的词用 CC-CEDICT 的英文释义兜底（路径见 CEDICT）。
"""
import json
import re
from pathlib import Path

import jieba
from pypinyin import Style, pinyin

from content import GLOSSARY, SENTENCES, SOURCE, STRUCTURE, SUMMARY, USER_WORDS

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
REPO = ROOT.parents[1]
HSK_TXT = REPO / "docs/research/hsk/新版HSK考试大纲-2025.txt"
CEDICT = Path("/tmp/cedict_ts.u8")

# ── HSK 词表：「序号 等级 词语 拼音 词性」，等级可能写成 4（5）或 7-9 ──
HSK, POS = {}, {}
POS_ID = {"名": "n. kata benda", "动": "v. kata kerja", "形": "adj. kata sifat", "副": "adv. kata keterangan",
          "介": "prep. kata depan", "代": "pron. kata ganti", "量": "kata penggolong", "连": "konj. kata sambung",
          "助": "partikel", "数": "num. angka", "叹": "seruan", "拟声": "tiruan bunyi"}
for line in HSK_TXT.read_text(encoding="utf-8").splitlines():
    m = re.match(r"^\d+ (\d(?:-9)?)(?:（[^）]*）)? (\S+) (.*)$", line)
    if m:
        level, word = m.group(1), re.sub(r"\d+$", "", m.group(2))
        HSK.setdefault(word, level)
        last = m.group(3).split()[-1] if m.group(3).split() else ""
        if re.fullmatch(r"[名动形副介代量连助数叹拟声、（）()]+", last) and word not in POS:
            POS[word] = [POS_ID.get(p, p) for p in re.findall(r"拟声|[名动形副介代量连助数叹]", last)]

# ── CC-CEDICT（简体 → 第一条英文释义）──
CE = {}
if CEDICT.exists():
    for line in CEDICT.read_text(encoding="utf-8").splitlines():
        m = re.match(r"^\S+ (\S+) \[[^\]]+\] /([^/]+)/", line)
        if m and m.group(1) not in CE:
            CE[m.group(1)] = m.group(2)

for w in USER_WORDS + list(GLOSSARY):
    jieba.add_word(w, freq=200000)

PUNCT = set("，。！？、；：%")


def py_of(word):
    if word in GLOSSARY:
        return GLOSSARY[word][0]
    return " ".join(p[0] for p in pinyin(word, style=Style.TONE, neutral_tone_with_five=False))


ALIAS = {"没": "没有", "来说": "对于"}
PROPER = {"重庆", "重庆市", "重庆人", "江北区", "杨河路", "北滨路", "渝康码", "新冠肺炎"}


def level_of(word):
    """词表里有：返回等级；专名：「专名」；由词表内的词或数字组成：不标；否则「超纲」。"""
    word = ALIAS.get(word, word)
    if word in HSK:
        return HSK[word]
    if word in PROPER:
        return "专名"
    if re.fullmatch(r"[0-9.%]+", word):
        return None
    parts = [p for p in jieba.lcut(word, HMM=False) if p != word] or list(word)
    rest = word
    for p in sorted(HSK, key=len, reverse=True):
        if len(p) > 1 and p in rest:
            rest = rest.replace(p, "")
    rest = re.sub(r"[0-9.%]", "", rest)
    if all(c in HSK for c in rest):
        return None  # 组合词，组成部分都在词表内
    return "超纲"


def token(word):
    if word in PUNCT or not word.strip():
        return {"w": word, "p": True}
    t = {"w": word, "py": py_of(word)}
    lv = level_of(word)
    if lv:
        t["hsk"] = lv
    return t


def entry(word):
    e = {"w": word, "py": py_of(word)}
    lv = level_of(word)
    if lv:
        e["hsk"] = lv
    if ALIAS.get(word, word) in POS:
        e["pos"] = POS[ALIAS.get(word, word)]
    if word in CE:
        e["en"] = CE[word]
    if word in GLOSSARY:
        _, idm, note = GLOSSARY[word]
        e["id"] = idm
        if note:
            e["note"] = note
    return e


def fix_clause_starts(cs, count, start, end):
    """识别分段可能乱序（如 [51.79, 51.28]）或比小句多：截成小句数，不递增的改到上一个和句尾中间。"""
    out = []
    for k in range(count):
        v = cs[k] if k < len(cs) else round(start + (end - start) * k / count, 2)
        if out and v <= out[-1]:
            v = round(out[-1] + (end - out[-1]) / (count - k + 1), 2)
        out.append(v)
    return out


CLAUSES = json.loads((HERE / "sentences.json").read_text(encoding="utf-8"))
sentences, dictionary = [], {}
for i, (start, end, speaker, zh, idn, cards, grammar) in enumerate(SENTENCES):
    toks = [token(w) for w in jieba.lcut(zh)]
    for t in toks:
        if not t.get("p") and not re.fullmatch(r"[0-9.]+", t["w"]):
            dictionary.setdefault(t["w"], entry(t["w"]))
    for c in cards:
        dictionary.setdefault(c, entry(c))
        assert c in GLOSSARY, f"重点词缺释义：{c}"
    # 小句：按「，」切；每个小句的开始时间取识别结果里落在本句时间范围内的分段起点
    starts = [c["start"] for c in CLAUSES if start - 0.1 <= c["start"] < end - 0.2]
    n_cl = zh.count("，") + 1
    cs = (starts + [None] * n_cl)[:n_cl]
    for k in range(n_cl):  # 识别分段不够时按字数比例补
        if cs[k] is None:
            done = sum(len(x) for x in zh.split("，")[:k])
            cs[k] = round(start + (end - start) * done / len(zh), 2)
    c = 0
    for t in toks:
        t["c"] = c
        if t["w"] == "，":
            c += 1
    cs = fix_clause_starts(cs, toks[-1]["c"] + 1 if toks else 1, start, end)
    s = {"i": i, "start": start, "end": end, "speaker": speaker, "zh": zh, "id": idn,
         "tokens": toks, "cards": cards, "cs": cs,
         "structure": [{"zh": a, "id": b} for a, b in STRUCTURE[i]]}
    if grammar:
        s["grammar"] = dict(zip(["pattern", "gloss", "zh", "id"], grammar))
    sentences.append(s)

assert len(STRUCTURE) == len(SENTENCES), "每句都要有结构分析"
for w in SUMMARY["words"]:
    dictionary.setdefault(w, entry(w))
import enrich
data = enrich.apply({"source": SOURCE, "summary": SUMMARY, "sentences": sentences, "dict": dictionary})
(ROOT / "data.js").write_text("window.DEMO = " + json.dumps(data, ensure_ascii=False) + ";\n", encoding="utf-8")

# 报告：没有印尼语释义的词（只有英文兜底或什么都没有）
missing = sorted(w for w, e in dictionary.items() if "id" not in e)
print(f"{len(sentences)} 句，{len(dictionary)} 个词；HSK 词表 {len(HSK)} 条；CEDICT {len(CE)} 条")
print("无印尼语释义：", " ".join(missing))
