# -*- coding: utf-8 -*-
"""
演示内容生成器（真机演示用，与单测用的协议示例分开）。
用法：python3 tools/mock/gen_demo.py   → 写入 core/data/mock/demo/*.json

- 课程：HSK 1，两个单元（你好 / 在饭馆），每课 9–12 步；
  l1 词汇课「生词卡 → 马上考这个词」交替，4 个词后一道配对汇总；
  l2 句子课两组「句子 → 组句 → 填空 → 跟读」，最后用讲解卡讲句型；
  l3 汉字与阅读、l4 口语、l5 复习（复习课覆盖本单元出现过的全部题型）；
- 词汇、例句、句子都按单元编排，每个词卡的例句都包含该词；
- 所有作答题带 knowledge（word:<汉字> / grammar:<句型>）和三语 explanation；
- 试卷：模考、单元测验、分部练、定级测试，每张 20 题（分部练按分部取），题型随机（固定种子，结果可复现）；
  fill_blank 考试题去掉中文译文，char_compose 只给拼音和释义、不显示目标字；
- 音频：全部改成 tts:<中文文本>，由系统中文语音合成朗读（没有音频文件也能出声）。
"""
import copy
import json
import zlib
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


PUNCT = set("，。！？、：；“”「」（）")
PINYIN = {
    "你": "nǐ", "好": "hǎo", "老": "lǎo", "师": "shī", "谢": "xiè", "再": "zài", "见": "jiàn",
    "这": "zhè", "是": "shì", "我": "wǒ", "的": "de", "他": "tā", "朋": "péng", "友": "you",
    "学": "xué", "生": "sheng", "小": "xiǎo", "美": "měi", "谁": "shéi", "很": "hěn", "吗": "ma",
    "服": "fú", "务": "wù", "员": "yuán", "请": "qǐng", "给": "gěi", "菜": "cài", "单": "dān",
    "米": "mǐ", "饭": "fàn", "茶": "chá", "面": "miàn", "条": "tiáo", "杯": "bēi", "想": "xiǎng",
    "喝": "hē", "一": "yì", "碗": "wǎn", "要": "yào", "吃": "chī", "大": "dà",
    "们": "men", "休": "xiū", "木": "mù", "口": "kǒu", "可": "kě", "尔": "ěr", "曷": "hé",
    "有": "yǒu", "在": "zài", "叫": "jiào", "对": "duì", "不": "bù", "起": "qǐ",
    "去": "qù", "银": "yín", "行": "háng", "了": "le", "热": "rè",
}


def chars(text, new=""):
    """把中文句子拆成逐字排版数据；标点不带拼音，缺拼音直接报错，避免生成残缺内容。"""
    out = []
    for ch in text:
        if ch in PUNCT:
            out.append({"c": ch})
            continue
        if ch not in PINYIN:
            raise ValueError(f"缺少拼音：{ch}（{text}）")
        item = {"c": ch, "pinyin": PINYIN[ch]}
        if new and ch in new:
            item["isNew"] = True
        out.append(item)
    return out


# ---------- 通用步骤 ----------

def step_text(step):
    """给 tts 找一个最合适的中文朗读文本。"""
    p = step.get("payload", {})
    if step["type"] == "word_card":
        return p["word"]["hanzi"]
    if step["type"] == "single_choice":
        ans = (step.get("scoring") or {}).get("spec", {}).get("answer")
        for o in p.get("options", []):
            if o.get("id") == ans and o.get("text"):
                return o["text"]
    if step["type"] == "reorder":
        tokens = {t["id"]: t["text"] for t in p.get("tokens", [])}
        answers = (step.get("scoring") or {}).get("spec", {}).get("answers", [])
        if answers:
            return "".join(tokens.get(i, "") for i in answers[0])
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


def tts_audio(step):
    """把步骤里所有音频 url 换成 tts:<就近的中文文本>；已经写好的 tts url 保留。"""
    default = step_text(step)

    def walk(o, ctx):
        if isinstance(o, dict):
            local = chars_text(o["chars"]) if isinstance(o.get("chars"), list) else ctx
            if isinstance(o.get("sentence"), list):
                local = chars_text(o["sentence"])
            for k, v in list(o.items()):
                if k == "audio" and isinstance(v, dict) and "url" in v:
                    if not str(v["url"]).startswith("tts:"):
                        v["url"] = "tts:" + (local or default)
                else:
                    walk(v, local)
        elif isinstance(o, list):
            for v in o:
                walk(v, ctx)

    walk(step, None)
    return step


def with_id(step, sid):
    s = copy.deepcopy(step)
    s["id"] = sid
    s.pop("itemId", None)
    return tts_audio(s)


def word_explanation(w):
    m = w["meaning"]
    return L(f"「{w['hanzi']}」berarti {m['id']}.", f"「{w['hanzi']}」means {m['en']}.", f"「{w['hanzi']}」：{w['zh_gloss']}。")


def word_card(sid, w):
    s = {
        "id": sid, "type": "word_card", "kind": "word",
        "payload": {"word": {
            "id": "w-" + sid,
            "hanzi": w["hanzi"],
            "pinyin": w["pinyin"],
            "meaning": w["meaning"],
            "partOfSpeech": w["pos"],
            "hskLevel": "HSK 1",
            "audio": {"url": "tts:" + w["hanzi"]},
            "examples": [{
                "chars": chars(w["example"], new=w["hanzi"]),
                "translation": w["example_tr"],
                "audio": {"url": "tts:" + w["example"]},
            }],
            "knowledge": ["word:" + w["hanzi"]],
        }},
    }
    return with_id(s, sid)


def rotate_correct(items, shift):
    if shift == 0:
        return items
    return items[-shift:] + items[:-shift]


