"""代码规范检查（门禁）。用法：python3 tools/ci/lint.py [:模块路径]

规则（只检查正式代码，不检查测试）：
  不带参数时扫描 core / engine / interactions / feature / shell / androidApp 全部模块。
  L1、L2 只用于 engine / interactions / feature / shell —— core:designsystem 正是定义颜色和文案的地方，
  core:model / core:data 里的示例与 Mock 数据也允许出现汉字。其余规则所有模块都检查。
  L1 不能硬编码颜色：Color(0x…)、Color.Red 之类、"#RRGGBB"
  L2 不能硬编码界面文案：字符串字面量里出现汉字；Text("字母…") 直接写死英文/印尼文
  L3 单个 Kotlin 文件不超过 400 行（拆小，避免旧版 561 行的大文件）
  L4 不能留 println / TODO("…") 占位实现
  L5 包名必须和目录一致
  L6 commonMain 里不能用 java.* / android.* / System.currentTimeMillis（跨平台）
  L7 不能用 Material / Material3（包体约束，用 foundation + 自有组件）
"""
import os, re, sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
LAYERS = ("engine", "interactions", "feature", "shell")
# 不带模块参数时扫描的全部层：core 也要查 L3–L7（需求池 11：曾漏过 core:data 的 400 行超限）；L1、L2 仍只查 LAYERS
ALL_LAYERS = ("core",) + LAYERS + ("androidApp",)
MAX_LINES = 400
# 临时豁免：投资人视频 Demo（video-demo 合入）；演示后整目录删除，同时去掉这里（与 size.py 的 20MB 临时预算同批恢复）
TEMP_EXEMPT = ("feature/practice/src/commonMain/kotlin/com/echinese/feature/practice/discover/VideoDemo",)

def module_dirs(arg):
    if arg:
        return [os.path.join(ROOT, *arg.strip(":").split(":"))]
    out = []
    for layer in ALL_LAYERS:
        base = os.path.join(ROOT, layer)
        if layer in ("shell", "androidApp"):
            out.append(base)
        elif os.path.isdir(base):
            out += [os.path.join(base, d) for d in sorted(os.listdir(base)) if os.path.isdir(os.path.join(base, d))]
    return out

COLOR = re.compile(r'Color\(0x|Color\.(Red|Green|Blue|Black|White|Gray|Yellow|Cyan|Magenta|DarkGray|LightGray)\b|"#[0-9A-Fa-f]{6,8}"')
CJK_LITERAL = re.compile(r'"[^"\n]*[一-鿿][^"\n]*"')
TEXT_LITERAL = re.compile(r'\bText\(\s*"[A-Za-z]')
DEBUG = re.compile(r'\bprintln\(|\bTODO\(')
PKG = re.compile(r'^package\s+([\w.]+)', re.M)
PLATFORM = re.compile(r'^import\s+(java|javax|android)\.|System\.currentTimeMillis')
MATERIAL = re.compile(r'^import\s+androidx\.compose\.material3?\.')

def check_file(path, problems):
    rel = os.path.relpath(path, ROOT)
    if rel.startswith(TEMP_EXEMPT):
        return
    src = open(path, encoding="utf-8").read()
    business = rel.split("/")[0] in LAYERS
    # 文案表（实现 StringTable 的文件）本来就是放文案的地方，不查 L2
    string_table = re.search(r":\s*StringTable\b", src) is not None
    lines = src.splitlines()
    if len(lines) > MAX_LINES:
        problems.append(f"{rel}: L3 文件 {len(lines)} 行，超过 {MAX_LINES} 行，请拆分")
    for i, line in enumerate(lines, 1):
        stripped = line.lstrip()
        if stripped.startswith(("*", "/*", "//")):
            continue  # 注释与 KDoc 不检查
        code = line.split("//")[0]
        if business and COLOR.search(code):
            problems.append(f"{rel}:{i}: L1 硬编码颜色，请用 LocalTokens")
        if business and not string_table and (CJK_LITERAL.search(code) or TEXT_LITERAL.search(code)):
            problems.append(f"{rel}:{i}: L2 硬编码文案，请用 LocalStrings（内容数据请放在 Mock 或示例 JSON 里）")
        if DEBUG.search(code):
            problems.append(f"{rel}:{i}: L4 不要留 println / TODO() 占位")
        if "/commonMain/" in path and PLATFORM.search(code):
            problems.append(f"{rel}:{i}: L6 commonMain 里不能用平台 API，请写在 androidMain 或通过 core:platform 注入")
        if MATERIAL.search(code):
            problems.append(f"{rel}:{i}: L7 不能用 Material 组件，请用 core:designsystem")
    m = PKG.search(src)
    if m and "/kotlin/" in path:
        expect = os.path.dirname(path.split("/kotlin/", 1)[1]).replace("/", ".")
        if m.group(1) != expect:
            problems.append(f"{rel}: L5 包名 {m.group(1)} 与目录 {expect} 不一致")

def main():
    arg = sys.argv[1] if len(sys.argv) > 1 else None
    problems, count = [], 0
    for mdir in module_dirs(arg):
        src = os.path.join(mdir, "src")
        if not os.path.isdir(src):
            continue
        for root, _, files in os.walk(src):
            if "Test" in os.path.basename(os.path.dirname(root)) or "/commonTest/" in root or "/jvmTest/" in root or "/androidUnitTest/" in root:
                continue
            for f in files:
                if f.endswith(".kt"):
                    count += 1
                    check_file(os.path.join(root, f), problems)
    for p in problems:
        print(p)
    print(f"lint：检查 {count} 个文件，{len(problems)} 个问题")
    sys.exit(1 if problems else 0)

if __name__ == "__main__":
    main()
