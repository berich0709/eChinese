"""把印尼问卷生成 Word：中文问卷、印尼语问卷、中印对照。

题目数据来自 gen_survey.py（改题只改那里）。
用法：需要 python-docx（pip install python-docx），在本目录执行 python3 gen_survey_docx.py
"""
from pathlib import Path

from docx import Document
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Pt, RGBColor

from gen_survey import ANALYSIS, LETTERS, OPEN_Q, PARTS, Q, THANKS, TITLE

OUT = Path(__file__).parent
GREEN = RGBColor(0x0B, 0x6B, 0x45)
FONT = {"zh": "PingFang SC", "id": "Arial"}


def new_doc(lang):
    doc = Document()
    sec = doc.sections[0]
    sec.page_height, sec.page_width = Cm(29.7), Cm(21.0)
    sec.left_margin = sec.right_margin = Cm(2)
    sec.top_margin = sec.bottom_margin = Cm(1.8)
    st = doc.styles["Normal"]
    st.font.size = Pt(11)
    st.font.name = FONT[lang]
    st.element.rPr.rFonts.set(qn("w:eastAsia"), "PingFang SC")
    st.paragraph_format.space_after = Pt(2)
    return doc


def heading(doc, text, size, before=10, after=4):
    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(before)
    p.paragraph_format.space_after = Pt(after)
    p.paragraph_format.keep_with_next = True
    r = p.add_run(text)
    r.bold, r.font.size, r.font.color.rgb = True, Pt(size), GREEN
    return p


def question(doc, text):
    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(8)
    p.paragraph_format.keep_with_next = True
    p.add_run(text).bold = True


def option(doc, text, last):
    p = doc.add_paragraph(f"☐  {text}")
    p.paragraph_format.left_indent = Cm(0.8)
    p.paragraph_format.space_after = Pt(1)
    p.paragraph_format.keep_with_next = not last


def form(lang):
    """发给学员的单语言问卷，没有说明。"""
    i = 0 if lang == "zh" else 1
    doc = new_doc(lang)
    heading(doc, TITLE[lang], 18, before=0, after=6)
    part = None
    for n, (p, qzh, qid, opts, _src) in enumerate(Q, 1):
        if p != part:
            part = p
            heading(doc, PARTS[p][i], 13)
        question(doc, f"{n}. {qzh if lang == 'zh' else qid}")
        for k, o in enumerate(opts):
            option(doc, f"{LETTERS[k]}. {o[i]}", k == len(opts) - 1)
    question(doc, f"13. {OPEN_Q[lang]}")
    for _ in range(3):
        doc.add_paragraph("_" * 70).paragraph_format.left_indent = Cm(0.8)
    t = doc.add_paragraph()
    t.alignment = 1
    t.paragraph_format.space_before = Pt(14)
    r = t.add_run(THANKS[lang])
    r.bold, r.font.color.rgb = True, GREEN
    return doc


def shade(cell, color="EEF5F1"):
    tcPr = cell._tc.get_or_add_tcPr()
    shd = OxmlElement("w:shd")
    shd.set(qn("w:val"), "clear")
    shd.set(qn("w:color"), "auto")
    shd.set(qn("w:fill"), color)
    tcPr.append(shd)


def fix_table(tbl, widths):
    """固定列宽 + 显式边框（不依赖模板里的表格样式，Word / WPS / 预览都一致）。"""
    tbl.autofit = False
    tblPr = tbl._tbl.tblPr
    layout = OxmlElement("w:tblLayout")
    layout.set(qn("w:type"), "fixed")
    tblPr.append(layout)
    borders = OxmlElement("w:tblBorders")
    for edge in ("top", "left", "bottom", "right", "insideH", "insideV"):
        b = OxmlElement(f"w:{edge}")
        b.set(qn("w:val"), "single")
        b.set(qn("w:sz"), "4")
        b.set(qn("w:color"), "C9D3CF")
        borders.append(b)
    tblPr.append(borders)
    grid = tbl._tbl.tblGrid
    for col, w in zip(grid.findall(qn("w:gridCol")), widths):
        col.set(qn("w:w"), str(int(w.twips)))
    for col, w in zip(tbl.columns, widths):
        col.width = w
    for row in tbl.rows:
        for cell, w in zip(row.cells, widths):
            cell.width = w


def bilingual():
    """内部用的中印对照表。"""
    doc = new_doc("zh")
    heading(doc, "印尼中文学习问卷 · 中印对照", 18, before=0, after=2)
    doc.add_paragraph("12 道选择题 + 1 道选填题")
    part = None
    for n, (p, qzh, qid, opts, _src) in enumerate(Q, 1):
        if p != part:
            part = p
            heading(doc, f"第{'一二三四'[p - 1]}部分：{PARTS[p][0]} / {PARTS[p][1]}", 13)
        question(doc, f"Q{n}. {qzh}")
        sub = doc.add_paragraph(qid)
        sub.paragraph_format.keep_with_next = True
        tbl = doc.add_table(rows=1, cols=3)
        tbl.style = "Table Grid"
        tbl.alignment = WD_TABLE_ALIGNMENT.CENTER
        widths = (Cm(1.0), Cm(7.5), Cm(8.5))
        for c, (w, t) in enumerate(zip(widths, ("", "中文", "Bahasa Indonesia"))):
            cell = tbl.rows[0].cells[c]
            cell.width = w
            cell.text = t
            cell.paragraphs[0].runs and setattr(cell.paragraphs[0].runs[0], "bold", True)
            shade(cell)
        for k, (a, b) in enumerate(opts):
            row = tbl.add_row().cells
            for c, (w, t) in enumerate(zip(widths, (LETTERS[k], a, b))):
                row[c].width = w
                row[c].text = t
        fix_table(tbl, widths)
        for row in tbl.rows:
            for cell in row.cells:
                for para in cell.paragraphs:
                    para.paragraph_format.space_after = Pt(0)
                    for r in para.runs:
                        r.font.size = Pt(10)
    question(doc, f"Q13. {OPEN_Q['zh']}")
    doc.add_paragraph(OPEN_Q["id"])
    heading(doc, "发放和分析", 13)
    for x in ANALYSIS:
        doc.add_paragraph(x, style="List Bullet")
    return doc


if __name__ == "__main__":
    for name, doc in {
        "印尼问卷-中文.docx": form("zh"),
        "印尼问卷-印尼语.docx": form("id"),
        "印尼问卷-中印对照.docx": bilingual(),
    }.items():
        doc.save(OUT / name)
        print(name)
