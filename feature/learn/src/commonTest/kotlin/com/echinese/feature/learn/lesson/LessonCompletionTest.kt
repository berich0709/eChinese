package com.echinese.feature.learn.lesson

import androidx.compose.runtime.Composable
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.Step
import com.echinese.core.model.v2.SectionKind
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** V-12：完成页「再练一遍本课」判据——小测首轮正确率只数本次作答、跳过与展示类不进分母。 */
class LessonCompletionTest {
    private object Choice : StepPlugin<Unit, Unit> {
        override val type = "choice"
        override val answerable = true
        override fun decode(payload: JsonObject) = Unit
        override fun encodeResponse(response: Unit) = JsonObject(emptyMap())
        override fun decodeResponse(json: JsonObject) = Unit

        @Composable
        override fun Content(payload: Unit, state: StepUiState<Unit>, host: StepHost) = Unit
    }

    private object Display : StepPlugin<Unit, Unit> {
        override val type = "display"
        override val answerable = false
        override fun decode(payload: JsonObject) = Unit
        override fun encodeResponse(response: Unit) = JsonObject(emptyMap())
        override fun decodeResponse(json: JsonObject) = Unit

        @Composable
        override fun Content(payload: Unit, state: StepUiState<Unit>, host: StepHost) = Unit
    }

    private val catalog = StepCatalog(listOf(Choice, Display), emptyList(), emptyList())

    private fun step(id: String, type: String = "choice", section: String = SectionKind.QUIZ, skippable: String? = null) =
        Step(id = id, type = type, section = section, skippable = skippable)

    private fun lesson(vararg steps: Step) = Lesson(id = "play", steps = steps.toList())

    private fun finished(
        lesson: Lesson,
        wrong: List<String> = emptyList(),
        skipped: Set<String> = emptySet(),
    ) = LessonState(
        lessonId = lesson.id,
        index = lesson.steps.lastIndex,
        total = lesson.steps.size,
        resolution = Resolution.Unsupported(lesson.steps.first(), "test"),
        phase = StepPhase.Checked,
        answered = lesson.steps.size,
        correct = lesson.steps.size - wrong.size,
        wrongStepIds = wrong,
        skippedCategories = skipped,
        finished = true,
    )

    @Test
    fun 小测正确率只数本次作答且跳过与展示类不进分母() {
        val lesson = lesson(
            step("q1"),
            step("q2"),
            step("q3"),
            step("d1", type = "display"),
            step("s1", skippable = "listening"),
            step("w1", section = SectionKind.WORDS),
        )
        val state = finished(lesson, wrong = listOf("q1", "q2"), skipped = setOf("listening"))

        assertEquals(1f / 3f, quizCorrectRate(state, lesson, catalog))
    }

    @Test
    fun 小测全对是百分之百全错是零() {
        val lesson = lesson(step("q1"), step("q2"))

        assertEquals(1f, quizCorrectRate(finished(lesson), lesson, catalog))
        assertEquals(0f, quizCorrectRate(finished(lesson, wrong = listOf("q1", "q2")), lesson, catalog))
    }

    @Test
    fun 没有小测时不给正确率也不建议再练() {
        val lesson = lesson(step("w1", section = SectionKind.WORDS))

        assertNull(quizCorrectRate(finished(lesson), lesson, catalog))
    }
}
