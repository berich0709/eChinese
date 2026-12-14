# 评审意见 CT-9 第 2 轮（真机，连预发 v5）

结论：通过
A 类 0 条 / B 类 0 条 / C 类 0 条

门禁 6 项全 0。真机（OPPO，预发测试账号）：
- 第 1 课显示已学完（上一轮的事件已被后端收下）；仓库层日志来源改对（outline local / memory）。
- 学第 2 课：配对（4 行全对）、填空（故意填 x 答错），课时结束后**自动上传**：`EchinesePerf: learn upload sent=4 accepted=4 duplicates=0 rejected=0`。预发后端会校验每个 pointId（不对则 422 point_not_found），全部 accepted 说明逐计分点格式（ci_ / bl_ / ct_）与后端一致。
- A1（课时结束不上传）、B1（上传结果无日志）、C1（日志来源）均已修。
