# 评审意见 Z-03 第 1 轮

结论：通过
A 类 0 条 / B 类 0 条 / C 类 1 条

门禁 gate-1.md 全部 0。周报与首页基线改为周一前一天快照、退回周一；weekBaseline 抽为纯函数；周一场景实测 scoreFrom 141.6 → scoreTo 144.0（修前 +0，修后 +2）。

## 执行者的假设（认可）

- DemoSeed.kt 在基线上就 402 行（L3），为让 lint :core:data 为 0 做了纯 KDoc 折行：认可，零逻辑改动。
- ./ci.sh size 不在本卡五项内，未跑：认可。

## C 类（Claude 当场做，需要计数）

| # | 内容 | 为什么不是 A/B | 同类第几次 |
|---|---|---|---|
| C1 | `./ci.sh lint` 不带模块时只扫 engine/interactions/feature/shell，不扫 core → core:data 的 L3 超限在门禁里是盲区 | 门禁脚本问题 | 第 1 次（记入需求池，下次改 ci.sh lint 默认扫 core） |

## 退回消息

（无）
