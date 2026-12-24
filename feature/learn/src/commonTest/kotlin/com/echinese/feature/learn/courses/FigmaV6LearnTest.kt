package com.echinese.feature.learn.courses

import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.LocalizedText
import com.echinese.feature.learn.feedback.FeedbackStrings
import com.echinese.feature.learn.study.HomeV6Strings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FigmaV6LearnTest {
    @Test
    fun v6LearnStringTablesHaveThreeLanguageParity() {
        assertTrue(HomeV6Strings.problems().isEmpty(), HomeV6Strings.problems().joinToString())
        assertTrue(CoursesStrings.problems().isEmpty(), CoursesStrings.problems().joinToString())
        assertTrue(FeedbackStrings.problems().isEmpty(), FeedbackStrings.problems().joinToString())
    }

    @Test
    fun filterCoursesMatchesCategoryAndSearchQuery() {
        val items = listOf(
            CourseCardItem("c1", 1, "exam", LocalizedText(mapOf("zh" to "HSK 1 同步精讲")), 12, 3, true),
            CourseCardItem("c2", 2, "work", LocalizedText(mapOf("zh" to "职场汉语沟通")), 10, 0, false),
            CourseCardItem("c3", 1, "daily", LocalizedText(mapOf("zh" to "日常会话入门")), 8, 0, false),
        )
        assertEquals(3, filterCourses(items, CourseFilter.All, "", "zh").size)
        assertEquals(listOf("c2"), filterCourses(items, CourseFilter.Work, "", "zh").map { it.id })
        assertEquals(listOf("c1", "c3"), filterCourses(items, CourseFilter.Starter, "", "zh").map { it.id })
        assertEquals(listOf("c2"), filterCourses(items, CourseFilter.All, "职场", "zh").map { it.id })
    }
}
