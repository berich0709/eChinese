package com.echinese.feature.learn.lesson

import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.play.Step
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.step.api.StepPhase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** REQ-014：定级测试点击「还不认识」的题在交卷时全部记为答错（correct = false）。 */
class PlacementPlayTest {

    @Test
    fun 全部点还不认识的题在定级交卷中均记为答错() {
        val playId = PlayIds.items("placement:quick-hsk3", listOf("q1", "q2", "q3"))
        val play = placementPlayOf(playId)!!
        val lesson = Lesson(
            id = playId,
            steps = listOf("q1", "q2", "q3").map { id ->
                Step(id = id, type = "single_choice", scoring = ScoringSpec("exact"))
            },
        )
        val finishedState = LessonState(
            lessonId = playId,
            index = 2,
            total = 3,
            resolution = null,
            phase = StepPhase.Checked,
            answered = 3,
            correct = 0,
            wrongStepIds = emptyList(),
            unknownStepIds = listOf("q1", "q2", "q3"),
            finished = true,
            startedAtMs = 1_000L,
            finishedAtMs = 2_000L,
            isPlacement = true,
        )

        val attempts = placementAttempts(play, finishedState, lesson, catalog = null)
        assertEquals(3, attempts.size)
        assertTrue(attempts.all { it.correct == false })
    }
}
