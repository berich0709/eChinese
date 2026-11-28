"""把调研 Markdown 转成带目录、链接可点击的 HTML。

用法：python3 build_html.py [文件.md]   （不传参数时转换本目录的 竞品用户反馈调研-2026-11.md，输出同名 .html）
只支持这些文档用到的 Markdown 子集：标题、段落、列表（含一层嵌套）、表格、引用、分隔线、粗体、行内代码、链接、单独成行的图片。
"""
import html
import re
import sys
from pathlib import Path

SRC = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).with_name("竞品用户反馈调研-2026-11.md")
OUT = SRC.with_suffix(".html")

URL_RE = re.compile(r"https?://[^\s<>\"'，。；、）)]+[^\s<>\"'，。；、）).,;:!?]")


def inline(text: str) -> str:
    """行内格式：先转义，再处理代码、链接、裸网址、粗体。"""
    codes: list[str] = []

    def keep_code(m):
        codes.append(f"<code>{html.escape(m.group(1))}</code>")
        return f"\x00{len(codes) - 1}\x00"

    text = re.sub(r"`([^`]+)`", keep_code, text)
    links: list[str] = []

    def keep_md_link(m):
        label, url = m.group(1), m.group(2)
        links.append(f'<a href="{html.escape(url, quote=True)}" target="_blank" rel="noopener">{html.escape(label)}</a>')
        return f"\x01{len(links) - 1}\x01"

    text = re.sub(r"\[([^\]]+)\]\((https?://[^)\s]+)\)", keep_md_link, text)

    def keep_url(m):
        url = m.group(0)
        links.append(f'<a href="{html.escape(url, quote=True)}" target="_blank" rel="noopener">{html.escape(url)}</a>')
        return f"\x01{len(links) - 1}\x01"

    text = URL_RE.sub(keep_url, text)
    text = html.escape(text, quote=False)
    text = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", text)
    text = re.sub(r"【直】", '<span class="tag direct">直</span>', text)
    text = re.sub(r"【摘】", '<span class="tag snippet">摘</span>', text)
    text = re.sub(r"\x01(\d+)\x01", lambda m: links[int(m.group(1))], text)
    text = re.sub(r"\x00(\d+)\x00", lambda m: codes[int(m.group(1))], text)
    return text


def slug(text: str, used: set) -> str:
    base = re.sub(r"[^\w一-鿿]+", "-", text).strip("-").lower() or "sec"
    s, i = base, 2
    while s in used:
        s, i = f"{base}-{i}", i + 1
    used.add(s)
    return s


def convert(md: str):
    lines = md.splitlines()
    out: list[str] = []
    toc: list[tuple[int, str, str]] = []
    used: set = set()
    i = 0
    para: list[str] = []

    def flush_para():
        if para:
            out.append(f"<p>{inline(' '.join(para))}</p>")
            para.clear()

    while i < len(lines):
        line = lines[i]
        stripped = line.strip()
        if not stripped:
            flush_para(); i += 1; continue
        if stripped == "---":
            flush_para(); out.append("<hr>"); i += 1; continue
        im = re.fullmatch(r"!\[([^\]]*)\]\(([^)\s]+)\)", stripped)
        if im:
            flush_para()
            alt, src = html.escape(im.group(1)), html.escape(im.group(2), quote=True)
            out.append(f'<figure><a href="{src}" target="_blank" rel="noopener"><img src="{src}" alt="{alt}" loading="lazy"></a>'
                       f"<figcaption>{alt}</figcaption></figure>")
            i += 1; continue
        m = re.match(r"^(#{1,4})\s+(.*)$", stripped)
        if m:
            flush_para()
            level, title = len(m.group(1)), m.group(2)
            sid = slug(title, used)
            if level in (2, 3):
                toc.append((level, sid, title))
            out.append(f'<h{level} id="{sid}">{inline(title)}</h{level}>')
            i += 1; continue
        if stripped.startswith(">"):
            flush_para()
            buf = []
            while i < len(lines) and lines[i].strip().startswith(">"):
                buf.append(lines[i].strip()[1:].strip()); i += 1
            out.append("<blockquote>" + "".join(f"<p>{inline(b)}</p>" for b in buf if b) + "</blockquote>")
            continue
        if stripped.startswith("|"):
            flush_para()
            rows = []
            while i < len(lines) and lines[i].strip().startswith("|"):
                rows.append(lines[i].strip()); i += 1
            cells = [[c.strip() for c in r.strip("|").split("|")] for r in rows]
            head, body = cells[0], [r for r in cells[1:] if not all(re.fullmatch(r":?-{2,}:?", c) for c in r)]
            t = ['<div class="tbl"><table><thead><tr>']
            t += [f"<th>{inline(c)}</th>" for c in head]
            t.append("</tr></thead><tbody>")
            for r in body:
                t.append("<tr>" + "".join(f"<td>{inline(c)}</td>" for c in r) + "</tr>")
            t.append("</tbody></table></div>")
            out.append("".join(t)); continue
        lm = re.match(r"^(\s*)([-*]|\d+\.)\s+(.*)$", line)
        if lm:
            flush_para()
            ordered = lm.group(2)[0].isdigit()
            tag = "ol" if ordered else "ul"
            items: list[list] = []  # [text, [subitems]]
            while i < len(lines):
                cur = re.match(r"^(\s*)([-*]|\d+\.)\s+(.*)$", lines[i])
                if cur and len(cur.group(1)) == 0:
                    items.append([cur.group(3), []])
                elif cur and items:
                    items[-1][1].append(cur.group(3))
                elif lines[i].strip() and lines[i].startswith("   ") and items:
                    items[-1][0] += " " + lines[i].strip()
                else:
                    break
                i += 1
            h = [f"<{tag}>"]
            for text, subs in items:
                h.append(f"<li>{inline(text)}")
                if subs:
                    h.append("<ul>" + "".join(f"<li>{inline(s)}</li>" for s in subs) + "</ul>")
                h.append("</li>")
            h.append(f"</{tag}>")
            out.append("".join(h)); continue
        para.append(stripped); i += 1
    flush_para()
    return "\n".join(out), toc


