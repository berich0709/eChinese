# -*- coding: utf-8 -*-
"""
演示内容生成器（真机演示用，与单测用的协议示例分开）。
用法：python3 tools/mock/gen_demo.py   → 写入 core/data/mock/demo/*.json

- 课程：HSK 1，两个单元（你好 / 在饭馆），每个单元的课时合起来覆盖全部题型；
- 试卷：模考、单元测验、分部练、定级测试，每张 20 题（分部练按分部取），题型随机（固定种子，结果可复现）；
- 音频：全部改成 tts:<中文文本>，由系统中文语音合成朗读（没有音频文件也能出声）；
- 题目内容复用协议示例（core/model 测试资源）为模板，只换 id 和音频；内容本身不重要。
"""
import copy
import json
import os
import random

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
STEPS = os.path.join(ROOT, "core/model/src/commonTest/resources/steps")
OUT = os.path.join(ROOT, "core/data/mock/demo")
RNG = random.Random(20261119)


def tpl(name):
    with open(os.path.join(STEPS, name + ".json"), encoding="utf-8") as f:
        return json.load(f)


def L(i, e, z):
    return {"id": i, "en": e, "zh": z}


def chars_text(chars):
    return "".join(c.get("c", "") for c in chars if "c" in c)


def tts_audio(step):
    """把步骤里所有音频 url 换成 tts:<就近的中文文本>。"""
    default = step_text(step)

    def walk(o, ctx):
        if isinstance(o, dict):
            local = chars_text(o["chars"]) if isinstance(o.get("chars"), list) else ctx
            if isinstance(o.get("sentence"), list):
                local = chars_text(o["sentence"])
            for k, v in list(o.items()):
                if k == "audio" and isinstance(v, dict) and "url" in v:
                    v["url"] = "tts:" + (local or default)
                else:
                    walk(v, local)
        elif isinstance(o, list):
            for v in o:
                walk(v, ctx)

    walk(step, None)
    return step


def step_text(step):
    p = step.get("payload", {})
    if step["type"] == "word_card":
        return p["word"]["hanzi"]
    if step["type"] == "single_choice":
        ans = (step.get("scoring") or {}).get("spec", {}).get("answer")
        for o in p.get("options", []):
            if o.get("id") == ans and o.get("text"):
                return o["text"]
    found = []

    def walk(o):
        if isinstance(o, dict):
            if isinstance(o.get("chars"), list) and not found:
                found.append(chars_text(o["chars"]))
            for v in o.values():
                walk(v)
        elif isinstance(o, list):
            for v in o:
                walk(v)

    walk(step.get("stem", []))
    walk(p)
    return found[0] if found else "你好"


def with_id(step, sid):
    s = copy.deepcopy(step)
    s["id"] = sid
    s.pop("itemId", None)
    return tts_audio(s)


# ---------- 词汇（生成词卡与听音选词，避免每课都是同一个词） ----------
UNITS = [
    {
        "id": "u1", "no": 1, "hanzi": "你好", "title": L("Halo", "Hello", "你好"),
        "words": [
            ("你好", "nǐhǎo", L("halo", "hello", "你好")),
            ("谢谢", "xièxie", L("terima kasih", "thank you", "谢谢")),
            ("再见", "zàijiàn", L("sampai jumpa", "goodbye", "再见")),
            ("老师", "lǎoshī", L("guru", "teacher", "老师")),
            ("朋友", "péngyou", L("teman", "friend", "朋友")),
            ("学生", "xuésheng", L("murid", "student", "学生")),
        ],
    },
    {
        "id": "u2", "no": 2, "hanzi": "在饭馆", "title": L("Di restoran", "At the restaurant", "在饭馆"),
        "words": [
            ("菜单", "càidān", L("menu", "menu", "菜单")),
            ("米饭", "mǐfàn", L("nasi", "rice", "米饭")),
            ("茶", "chá", L("teh", "tea", "茶")),
            ("面条", "miàntiáo", L("mi", "noodles", "面条")),
            ("服务员", "fúwùyuán", L("pelayan", "waiter", "服务员")),
            ("杯", "bēi", L("gelas (kata penggolong)", "cup (measure word)", "杯")),
        ],
    },
]


def word_card(sid, w):
    s = tpl("word_card")
    hz, py, meaning = w
    word = s["payload"]["word"]
    word.update({"id": "w-" + sid, "hanzi": hz, "pinyin": py, "meaning": meaning, "hskLevel": "HSK 1"})
    return with_id(s, sid)