def choice_for_word(sid, w, words, listen, shift):
    """看字选意思 / 听音选字：正确项按 shift 放在不同位置，避免答案总在第一个。"""
    distractors = [x for x in words if x["hanzi"] != w["hanzi"]][:3]
    rotated = rotate_correct([w] + distractors, shift)
    options = []
    for j, item in enumerate(rotated):
        opt = {"id": "abcd"[j], "render": "text"}
        if listen:
            opt["text"] = item["hanzi"]
            opt["pinyin"] = item["pinyin"]
        else:
            opt["text"] = item["meaning"]["id"]
        options.append(opt)
    answer = "abcd"[shift]
    knowledge = ["word:" + w["hanzi"], "skill:" + ("listening" if listen else "reading")]
    if listen:
        stem = [{"type": "audio", "data": {"audio": {"url": "tts:" + w["hanzi"]}, "slow": True}}]
        instruction = L("Pilih kata yang Anda dengar", "Select the word you hear", "选出你听到的词")
        s = {"id": sid, "type": "single_choice", "kind": "listening", "skippable": "listening",
             "instruction": instruction, "stem": stem,
             "payload": {"layout": "grid2", "options": options},
             "scoring": {"rule": "exact", "spec": {"answer": answer}},
             "knowledge": knowledge, "explanation": word_explanation(w)}
    else:
        stem = [{"type": "hanzi_text", "data": {"chars": chars(w["hanzi"]), "size": "large"}}]
        instruction = L("Pilih arti yang benar", "Choose the correct meaning", "选出正确的意思")
        s = {"id": sid, "type": "single_choice", "kind": "reading",
             "instruction": instruction, "stem": stem,
             "payload": {"layout": "grid2", "options": options},
             "scoring": {"rule": "exact", "spec": {"answer": answer}},
             "knowledge": knowledge, "explanation": word_explanation(w)}
    return with_id(s, sid)


def match_step(sid, words):
    left = [{"id": f"l{i + 1}", "text": w["hanzi"], "pinyin": w["pinyin"], "key": f"l{i + 1}"}
            for i, w in enumerate(words)]
    right = []
    for i, w in enumerate(reversed(words)):
        right.append({"id": f"r{i + 1}", "text": w["meaning"]["id"], "key": f"l{len(words) - i}"})
    answers = [[f"l{i + 1}", f"r{len(words) - i}"] for i in range(len(words))]
    id_text = "；".join(f"{w['hanzi']} = {w['meaning']['id']}" for w in words)
    en_text = "；".join(f"{w['hanzi']} = {w['meaning']['en']}" for w in words)
    s = {
        "id": sid, "type": "match", "kind": "match",
        "instruction": L("Ketuk pasangan yang cocok", "Tap the matching pairs", "点击配对"),
        "payload": {"layout": "pairs", "left": left, "right": right},
        "scoring": {"rule": "set", "spec": {"answer": answers, "mode": "all_or_nothing"}},
        "knowledge": ["word:" + w["hanzi"] for w in words] + ["skill:reading"],
        "explanation": L(id_text + "。", en_text + ".", "配对：" + id_text + "。"),
    }
    return with_id(s, sid)


def sentence_step(sid, text, new, tr):
    s = {
        "id": sid, "type": "sentence", "kind": "sentence",
        "payload": {"chars": chars(text, new=new), "translation": tr, "audio": {"url": "tts:" + text}},
    }
    return with_id(s, sid)


def reorder_step(sid, ordered, text, stem_tr, knowledge, explanation):
    display = list(range(1, len(ordered))) + [0]
    tokens = [{"id": f"t{idx + 1}", "text": ordered[idx][0], "pinyin": ordered[idx][1]} for idx in display]
    answer = [f"t{i + 1}" for i in range(len(ordered))]
    s = {
        "id": sid, "type": "reorder", "kind": "order",
        "instruction": L("Terjemahkan ke bahasa Mandarin", "Translate into Chinese", "翻译成中文"),
        "stem": [{"type": "text", "data": {"text": stem_tr, "audio": {"url": "tts:" + text}, "bubble": True}}],
        "payload": {"tokens": tokens},
        "scoring": {"rule": "order", "spec": {"answers": [answer]}},
        "knowledge": knowledge, "explanation": explanation,
    }
    return with_id(s, sid)


def fill_step(sid, before, after, candidates, answer_id, translation, knowledge, explanation):
    parts = chars(before) + [{"blank": 0}] + chars(after)
    cand = [{"id": cid, "text": text, "pinyin": py} for cid, text, py in candidates]
    s = {
        "id": sid, "type": "fill_blank", "kind": "fill",
        "instruction": L("Lengkapi kalimatnya", "Complete the sentence", "把句子补充完整"),
        "payload": {"sentence": parts, "translation": translation, "candidates": cand},
        "scoring": {"rule": "per_blank", "spec": {"answers": [[answer_id]]}},
        "knowledge": knowledge, "explanation": explanation,
    }
    return with_id(s, sid)


def record_step(sid, text, tr, knowledge, explanation):
    s = {
        "id": sid, "type": "record", "kind": "speaking", "skippable": "speaking",
        "instruction": L("Ucapkan kalimat ini", "Say this sentence", "读出这句话"),
        "payload": {"sentence": chars(text), "translation": tr, "audio": {"url": "tts:" + text}},
        "scoring": {"rule": "remote", "spec": {"task": "read_aloud"}},
        "knowledge": knowledge, "explanation": explanation,
    }
    return with_id(s, sid)


def explain_step(sid, title, paragraph, examples, emphasis):
    blocks = [{"type": "p", "text": paragraph}]
    for text, tr in examples:
        blocks.append({"type": "example", "chars": chars(text), "translation": tr})
    if emphasis:
        blocks.append({"type": "em", "text": emphasis})
    s = {"id": sid, "type": "explain_card", "kind": "explain",
         "payload": {"title": title, "blocks": blocks}}
    return with_id(s, sid)


def true_false_step(sid, audio_text, shown_text, answer, knowledge, explanation):
    s = {
        "id": sid, "type": "true_false", "kind": "listening",
        "instruction": L("Benar atau salah?", "True or false?", "判断对错"),
        "stem": [
            {"type": "audio", "data": {"audio": {"url": "tts:" + audio_text}}},
            {"type": "hanzi_text", "data": {"chars": chars(shown_text)}},
        ],
        "payload": {},
        "scoring": {"rule": "exact", "spec": {"answer": answer}},
        "knowledge": knowledge, "explanation": explanation,
    }
    return with_id(s, sid)


