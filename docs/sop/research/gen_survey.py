"""生成印尼问卷的三个版本：中文问卷、印尼语问卷、带来源说明的对照表。

用法：python3 gen_survey.py && 用 Chrome 打印成 PDF（见文末命令）。
题目内容以本文件为准，改题后重新生成；印尼问卷.md 是同一内容的 Markdown 版。
"""
from pathlib import Path
import html

OUT = Path(__file__).parent

TITLE = {"zh": "印尼中文学习问卷", "id": "Survei Belajar Bahasa Mandarin"}
THANKS = {"zh": "谢谢你的参与！", "id": "Terima kasih atas partisipasi Anda!"}
OPEN_Q = {
    "zh": "你对学中文的 App 还有什么建议？（选填）",
    "id": "Ada saran lain untuk aplikasi belajar Mandarin? (opsional)",
}

# 每题：编号、部分、中文题干、印尼语题干、选项 [(中文, 印尼语)]、来源说明
PARTS = {
    1: ("学习目的和基础", "Tujuan dan Kemampuan"),
    2: ("用过的 App", "Aplikasi yang Pernah Dipakai"),
    3: ("内容", "Materi"),
    4: ("交互和使用习惯", "Cara dan Kebiasaan Belajar"),
}

Q = [
    (1, "你学中文的主要目的是什么？（最多选 2 项）",
     "Apa tujuan utama Anda belajar bahasa Mandarin? (pilih maksimal 2)",
     [("考 HSK 证书", "Lulus ujian HSK"),
      ("去中国留学 / 申请奖学金", "Kuliah atau beasiswa ke Tiongkok"),
      ("工作需要（在中资企业工作、升职）", "Kebutuhan kerja (perusahaan Tiongkok, naik jabatan)"),
      ("做生意", "Bisnis / berdagang"),
      ("会读写汉字（家庭、文化原因）", "Bisa membaca dan menulis Hanzi (keluarga / budaya)"),
      ("学校课程需要", "Pelajaran di sekolah / kampus"),
      ("旅游", "Persiapan jalan-jalan"),
      ("兴趣（看剧、听歌）", "Hobi (drama, lagu)")],
     "R1（多邻国 7 个原因）、R2（SuperChinese 4 个原因）、R4（印尼用户「为了学业」排第一）。把「为了学业」拆成考 HSK、留学、学校课程三项，对应 App 里不同的学习路线。E 只问目的，不问民族。"),
    (1, "你现在的中文水平？",
     "Seberapa banyak bahasa Mandarin yang Anda tahu sekarang?",
     [("刚开始学 / 零基础", "Baru mulai belajar"),
      ("会一些常用词", "Tahu beberapa kata yang umum digunakan"),
      ("能进行简单对话", "Bisa melakukan percakapan sederhana"),
      ("能聊各种话题", "Bisa bicara tentang berbagai topik"),
      ("能详细讨论各种话题", "Bisa membahas berbagai topik secara detail"),
      ("我考过 HSK，级别：______", "Saya sudah pernah ikut HSK, level: ______")],
     "A–E 直接沿用多邻国引导的 5 档原文（R1）；F 参考 e学中文按 HSK 等级设置目标（R3）。"),
    (1, "你目前在用哪些方式学中文？（多选）",
     "Saat ini Anda belajar Mandarin dengan cara apa? (boleh pilih lebih dari satu)",
     [("学校或大学的中文课", "Kelas Mandarin di sekolah / kampus"),
      ("补习班、培训机构", "Les / lembaga kursus"),
      ("私人老师", "Guru privat"),
      ("学习 App", "Aplikasi belajar"),
      ("YouTube、TikTok 等视频", "Video YouTube / TikTok"),
      ("自学课本", "Belajar sendiri dengan buku"),
      ("还没开始学", "Belum mulai belajar")],
     "R5（busuu 调查问用户在 App 之外还用什么方式学）、R6（印尼需求论文里对学习方式的调查）。能看出学员是否同时上线下课，决定 App 要不要和课堂配合。"),
    (2, "你用过哪些学中文的 App？（多选）",
     "Aplikasi belajar Mandarin apa yang pernah Anda pakai? (boleh pilih lebih dari satu)",
     [("Duolingo", "Duolingo"), ("HelloChinese", "HelloChinese"), ("SuperChinese", "SuperChinese"),
      ("Chinesia", "Chinesia"), ("Pinter Mandarin", "Pinter Mandarin"), ("Migii / Hanzii", "Migii / Hanzii"),
      ("e学中文 / 中文联盟 (Chinese Plus)", "e学中文 / Chinese Plus"),
      ("Pleco 或其他词典", "Pleco atau kamus lain"),
      ("没用过", "Belum pernah"), ("其他", "Lainnya")],
     "竞品调研-v3 里在印尼有使用量的 App。"),
    (2, "如果你停用了某个 App，主要原因是？（最多选 2 项；上一题选「没用过」的跳过）",
     "Jika Anda berhenti memakai aplikasi tersebut, apa alasannya? (pilih maksimal 2; lewati jika belum pernah memakai aplikasi)",
     [("免费内容太少，很快就要付费", "Konten gratis terlalu sedikit"),
      ("太无聊，坚持不下去", "Membosankan, sulit konsisten"),
      ("太像游戏，对考试没帮助", "Terlalu seperti game, tidak membantu ujian"),
      ("太难或进度太快", "Terlalu sulit / terlalu cepat"),
      ("讲解是英文或中文，看不懂", "Penjelasan dalam bahasa Inggris / Mandarin, sulit dipahami"),
      ("发音评分、AI 不准", "Penilaian suara / AI tidak akurat"),
      ("不能从适合自己的水平开始", "Tidak bisa mulai dari level yang sesuai"),
      ("卡顿、闪退、太占流量", "Lambat, sering error, boros kuota"),
      ("还在用", "Masih dipakai")],
     "R7（竞品差评，每项都来自真实评价：A HelloChinese、SuperChinese；C 多邻国；E e学中文；F Chinesia；G Chinesia 没有定级；H Chinesia 闪退）。只问内容和体验，不问价格。"),
    (3, "学中文时，你觉得最难的是哪部分？（最多选 2 项）",
     "Bagian mana yang paling sulit bagi Anda? (pilih maksimal 2)",
     [("声调", "Nada (tones)"), ("听力", "Mendengar"), ("口语", "Berbicara"),
      ("认读、记汉字", "Mengenal dan menghafal Hanzi"), ("写汉字", "Menulis Hanzi"),
      ("语法、语序", "Tata bahasa / susunan kalimat"), ("记词汇", "Menghafal kosakata")],
     "R6（UNS 论文：非华裔学生的主要困难是记汉字、写汉字；需求分析论文把发音和声调列为重点），加上 HSK 的听说读写四项技能。"),
    (3, "你更喜欢哪种学习方式？",
     "Gaya belajar seperti apa yang Anda sukai?",
     [("像游戏：每次很短，有积分和奖励", "Seperti game: singkat, ada poin dan hadiah"),
      ("像上课：分章节，有讲解、练习和测验", "Seperti kelas: per bab, ada penjelasan, latihan, dan tes"),
      ("两者结合：有体系，也有趣", "Campuran: terstruktur tapi tetap seru"),
      ("直接刷题、做模考", "Langsung latihan soal / tryout")],
     "对比多邻国（游戏化路径，R1）、SuperChinese（固定课程结构）、e学中文（专项练习 + 模考，R3）三种真实产品形态；验证「比多邻国更严肃」的定位。"),
    (3, "你最想要 App 有哪些功能？（最多选 3 项）",
     "Fitur apa yang paling Anda inginkan? (pilih maksimal 3)",
     [("中印词典（有例句、发音）", "Kamus Mandarin–Indonesia dengan contoh kalimat dan suara"),
      ("写汉字练习（笔顺、描红）", "Latihan menulis Hanzi (urutan goresan)"),
      ("AI 陪练说话，纠正声调", "Latihan bicara dengan AI dan koreksi nada"),
      ("HSK 模考，给出分数和薄弱项", "Tryout HSK dengan skor dan analisis kelemahan"),
      ("老师讲解视频", "Video penjelasan dari guru"),
      ("老师直播课", "Kelas live dengan guru"),
      ("老师批改作业和口语", "Tugas dan rekaman suara dikoreksi guru"),
      ("不联网也能学", "Bisa belajar offline"),
      ("工作场景中文（工厂、办公室、生意）", "Mandarin untuk kerja (pabrik, kantor, bisnis)"),
      ("分级阅读、小故事", "Bacaan dan cerita bertingkat")],
     "R5（busuu 调查：用户最看重哪些功能）。选项来自竞品功能对比表：A Hanzii；B SuperChinese；C SuperChinese 的 CHAO、Pinter 的小明；D SuperTest、Migii；E、F Chinesia；J HelloChinese。"),
    (3, "你希望讲解用什么语言？拼音怎么显示？",
     "Bagaimana penjelasan dan pinyin yang Anda inginkan?",
     [("印尼语讲解，一直显示拼音", "Penjelasan bahasa Indonesia, pinyin selalu ditampilkan"),
      ("印尼语讲解，只给生词标拼音", "Penjelasan bahasa Indonesia, pinyin hanya untuk kata baru"),
      ("英语讲解", "Penjelasan bahasa Inggris"),
      ("尽量用中文，不要拼音", "Sebanyak mungkin bahasa Mandarin, tanpa pinyin")],
     "多邻国的拼音设置（全部 / 只标生词）、SuperChinese 的拼音开关（R2）；讲解语言来自竞品调研：e学中文是英文讲解，Pinter 是印尼语原生。"),
    (4, "你每天能花多少时间学中文？",
     "Berapa lama Anda bisa belajar setiap hari?",
     [("5 分钟（轻松）", "5 menit / hari (Santai)"),
      ("10 分钟（普通）", "10 menit / hari (Biasa)"),
      ("15 分钟（认真）", "15 menit / hari (Serius)"),
      ("20 分钟（努力）", "20 menit / hari (Hebat)"),
      ("30 分钟以上", "Lebih dari 30 menit / hari")],
     "A–D 沿用多邻国引导的选项和印尼语原文（R1）；SuperChinese 默认推荐 10 分钟（R2）；加了 E 给备考用户。决定一节课拆多长。"),
    (4, "你通常在什么时候、什么场景学习？（多选）",
     "Kapan dan di mana Anda biasanya belajar? (boleh pilih lebih dari satu)",
     [("通勤路上（公交、摩托出租车）", "Di perjalanan (bus, ojek, KRL)"),
      ("课间、午休", "Saat istirahat sekolah / kerja"),
      ("晚上在家", "Malam hari di rumah"),
      ("睡前", "Sebelum tidur"),
      ("周末集中学", "Akhir pekan"),
      ("上课时老师要求用", "Saat kelas, diminta guru")],
     "R5（busuu 调查问了使用时间和地点）；R8（多邻国、e学中文提供「现在不方便听」）。决定离线、静音、听力跳过等交互的优先级。"),
    (4, "在 App 里练口语时，你愿意开口说、录音吗？",
     "Saat belajar di aplikasi, apakah Anda nyaman berbicara dan merekam suara?",
     [("愿意，每课都想练", "Ya, ingin latihan bicara di setiap pelajaran"),
      ("愿意，但只在方便的时候", "Ya, tapi hanya saat situasinya memungkinkan"),
      ("不太愿意，希望可以跳过", "Kurang nyaman, ingin bisa dilewati"),
      ("更希望和真人老师练", "Lebih suka latihan dengan guru sungguhan")],
     "R8（多邻国、e学中文允许跳过开口题；SuperChinese 被麦克风权限挡住）；HSK 3.0 从三级起必须加考口语。决定口语是必做、可跳过，还是交给老师。"),
]

