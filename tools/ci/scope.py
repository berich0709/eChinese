"""改动范围检查（门禁）。用法：python3 tools/ci/scope.py <任务ID>

读取 docs/tasks/<ID>.md 的「允许修改的路径」，检查当前工作区相对 HEAD 的全部改动（含未跟踪文件）：
  S1 每个改动文件都必须匹配某一条「允许」路径
  S2 不能改 .ds/readonly.txt 登记的只读路径（任务卡明确允许的文件除外）
  S3 注册表文件（Plugins.kt、BuiltInRules.kt）只允许新增行，不允许删除或修改已有行
"""
import fnmatch, os, re, subprocess, sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
APPEND_ONLY = [
    "shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt",
    "engine/scoring/src/commonMain/kotlin/com/echinese/engine/scoring/rules/BuiltInRules.kt",
]

def git(*args):
    return subprocess.run(["git", *args], cwd=ROOT, capture_output=True, text=True, check=True).stdout

def changed_files():
    out = set()
    for line in git("status", "--porcelain", "--untracked-files=all").splitlines():
        path = line[3:].split(" -> ")[-1].strip().strip('"')
        out.add(path)
    return sorted(out)

def glob_match(path, pattern):
    regex = re.escape(pattern).replace(r"\*\*/", "(?:.*/)?").replace(r"\*\*", ".*").replace(r"\*", "[^/]*")
    return re.fullmatch(regex, path) is not None

def allowed_patterns(task_id):
    card = os.path.join(ROOT, "docs", "tasks", f"{task_id}.md")
    if not os.path.exists(card):
        sys.exit(f"找不到任务卡：{card}")
    text = open(card, encoding="utf-8").read()
    section = text.split("## 允许修改的路径", 1)[1].split("\n## ", 1)[0]
    return re.findall(r"- 允许：`([^`]+)`", section)

def readonly_patterns():
    path = os.path.join(ROOT, ".ds", "readonly.txt")
    return [l.strip() for l in open(path) if l.strip() and not l.startswith("#")]

def main():
    task_id = sys.argv[1]
    allow = allowed_patterns(task_id)
    readonly = readonly_patterns()
    problems = []
    files = changed_files()
    for f in files:
        ok = any(glob_match(f, p) for p in allow)
        if not ok:
            problems.append(f"S1 {f}：不在允许修改的路径内")
        elif any(glob_match(f, r) for r in readonly) and not any(p == f for p in allow):
            problems.append(f"S2 {f}：只读路径（接口 / 构建 / 文档）")
    # 重构卡（任务卡里有「允许删除注册行」）可以删除 / 改写注册行；其余卡仍只许新增
    card = os.path.join("docs", "tasks", f"{task_id}.md")
    registry_edit = os.path.exists(card) and "允许删除注册行" in open(card, encoding="utf-8").read()
    for reg in ([] if registry_edit else APPEND_ONLY):
        if reg in files:
            diff = git("diff", "--unified=0", "HEAD", "--", reg)
            removed = [l for l in diff.splitlines() if l.startswith("-") and not l.startswith("---")]
            if removed:
                problems.append(f"S3 {reg}：只允许新增注册行，发现删除或修改：{removed[:3]}")
    print(f"scope {task_id}：{len(files)} 个改动文件，允许路径 {len(allow)} 条")
    for p in problems:
        print("  - " + p)
    sys.exit(1 if problems else 0)

if __name__ == "__main__":
    main()