def tone_step(sid, char, bare_pinyin, tone, labels, knowledge, explanation):
    options = [{"id": f"t{i}", "render": "tone", "tone": i, "label": labels[i - 1]} for i in range(1, 5)]
    s = {
        "id": sid, "type": "single_choice", "kind": "tone", "skippable": "listening",
        "instruction": L("Dengarkan, lalu pilih nadanya", "Listen, then choose the tone", "听一听，选出声调"),
        "stem": [
            {"type": "audio", "data": {"audio": {"url": "tts:" + char}}},
            {"type": "hanzi_text", "data": {"chars": [{"c": char, "pinyin": bare_pinyin}],
                                            "size": "large", "hidePinyinTone": True}},
        ],
        "payload": {"layout": "grid2", "options": options},
        "scoring": {"rule": "exact", "spec": {"answer": f"t{tone}"}},
        "knowledge": knowledge, "explanation": explanation,
    }
    return with_id(s, sid)


def char_compose_step(sid, result, pinyin, meaning, parts, answer, knowledge, explanation):
    s = {
        "id": sid, "type": "char_compose", "kind": "compose",
        "instruction": L("Gabungkan komponen menjadi karakter ini", "Combine components to form this character",
                         "用部件拼出这个字"),
        "payload": {
            "structure": "left_right", "result": result,
            "target": {"pinyin": pinyin, "meaning": meaning},
            "parts": [dict({"id": pid, "text": text}, **({"pinyin": py} if py else {})) for pid, text, py in parts],
        },
        "scoring": {"rule": "order", "spec": {"answers": [answer]}},
        "knowledge": knowledge, "explanation": explanation,
    }
    return with_id(s, sid)


def stroke_step(sid, knowledge, explanation):
    s = tpl("stroke_trace")
    s["knowledge"] = knowledge
    s["explanation"] = explanation
    return with_id(s, sid)


def multi_choice_step(sid, component, name, meaning, options, answer, knowledge, explanation):
    s = {
        "id": sid, "type": "multi_choice", "kind": "parts",
        "instruction": L("Pilih SEMUA karakter yang memiliki komponen ini",
                         "Select ALL characters with this component", "选出所有含有这个部件的字"),
        "stem": [{"type": "component", "data": {"component": component, "name": name, "meaning": meaning}}],
        "payload": {"columns": 3,
                    "options": [{"id": oid, "render": "text", "text": text, "pinyin": py}
                                for oid, text, py in options]},
        "scoring": {"rule": "set", "spec": {"answer": answer, "mode": "all_or_nothing"}},
        "knowledge": knowledge, "explanation": explanation,
    }
    return with_id(s, sid)


def passage_step(sid, sentences, question, options, answer, knowledge, explanation):
    s = {
        "id": sid, "type": "single_choice", "kind": "reading",
        "instruction": L("Baca, lalu jawab", "Read and answer", "阅读后回答"),
        "stem": [
            {"type": "passage", "data": {"sentences": [{"chars": chars(x)} for x in sentences]}},
            {"type": "hanzi_text", "data": {"chars": chars(question)}},
        ],
        "payload": {"layout": "list",
                    "options": [{"id": oid, "render": "text", "text": text} for oid, text in options]},
        "scoring": {"rule": "exact", "spec": {"answer": answer}},
        "knowledge": knowledge, "explanation": explanation,
    }
    return with_id(s, sid)


def pool_step(sid, questions, options, answers, knowledge, explanation):
    s = {
        "id": sid, "type": "match", "kind": "reading",
        "instruction": L("Pilih jawaban yang cocok untuk tiap pertanyaan",
                         "Choose the matching answer for each question", "为每个问句选出对应的回答"),
        "payload": {"layout": "pool",
                    "questions": [{"id": qid, "text": text} for qid, text in questions],
                    "options": [{"id": oid, "text": text} for oid, text in options]},
        "scoring": {"rule": "per_blank", "spec": {"answers": answers}},
        "knowledge": knowledge, "explanation": explanation,
    }
    return with_id(s, sid)


def template_meta_step(sid, name, knowledge, explanation):
    """复用协议示例的步骤，只补本任务的 knowledge / explanation。"""
    s = tpl(name)
    s["knowledge"] = knowledge
    s["explanation"] = explanation
    return with_id(s, sid)


# ---------- 词汇 ----------

def W(hanzi, pinyin, meaning, pos, example, example_tr, zh_gloss):
    return {"hanzi": hanzi, "pinyin": pinyin, "meaning": meaning, "pos": pos,
            "example": example, "example_tr": example_tr, "zh_gloss": zh_gloss}


