package com.echinese.core.model.score

/** 待出分的作答出分后的通知：工单号 + 回填后的判分结果（判分引擎与数据层共用）。 */
data class ScoreUpdate(val ticket: String, val result: ScoreResult)
