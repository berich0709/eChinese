# -*- coding: utf-8 -*-
"""根据 tasks_data.py 生成 docs/tasks/<ID>.md 与看板 README.md。"""
import json, os, sys
sys.path.insert(0, os.path.dirname(__file__))
from tasks_data import T

OUT = sys.argv[1]
ids = {x["id"]: x for x in T}
assert len(ids) == len(T), "重复的任务 ID"
for x in T:
    for p in x["pre"]:
        assert p in ids, (x["id"], "前置不存在", p)

# 拓扑分层：同一层的任务互不依赖，可以并行
level = {}
def lv(i, stack=()):
    if i in level: return level[i]
    assert i not in stack, ("循环依赖", stack + (i,))
    level[i] = 0 if not ids[i]["pre"] else 1 + max(lv(p, stack + (i,)) for p in ids[i]["pre"])
    return level[i]
for i in ids: lv(i)

def mod_dir(m):
    if m == ":androidApp": return "androidApp", "androidApp/src/main/kotlin/com/echinese/app"
    if m == ":shell": return "shell", "shell/src/commonMain/kotlin/com/echinese/shell"
    parts = m.strip(":").split(":")
    d = "/".join(parts)
    pk = "/".join(["classroom" if p == "class" else p for p in parts])
    return d, f"{d}/src/commonMain/kotlin/com/echinese/{pk}"

def allow(x):
    m = x["module"]
    if m == ":": return []
    d, src = mod_dir(m)
    sub = ("/" + x["pkg"]) if x["pkg"] else ""
    test = src.replace("/src/commonMain/", "/src/commonTest/").replace("/src/main/", "/src/test/")
    out = [f"`{src}{sub}/**`", f"`{test}{sub}/**`"]
    if x["ui"]:
        out.append(f"`{test.replace('/commonTest/', '/jvmTest/')}{sub}/**`（截图测试，只能放 jvmTest）")
    if x["ui"]: out.append(f"`{d}/screenshots/{x['id']}/**`（截图测试基准图）")
    if x["id"] == "D-02": out.append(f"`{d}/src/commonMain/composeResources/files/strings/**`")
    if m == ":engine:scoring":
        out.append("`engine/scoring/src/commonMain/kotlin/com/echinese/engine/scoring/rules/BuiltInRules.kt`（只允许新增注册行）")
    if x["register"]:  # shell 子包的卡也要能在 Plugins.kt 注册
        out.append("`shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt`（只允许新增注册行）")
    out += [f"`{p}`" for p in x["extra_allow"]]
    return out

def gmod(m): return "" if m == ":" else m

def render(x):
    L = [f"# {x['id']} {x['title']}", ""]
    meta = [f"- 里程碑：{x['ms']}", f"- 执行：{x['owner']}", f"- 模块：`{x['module']}`" + (f"（包 `{x['pkg']}`）" if x["pkg"] else "")]
    meta.append("- 前置：" + ("、".join(x["pre"]) if x["pre"] else "无"))
    if x["proto"]:
        meta.append("- 原型：" + "、".join(f"`#{p}`（参考图 `docs/tasks/assets/{p}.png`）" for p in x["proto"]))
    L += meta + ["", "## 目标", "", x["goal"], ""]
    if x["owner"] == "Claude":
        if x["reqs"]: L += ["## 要求", ""] + [f"- {r}" for r in x["reqs"]] + [""]
        L += ["## 验收", ""] + [f"- [ ] {a}" for a in x["accept"]] + [""]
        return "\n".join(L)
    ctx = ["开始前先读：`AGENTS.md`、`" + mod_dir(x["module"])[0] + "/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。",
           "颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。",
           "不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。"] + x["ctx"]
    L += ["## 背景与约束", ""] + [f"- {c}" for c in ctx] + [""]
    L += ["## 允许修改的路径", ""] + [f"- 允许：{a}" for a in allow(x)]
    if x.get("registry_edit"): L += ["- 允许删除注册行：本卡是重构卡，可以删除 / 改写 `shell/.../Plugins.kt` 已有的注册行（scope S3 对本卡关闭）"]
    L += ["- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块", "- 其余路径一律不动。", ""]
    if x["reqs"]: L += ["## 要求", ""] + [f"{i+1}. {r}" for i, r in enumerate(x["reqs"])] + [""]
    acc = list(x["accept"]) + ["改动只在「允许修改的路径」内", "不新增依赖"]
    L += ["## 验收标准", ""] + [f"- [ ] {a}" for a in acc] + [""]
    gm = gmod(x["module"])
    checks = ["`./ci.sh rules` → 期望退出码 0", f"`./ci.sh build {gm}` → 期望退出码 0", f"`./ci.sh test {gm}` → 期望退出码 0", f"`./ci.sh lint {gm}` → 期望退出码 0"]
    if x["ui"]: checks.append(f"`./ci.sh shot {gm} {x['id']}` → 期望退出码 0，截图输出到 `build/shots/{x['id']}/`")
    checks.append(f"`./ci.sh scope {x['id']}` → 期望退出码 0")
    L += ["## 必须运行的检查", "", "按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。", ""] + [f"{i+1}. {c}" for i, c in enumerate(checks)] + [""]
    L += ["## 交付物", "", "- 改动文件清单（新增 / 修改 / 删除）", "- 每条检查的命令与退出码", "- 截图文件路径（UI 任务）", "- 未完成项、阻塞原因、需要决策的点；所做的假设", ""]
    L += ["## 额外说明", "", "- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。", "- 不要提交 git，不要修改其他任务的文件。", ""]
    return "\n".join(L)