UNITS = [
    {
        "id": "u1", "no": 1, "hanzi": "你好", "title": L("Halo", "Hello", "你好"),
        "words": [
            W("你好", "nǐhǎo", L("halo", "hello", "你好"), L("kata seru", "interjection", "感叹词"),
              "你好，老师！", L("Halo, guru!", "Hello, teacher!", "你好，老师！"), "问候语"),
            W("谢谢", "xièxie", L("terima kasih", "thank you", "谢谢"), L("kata kerja", "verb", "动词"),
              "谢谢老师！", L("Terima kasih, guru!", "Thank you, teacher!", "谢谢老师！"), "表示感谢"),
            W("再见", "zàijiàn", L("sampai jumpa", "goodbye", "再见"), L("kata seru", "interjection", "感叹词"),
              "老师，再见！", L("Sampai jumpa, guru!", "Goodbye, teacher!", "老师，再见！"), "告别时说的话"),
            W("老师", "lǎoshī", L("guru", "teacher", "老师"), L("kata benda", "noun", "名词"),
              "这是我的老师。", L("Ini guru saya.", "This is my teacher.", "这是我的老师。"), "教书的人"),
            W("朋友", "péngyou", L("teman", "friend", "朋友"), L("kata benda", "noun", "名词"),
              "他是我的朋友。", L("Dia teman saya.", "He is my friend.", "他是我的朋友。"), "彼此有交情的人"),
            W("学生", "xuésheng", L("murid", "student", "学生"), L("kata benda", "noun", "名词"),
              "我是学生。", L("Saya murid.", "I am a student.", "我是学生。"), "在学校学习的人"),
        ],
    },
    {
        "id": "u2", "no": 2, "hanzi": "在饭馆", "title": L("Di restoran", "At the restaurant", "在饭馆"),
        "words": [
            W("菜单", "càidān", L("menu", "menu", "菜单"), L("kata benda", "noun", "名词"),
              "服务员，请给我菜单。", L("Pelayan, tolong beri saya menu.", "Waiter, the menu please.", "服务员，请给我菜单。"),
              "饭馆里写菜的纸"),
            W("米饭", "mǐfàn", L("nasi", "rice", "米饭"), L("kata benda", "noun", "名词"),
              "我要一碗米饭。", L("Saya mau semangkuk nasi.", "I want a bowl of rice.", "我要一碗米饭。"), "用米做的主食"),
            W("茶", "chá", L("teh", "tea", "茶"), L("kata benda", "noun", "名词"),
              "请给我一杯茶。", L("Tolong beri saya secangkir teh.", "Please give me a cup of tea.", "请给我一杯茶。"),
              "用茶叶泡的饮料"),
            W("面条", "miàntiáo", L("mi", "noodles", "面条"), L("kata benda", "noun", "名词"),
              "我想吃面条。", L("Saya mau makan mi.", "I want to eat noodles.", "我想吃面条。"), "用面粉做的长条形食物"),
            W("服务员", "fúwùyuán", L("pelayan", "waiter", "服务员"), L("kata benda", "noun", "名词"),
              "服务员，请给我一杯茶。", L("Pelayan, tolong beri saya secangkir teh.",
                                  "Waiter, please give me a cup of tea.", "服务员，请给我一杯茶。"),
              "饭馆里招待客人的人"),
            W("杯", "bēi", L("gelas (kata penggolong)", "cup (measure word)", "杯（量词）"),
              L("kata penggolong", "measure word", "量词"),
              "我想喝一杯茶。", L("Saya mau minum secangkir teh.", "I want to drink a cup of tea.", "我想喝一杯茶。"),
              "装饮料的容器，也是量词"),
        ],
    },
]


# ---------- 课时 ----------

def lesson_l1(unit):
    u = unit["id"]
    words = unit["words"][:5]
    steps = []
    for i, w in enumerate(words):
        if i == 4:
            steps.append(match_step(f"{u}-l1-m", words[:4]))
        steps.append(word_card(f"{u}-l1-w{i + 1}", w))
        steps.append(choice_for_word(f"{u}-l1-c{i + 1}", w, unit["words"], i % 2 == 1, i % 4))
    return steps


