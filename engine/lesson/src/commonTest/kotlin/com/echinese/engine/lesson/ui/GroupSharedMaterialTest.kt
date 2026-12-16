package com.echinese.engine.lesson.ui

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.Langs
import com.echinese.core.model.play.StepGroup
import com.echinese.engine.lesson.LessonStrings
import kotlin.test.Test
import kotlin.test.assertEquals

/** CC-4：题组共享材料区的标题（共同材料 · 第 i / n 题）按组内位置显示，三语来自文案表。 */
class GroupSharedMaterialTest {
    private fun title(lang: String, index: Int, count: Int): String =
        groupSharedTitle(
            Strings(lang, listOf(LessonStrings)),
            StepGroup(id = "gr_1", index = index, count = count),
        )

    @Test
    fun 标题按组内位置显示第几题与总数() {
        assertEquals("Materi bersama · Soal 1 / 2", title(Langs.ID, index = 0, count = 2))
        assertEquals("Materi bersama · Soal 2 / 2", title(Langs.ID, index = 1, count = 2))
    }

    @Test
    fun 标题三种语言都来自文案表() {
        assertEquals("Shared material · Question 2 / 3", title(Langs.EN, index = 1, count = 3))
        assertEquals("共同材料 · 第 2 / 3 题", title(Langs.ZH, index = 1, count = 3))
    }
}
