#!/usr/bin/env python3
"""生成《eChinese 流程演示》：只放流程截图，横版 A4，每页 4 张大图 + 一句说明。
用法：python3 gen_flows.py && 用 Chrome 打印成 PDF（见文末命令）。图片来自 flow/（真机 v0.3 截图）。"""
from html import escape

# (流程标题, 副标题, [(图片, 步骤说明)])
FLOWS = [
    ("F1 首次使用", "设目标 → 5 题快速测试 → 预计分数与计划 → 第一课（约 3 分钟）", [
        ("welcome", "打开：选界面语言（印尼语 / 英语 / 中文），跟随手机语言"),
        ("home_new", "首页：新用户先「设定目标，开始提分」"),
        ("goal", "目标：HSK 几级、考试日期（还有 20 天）、每天几分钟；每级用考纲描述"),
        ("quick", "快速测试第 1 题（听力）：不方便听可以「现在不方便听」，暂停 15 分钟"),
        ("translate", "快速测试：把印尼语句子排成中文，即时判分"),
        ("result_behind", "结果：80 / 300、及格约 180、还差 100；按每天 5 分钟到不了及格 → 提示「每天 15 分钟可到」"),
        ("result_ok", "点「改成每天 15 分钟」：计划立刻变成每周 2 课、考前预计 255 分"),
        ("lesson4", "「开始第一课」→ 课页：本课学什么（词 / 汉字 / 语法）、5 个环节"),
    ]),
    ("F2 每天", "打开就学：复习 → 新内容 → 提分练习，10 分钟（约 2 分钟演示）", [
        ("home", "首页：预计分数 145 / 300、还差 35 分、本周 +16、连续 7 天；「今天 · 10 分钟」列出三件事"),
        ("ask_teacher", "首页底部「有问题？问老师」：一点跳到老师的 WhatsApp（渠道由后台配置）"),
        ("comp", "今天第 1 题：复习（部件拼字「你」）"),
        ("correct", "答对：+10、一句讲解，「继续」"),
        ("match", "配对：配完自动判分"),
        ("wrong", "答错：正确答案 + 印尼语讲解 + 「印尼学员常错」✗ 吗你是学生？ ✓ 你是学生吗？"),
        ("fill", "填空：按印尼语提示补全句子"),
        ("exit", "随时退出：进度已保存，下次从这道题继续"),
        ("today_done", "今天完成：用时、学会的考点、预计分数变化"),
        ("mistakes", "错题重做：上次做错的题集中再练"),
    ]),
    ("F3 学一课", "课文 → 生词 → 语法 → 练习 → 小测 → 错题重做 → 完成", [
        ("unit", "单元指南：话题、关键句点读、本单元考点"),
        ("lesson4", "课页：本课学什么（词 / 汉字 / 语法），5 个环节写明内容与时长"),
        ("dialogue", "课文：对话逐句点读、拼音 + 印尼语翻译"),
        ("lookup", "点字查词：小气泡「菜 cài · sayur」→「更多」"),
        ("wordsheet", "查词面板：释义、组词，「加入生词本」"),
        ("grammar", "语法讲解（印尼语）：句型 + 对比印尼语 + 常错"),
        ("tf", "练习 / 小测：判断对错、填空、排序、配对等 14 种交互，即时判分"),
    ]),
    ("F4 练薄弱 · 查词", "练习 Tab → 知识库 → 词条 →「练这些」", [
        ("practice", "练习 Tab：今天清单、到期复习、错题、知识库三格、收藏"),
        ("kb", "知识库 · 词汇：按掌握状态（薄弱 / 学习中 / 已掌握 / 未学）× 课筛选"),
        ("word", "词条：发音、掌握度、收藏"),
        ("word2", "词条（下半）：例句、搭配、下次复习时间、所属课"),
        ("gpoint", "语法点：句型、对比、常错、例句"),
        ("favorites", "收藏：5 个词 →「练这些（5）」直接练"),
    ]),
    ("F5 备考", "预计分数分项 → 分项练习 → 模考 → 报告", [
        ("prep", "备考：146 / 300、最弱：听力；听 45 / 读 50 / 写 51；考纲覆盖；模考上次 138 分"),
        ("score", "预计分数：新版 HSK 3 八个题型的正确率 × 权重，标「估算」"),
        ("prep_tip", "最快提分：练「听长对话回答问题」6 题，预计 +3.3 分 →「加入今天」"),
        ("drills", "分项练习：听 / 读 / 写各 3 个题型，带正确率，最差的标「最弱」"),
        ("mock", "模考：倒计时、按部分作答、标记、已答 0 / 24"),
        ("mock_report", "模考报告：总分、分项、失分最多的考点 →「加入今天」"),
        ("listen", "提分练习：最弱题型「听对话选答案」，0.6× 慢速，可「现在不方便听」"),
    ]),
    ("F6 家长 · 我的", "提分曲线 → 周报图片 → 分享给家长 → 联系老师 → 换肤", [
        ("me_demo", "我的：目标、本周记录、连续 7 天、提分曲线 8 周 +50（虚线是及格线）"),
        ("weekly", "本周周报是一张图片卡：本周 +17 分、6 天、75 分钟、学会 11 词、每天分钟"),
        ("share", "分享给家长：发出去的是图片 + 链接，WhatsApp 等直接看，家长不用装 App"),
        ("contact", "联系老师：WhatsApp / LINE / 邮箱，渠道由后台按国家配置"),
        ("theme_sunset", "换肤：后台下发的「Sunset」皮肤，切换后整个 App 变色，换国家 / 品牌不用发版"),
        ("demo", "演示专区（仅演示版）：一键「载入 3 周学习记录」/「清空记录，体验新用户」"),
    ]),
]