def lesson_l2(unit):
    u = unit["id"]
    if u == "u1":
        groups = [
            {
                "sentence": "你好，我是学生。", "new": "你好",
                "tr": L("Halo, saya murid.", "Hello, I am a student.", "你好，我是学生。"),
                "ordered": [("你好", "nǐ hǎo"), ("我", "wǒ"), ("是", "shì"), ("学生", "xué sheng")],
                "knowledge": ["word:你好", "word:学生", "grammar:是字句"],
                "explanation": L("「我是学生」= Saya murid.", "「我是学生」= I am a student.",
                                 "「是」连接主语和身份：我是学生。"),
                "fill_before": "你好，我是", "fill_after": "。", "fill_answer": "xuesheng",
                "fill_candidates": [("xuesheng", "学生", "xué sheng"), ("laoshi", "老师", "lǎo shī"),
                                    ("pengyou", "朋友", "péng you"), ("xiexie", "谢谢", "xiè xie")],
                "fill_tr": L("Halo, saya ___.", "Hello, I am ___.", "你好，我是___。"),
                "fill_knowledge": ["word:学生", "grammar:是字句"],
                "fill_explanation": L("学生 = murid.", "学生 = student.", "学生：在学校学习的人。"),
            },
            {
                "sentence": "老师，谢谢你！", "new": "谢谢",
                "tr": L("Terima kasih, guru!", "Thank you, teacher!", "老师，谢谢你！"),
                "ordered": [("老师", "lǎo shī"), ("谢谢", "xiè xie"), ("你", "nǐ")],
                "knowledge": ["word:谢谢", "word:老师", "grammar:称呼+谢谢"],
                "explanation": L("「谢谢你」= terima kasih.", "「谢谢你」= thank you.",
                                 "对别人说「谢谢」，加「你」更口语：谢谢你。"),
                "fill_before": "老师，", "fill_after": "你！", "fill_answer": "xiexie",
                "fill_candidates": [("xiexie", "谢谢", "xiè xie"), ("zaijian", "再见", "zài jiàn"),
                                    ("nihao", "你好", "nǐ hǎo"), ("duibuqi", "对不起", "duì bu qǐ")],
                "fill_tr": L("Guru, ___!", "Teacher, ___!", "老师，___你！"),
                "fill_knowledge": ["word:谢谢", "grammar:称呼+谢谢"],
                "fill_explanation": L("谢谢 = terima kasih.", "谢谢 = thank you.", "谢谢：表示感谢。"),
            },
        ]
        explain = dict(
            title=L("Sapaan dan terima kasih", "Greetings and thanks", "问候与感谢"),
            paragraph=L("你好 = halo；谢谢 = terima kasih；再见 = sampai jumpa.",
                        "你好 = hello; 谢谢 = thank you; 再见 = goodbye.",
                        "你好 = 问候；谢谢 = 感谢；再见 = 告别。"),
            examples=[("你好，老师！", L("Halo, guru!", "Hello, teacher!", "你好，老师！")),
                      ("谢谢老师！", L("Terima kasih, guru!", "Thank you, teacher!", "谢谢老师！")),
                      ("老师，再见！", L("Sampai jumpa, guru!", "Goodbye, teacher!", "老师，再见！"))],
            emphasis=L("对老师先说「你好」，离开时说「再见」。", "Say 「你好」 when you meet your teacher and 「再见」 when you leave.",
                       "对老师先说「你好」，离开时说「再见」。"),
        )
    else:
        groups = [
            {
                "sentence": "服务员，请给我菜单。", "new": "菜单",
                "tr": L("Pelayan, tolong beri saya menu.", "Waiter, the menu please.", "服务员，请给我菜单。"),
                "ordered": [("服务员", "fú wù yuán"), ("请", "qǐng"), ("给", "gěi"), ("我", "wǒ"), ("菜单", "cài dān")],
                "knowledge": ["word:菜单", "word:服务员", "grammar:请给我+名词"],
                "explanation": L("「请给我菜单」= minta menu.", "「请给我菜单」= please give me the menu.",
                                 "「请给我 + 名词」是点餐的礼貌说法。"),
                "fill_before": "服务员，请给我", "fill_after": "。", "fill_answer": "caidan",
                "fill_candidates": [("caidan", "菜单", "cài dān"), ("cha", "茶", "chá"),
                                    ("mifan", "米饭", "mǐ fàn"), ("miantiao", "面条", "miàn tiáo")],
                "fill_tr": L("Pelayan, tolong beri saya ___.", "Waiter, the ___ please.", "服务员，请给我___。"),
                "fill_knowledge": ["word:菜单", "grammar:请给我+名词"],
                "fill_explanation": L("菜单 = menu.", "菜单 = menu.", "菜单：饭馆里写菜的纸。"),
            },
            {
                "sentence": "我想喝一杯茶。", "new": "茶杯",
                "tr": L("Saya mau minum secangkir teh.", "I want to drink a cup of tea.", "我想喝一杯茶。"),
                "ordered": [("我", "wǒ"), ("想", "xiǎng"), ("喝", "hē"), ("一杯", "yì bēi"), ("茶", "chá")],
                "knowledge": ["word:茶", "word:杯", "grammar:想喝+数量+名词"],
                "explanation": L("「一杯茶」= secangkir teh.", "「一杯茶」= a cup of tea.",
                                 "「想 + 动词 + 数量 + 名词」：想喝一杯茶。"),
                "fill_before": "我想喝一杯", "fill_after": "。", "fill_answer": "cha",
                "fill_candidates": [("cha", "茶", "chá"), ("mifan", "米饭", "mǐ fàn"),
                                    ("miantiao", "面条", "miàn tiáo"), ("caidan", "菜单", "cài dān")],
                "fill_tr": L("Saya mau minum secangkir ___.", "I want to drink a cup of ___.", "我想喝一杯___。"),
                "fill_knowledge": ["word:茶", "word:杯", "grammar:数量词"],
                "fill_explanation": L("一杯茶 = secangkir teh.", "一杯茶 = a cup of tea.", "「杯」是装饮料的量词：一杯茶。"),
            },
        ]
        explain = dict(
            title=L("Pola memesan makanan", "Ordering food", "点餐句型"),
            paragraph=L("请给我 + kata benda；我想喝 / 吃 + jumlah + kata benda.",
                        "请给我 + noun; 我想喝 / 吃 + number + noun.",
                        "「请给我 + 名词」和「我想喝 / 吃 + 数量 + 名词」是点餐常用句型。"),
            examples=[("请给我菜单。", L("Tolong beri saya menu.", "Please give me the menu.", "请给我菜单。")),
                      ("我想喝一杯茶。", L("Saya mau minum secangkir teh.", "I want to drink a cup of tea.", "我想喝一杯茶。"))],
            emphasis=L("「一杯」= satu cangkir；「一碗」= satu mangkuk。",
                       "「一杯」= a cup; 「一碗」= a bowl.",
                       "饮料用「杯」，碗装食物用「碗」。"),
        )
    steps = []
    for gi, g in enumerate(groups):
        n = gi + 1
        steps.append(sentence_step(f"{u}-l2-s{n}", g["sentence"], g["new"], g["tr"]))
        steps.append(reorder_step(f"{u}-l2-o{n}", g["ordered"], g["sentence"], g["tr"],
                                  g["knowledge"], g["explanation"]))
        steps.append(fill_step(f"{u}-l2-f{n}", g["fill_before"], g["fill_after"], g["fill_candidates"],
                               g["fill_answer"], g["fill_tr"], g["fill_knowledge"], g["fill_explanation"]))
        steps.append(record_step(f"{u}-l2-r{n}", g["sentence"], g["tr"],
                                 g["knowledge"] + ["skill:speaking"], g["explanation"]))
    steps.append(explain_step(f"{u}-l2-e", explain["title"], explain["paragraph"],
                              explain["examples"], explain["emphasis"]))
    return steps


