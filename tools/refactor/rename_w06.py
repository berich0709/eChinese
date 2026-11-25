#!/usr/bin/env python3
"""W-06 改名与重新分包（docs/sop/13-重构目标结构.md）。一次性脚本，幂等性不保证：在干净工作区上跑一次，然后编译。

做三件事：
1. 移包：core.model.v2 按文件拆到 course / syllabus / study；core.model.content + core.model.exam → play；
   core.data.content.v2 → core.data.content；core.data.mock.v2 → core.data.mock。
   目录随包移动；所有 import 按「符号 → 新包」改写；同包互相引用、跨新包的补 import。
2. 改名（整词）：去掉 V2 后缀、同名冲突改名（v2 LessonState → LessonStatus、v2 Section → LessonSection、PaperV2 → PaperContent）。
3. 文件名跟着类名改。

不改：持久化字符串（PlayIds 的 "v2:lesson:" 前缀、数据库里的 kind）——改了会让已安装设备的断点 / 缓存失效。
"""
import os, re, subprocess, sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
os.chdir(ROOT)

MODEL = "core/model/src/{set}/kotlin/com/echinese/core/model"
DATA = "core/data/src/{set}/kotlin/com/echinese/core/data"
SETS = ["commonMain", "commonTest", "jvmTest"]

# ---- 1. 文件级移包：旧包 → (按文件名决定的新包) ----
FILE_PKG = {
    # core.model.v2
    ("com.echinese.core.model.v2", "Course.kt"): "com.echinese.core.model.course",
    ("com.echinese.core.model.v2", "Syllabus.kt"): "com.echinese.core.model.syllabus",
    ("com.echinese.core.model.v2", "Plan.kt"): "com.echinese.core.model.study",
    ("com.echinese.core.model.v2", "Progress.kt"): "com.echinese.core.model.study",
    ("com.echinese.core.model.v2", "Record.kt"): "com.echinese.core.model.study",
    # 播放协议
    ("com.echinese.core.model.content", "Lesson.kt"): "com.echinese.core.model.play",
    ("com.echinese.core.model.content", "Dictionary.kt"): "com.echinese.core.model.play",
    ("com.echinese.core.model.exam", "Paper.kt"): "com.echinese.core.model.play",
}
# 整包移动（其余文件）：旧包 → 新包
PKG_MOVE = {
    "com.echinese.core.model.v2": "com.echinese.core.model.study",       # v2 包里的测试等其余文件
    "com.echinese.core.model.content": "com.echinese.core.model.play",
    "com.echinese.core.model.exam": "com.echinese.core.model.play",
    "com.echinese.core.data.content.v2": "com.echinese.core.data.content",
    "com.echinese.core.data.mock.v2": "com.echinese.core.data.mock",
}

# ---- 2. 改名（整词） ----
RENAME = [
    ("RepositoriesV2", "Repositories"),
    ("CachedCourseRepositoryV2", "CachedCourseRepository"),
    ("FakeCourseRepositoryV2", "FakeCourseRepository"),
    ("CourseRepositoryV2", "CourseRepository"),
    ("MockContentApiV2", "MockContentApi"),
    ("ContentApiV2", "ContentApi"),
    ("AuthApiV2", "AuthApi"),
    ("PaperV2", "PaperContent"),
    ("TodayPlanV2", "TodayPlan"),
    ("TodayPartV2", "TodayPart"),
    ("SettingsV2", "LearnerSettings"),
    ("submitPaperToV2", "submitPaperResult"),
    ("tabBarV2", "tabBarNew"),
    ("lessonDoneV2", "lessonDoneCourse"),
    ("ExamV2Submit", "PaperSubmit"),
]
# 只在引用了 core.model.v2 的这两个类型的文件里改（避免误伤引擎的 LessonState、考试的 Section）
SCOPED = [
    ("com.echinese.core.model.v2", "LessonState", "LessonStatus"),
    ("com.echinese.core.model.v2", "Section", "LessonSection"),
]
# 文件名改名（目录内）
FILE_RENAME = {
    "RepositoriesV2.kt": "Repositories.kt",
    "ApiV2.kt": "Api.kt",
    "MockContentApiV2.kt": "MockContentApi.kt",
    "ContentRepositoriesV2.kt": "ContentRepositories.kt",
    "ExamV2Submit.kt": "PaperSubmit.kt",
    "ContractV2Test.kt": "ContractTest.kt",
    "MockContentApiV2Test.kt": "MockContentApiTest.kt",
    "ContentRepositoriesV2Test.kt": "ContentRepositoriesTest.kt",
    "LessonDoneV2ShotTest.kt": "LessonDoneCourseShotTest.kt",
    "V2PlayFixtures.kt": "PlayFixtures.kt",
    "V2PlayMockContentTest.kt": "PlayMockContentTest.kt",
    "V2PlayTodayTest.kt": "PlayTodayTest.kt",
    "V2MockContentTest.kt": "MockContentTest.kt",
    "V2PaperSubmitTest.kt": "PaperSubmitTest.kt",
    "MigrationV2Test.kt": "MigrationTest.kt",
}