os.makedirs(OUT, exist_ok=True)
for x in T:
    open(os.path.join(OUT, f"{x['id']}.md"), "w", encoding="utf-8").write(render(x))

# 看板（状态来自 tools/tasks/status.json：done / running / review / rework）
_status_path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "status.json")
STATUS = json.load(open(_status_path)) if os.path.exists(_status_path) else {}
ICON = {"done": "✅", "running": "🟦", "review": "🟨", "rework": "🔁", "dropped": "⛔"}
ms_name = {"M0": "骨架、契约、样板", "M1": "设计系统与题干", "M2": "判分与交互插件", "M3": "课时引擎与数据层", "M4": "学习与练习板块", "M5": "考试板块", "M6": "账号、班级、我的、付费、组装"}
B = ["# 任务看板", "", "> 由生成脚本根据任务数据产出；状态列由 `/ds-status` 维护。任务卡格式说明见 [../开发方案-DeepSeek协作.md](../开发方案-DeepSeek协作.md) 第 3 章。", ""]
cnt = {"Claude": 0, "DeepSeek": 0}
for x in T: cnt[x["owner"]] += 1
done_n = sum(1 for x in T if STATUS.get(x["id"]) == "done")
B += [f"共 **{len(T)}** 张卡：Claude {cnt['Claude']} 张，DeepSeek {cnt['DeepSeek']} 张。已完成 **{done_n}** 张。", ""]
B += ["状态：⬜ 待开始 · 🟦 执行中 · 🟨 待验收 · 🔁 返工中 · ✅ 已验收", ""]
for ms in ["M0", "M1", "M2", "M3", "M4", "M5", "M6"]:
    xs = [x for x in T if x["ms"] == ms]
    B += [f"## {ms} {ms_name[ms]}（{len(xs)} 张）", "", "| ID | 任务 | 执行 | 模块 | 前置 | 原型 | 批次 | 状态 |", "|---|---|---|---|---|---|---|---|"]
    for x in xs:
        B.append(f"| [{x['id']}]({x['id']}.md) | {x['title']} | {x['owner']} | `{x['module']}` | {'、'.join(x['pre']) or '—'} | {'、'.join(x['proto']) or '—'} | {level[x['id']]} | {ICON.get(STATUS.get(x['id']), '⬜')} |")
    B.append("")
B += ["## 并行批次", "", "「批次」= 依赖链上的层数。同一批次、且前置都已验收的卡可以并行执行（建议同时 2–3 张）。", ""]
for k in sorted(set(level.values())):
    B.append(f"- 批次 {k}：" + "、".join(i for i in ids if level[i] == k))
B.append("")
open(os.path.join(OUT, "README.md"), "w", encoding="utf-8").write("\n".join(B))
protos = sorted({p for x in T for p in x["proto"]})
# 原型页面清单，供导出参考截图使用
open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "protos.txt"), "w").write("\n".join(protos) + "\n")
print(len(T), cnt, "levels", max(level.values()), "protos", len(protos))