CSS = """
@page { size: A4 landscape; margin: 9mm 10mm; }
* { box-sizing: border-box; }
body { margin: 0; font-family: -apple-system, "PingFang SC", "Noto Sans CJK SC", "Helvetica Neue", sans-serif; color: #1d2b22; }
.page { page-break-after: always; height: 192mm; display: flex; flex-direction: column; }
.page:last-child { page-break-after: auto; }
.hd { display: flex; align-items: baseline; gap: 10pt; border-bottom: 1.2pt solid #1f8a5b; padding-bottom: 3pt; margin-bottom: 5mm; }
.hd h1 { font-size: 17pt; margin: 0; color: #1f8a5b; }
.hd .sub { font-size: 10pt; color: #5b6b62; }
.hd .pg { margin-left: auto; font-size: 9pt; color: #8a948e; }
.row { display: flex; gap: 6mm; flex: 1; }
.fig { flex: 1; display: flex; flex-direction: column; min-width: 0; }
.fig img { width: 100%; height: auto; border: 0.6pt solid #cfd8d2; border-radius: 3mm; display: block; }
.cap { font-size: 9.5pt; line-height: 1.35; margin-top: 2.5mm; display: flex; gap: 2mm; }
.n { flex: none; width: 5.5mm; height: 5.5mm; border-radius: 50%; background: #1f8a5b; color: #fff; font-size: 8.5pt; font-weight: 700; display: flex; align-items: center; justify-content: center; }
.cover { justify-content: center; align-items: center; text-align: center; }
.cover h1 { font-size: 30pt; color: #1f8a5b; margin: 0 0 6pt; }
.cover p { font-size: 12pt; color: #5b6b62; margin: 3pt 0; }
.cover table { margin-top: 10mm; border-collapse: collapse; font-size: 11pt; }
.cover td { padding: 3pt 14pt; text-align: left; }
.cover td:first-child { color: #1f8a5b; font-weight: 700; }
"""

def page(title, sub, figs, start, pg, total):
    h = [f'<section class="page"><div class="hd"><h1>{escape(title)}</h1><span class="sub">{escape(sub)}</span><span class="pg">{pg} / {total}</span></div><div class="row">']
    for i, (img, cap) in enumerate(figs, start):
        h.append(f'<div class="fig"><img src="flow/{img}.jpg"><div class="cap"><span class="n">{i}</span><span>{escape(cap)}</span></div></div>')
    for _ in range(4 - len(figs)):
        h.append('<div class="fig"></div>')
    h.append('</div></section>')
    return "".join(h)

out = [f'<!doctype html><html lang="zh"><head><meta charset="utf-8"><title>eChinese 流程演示</title><style>{CSS}</style></head><body>']
out.append('<section class="page cover"><h1>eChinese · 六条核心流程</h1><p>Android 真机 v0.6（2026-11-28）· 演示内容 HSK 3 · 界面中文 / 讲解印尼语</p><table>')
for title, sub, figs in FLOWS:
    out.append(f'<tr><td>{escape(title)}</td><td>{escape(sub)}</td></tr>')
out.append('</table></section>')
for title, sub, figs in FLOWS:
    chunks = [figs[i:i + 4] for i in range(0, len(figs), 4)]
    for k, ch in enumerate(chunks):
        out.append(page(title, sub, ch, k * 4 + 1, k + 1, len(chunks)))
out.append('</body></html>')
open("eChinese-流程演示.html", "w", encoding="utf-8").write("\n".join(out))
print("ok", sum(len(f[2]) for f in FLOWS), "shots")
# PDF：
# "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" --headless=new --disable-gpu --no-pdf-header-footer \
#   --print-to-pdf="$PWD/eChinese-流程演示.pdf" "file://$PWD/eChinese-流程演示.html"