DECL = re.compile(r'^(?:(?:public|internal|private|data|sealed|enum|abstract|open|inline|value|annotation|fun interface)\s+)*'
                  r'(?:class|interface|object|typealias|fun|val|var)\s+(?:<[^>]+>\s*)?(?:[A-Za-z0-9_.]+\.)?([A-Za-z_][A-Za-z0-9_]*)', re.M)


def kt_files():
    out = subprocess.run(["git", "ls-files", "*.kt", "*.kts"], capture_output=True, text=True).stdout.split()
    return [f for f in out if "/build/" not in f]


def package_of(text):
    m = re.search(r'^package\s+([\w.]+)', text, re.M)
    return m.group(1) if m else ""


def new_pkg_for(old_pkg, filename):
    return FILE_PKG.get((old_pkg, filename)) or PKG_MOVE.get(old_pkg)


def pkg_dir(path, old_pkg, new_pkg):
    old_rel = old_pkg.replace(".", "/")
    new_rel = new_pkg.replace(".", "/")
    assert old_rel in path, (path, old_rel)
    return path.replace(old_rel + "/", new_rel + "/", 1)


def main():
    files = kt_files()
    texts = {f: open(f, encoding="utf-8").read() for f in files}

    # 1a. 算出每个被移动文件的新包与新路径，以及符号 → 新包
    moves = {}   # path -> (old_pkg, new_pkg, new_path)
    symbol_pkg = {}  # (old_pkg, symbol) -> new_pkg
    for f, t in texts.items():
        old = package_of(t)
        new = new_pkg_for(old, os.path.basename(f))
        if not new:
            continue
        moves[f] = (old, new, pkg_dir(f, old, new))
        if "/commonMain/" in f:
            for name in DECL.findall(t):
                symbol_pkg[(old, name)] = new

    # 1b. 改写 import 与 package；给被拆开的同包文件补 import
    for f in files:
        t = texts[f]
        own_old = package_of(t)
        own_new = moves[f][1] if f in moves else own_old

        def fix_import(m):
            pkg, name = m.group(1), m.group(2)
            np = symbol_pkg.get((pkg, name)) or PKG_MOVE.get(pkg)
            return f"import {np}.{name}" if np else m.group(0)
        t = re.sub(r'^import\s+([\w.]+)\.([A-Za-z_][A-Za-z0-9_]*)$', fix_import, t, flags=re.M)

        if f in moves:
            t = re.sub(r'^package\s+[\w.]+', f"package {own_new}", t, count=1, flags=re.M)
            # 原来同包、移动后不同包的符号：按整词出现补 import
            needed = set()
            for (pkg, name), np in symbol_pkg.items():
                if pkg == own_old and np != own_new and re.search(r'\b' + re.escape(name) + r'\b', t):
                    needed.add(f"import {np}.{name}")
            if needed:
                existing = set(re.findall(r'^import .*$', t, re.M))
                add = sorted(needed - existing)
                if add:
                    anchor = re.search(r'^package .*$', t, re.M)
                    t = t[:anchor.end()] + "\n\n" + "\n".join(add) + t[anchor.end():]
        texts[f] = t

    # 2. 限定范围的改名（只在引用了旧包该类型的文件里）
    for f in files:
        t = texts[f]
        for pkg, old, new in SCOPED:
            np = symbol_pkg.get((pkg, old))
            in_scope = (f in moves and moves[f][0] == pkg) or (np and re.search(rf'^import {re.escape(np)}\.{old}$', t, re.M))
            if in_scope:
                t = re.sub(rf'\b{old}\b', new, t)
        texts[f] = t

    # 3. 全局整词改名
    for f in files:
        t = texts[f]
        for old, new in RENAME:
            t = re.sub(rf'\b{old}\b', new, t)
        texts[f] = t

    # 4. 写回 + 移动文件（git mv）
    for f in files:
        open(f, "w", encoding="utf-8").write(texts[f])
    for f, (_, _, dest) in moves.items():
        os.makedirs(os.path.dirname(dest), exist_ok=True)
        subprocess.run(["git", "mv", f, dest], check=True)
    for f in kt_files():
        base = os.path.basename(f)
        if base in FILE_RENAME:
            subprocess.run(["git", "mv", f, os.path.join(os.path.dirname(f), FILE_RENAME[base])], check=True)
    # 空目录清理
    for d in [MODEL.format(set=s) + "/v2" for s in SETS] + [DATA.format(set=s) + "/content/v2" for s in SETS] + [DATA.format(set=s) + "/mock/content" for s in SETS]:
        if os.path.isdir(d) and not os.listdir(d):
            os.rmdir(d)
    print("moved", len(moves), "files;", "symbols", len(symbol_pkg))


if __name__ == "__main__":
    main()
