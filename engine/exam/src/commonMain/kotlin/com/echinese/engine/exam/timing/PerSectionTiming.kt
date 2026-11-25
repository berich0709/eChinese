package com.echinese.engine.exam.timing

import com.echinese.core.model.play.Paper
import com.echinese.core.model.play.Section
import com.echinese.core.model.ext.TimerOutcome
import com.echinese.core.model.ext.TimerState
import com.echinese.core.model.ext.TimingPolicy

/**
 * 分部计时：每个分部一个键（分部 id），进入分部时把 [TimerState.activeKey] 切到该分部。
 * 当前分部时间到返回 [TimerOutcome.SectionExpired]；其他分部的剩余时间不受影响。
 */
object PerSectionTiming : TimingPolicy {
    override val type = "per_section"

    override fun initial(paper: Paper): TimerState {
        val remaining = paper.sections.associate { it.id to (it.durationSec ?: 0) }
        val active = paper.sections.firstOrNull()?.id ?: PaperTotalTiming.KEY
        return TimerState(remainingSec = remaining, activeKey = active)
    }

    override fun onSectionEnter(state: TimerState, section: Section): TimerState {
        val remaining = if (state.remainingSec.containsKey(section.id)) {
            state.remainingSec
        } else {
            state.remainingSec + (section.id to (section.durationSec ?: 0))
        }
        return state.copy(remainingSec = remaining, activeKey = section.id)
    }

    override fun tick(state: TimerState, elapsedSec: Int): TimerOutcome {
        if (state.paused) return TimerOutcome.Running(state)
        val key = state.activeKey
        val remaining = ((state.remainingSec[key] ?: 0) - elapsedSec).coerceAtLeast(0)
        val next = state.copy(remainingSec = state.remainingSec + (key to remaining))
        return if (remaining == 0) TimerOutcome.SectionExpired(next, key) else TimerOutcome.Running(next)
    }
}
