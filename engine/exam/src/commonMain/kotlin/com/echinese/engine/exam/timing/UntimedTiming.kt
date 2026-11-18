package com.echinese.engine.exam.timing

import com.echinese.core.model.exam.Paper
import com.echinese.core.model.exam.Section
import com.echinese.core.model.ext.TimerOutcome
import com.echinese.core.model.ext.TimerState
import com.echinese.core.model.ext.TimingPolicy

/**
 * 不计时：没有倒计时，[tick] 永远返回 [TimerOutcome.Running]，不会自动交卷。
 * 试卷的 timing 未注册时也降级到它。
 */
object UntimedTiming : TimingPolicy {
    override val type = "untimed"

    override fun initial(paper: Paper): TimerState = TimerState(remainingSec = emptyMap(), activeKey = "paper")

    override fun onSectionEnter(state: TimerState, section: Section): TimerState = state

    override fun tick(state: TimerState, elapsedSec: Int): TimerOutcome = TimerOutcome.Running(state)
}