def lesson_l3(unit):
    u = unit["id"]
    if u == "u1":
        steps = [
            char_compose_step(
                "u1-l3-cc", "你", "nǐ", L("kamu", "you", "第二人称"),
                [("p1", "亻", "rén"), ("p2", "尔", "ěr"), ("p3", "口", "kǒu"), ("p4", "可", "kě"), ("p5", "木", "mù")],
                ["p1", "p2"], ["word:你", "char:你", "component:亻"],
                L("你 = kamu；亻 + 尔。", "你 = you; 亻 + 尔.", "「你」由「亻」和「尔」组成。")),
            stroke_step("u1-l3-st", ["word:大", "char:大", "skill:writing"],
                        L("大 = besar；按笔顺描写。", "大 = big; trace it in stroke order.", "大：按笔顺描写。")),
            multi_choice_step(
                "u1-l3-mc", "亻", "dān rén páng", L("orang · 单人旁", "person · 单人旁", "人 · 单人旁"),
                [("ni", "你", "nǐ"), ("ta", "他", "tā"), ("men", "们", "men"), ("xiu", "休", "xiū"),
                 ("hao", "好", "hǎo"), ("xie", "谢", "xiè")],
                ["ni", "ta", "men", "xiu"], ["word:你", "word:他", "word:们", "word:休", "component:亻"],
                L("含有亻的字：你、他、们、休。", "Characters with 亻: 你, 他, 们, 休.",
                  "含有「亻」的字：你、他、们、休。")),
            passage_step(
                "u1-l3-p", ["小美是学生。", "老师是小美的朋友。"], "小美是谁？",
                [("A", "老师"), ("B", "学生"), ("C", "朋友"), ("D", "服务员")], "B",
                ["word:学生", "word:老师", "word:朋友", "skill:reading"],
                L("小美 adalah murid.", "Xiaomei is a student.", "小美是学生。")),
            pool_step(
                "u1-l3-mp",
                [("q1", "你好吗？"), ("q2", "他是谁？"), ("q3", "你是学生吗？")],
                [("A", "我很好，谢谢。"), ("B", "他是我朋友。"), ("C", "再见！"), ("D", "我是学生。"), ("E", "老师好！")],
                [["A"], ["B"], ["D"]],
                ["word:你好", "word:朋友", "word:学生", "skill:reading"],
                L("你好吗？→ 我很好，谢谢。他是谁？→ 他是我朋友。你是学生吗？→ 我是学生。",
                  "你好吗？→ 我很好，谢谢。他是谁？→ 他是我朋友。你是学生吗？→ 我是学生。",
                  "「你好吗？」回答「我很好，谢谢」；「他是谁？」回答「他是我朋友」；「你是学生吗？」回答「我是学生」。")),
            tone_step("u1-l3-t", "你", "ni", 3, ["nī", "ní", "nǐ", "nì"],
                      ["word:你", "tone:3", "skill:listening"],
                      L("你 = nǐ（nada ketiga）.", "你 = nǐ (third tone).", "「你」读 nǐ，第三声。")),
            true_false_step("u1-l3-tf", "你好，老师！", "谢谢，老师！", False,
                            ["word:你好", "word:老师", "skill:listening"],
                            L("Audio: Nǐ hǎo, lǎoshī! — bukan Xièxie.", "Audio: Nǐ hǎo, lǎoshī! — not Xièxie.",
                              "录音是「你好，老师！」，不是「谢谢」。")),
            fill_step("u1-l3-f", "我", "学生。",
                      [("shi", "是", "shì"), ("you", "有", "yǒu"), ("zai", "在", "zài"), ("jiao", "叫", "jiào")],
                      "shi", L("Saya ___ murid.", "I ___ a student.", "我___学生。"),
                      ["word:学生", "grammar:是字句"],
                      L("我是学生 = Saya murid.", "我是学生 = I am a student.", "「是」连接主语和身份：我是学生。")),
            sentence_step("u1-l3-s", "我是学生。", "学生", L("Saya murid.", "I am a student.", "我是学生。")),
            reorder_step("u1-l3-o", [("小美", "xiǎo měi"), ("是", "shì"), ("学生", "xué sheng")],
                         "小美是学生。", L("Xiaomei adalah murid.", "Xiaomei is a student.", "小美是学生。"),
                         ["word:小美", "word:学生", "grammar:是字句"],
                         L("「小美是学生」= Xiaomei adalah murid.", "「小美是学生」= Xiaomei is a student.",
                           "「小美是学生」：主语 + 是 + 身份。")),
        ]
    else:
        steps = [
            char_compose_step(
                "u2-l3-cc", "喝", "hē", L("minum", "drink", "饮用"),
                [("p1", "氵", "shuǐ"), ("p2", "曷", "hé"), ("p3", "口", "kǒu"), ("p4", "可", "kě"), ("p5", "亻", "rén")],
                ["p3", "p2"], ["word:喝", "char:喝", "component:口"],
                L("喝 = minum；口 + 曷。", "喝 = drink; 口 + 曷.", "「喝」由「口」和「曷」组成。")),
            stroke_step("u2-l3-st", ["word:大", "char:大", "skill:writing"],
                        L("大 = besar；按笔顺描写。", "大 = big; trace it in stroke order.", "大：按笔顺描写。")),
            template_meta_step(
                "u2-l3-mc", "multi_choice",
                ["word:河", "word:海", "word:汤", "word:酒", "component:氵"],
                L("含有氵的字：河、海、汤、酒。", "Characters with 氵: 河, 海, 汤, 酒.",
                  "含有「氵」的字：河、海、汤、酒。")),
            template_meta_step(
                "u2-l3-p", "single_choice_passage", ["word:茶", "word:杯", "skill:reading"],
                L("妈妈 minta secangkir teh.", "Mom asked for a cup of tea.", "妈妈要了一杯茶。")),
            template_meta_step(
                "u2-l3-mp", "match_pool", ["word:茶", "word:菜", "word:钱", "skill:reading"],
                L("「你想喝什么？」→「给我一杯热茶吧。」；「这儿的菜怎么样？」→「很好吃，就是有点儿贵。」；"
                  "「一共多少钱？」→「五十八块。」",
                  "「你想喝什么？」→「给我一杯热茶吧。」; 「这儿的菜怎么样？」→「很好吃，就是有点儿贵。」; "
                  "「一共多少钱？」→「五十八块。」",
                  "问「你想喝什么」回答「给我一杯热茶吧」；问「这儿的菜怎么样」回答「很好吃，就是有点儿贵」；问「一共多少钱」回答「五十八块」。")),
            template_meta_step(
                "u2-l3-t", "single_choice_tone", ["word:茶", "tone:2", "skill:listening"],
                L("茶 chá = teh（nada kedua）.", "茶 chá = tea (second tone).", "「茶」读 chá，第二声。")),
            true_false_step("u2-l3-tf", "我要一碗米饭。", "我要一碗面条。", False,
                            ["word:米饭", "word:面条", "skill:listening"],
                            L("Audio: Wǒ yào yì wǎn mǐfàn. — bukan miàntiáo.",
                              "Audio: Wǒ yào yì wǎn mǐfàn. — not miàntiáo.",
                              "录音是「我要一碗米饭」，不是「面条」。")),
            fill_step("u2-l3-f", "我想喝一杯", "。",
                      [("cha", "茶", "chá"), ("mifan", "米饭", "mǐ fàn"),
                       ("miantiao", "面条", "miàn tiáo"), ("caidan", "菜单", "cài dān")],
                      "cha", L("Saya mau minum secangkir ___.", "I want to drink a cup of ___.", "我想喝一杯___。"),
                      ["word:茶", "word:杯", "grammar:数量词"],
                      L("一杯茶 = secangkir teh.", "一杯茶 = a cup of tea.", "「杯」是装饮料的量词：一杯茶。")),
            sentence_step("u2-l3-s", "我想吃面条。", "面条",
                          L("Saya mau makan mi.", "I want to eat noodles.", "我想吃面条。")),
            reorder_step("u2-l3-o", [("我", "wǒ"), ("想", "xiǎng"), ("吃", "chī"), ("面条", "miàn tiáo")],
                         "我想吃面条。", L("Saya mau makan mi.", "I want to eat noodles.", "我想吃面条。"),
                         ["word:面条", "grammar:想吃+名词"],
                         L("「我想吃面条」= Saya mau makan mi.", "「我想吃面条」= I want to eat noodles.",
                           "「想 + 吃 + 名词」：我想吃面条。")),
        ]
    return steps


