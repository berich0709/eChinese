"""第 3 步：把 ../data.js 和 ../video.mp4 放进 App（探索 → Demo）。

- 数据 → feature/practice 的 VideoDemoJson.kt（JSON 按段拆成字符串常量，单个常量不超过 JVM 的 64KB 限制；
  放在 commonMain，iOS 以后也能直接用）；
- 视频 → androidApp/src/main/assets/video-demo/video.mp4（播放地址 asset:///video-demo/video.mp4）。

改了 content.py / build.py 之后：python3 build.py && python3 app.py
"""
import json
import shutil
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
REPO = ROOT.parents[1]
KT = REPO / "feature/practice/src/commonMain/kotlin/com/echinese/feature/practice/discover/VideoDemoJson.kt"
ASSET = REPO / "androidApp/src/main/assets/video-demo/video.mp4"
CHUNK = 12000  # 字符；中文按 3 字节算也远小于 65535 字节


def kotlin_string(s: str) -> str:
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$").replace("\n", "\\n") + '"'


def main():
    js = (ROOT / "data.js").read_text(encoding="utf-8")
    data = json.loads(js[js.index("{"): js.rindex("}") + 1])
    text = json.dumps(data, ensure_ascii=False, separators=(",", ":"))
    parts = [text[i:i + CHUNK] for i in range(0, len(text), CHUNK)]
    body = ",\n".join("    " + kotlin_string(p) for p in parts)
    KT.write_text(
        "// 生成文件，不要手改：design/video-demo/build/app.py（数据源 design/video-demo/data.js）。\n"
        "package com.echinese.feature.practice.discover\n\n"
        "/** 视频 Demo 的内容（句子、词典、总结）；JSON 拆段存放，[VideoDemoContent.parse] 读取。 */\n"
        "internal val VIDEO_DEMO_JSON: String = listOf(\n" + body + ",\n).joinToString(\"\")\n",
        encoding="utf-8",
    )
    ASSET.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(ROOT / "video.mp4", ASSET)
    print(f"{KT.relative_to(REPO)}: {len(parts)} 段, {len(text)} 字符")
    print(f"{ASSET.relative_to(REPO)}: {ASSET.stat().st_size} 字节")


if __name__ == "__main__":
    main()