def listen_choice(sid, words, answer_idx):
    s = tpl("single_choice")
    opts = []
    for i, (hz, py, _) in enumerate(words[:4]):
        opts.append({"id": "abcd"[i], "render": "text", "text": hz, "pinyin": py})
    s["payload"]["options"] = opts
    s["scoring"] = {"rule": "exact", "spec": {"answer": "abcd"[answer_idx]}}
    s.pop("explanation", None)
    return with_id(s, sid)


def lessons_for(unit):
    u = unit["id"]
    w = unit["words"]
    return [
        ("l1", L("Kosakata", "Vocabulary", "词汇"), [
            word_card(f"{u}-l1-w1", w[0]), word_card(f"{u}-l1-w2", w[1]), word_card(f"{u}-l1-w3", w[2]),
            listen_choice(f"{u}-l1-c1", w, 1), with_id(tpl("true_false"), f"{u}-l1-tf"),
            listen_choice(f"{u}-l1-c2", w[2:] + w[:2], 0),
        ]),
        ("l2", L("Kalimat", "Sentences", "句子"), [
            with_id(tpl("sentence"), f"{u}-l2-s"), with_id(tpl("explain_card"), f"{u}-l2-e"),
            with_id(tpl("reorder"), f"{u}-l2-o"), with_id(tpl("fill_blank"), f"{u}-l2-f"),
            with_id(tpl("match"), f"{u}-l2-m"), with_id(tpl("single_choice_tone"), f"{u}-l2-t"),
        ]),
        ("l3", L("Hanzi & membaca", "Characters & reading", "汉字与阅读"), [
            with_id(tpl("char_compose"), f"{u}-l3-cc"), with_id(tpl("stroke_trace"), f"{u}-l3-st"),
            with_id(tpl("multi_choice"), f"{u}-l3-mc"), with_id(tpl("single_choice_passage"), f"{u}-l3-p"),
            with_id(tpl("match_pool"), f"{u}-l3-mp"),
        ]),
        ("l4", L("Berbicara", "Speaking", "口语"), [
            word_card(f"{u}-l4-w", w[3]), with_id(tpl("record"), f"{u}-l4-r"),
            listen_choice(f"{u}-l4-c", w[3:] + w[:3], 0),
        ]),
        ("l5", L("Ulasan", "Review", "复习"), [
            listen_choice(f"{u}-l5-c", w[1:] + w[:1], 2), with_id(tpl("true_false"), f"{u}-l5-tf"),
            with_id(tpl("fill_blank"), f"{u}-l5-f"), with_id(tpl("reorder"), f"{u}-l5-o"),
            with_id(tpl("match"), f"{u}-l5-m"),
        ]),
    ]


# ---------- 试卷：20 题，题型随机 ----------
SECTION_POOL = {
    "listening": ["single_choice", "true_false", "single_choice_tone"],
    "reading": ["single_choice_passage", "multi_choice", "match", "true_false"],
    "writing": ["reorder", "fill_blank", "char_compose"],
}
SECTION_TITLES = {
    "listening": L("Mendengar", "Listening", "听力"),
    "reading": L("Membaca", "Reading", "阅读"),
    "writing": L("Menulis", "Writing", "书写"),
}
SECTION_COUNTS = [("listening", 7), ("reading", 8), ("writing", 5)]


def exam_item(pid, sec, n, kind):
    s = tpl(kind)
    s.pop("skippable", None)
    s.pop("explanation", None)
    return with_id(s, f"{pid}-{sec[0]}{n}")


def paper(pid, title, kind="mock", timing="per_section", navigation="section_locked", sections=SECTION_COUNTS):
    secs = []
    for sec, count in sections:
        items = [exam_item(pid, sec, i + 1, RNG.choice(SECTION_POOL[sec])) for i in range(count)]
        secs.append({"id": sec, "title": SECTION_TITLES[sec], "durationSec": count * 60, "groups": [{"id": f"{pid}-{sec}-g", "items": items}]})
    total = sum(c for _, c in sections)
    return {
        "id": pid, "subjectId": "hsk", "level": "HSK 1", "kind": kind, "title": title,
        "timing": timing, "navigation": navigation, "durationSec": total * 60,
        "sections": secs,
        "scoring": {"sectionMax": {sec: 100 for sec, _ in sections}, "totalMax": 100 * len(sections), "passLine": 60 * len(sections)},
    }


