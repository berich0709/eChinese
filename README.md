# eChinese v2

面向印尼、HSK 1–9 的中文学习与备考 App 的重写版。KMP + Compose Multiplatform，先做 Android，后做 iOS。

- 文档入口：[docs/README.md](docs/README.md)
- 原型：`design/eChinese原型.html`（浏览器直接打开）
- 任务看板：[docs/tasks/README.md](docs/tasks/README.md)
- 任务卡生成：`python3 tools/tasks/gen_tasks.py docs/tasks`

开发方式：Claude 负责骨架、契约、样板与验收，DeepSeek 按任务卡实现，见 [docs/开发方案-DeepSeek协作.md](docs/开发方案-DeepSeek协作.md)。

旧版代码在 `~/code/eChinese`，只作参考。