REFS = [
    ("R1", "多邻国新手引导（印尼语界面，真机截图）", "学习原因 7 项、水平 5 档、每日目标 5/10/15/20 分钟"),
    ("R2", "SuperChinese 新手引导（真机截图）", "学习原因：留学 / 旅游 / 职业发展 / 个人兴趣；水平 3 档；每日计划 10 分钟"),
    ("R3", "e学中文（真机笔记）", "学习目标按 HSK 1–6 选"),
    ("R4", "多邻国 2025 语言报告、2026 年印尼数据", "印尼用户的头号学习理由是「为了学业」，全球第一"),
    ("R5", "Rosell-Aguilar（2018）busuu 用户调查，n = 4095", "使用时间和场景、最有价值的功能、提高了哪项技能"),
    ("R6", "印尼高校需求调研论文（UNS 动机与困难；UKI 需求分析；SMPN 163 需求分析）", "最难的部分：记汉字、写汉字、声调；希望的主题和学习方式"),
    ("R7", "竞品差评汇总（竞品调研-v3）", "停用原因：收费太早、AI 不准、讲解是英文、没有定级、闪退"),
    ("R8", "多邻国、e学中文的「现在不方便听 / 说」（真机笔记）", "能不能开口说、在什么场景学"),
]

ANALYSIS = [
    "样本至少 200 份；按 Q1 分组后，「考 HSK / 留学」「工作」「读写」三组各不少于 50 份。",
    "用 Google Forms 发放（支持「最多选 N 项」和跳题）；渠道：线下学员、HSK 合作方、老师的 WhatsApp 群和 TikTok；额外找没上过课的人填。",
    "发出前请 5–10 个印尼学员试填，并请印尼本地老师校对印尼语。",
    "交叉分析：Q1 × Q7（考级用户是否偏向「像上课」）；Q1 × Q6（不同目的的难点）；Q1 × Q8（各类人想要的功能，定一期范围）；Q5（竞品问题清单）；Q10 × Q11 × Q12（课时长度、离线和跳过、口语设计）。",
    "对应产品方案：Q1 → 三条学习路线；Q7 → 定位；Q8 → 一期功能；Q9 → 讲解语言和拼音默认值；Q10–Q12 → 课时结构和交互。",
]