def build():
    os.makedirs(OUT, exist_ok=True)
    courses = [
        {"id": "hsk1", "subjectId": "hsk", "kind": "main", "layout": "path", "title": L("HSK 1", "HSK 1", "HSK 1"),
         "level": "HSK 1", "unitCount": 2, "lessonCount": 10},
        {"id": "hsk2", "subjectId": "hsk", "kind": "main", "layout": "path", "title": L("HSK 2", "HSK 2", "HSK 2"),
         "level": "HSK 2", "unitCount": 2, "lessonCount": 10, "offerIds": ["of-hsk-adv"]},
    ]
    nodes, states, lessons = [], {}, []
    for ui, unit in enumerate(UNITS):
        u = unit["id"]
        nodes.append({"id": u, "type": "group", "order": unit["no"], "title": unit["title"],
                      "payload": {"unitNo": unit["no"], "section": 1, "hanzi": unit["hanzi"]}})
        order = [f"{u}l1", f"{u}l2", f"{u}l3", f"{u}c", f"{u}l4", f"{u}l5", f"{u}t"]
        for i, (lid, title, steps) in enumerate(lessons_for(unit)):
            node_id = f"{u}{lid}"
            lesson_id = f"ls-{u}{lid}"
            lessons.append({"id": lesson_id, "version": 1, "steps": steps})
            ntype = "review" if lid == "l5" else "lesson"
            nodes.append({"id": node_id, "type": ntype, "parentId": u, "order": order.index(node_id),
                          "title": title, "payload": {"lessonId": lesson_id}})
        nodes.append({"id": f"{u}c", "type": "milestone", "parentId": u, "order": order.index(f"{u}c"),
                      "title": L("Peti", "Chest", "宝箱"), "payload": {}})
        nodes.append({"id": f"{u}t", "type": "checkpoint", "parentId": u, "order": order.index(f"{u}t"),
                      "title": L("Uji unit", "Unit test", "单元测验"), "payload": {"paperId": f"pp-hsk1-{u}"}})
        # 解锁链：按路径顺序，下一节由上一节解锁；单元测验后解锁下一单元第一课
        for a, b in zip(order, order[1:]):
            next(n for n in nodes if n["id"] == a)["unlockHints"] = [b]
        if ui + 1 < len(UNITS):
            next(n for n in nodes if n["id"] == order[-1])["unlockHints"] = [f"{UNITS[ui + 1]['id']}l1"]
        for nid in order:
            states[nid] = {"kind": "locked", "reason": {"kind": "prerequisite"}}
    # 演示进度：第一单元前两课已完成，第三课是当前课
    states.update({"u1l1": {"kind": "done", "stars": 3}, "u1l2": {"kind": "done", "stars": 2}, "u1l3": {"kind": "available"}})
    tree = {"courseId": "hsk1", "version": 1, "nodes": nodes, "states": states}

    papers = [
        paper("pp-hsk1-m1", L("Simulasi 1", "Mock test 1", "模考 1")),
        paper("pp-hsk1-m2", L("Simulasi 2", "Mock test 2", "模考 2")),
        paper("pp-hsk1-m3", L("Simulasi 3", "Mock test 3", "模考 3")),
        paper("pp-hsk1-u1", L("Uji unit 1", "Unit 1 test", "第 1 单元测验"), kind="unit", timing="untimed", navigation="free"),
        paper("pp-hsk1-u2", L("Uji unit 2", "Unit 2 test", "第 2 单元测验"), kind="unit", timing="untimed", navigation="free"),
        paper("pp-placement", L("Tes penempatan", "Placement test", "定级测试"), kind="placement", timing="untimed", navigation="free"),
    ]
    for sec, _ in SECTION_COUNTS:
        papers.append(paper(f"ps-hsk1-{sec}", SECTION_TITLES[sec], kind="section", timing="untimed", navigation="free",
                            sections=[(sec, 10)]))
    summaries = []
    for p in papers:
        if p["kind"] in ("mock", "section"):
            n = sum(len(g["items"]) for s in p["sections"] for g in s["groups"])
            summaries.append({"id": p["id"], "title": p["title"], "level": "HSK 1", "kind": p["kind"],
                              "questionCount": n, "durationSec": p["durationSec"] if p["kind"] == "mock" else None,
                              "free": p["id"] not in ("pp-hsk1-m2", "pp-hsk1-m3"),
                              "offerIds": ["of-hsk1-mock"] if p["id"] in ("pp-hsk1-m2", "pp-hsk1-m3") else []})

    def dump(name, data):
        with open(os.path.join(OUT, name), "w", encoding="utf-8") as f:
            json.dump(data, f, ensure_ascii=False, separators=(",", ":"))
            f.write("\n")

    dump("courses.json", courses)
    dump("tree.json", tree)
    dump("lessons.json", lessons)
    dump("papers.json", summaries)
    dump("paper_full.json", papers)
    types = sorted({s["type"] for les in lessons for s in les["steps"]})
    print(f"课时 {len(lessons)} 节，题型 {len(types)} 种：{types}")
    print(f"试卷 {len(papers)} 张：" + "，".join(f"{p['id']}({sum(len(g['items']) for s in p['sections'] for g in s['groups'])})" for p in papers))


if __name__ == "__main__":
    build()
