package com.echinese.core.data.learn

import com.echinese.core.model.config.CourseSlots
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 选课表（docs/sop/24）：local.properties 的 COURSE_SLOTS 解析与键归一。 */
class CourseSlotsTest {

    @Test
    fun 解析级别目的到课程id() {
        assertEquals(
            mapOf("1/exam" to "cr_a", "2/exam" to "cr_b"),
            CourseSlots.parse("1/exam=cr_a,2/exam=cr_b"),
        )
        // 分号也接受（旧配置 / 手写方便）。
        assertEquals(
            mapOf("1/exam" to "cr_a", "3/work" to "cr_c"),
            CourseSlots.parse("1/exam=cr_a;3/work=cr_c"),
        )
        // 空串 = 没有选课表（学习页显示「正在制作中」）。
        assertTrue(CourseSlots.parse("").isEmpty())
    }

    @Test
    fun 格式不对的项跳过() {
        val parsed = CourseSlots.parse("1/exam=cr_a, ,bad,2/exam=,=cr_x,3/work=cr_c")
        assertEquals(mapOf("1/exam" to "cr_a", "3/work" to "cr_c"), parsed)
    }

    @Test
    fun 键按级别与归一后的目的() {
        assertEquals("3/exam", CourseSlots.key(3, "exam"))
        assertEquals("3/work", CourseSlots.key(3, "work"))
        assertEquals("3/daily", CourseSlots.key(3, "heritage"))
    }
}