PAGE = """<!doctype html>
<html lang="zh">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>__TITLE__</title>
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Noto+Sans+SC:wght@400;500;700;900&display=swap">
<style>
/* 布局：左侧固定目录 + 右侧阅读栏；窄屏目录收起到顶部 */
:root{
  --bg:#F4F6F5; --surface:#FFFFFF; --ink:#16211D; --muted:#5D6C66; --line:#DCE4E0;
  --accent:#0D7F53; --accent-soft:#E0F2E9; --warn:#9A5A00; --warn-soft:#FFF1D2;
  --font:"Noto Sans SC","PingFang SC","Microsoft YaHei",system-ui,sans-serif;
}
@media (prefers-color-scheme:dark){:root{
  --bg:#0F1513; --surface:#18201D; --ink:#E5EDE9; --muted:#9AA9A3; --line:#2A3631;
  --accent:#55D3A2; --accent-soft:#16312A; --warn:#FFC566; --warn-soft:#2E2616; color-scheme:dark}}
*{box-sizing:border-box}
html{scroll-behavior:smooth}
body{margin:0;background:var(--bg);color:var(--ink);font-family:var(--font);font-size:15px;line-height:1.75}
a{color:var(--accent);text-decoration:underline;text-underline-offset:2px;word-break:break-all}
a:hover{text-decoration-thickness:2px}
.layout{display:grid;grid-template-columns:270px minmax(0,1fr);max-width:1320px;margin:0 auto}
nav.toc{position:sticky;top:0;height:100vh;overflow:auto;padding:28px 18px;border-right:1px solid var(--line);font-size:13px;line-height:1.5}
nav.toc .title{font-weight:900;font-size:15px;margin-bottom:12px}
nav.toc a{display:block;color:var(--muted);text-decoration:none;padding:4px 8px;border-radius:6px;word-break:normal}
nav.toc a.l3{padding-left:20px;font-size:12px}
nav.toc a:hover{background:var(--accent-soft);color:var(--accent)}
main{padding:36px clamp(16px,4vw,56px) 80px;min-width:0}
main>*{max-width:960px}
h1{font-size:clamp(24px,3.4vw,34px);font-weight:900;line-height:1.3;margin:0 0 18px;text-wrap:balance}
h2{font-size:23px;font-weight:900;margin:48px 0 14px;padding-top:14px;border-top:2px solid var(--ink);text-wrap:balance}
h3{font-size:18px;font-weight:700;margin:32px 0 10px;text-wrap:balance}
h4{font-size:15px;font-weight:700;margin:22px 0 8px}
p,ul,ol{margin:0 0 12px}
ul,ol{padding-left:22px}
li{margin:4px 0}
li>ul{margin:4px 0 0}
hr{border:0;border-top:1px solid var(--line);margin:28px 0}
blockquote{margin:0 0 18px;padding:12px 16px;background:var(--surface);border:1px solid var(--line);border-radius:10px;color:var(--muted);font-size:14px}
blockquote p{margin:4px 0}
code{font-family:ui-monospace,Menlo,monospace;font-size:.86em;background:var(--accent-soft);padding:1px 5px;border-radius:4px;word-break:break-all}
strong{font-weight:700}
.tbl{overflow-x:auto;margin:0 0 18px;border:1px solid var(--line);border-radius:10px;background:var(--surface);max-width:100%}
table{border-collapse:collapse;width:100%;font-size:13.5px;line-height:1.6}
th,td{padding:8px 12px;border-bottom:1px solid var(--line);text-align:left;vertical-align:top}
th{background:var(--accent-soft);font-weight:700;white-space:nowrap}
tr:last-child td{border-bottom:0}
td{min-width:72px}
figure{margin:4px 0 22px}
figure img{display:block;max-width:100%;height:auto;border:1px solid var(--line);border-radius:10px}
figcaption{font-size:12.5px;color:var(--muted);margin-top:6px}
.tag{display:inline-block;font-size:11px;font-weight:700;padding:0 6px;border-radius:4px;margin-right:4px;vertical-align:1px}
.tag.direct{background:var(--accent-soft);color:var(--accent)}
.tag.snippet{background:var(--warn-soft);color:var(--warn)}
.meta{font-size:12px;color:var(--muted);margin-bottom:24px}
nav.toc summary{display:none}
@media (max-width:900px){
  .layout{grid-template-columns:minmax(0,1fr)}
  nav.toc{position:sticky;top:0;z-index:5;height:auto;padding:0 16px;border-right:0;border-bottom:1px solid var(--line);background:var(--bg)}
  nav.toc .title{display:none}
  nav.toc summary{display:flex;align-items:center;gap:8px;list-style:none;cursor:pointer;padding:12px 0;font-weight:900;font-size:15px}
  nav.toc summary::-webkit-details-marker{display:none}
  nav.toc summary::after{content:"▾";color:var(--muted);transition:transform .2s}
  nav.toc details[open] summary::after{transform:rotate(180deg)}
  nav.toc .list{max-height:60vh;overflow:auto;padding-bottom:12px}
  h1,h2,h3,h4{scroll-margin-top:56px}
  main{padding-top:20px}
}
</style>
</head>
<body>
<div class="layout">
<nav class="toc" aria-label="目录"><details id="toc" open><summary>目录</summary><div class="title">目录</div><div class="list">__TOC__</div></details></nav>
<main>
<div class="meta">由 __SRC__ 生成 · 标记：<span class="tag direct">直</span>看到原文　<span class="tag snippet">摘</span>仅搜索摘要 · 所有链接在新标签页打开</div>
__BODY__
</main>
</div>
<script>
(function(){
  var toc=document.getElementById("toc"), narrow=window.matchMedia("(max-width:900px)");
  function sync(){ if(narrow.matches) toc.removeAttribute("open"); else toc.setAttribute("open",""); }
  sync();
  narrow.addEventListener ? narrow.addEventListener("change",sync) : narrow.addListener(sync);
  toc.addEventListener("click",function(e){ if(narrow.matches && e.target.tagName==="A") toc.removeAttribute("open"); });
})();
</script>
</body>
</html>
"""


def main():
    md = SRC.read_text(encoding="utf-8")
    body, toc = convert(md)
    h1 = re.search(r"^#\s+(.+)$", md, re.M)
    title = re.split(r"[：:]", h1.group(1))[0].strip() if h1 else SRC.stem
    toc_html = "".join(
        f'<a class="l{lvl}" href="#{sid}">{html.escape(re.sub(r"[*`]", "", t))}</a>' for lvl, sid, t in toc
    )
    page = PAGE.replace("__TITLE__", html.escape(title)).replace("__TOC__", toc_html).replace("__BODY__", body).replace("__SRC__", html.escape(SRC.name))
    OUT.write_text(page, encoding="utf-8")
    n_links = page.count('target="_blank"')
    print(f"wrote {OUT.name}: {len(page)//1024} KB, {n_links} links", file=sys.stderr)


if __name__ == "__main__":
    main()
