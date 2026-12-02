package com.echinese.feature.learn.lesson

import androidx.compose.runtime.Composable
import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.play.Step
import com.echinese.core.model.score.Grader
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.lesson.LessonAnswer
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/** 答题纸数据（对 / 错 / 未作答）。 */
class LessonAnswerSheetTest {
    private object FakeChoice : StepPlugin<Unit, String> {
        override val type = "single_choice"
        override val answerable = true
        override fun decode(payload: JsonObject) = Unit
        override fun encodeResponse(response: String) = JsonObject(mapOf("answer" to JsonPrimitive(response)))
        override fun decodeResponse(json: JsonObject) = (json["answer"] as? JsonPrimitive)?.content.orEmpty()
        @Composable override fun Content(payload: Unit, state: StepUiState<String>, host: StepHost) {}
    }

    private val catalog = StepCatalog(listOf(FakeChoice), emptyList(), emptyList())

    private fun question(id: String) = Step(
        id = id,
        type = "single_choice",
        scoring = ScoringSpec("exact", JsonObject(mapOf("answer" to JsonPrimitive("b")))),
    )

    private fun answer(id: String, response: String, correct: Boolean) = LessonAnswer(
        stepId = id,
        response = JsonObject(mapOf("answer" to JsonPrimitive(response))),
        result = ScoreResult.Graded(
            score = if (correct) 1.0 else 0.0,
            detail = JsonObject(mapOf("expected" to JsonPrimitive("b"))),
        ),
    )

    @Test
    fun 对错与未作答按本次作答记录生成格子() {
        val steps = listOf(
            question("q1"),
            question("q2"),
            question("q3"),
            Step(id = "card", type = "word_card"),
            question("q4"),
        )
        val answers = listOf(
            answer("q2", response = "a", correct = false),
            answer("q1", response = "b", correct = true),
            // 跳过同类题时引擎给当前题追加 skipped = true 的记录。
            LessonAnswer(stepId = "q4", response = null, result = null, skipped = true),
        )

        val cells = answerSheetCells(steps, answers, catalog)

        assertEquals(listOf(1, 2, 3, 4), cells.map { it.number }, "题号只数作答类步骤，展示类不进答题纸")
        assertEquals(listOf("q1", "q2", "q3", "q4"), cells.map { it.step.id })
        assertEquals(
            listOf(AnswerMark.Correct, AnswerMark.Wrong, AnswerMark.Unanswered, AnswerMark.Unanswered),
            cells.map { it.mark },
        )
        assertEquals(AnswerSheetSummary(correct = 1, wrong = 1, unanswered = 2), answerSheetSummary(cells))
    }

    @Test
    fun 没有作答记录和待出分的题都算未作答() {
        val steps = listOf(question("q1"), question("q2"))
        val pending = LessonAnswer(
            stepId = "q1",
            response = JsonObject(mapOf("audioRef" to JsonPrimitive("local.m4a"))),
            result = ScoreResult.Pending(Grader.Remote),
        )

        val cells = answerSheetCells(steps, listOf(pending), catalog)

        assertEquals(listOf(AnswerMark.Unanswered, AnswerMark.Unanswered), cells.map { it.mark })
        assertEquals(0, answerSheetSummary(cells).correct)
        assertEquals(0, answerSheetSummary(cells).wrong)
        assertEquals(2, answerSheetSummary(cells).unanswered)
    }

    @Test
    fun 没有插件目录时按判分规则识别题目() {
        val steps = listOf(question("q1"), Step(id = "card", type = "word_card"))

        val cells = answerSheetCells(steps, emptyList(), catalog = null)

        assertEquals(listOf("q1"), cells.map { it.step.id })
        assertEquals(AnswerMark.Unanswered, cells.single().mark)
    }
}