CSS = """
@page { size: A4; margin: 16mm 16mm 18mm; }
* { box-sizing: border-box; }
body { font-family: "PingFang SC", "Noto Sans SC", "Helvetica Neue", Arial, sans-serif; color: #1d2421; font-size: 11pt; line-height: 1.45; margin: 0; }
h1 { font-size: 20pt; margin: 0 0 2mm; color: #0b6b45; }
.sub { color: #5b6864; font-size: 10pt; margin-bottom: 6mm; }
h2 { font-size: 12pt; color: #0b6b45; border-bottom: 1.5px solid #cfe5da; padding-bottom: 1.5mm; margin: 6mm 0 3mm; }
.q { break-inside: avoid; margin-bottom: 4.5mm; }
.qt { font-weight: 700; margin-bottom: 1.5mm; }
.qt .n { display: inline-block; min-width: 9mm; color: #0b6b45; }
.opts { display: grid; grid-template-columns: 1fr 1fr; gap: 1mm 6mm; padding-left: 9mm; }
.opts.one { grid-template-columns: 1fr; }
.opt { display: flex; gap: 2mm; align-items: baseline; }
.box { display: inline-block; width: 3.4mm; height: 3.4mm; border: 1.2px solid #55615c; border-radius: .8mm; flex-shrink: 0; transform: translateY(.5mm); }
.lines { padding-left: 9mm; }
.lines div { border-bottom: 1px solid #b9c4bf; height: 8mm; }
.thanks { margin-top: 8mm; text-align: center; color: #0b6b45; font-weight: 700; }
table { width: 100%; border-collapse: collapse; font-size: 9.5pt; margin: 1.5mm 0; }
th, td { border: 1px solid #d5ddd9; padding: 1.4mm 2mm; text-align: left; vertical-align: top; }
th { background: #eef5f1; }
td.k, th.k { width: 11mm; white-space: nowrap; text-align: center; font-weight: 700; color: #0b6b45; }
.src { font-size: 9pt; color: #4a5753; background: #f5f7f6; border-left: 3px solid #9fcdb6; padding: 1.5mm 2.5mm; margin-top: 1.5mm; }
.qq { break-inside: avoid; margin-bottom: 5mm; }
.qq .qt .n { min-width: 0; margin-right: 2mm; }
.qq .qt span:not(.n) { display: block; font-weight: 500; color: #3c4a45; }
ul { margin: 0; padding-left: 5mm; } li { margin-bottom: 1.2mm; font-size: 10pt; }
"""

