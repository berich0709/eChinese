package com.echinese.engine.lesson

import com.echinese.core.model.score.ScoreResult
import com.echinese.core.platform.api.Sfx
import com.echinese.engine.step.api.HapticKind
import com.echinese.engine.step.api.StepMode

/**
 * 课时里的一次音效 / 震动反馈（体感规范第 3 节）。
 * [sfx] / [haptic] 为 null 表示这一项被用户开关关掉；都为 null 时整次不触发。
 */
data class LessonCue(val sfx: Sfx? = null, val haptic: HapticKind? = null)

/** 连对达到这个次数起用 Combo 音效代替 Correct。 */
const val COMBO_SFX_MIN = 3

/**
 * 判分结果 → 反馈：
 * - 答对 Correct + success；连对 ≥ [COMBO_SFX_MIN] 用 Combo 代替 Correct；
 * - 答错 Wrong + error；
 * - 考试模式没有对错反馈（只保留点选反馈）；待出分 / 未判分没有反馈；
 * - 开关关闭的那一项不触发。
 */
fun resultCue(
    result: ScoreResult?,
    combo: Int,
    mode: StepMode,
    soundOn: Boolean,
    hapticsOn: Boolean,
): LessonCue? {
    if (mode == StepMode.Exam) return null
    val graded = result as? ScoreResult.Graded ?: return null
    val sfx = when {
        !soundOn -> null
        graded.correct && combo >= COMBO_SFX_MIN -> Sfx.Combo
        graded.correct -> Sfx.Correct
        else -> Sfx.Wrong
    }
    val haptic = if (!hapticsOn) null else if (graded.correct) HapticKind.Success else HapticKind.Error
    return if (sfx == null && haptic == null) null else LessonCue(sfx, haptic)
}

/** 课时完成 → Complete + success；开关关闭的那一项不触发。 */
fun completionCue(soundOn: Boolean, hapticsOn: Boolean): LessonCue? {
    val sfx = if (soundOn) Sfx.Complete else null
    val haptic = if (hapticsOn) HapticKind.Success else null
    return if (sfx == null && haptic == null) null else LessonCue(sfx, haptic)
}
