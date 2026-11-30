package com.echinese.engine.lesson.ui.done

import com.echinese.core.designsystem.i18n.problems
import kotlin.test.Test
import kotlin.test.assertTrue

/** 完成页文案表三种语言的键一致、都带 lesson.done. 前缀、没有空值。 */
class LessonDoneStringsTest {
    @Test
    fun 完成页文案三语一致() {
        val problems = LessonDoneStrings.problems()
        assertTrue(problems.isEmpty(), problems.joinToString())
    }
}
