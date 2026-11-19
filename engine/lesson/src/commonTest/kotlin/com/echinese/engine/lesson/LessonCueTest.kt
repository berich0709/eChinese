package com.echinese.engine.lesson

import com.echinese.core.model.score.Grader
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.platform.api.Sfx
import com.echinese.engine.step.api.HapticKind
import com.echinese.engine.step.api.StepMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 判分结果 / 连对 / 考试模式 / 开关 → 音效与震动的选择规则。 */
class LessonCueTest {
    private val correct = ScoreResult.Graded(score = 1.0)
    private val wrong = ScoreResult.Graded(score = 0.0)

    @Test
    fun 答对用Correct与success() {
        assertEquals(LessonCue(Sfx.Correct, HapticKind.Success), resultCue(correct, 1, StepMode.Learn, true, true))
    }

    @Test
    fun 连对满三次起用Combo() {
        assertEquals(LessonCue(Sfx.Correct, HapticKind.Success), resultCue(correct, 2, StepMode.Learn, true, true))
        assertEquals(LessonCue(Sfx.Combo, HapticKind.Success), resultCue(correct, 3, StepMode.Learn, true, true))
        assertEquals(LessonCue(Sfx.Combo, HapticKind.Success), resultCue(correct, 7, StepMode.Review, true, true))
    }

    @Test
    fun 答错用Wrong与error() {
        assertEquals(LessonCue(Sfx.Wrong, HapticKind.Error), resultCue(wrong, 0, StepMode.Learn, true, true))
        // 答错会把连对清零，不会再走 Combo。
        assertEquals(LessonCue(Sfx.Wrong, HapticKind.Error), resultCue(wrong, 5, StepMode.Review, true, true))
    }

    @Test
    fun 考试模式不播答对答错() {
        assertNull(resultCue(correct, 3, StepMode.Exam, true, true))
        assertNull(resultCue(wrong, 0, StepMode.Exam, true, true))
    }

    @Test
    fun 待出分与未判分没有反馈() {
        assertNull(resultCue(ScoreResult.Pending(Grader.Remote), 1, StepMode.Learn, true, true))
        assertNull(resultCue(ScoreResult.Ungraded, 1, StepMode.Learn, true, true))
        assertNull(resultCue(null, 1, StepMode.Learn, true, true))
    }

    @Test
    fun 关闭声音只保留震动() {
        assertEquals(LessonCue(haptic = HapticKind.Success), resultCue(correct, 1, StepMode.Learn, soundOn = false, hapticsOn = true))
        assertEquals(LessonCue(haptic = HapticKind.Error), resultCue(wrong, 0, StepMode.Learn, soundOn = false, hapticsOn = true))
    }

    @Test
    fun 关闭震动只保留声音() {
        assertEquals(LessonCue(sfx = Sfx.Correct), resultCue(correct, 1, StepMode.Learn, soundOn = true, hapticsOn = false))
        assertEquals(LessonCue(sfx = Sfx.Wrong), resultCue(wrong, 0, StepMode.Learn, soundOn = true, hapticsOn = false))
    }

    @Test
    fun 两个开关都关掉时整次不触发() {
        assertNull(resultCue(correct, 3, StepMode.Learn, soundOn = false, hapticsOn = false))
        assertNull(resultCue(wrong, 0, StepMode.Learn, soundOn = false, hapticsOn = false))
        assertNull(completionCue(soundOn = false, hapticsOn = false))
    }

    @Test
    fun 课时完成用Complete与success并跟随开关() {
        assertEquals(LessonCue(Sfx.Complete, HapticKind.Success), completionCue(soundOn = true, hapticsOn = true))
        assertEquals(LessonCue(haptic = HapticKind.Success), completionCue(soundOn = false, hapticsOn = true))
        assertEquals(LessonCue(sfx = Sfx.Complete), completionCue(soundOn = true, hapticsOn = false))
    }
}
