# 评审意见 RV-01 第 1 轮

结论：通过
A 类 0 条 / B 类 0 条 / C 类 0 条

门禁 gate-1 全部 0。问卷（三张卡片、编号显示主次、最多 3 项）→ 目标两步；「我的」学习目的行与面板；全部 courseForLevel 传主目的；Tab 按 tabsByPurpose；Mock 三门课（exam / work / heritage）；老用户提示。截图 onboard_purpose_zh 符合设计。

## 执行者的假设（认可）

- 目的只有 3 个，「第 4 个提示」逻辑在但触发不了：认可。
- 老用户提示不做一次性持久化（选了目的即消失）：认可。
- 「我的」里的目的面板独立实现（feature 间不能互相依赖）：认可；以后若要复用，抽到 designsystem。
- 过渡期 tabsByPurpose 不含 practice，练习 Tab 暂时不显示，直到 RV-02 / RV-03 注册探索与口语：认可（RV-05 本来就删练习 Tab）。

## 退回消息

（无）
