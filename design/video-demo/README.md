# 视频学中文 · 演示

用浏览器直接打开 `index.html`（手机竖屏效果最好）。

- **视频里的字幕**：按小句跟着说话显示，每个词上面有拼音、下面一行是印尼语翻译；**直接点字幕里的词**，视频暂停并弹出词卡：拼音和发音、HSK 等级、词性、印尼语讲解（见下）、中文说明、英文释义、收藏到生词本。
- **暂停或点「讲解这句话」**：整句带拼音、翻译、整体结构（句子主干、修饰语位置、和印尼语语序的差别）、语法点、重点词。
- **总结一下视频**：内容摘要、重点词、重点句型。
- **词卡（印尼语讲解）**：印尼语释义、Cara pakai（用法）、Tips untuk penutur Indonesia（易错点）、Kolokasi umum（常用搭配）、Contoh kalimat（带拼音和印尼语翻译的例句，可朗读）。187 个词全部有印尼语用法，160 个有例句，82 个重点词有搭配和提示。
- 其他：重听本句、单句循环、慢速、拼音和印尼语开关、界面中文和印尼语切换、全屏；全部句子列表默认收起。

- 视频：中国新闻网《重庆部分火锅店恢复堂食 食客称感觉太棒了》（2020-03-14），来自 Wikimedia Commons，**CC BY 4.0**，2 分 31 秒。
- 文件：`video.mp4` 视频；`data.js` 句子、时间轴、分词、拼音、HSK 等级、释义；`asr.json` 语音识别原始结果。

## 怎么做出来的（对应 docs/research/AI视频学习与口语陪练-技术调研.md 第 3 章）

1. **语音识别**：faster-whisper（medium，本机运行）得到每个词的时间。
2. **校对和切句**：`pipeline/split.py`。按画面里的字幕改正识别错误（如「鱼康码」→「渝康码」），按标点切句。
3. **讲解内容**：`pipeline/content.py`。印尼语翻译、重点词、语法点、每句的结构分析、视频摘要、词语释义。正式流程由大模型生成、老师审核；演示版是人工写的。
4. **分词、拼音、HSK 等级**：`pipeline/build.py`。jieba 分词，pypinyin 和人工词表注拼音，等级和词性查 `docs/research/hsk/新版HSK考试大纲-2025.txt`，英文释义用 CC-CEDICT，不在大纲里的标「超纲」或「专名」。输出 `data.js`。

重新生成：`cd pipeline && python3 split.py && python3 build.py`（需要 jieba、pypinyin）。

补充讲解：`python3 enrich.py`（句子语法例句在 enrich.py，词语讲解在 enrich_words.py；会顺带运行 app.py）。

同步到 App（探索 → Demo）：`cd pipeline && python3 app.py`（把 `data.js` 转成 `VideoDemoJson.kt`，把 `video.mp4` 拷到 `androidApp/src/main/assets/video-demo/video.mp4`）。