LETTERS = "ABCDEFGHIJ"
e = html.escape


def page(title, body):
    return f'<!doctype html><html><head><meta charset="utf-8"><title>{e(title)}</title><style>{CSS}</style></head><body>{body}</body></html>'


def form(lang):
    """可直接发给学员的问卷：单语言，没有说明。"""
    i = 0 if lang == "zh" else 1
    out, part = [f"<h1>{TITLE[lang]}</h1>"], None
    for n, (p, qzh, qid, opts, _src) in enumerate(Q, 1):
        head = ""
        if p != part:
            part = p
            head = f"<h2>{e(PARTS[p][i])}</h2>"
        text = qzh if lang == "zh" else qid
        longest = max(len(o[i]) for o in opts)
        cls = "opts one" if longest > (14 if lang == "zh" else 34) else "opts"
        items = "".join(f'<div class="opt"><span class="box"></span><span>{LETTERS[k]}. {e(o[i])}</span></div>' for k, o in enumerate(opts))
        out.append(f'<div class="q">{head}<div class="qt"><span class="n">{n}.</span>{e(text)}</div><div class="{cls}">{items}</div></div>')
    out.append(f'<div class="q"><div class="qt"><span class="n">13.</span>{e(OPEN_Q[lang])}</div><div class="lines"><div></div><div></div><div></div></div></div>')
    out.append(f'<div class="thanks">{THANKS[lang]}</div>')
    return page(TITLE[lang], "".join(out))


