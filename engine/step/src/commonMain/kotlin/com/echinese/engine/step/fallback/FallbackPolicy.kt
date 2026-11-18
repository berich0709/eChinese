package com.echinese.engine.step.fallback

import com.echinese.core.model.content.Step
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepResolver

/**
 * 整条降级链都不支持时的处理结果。
 * 学习 / 复习 / 预览可以跳过；考试必须拒绝开考（在预检阶段）。
 */
sealed interface FallbackOutcome {
    /** 不需要降级：步骤能播放，或考试预检通过。 */
    data object Clear : FallbackOutcome

    /** 学习 / 复习 / 预览：显示「需要更新 App」，允许跳过，不计分。 */
    data class Skippable(val unsupported: Resolution.Unsupported) : FallbackOutcome

    /** 考试：预检不通过，不允许开考。 */
    data class ExamBlocked(val unsupported: List<Resolution.Unsupported>) : FallbackOutcome
}

/**
 * 未知步骤的降级策略。只判断「怎么处理」，不做跳转、计时和事件上报：
 * 跳过事件由课时播放器记录，开考拦截由考试引擎执行。
 */
object FallbackPolicy {
    /** 已解析的步骤：可播放返回 [FallbackOutcome.Clear]；否则按模式给出跳过或拒绝开考。 */
    fun forResolution(resolution: Resolution, mode: StepMode): FallbackOutcome = when (resolution) {
        is Resolution.Playable -> FallbackOutcome.Clear
        is Resolution.Unsupported -> when (mode) {
            StepMode.Exam -> FallbackOutcome.ExamBlocked(listOf(resolution))
            StepMode.Learn, StepMode.Review, StepMode.Preview -> FallbackOutcome.Skippable(resolution)
        }
    }

    /** 便捷入口：先按模式解析步骤，再给出处理结果。 */
    fun forStep(step: Step, catalog: StepCatalog, mode: StepMode): FallbackOutcome =
        forResolution(StepResolver.resolve(step, catalog, mode), mode)

    /** 考试开考前预检：有任何一题整条降级链都不支持，就拒绝开考。 */
    fun forExam(steps: List<Step>, catalog: StepCatalog): FallbackOutcome =
        StepResolver.preflight(steps, catalog).let { unsupported ->
            if (unsupported.isEmpty()) FallbackOutcome.Clear else FallbackOutcome.ExamBlocked(unsupported)
        }
}
