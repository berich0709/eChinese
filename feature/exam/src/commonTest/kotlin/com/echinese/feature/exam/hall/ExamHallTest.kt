package com.echinese.feature.exam.hall

import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.LocalizedText
import com.echinese.feature.exam.prep.ExamPrepStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExamHallTest {
    @Test
    fun examV6StringTablesHaveThreeLanguageParity() {
        assertTrue(ExamHallStrings.problems().isEmpty(), ExamHallStrings.problems().joinToString())
        assertTrue(ExamPrepStrings.problems().isEmpty(), ExamPrepStrings.problems().joinToString())
    }

    @Test
    fun filterExamHallPapersSeparatesMockSectionAndUnit() {
        val papers = listOf(
            ExamHallPaperItem("p1", 1, "mock", LocalizedText(mapOf("zh" to "全真卷 1")), 40, 40, 156, true, false),
            ExamHallPaperItem("p2", 1, "section", LocalizedText(mapOf("zh" to "听力专项")), 20, 15, null, false, false),
            ExamHallPaperItem("p3", 1, "unit_test", LocalizedText(mapOf("zh" to "阶段测")), 15, 10, null, false, false),
        )
        assertEquals(3, filterExamHallPapers(papers, ExamHallFilter.All).size)
        assertEquals(listOf("p1"), filterExamHallPapers(papers, ExamHallFilter.Mock).map { it.id })
        assertEquals(listOf("p2"), filterExamHallPapers(papers, ExamHallFilter.Section).map { it.id })
        assertEquals(listOf("p3"), filterExamHallPapers(papers, ExamHallFilter.Unit).map { it.id })
    }
}