def lesson_l4(unit):
    u = unit["id"]
    if u == "u1":
        steps = [
            word_card("u1-l4-w1", unit["words"][5]),
            choice_for_word("u1-l4-c1", unit["words"][5], unit["words"], True, 1),
            record_step("u1-l4-r1", "我是学生。", L("Saya murid.", "I am a student.", "我是学生。"),
                        ["word:学生", "grammar:是字句", "skill:speaking"],
                        L("读一读：我是学生。", "Read: 我是学生.", "读一读：我是学生。")),
            word_card("u1-l4-w2", unit["words"][4]),
            choice_for_word("u1-l4-c2", unit["words"][4], unit["words"], False, 2),
            record_step("u1-l4-r2", "他是我朋友。", L("Dia teman saya.", "He is my friend.", "他是我朋友。"),
                        ["word:朋友", "grammar:是字句", "skill:speaking"],
                        L("读一读：他是我朋友。", "Read: 他是我朋友.", "读一读：他是我朋友。")),
            word_card("u1-l4-w3", unit["words"][3]),
            record_step("u1-l4-r3", "老师，你好！", L("Halo, guru!", "Hello, teacher!", "老师，你好！"),
                        ["word:老师", "word:你好", "skill:speaking"],
                        L("读一读：老师，你好！", "Read: 老师，你好！", "读一读：老师，你好！")),
            explain_step("u1-l4-e", L("Memperkenalkan diri", "Introducing yourself", "自我介绍"),
                         L("我是 + identitas；他 / 她是我的朋友。", "我是 + identity; 他 / 她是我的朋友.",
                           "「我是 + 身份」介绍自己；「他 / 她是我的朋友」介绍别人。"),
                         [("我是学生。", L("Saya murid.", "I am a student.", "我是学生。")),
                          ("他是我的朋友。", L("Dia teman saya.", "He is my friend.", "他是我的朋友。"))],
                         L("先说「我是」，再说身份。", "Start with 「我是」, then your role.", "先说「我是」，再说身份。")),
        ]
    else:
        steps = [
            word_card("u2-l4-w1", unit["words"][5]),
            choice_for_word("u2-l4-c1", unit["words"][5], unit["words"], True, 1),
            record_step("u2-l4-r1", "请给我一杯茶。", L("Tolong beri saya secangkir teh.", "Please give me a cup of tea.", "请给我一杯茶。"),
                        ["word:杯", "word:茶", "skill:speaking"],
                        L("读一读：请给我一杯茶。", "Read: 请给我一杯茶.", "读一读：请给我一杯茶。")),
            word_card("u2-l4-w2", unit["words"][3]),
            choice_for_word("u2-l4-c2", unit["words"][3], unit["words"], False, 2),
            record_step("u2-l4-r2", "我想吃面条。", L("Saya mau makan mi.", "I want to eat noodles.", "我想吃面条。"),
                        ["word:面条", "grammar:想吃+名词", "skill:speaking"],
                        L("读一读：我想吃面条。", "Read: 我想吃面条.", "读一读：我想吃面条。")),
            word_card("u2-l4-w3", unit["words"][4]),
            record_step("u2-l4-r3", "服务员，请给我菜单。", L("Pelayan, tolong beri saya menu.", "Waiter, the menu please.", "服务员，请给我菜单。"),
                        ["word:服务员", "word:菜单", "skill:speaking"],
                        L("读一读：服务员，请给我菜单。", "Read: 服务员，请给我菜单.", "读一读：服务员，请给我菜单。")),
            explain_step("u2-l4-e", L("Memesan dengan sopan", "Ordering politely", "礼貌点餐"),
                         L("请给我 + kata benda；我想喝 / 吃 + jumlah + kata benda.",
                           "请给我 + noun; 我想喝 / 吃 + number + noun.",
                           "「请给我 + 名词」和「我想喝 / 吃 + 数量 + 名词」是礼貌点餐的说法。"),
                         [("请给我菜单。", L("Tolong beri saya menu.", "Please give me the menu.", "请给我菜单。")),
                          ("我想喝一杯茶。", L("Saya mau minum secangkir teh.", "I want to drink a cup of tea.", "我想喝一杯茶。"))],
                         L("点餐先说「请」。", "Say 「请」 when ordering.", "点餐先说「请」。")),
        ]
    return steps


def pick(steps, step_type):
    return next(s for s in steps if s["type"] == step_type)


def lesson_l5(unit, l1, l2, l3, l4):
    u = unit["id"]
    sources = [
        pick(l4, "word_card"),
        pick(l3, "sentence"),
        pick(l1, "single_choice"),
        pick(l1, "match"),
        pick(l2, "reorder"),
        pick(l2, "fill_blank"),
        pick(l3, "true_false"),
        pick(l3, "char_compose"),
        pick(l3, "stroke_trace"),
        pick(l3, "multi_choice"),
        pick(l2, "record"),
        pick(l2, "explain_card"),
    ]
    return [with_id(s, f"{u}-l5-{i + 1}") for i, s in enumerate(sources)]


