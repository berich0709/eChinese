package com.echinese.feature.exam

import com.echinese.core.designsystem.i18n.problems
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * 考试板块文案三语一致。
 * 考试 Tab、定级测试与旧成绩页已删；ExamStrings 仍被备考、作答页、答题卡与快速测试使用。
 */
class ExamStringsTest {
    @Test
    fun 文案三语一致() {
        assertTrue(ExamStrings.problems().isEmpty(), ExamStrings.problems().toString())
    }
}
