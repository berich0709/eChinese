package com.echinese.engine.lesson.ui

import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin

/** 点选即交的等待时长：留一点时间让用户看清自己选了哪一项，再自动判分。 */
internal const val SelectToSubmitDelayMillis = 250L

/**
 * 这一步是否「点选即交」：是则返回自动判分前要等多久（毫秒），null 表示保持手动「检查」。
 * 条件：插件声明 [StepPlugin.submitOnSelect]、在学习或复习模式、还停在作答阶段。
 * 关闭动效（[MotionLevel.Off]）时不等待，选完立即判分。
 */
internal fun selectToSubmitDelayMs(
    plugin: StepPlugin<*, *>?,
    mode: StepMode,
    phase: StepPhase,
    motion: MotionLevel,
): Long? {
    if (plugin?.submitOnSelect != true) return null
    if (mode != StepMode.Learn && mode != StepMode.Review) return null
    if (phase != StepPhase.Answering) return null
    return if (motion == MotionLevel.Off) 0L else SelectToSubmitDelayMillis
}
