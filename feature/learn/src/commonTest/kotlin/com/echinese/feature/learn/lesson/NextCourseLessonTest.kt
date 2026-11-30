package com.echinese.feature.learn.lesson

import com.echinese.core.model.Langs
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
    fun 下一课文字优先teaser为空时回退scene() {
        val next = LessonOutline(
            id = "L-3-06",
            order = 6,
            title = LocalizedText.of(Langs.ID to "Membayar"),
            scene = LocalizedText.of(Langs.ID to "Setelah makan, tamu membayar."),
            teaser = LocalizedText.of(Langs.ID to "Menanyakan harga dan membayar."),
        )
        assertEquals("Menanyakan harga dan membayar.", nextLessonSubtitle(next, Langs.ID))
        assertEquals("Setelah makan, tamu membayar.", nextLessonSubtitle(next.copy(teaser = LocalizedText.Empty), Langs.ID))
        // 两者都空时返回空串，NextCard 不画副标题。
        assertEquals("", nextLessonSubtitle(next.copy(teaser = LocalizedText.Empty, scene = LocalizedText.Empty), Langs.ID))
    }

    @Test
    fun 下一课大纲按单元与课顺序取() {
        assertEquals("L-3-02", nextCourseLessonOutline(outline, "L-3-01")?.id)
        assertEquals("L-3-05", nextCourseLessonOutline(outline, "L-3-04")?.id)
        assertNull(nextCourseLessonOutline(outline, "missing"))
        assertNull(nextCourseLessonOutline(outline, "L-3-05"))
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
