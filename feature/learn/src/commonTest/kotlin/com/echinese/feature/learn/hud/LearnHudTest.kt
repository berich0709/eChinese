package com.echinese.feature.learn.hud

import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.Course
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LearnHudTest {
    private fun course(
        level: String? = "HSK 2",
        subjectId: String = "hsk",
        title: LocalizedText = LocalizedText.of(
            Langs.ID to "HSK 2",
            Langs.EN to "HSK 2",
            Langs.ZH to "HSK 2",
        ),
    ) = Course(
        id = "hsk2",
        subjectId = subjectId,
        kind = "main",
        layout = "path",
        title = title,
        level = level,
    )

    @Test
    fun 文案三语一致() {
        assertTrue(HudStrings.problems().isEmpty(), HudStrings.problems().toString())
    }

    @Test
    fun 今日目标按分钟数计算比例() {
        assertEquals(0.6f, dailyGoalFraction(minutesToday = 6, dailyGoalMinutes = 10))
        assertEquals(0f, dailyGoalFraction(minutesToday = 0, dailyGoalMinutes = 10))
    }

    @Test
    fun 超过目标按百分之百显示() {
        assertEquals(1f, dailyGoalFraction(minutesToday = 20, dailyGoalMinutes = 10))
    }

    @Test
    fun 目标为零或负数时不会除以零() {
        assertEquals(0f, dailyGoalFraction(minutesToday = 6, dailyGoalMinutes = 0))
        assertEquals(0f, dailyGoalFraction(minutesToday = 6, dailyGoalMinutes = -10))
    }

    @Test
    fun 负的已完成分钟数按零处理() {
        assertEquals(0f, dailyGoalFraction(minutesToday = -3, dailyGoalMinutes = 10))
    }

    @Test
    fun 学科徽标取学科代码并大写() {
        assertEquals("HSK", courseBadge(course(subjectId = "hsk")))
        assertEquals("CSCA", courseBadge(course(subjectId = "csca")))
    }

    @Test
    fun 课程胶囊优先显示等级() {
        assertEquals("HSK 2", courseLabel(course(level = "HSK 2"), Langs.ID))
    }

    @Test
    fun 没有等级时回退到当前语言的课程标题() {
        val title = LocalizedText.of(Langs.ID to "Nada & pelafalan", Langs.ZH to "声调与发音")
        assertEquals("Nada & pelafalan", courseLabel(course(level = null, title = title), Langs.ID))
        assertEquals("声调与发音", courseLabel(course(level = null, title = title), Langs.ZH))
    }

    @Test
    fun 空等级也回退到课程标题() {
        assertEquals("HSK 2", courseLabel(course(level = "  "), Langs.ID))
    }
}