def lessons_for(unit):
    l1 = lesson_l1(unit)
    l2 = lesson_l2(unit)
    l3 = lesson_l3(unit)
    l4 = lesson_l4(unit)
    l5 = lesson_l5(unit, l1, l2, l3, l4)
    return [
        ("l1", L("Kosakata", "Vocabulary", "词汇"), l1),
        ("l2", L("Kalimat", "Sentences", "句子"), l2),
        ("l3", L("Hanzi & membaca", "Characters & reading", "汉字与阅读"), l3),
        ("l4", L("Berbicara", "Speaking", "口语"), l4),
        ("l5", L("Ulasan", "Review", "复习"), l5),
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

PAPER_META = {
    "single_choice": dict(
        knowledge=["word:菜单", "skill:listening"],
        explanation=L("菜单 càidān = menu.", "菜单 càidān = menu.", "菜单 càidān：菜单。")),
    "true_false": dict(
        knowledge=["word:银行", "skill:listening"],
        explanation=L("Pernyataan ini benar: 他想去银行.", "This statement is true: 他想去银行.",
                      "这句话是对的：他想去银行。")),
    "single_choice_tone": dict(
        knowledge=["word:茶", "tone:2", "skill:listening"],
        explanation=L("茶 chá = teh（nada kedua）.", "茶 chá = tea (second tone).", "茶 chá：第二声。")),
    "single_choice_passage": dict(
        knowledge=["word:茶", "word:杯", "skill:reading"],
        explanation=L("妈妈 minta secangkir teh.", "Mom asked for a cup of tea.", "妈妈要了一杯茶。")),
    "multi_choice": dict(
        knowledge=["word:河", "word:海", "word:汤", "word:酒", "component:氵"],
        explanation=L("含有氵的字：河、海、汤、酒。", "Characters with 氵: 河, 海, 汤, 酒.",
                      "含有「氵」的字：河、海、汤、酒。")),
    "match": dict(
        knowledge=["word:茶", "word:米饭", "word:菜单", "word:服务员", "skill:reading"],
        explanation=L("茶 = teh；米饭 = nasi；菜单 = menu；服务员 = pelayan.",
                      "茶 = tea; 米饭 = rice; 菜单 = menu; 服务员 = waiter.",
                      "茶 = 茶；米饭 = 米饭；菜单 = 菜单；服务员 = 服务员。")),
    "match_pool": dict(
        knowledge=["word:茶", "word:菜", "word:钱", "skill:reading"],
        explanation=L("「你想喝什么？」→「给我一杯热茶吧。」；「这儿的菜怎么样？」→「很好吃，就是有点儿贵。」；"
                      "「一共多少钱？」→「五十八块。」",
                      "「你想喝什么？」→「给我一杯热茶吧。」; 「这儿的菜怎么样？」→「很好吃，就是有点儿贵。」; "
                      "「一共多少钱？」→「五十八块。」",
                      "问「你想喝什么」回答「给我一杯热茶吧」；问「这儿的菜怎么样」回答「很好吃，就是有点儿贵」；问「一共多少钱」回答「五十八块」。")),
    "reorder": dict(
        knowledge=["word:面条", "grammar:要+数量+名词"],
        explanation=L("正确语序：我要一碗面条。", "Correct order: 我要一碗面条.", "正确语序：我要一碗面条。")),
    "fill_blank": dict(
        knowledge=["word:杯", "grammar:量词"],
        explanation=L("「一杯茶」= secangkir teh；杯 adalah kata penggolong.",
                      "「一杯茶」= a cup of tea; 杯 is a measure word.",
                      "「一杯茶」：杯是量词。")),
    "char_compose": dict(
        knowledge=["word:喝", "char:喝", "component:口"],
        explanation=L("喝 = minum；口 + 曷。", "喝 = drink; 口 + 曷.", "「喝」由「口」和「曷」组成。")),
}


def exam_item(pid, sec, n, kind):
    s = tpl(kind)
    s.pop("skippable", None)
    s = with_id(s, f"{pid}-{sec[0]}{n}")
    meta = PAPER_META[kind]
    s["knowledge"] = meta["knowledge"]
    s["explanation"] = meta["explanation"]
    if kind == "fill_blank":
        # 考试题不显示中文译文：中文译文就是答案本身
        translation = s.get("payload", {}).get("translation")
        if isinstance(translation, dict):
            translation.pop("zh", None)
    if kind == "char_compose":
        # 提示只给拼音和释义，不显示目标字
        target = s.get("payload", {}).get("target")
        if isinstance(target, dict):
            meaning = target.get("meaning")
            if isinstance(meaning, dict):
                meaning.pop("zh", None)
    return s


def paper(pid, title, kind="mock", timing="per_section", navigation="section_locked", sections=SECTION_COUNTS):
    secs = []
    for sec, count in sections:
        items = [exam_item(pid, sec, i + 1, RNG.choice(SECTION_POOL[sec])) for i in range(count)]
        secs.append({"id": sec, "title": SECTION_TITLES[sec], "durationSec": count * 60,
                     "groups": [{"id": f"{pid}-{sec}-g", "items": items}]})
    total = sum(c for _, c in sections)
    return {
        "id": pid, "subjectId": "hsk", "level": "HSK 1", "kind": kind, "title": title,
        "timing": timing, "navigation": navigation, "durationSec": total * 60,
        "sections": secs,
        "scoring": {"sectionMax": {sec: 100 for sec, _ in sections}, "totalMax": 100 * len(sections),
                    "passLine": 60 * len(sections)},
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
    # 演示进度从零开始：只有第一课可学（没有保存进度的账号登录后先做快速测试，再按结果设定起点）
    states.update({"u1l1": {"kind": "available"}})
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

    # 内容版本号 = 内容的校验值：内容一改版本就变，手机上的缓存才会刷新（讨论记录第 24 轮）。
    # 课程树的版本取整包内容（树 + 全部课时 + 试卷）的校验值，演示模式启动时据此判断是否清空旧缓存。
    def content_version(obj):
        return zlib.crc32(json.dumps(obj, ensure_ascii=False, sort_keys=True).encode("utf-8")) % 2_000_000_000 + 1
    for les in lessons:
        les["version"] = content_version(les["steps"])
    tree["version"] = content_version({"nodes": nodes, "states": states, "lessons": lessons, "papers": papers})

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
    print(f"课时 {len(lessons)} 节：" + "，".join(f"{l['id']}={len(l['steps'])} 步" for l in lessons))
    print(f"题型 {len(types)} 种：{types}")
    print(f"试卷 {len(papers)} 张：" + "，".join(
        f"{p['id']}({sum(len(g['items']) for s in p['sections'] for g in s['groups'])})" for p in papers))


if __name__ == "__main__":
    build()
