package com.echinese.feature.learn.lesson

import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseUnit
import com.echinese.core.model.course.LessonOutline
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** V-12：完成页「下一课」按课程大纲（单元 order + 课 order）算，不再用 v1 课程树。 */
class NextCourseLessonTest {
    private fun lesson(id: String, order: Int) =
        LessonOutline(id = id, order = order, title = LocalizedText.of("id" to id))

    private val outline = CourseOutline(
        id = "hsk3",
        level = 3,
        units = listOf(
            CourseUnit(
                id = "U-3-1",
                order = 1,
                lessons = listOf(lesson("L-3-01", 1), lesson("L-3-02", 2)),
            ),
            CourseUnit(
                id = "U-3-2",
                order = 2,
                lessons = listOf(lesson("L-3-04", 4), lesson("L-3-05", 5)),
            ),
        ),
    )

    @Test
    fun 同一单元内取下一课() {
        assertEquals(CourseNextLesson("L-3-02"), nextCourseLesson(outline, "L-3-01"))
    }

    @Test
    fun 单元最后一课时跨到下一单元() {
        assertEquals(CourseNextLesson("L-3-04"), nextCourseLesson(outline, "L-3-02"))
    }

    @Test
    fun 课程最后一课没有下一课() {
        assertNull(nextCourseLesson(outline, "L-3-05"))
    }

    @Test
    fun 找不到当前课时时没有下一课() {
        assertNull(nextCourseLesson(outline, "missing"))
    }

    @Test
    fun 课按order排序而不是数组顺序() {
        val shuffled = outline.copy(
            units = outline.units.reversed().map { unit ->
                unit.copy(lessons = unit.lessons.reversed())
            },
        )

        assertEquals(CourseNextLesson("L-3-02"), nextCourseLesson(shuffled, "L-3-01"))
        assertEquals(CourseNextLesson("L-3-04"), nextCourseLesson(shuffled, "L-3-02"))
    }
}
