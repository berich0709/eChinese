# 评审意见 XLG-CC-0 第 1 轮

结论：通过
A 类 0 条 / B 类 0 条 / C 类 2 条

门禁 6 项全 0。契约与设计一致：Step / Item 加 hints、group；新增 StepGroup(id, shared, index, count)。转换透传 hints；题组共享材料只放 StepGroup.shared 一份，不再复制进每题 stem；材料中的未知组件进入 FX-5 跳过汇总；课时引擎临时把 shared 拼在题干前（界面行为不变）。序列化往返、转换、演示内容回归测试齐全。index / count 按可播放小题计（被跳过的题不计），接受。

## C 类（并入 XLG-CC-4）
| # | 问题 | 处理 |
|---|---|---|
| C1 | feature:learn 完成页静态快照 LessonSnapshot.kt、答题纸 AnswerSheet.kt 直接渲染 step.stem，不显示 group.shared | XLG-CC-4 一并处理，放开 feature/learn |
| C2 | 真机界面不变（过渡拼接） | XLG-CC-4 合并时真机验收题组 |