def annotated():
    """内部用：中文和印尼语对照表 + 发放和分析建议（参考来源只保留在 印尼问卷.md）。"""
    out = [f"<h1>印尼中文学习问卷 · 中印对照</h1><div class='sub'>12 道选择题 + 1 道选填题</div>"]
    part = None
    for n, (p, qzh, qid, opts, src) in enumerate(Q, 1):
        head = ""
        if p != part:
            part = p
            head = f"<h2>第{'一二三四'[p-1]}部分：{e(PARTS[p][0])} / {e(PARTS[p][1])}</h2>"
        rows = "".join(f"<tr><td class='k'>{LETTERS[k]}</td><td>{e(a)}</td><td>{e(b)}</td></tr>" for k, (a, b) in enumerate(opts))
        out.append(f"<div class='qq'>{head}<div class='qt'><span class='n'>Q{n}.</span>{e(qzh)}<span>{e(qid)}</span></div>"
                   f"<table><tr><th></th><th>中文</th><th>Bahasa Indonesia</th></tr>{rows}</table></div>")
    out.append(f"<div class='qq'><div class='qt'><span class='n'>Q13.</span>{e(OPEN_Q['zh'])}<span>{e(OPEN_Q['id'])}</span></div></div>")
    out.append("<h2>发放和分析</h2><ul>" + "".join(f"<li>{e(x)}</li>" for x in ANALYSIS) + "</ul>")
    return page("印尼问卷对照与说明", "".join(out))


if __name__ == "__main__":
    files = {
        "印尼问卷-中文.html": form("zh"),
        "印尼问卷-印尼语.html": form("id"),
        "印尼问卷-中印对照.html": annotated(),
    }
    for name, content in files.items():
        (OUT / name).write_text(content, encoding="utf-8")
        print(name)

# PDF（在本目录执行）：
# for f in 印尼问卷-中文 印尼问卷-印尼语 印尼问卷-中印对照; do
#   "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" --headless=new --disable-gpu --no-pdf-header-footer \
#     --print-to-pdf="$PWD/$f.pdf" "file://$PWD/$f.html"; done
