package com.echinese.engine.exam.timing

import com.echinese.core.model.ext.TimingPolicy

/** 内置计时策略。新增一种计时方式：新建实现，再在这里加一项（只允许新增行）。 */
fun builtInTiming(): List<TimingPolicy> = listOf(
    PaperTotalTiming,
    PerSectionTiming,
    UntimedTiming,
)
