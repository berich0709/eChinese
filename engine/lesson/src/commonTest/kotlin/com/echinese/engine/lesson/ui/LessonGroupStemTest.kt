package com.echinese.engine.lesson.ui

import com.echinese.core.model.play.StemBlock
import com.echinese.core.model.play.Step
import com.echinese.core.model.play.StepGroup
import kotlin.test.Test
import kotlin.test.assertEquals

/** CC-0：题组小题显示时共享材料拼在题干前面（CC-4 前的临时行为）。 */
class LessonGroupStemTest {

    private val shared = StemBlock(type = "passage")
    private val own = StemBlock(type = "hanzi_text")

    @Test
    fun 题组共享材料拼在题干前面() {
        val step = Step(
            id = "q_1",
            type = "single_choice",
            stem = listOf(own),
            group = StepGroup(id = "gr_1", shared = listOf(shared)),
        )
        assertEquals(listOf(shared, own), stepStemBlocks(step))
    }

    @Test
    fun 非题组步骤题干不变() {
        val step = Step(id = "q_2", type = "single_choice", stem = listOf(own))
        assertEquals(listOf(own), stepStemBlocks(step))
    }

    @Test
    fun 题组没有共享材料时题干不变() {
        val step = Step(
            id = "q_3",
            type = "single_choice",
            stem = listOf(own),
            group = StepGroup(id = "gr_1"),
        )
        assertEquals(listOf(own), stepStemBlocks(step))
    }
}
