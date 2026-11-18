package com.echinese.engine.exam.timing

import com.echinese.core.model.exam.Paper
import com.echinese.core.model.exam.Section
import com.echinese.core.model.ext.TimerOutcome
import com.echinese.core.model.ext.TimerState
import com.echinese.core.model.ext.TimingPolicy

/**
 * 整卷计时：只有一个键 "paper"，进入分部不切换计时器，时间到返回 [TimerOutcome.PaperExpired]。
 * 时长取 [Paper.durationSec]；没有配置时按 0 处理（由试卷编排保证有值）。
 */
object PaperTotalTiming : TimingPolicy {
    override val type = "paper_total"

    /** 整卷计时使用的计时器键。 */
    const val KEY = "paper"

    override fun initial(paper: Paper): TimerState =
        TimerState(remainingSec = mapOf(KEY to (paper.durationSec ?: 0)), activeKey = KEY)

    override fun onSectionEnter(state: TimerState, section: Section): TimerState = state

    override fun tick(state: TimerState, elapsedSec: Int): TimerOutcome {
        if (state.paused) return TimerOutcome.Running(state)
        val remaining = ((state.remainingSec[KEY] ?: 0) - elapsedSec).coerceAtLeast(0)
        val next = state.copy(remainingSec = state.remainingSec + (KEY to remaining))
        return if (remaining == 0) TimerOutcome.PaperExpired(next) else TimerOutcome.Running(next)
    }
}
