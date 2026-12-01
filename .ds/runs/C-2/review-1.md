# 评审意见 C-2 第 1 轮

结论：通过
A 类 0 条 / B 类 0 条 / C 类 4 条

门禁 6 项全 0（Claude 独立运行，全量）。ai_text：标签（HSK 3 · 用了 28 个学过的词 · 2 个新词）、宋体正文、新词金色下划线、朗读 / 逐句 / 拼音、读后题入口、换一篇；ai_text_quiz：单选与判对。执行者列出的契约缺口属实。

## C 类（Claude 契约跟进）
| # | 问题 | 处理 |
|---|---|---|
| C1 | 页面直接读 core:data 的 MockReadingTexts（离线精选课文） | 契约：AiService 加 curatedTexts()，页面改走接口 |
| C2 | EText 不支持富文本，课文用 BasicText 画金线 | designsystem 加 EText(AnnotatedString) |
| C3 | AiTextRoute.textId 没有保存 / 读取接口 | 契约：保存课文（收藏到书房「积累」）时一起加 |
| C4 | readingText 返回 null 分不清离线和次数用完 | 契约：返回 Result 或 AiFailure |
