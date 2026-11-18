package com.echinese.engine.lesson.ui.done

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DoneModelTest {
    @Test fun 用时显示为分秒() {
        assertEquals("4:12", formatDuration(252_000))
        assertEquals("0:00", formatDuration(0))
        assertEquals("0:59", formatDuration(59_999))
        assertEquals("1:00", formatDuration(60_000))
    }

    @Test fun 用时异常按零处理() {
        assertEquals("0:00", formatDuration(-1))
    }

    @Test fun 正确率四舍五入() {
        assertEquals(92, accuracyPercent(correct = 11, answered = 12))
        assertEquals(0, accuracyPercent(correct = 0, answered = 4))
        assertEquals(100, accuracyPercent(correct = 4, answered = 4))
    }

    @Test fun 没作答时不显示正确率() {
        assertNull(accuracyPercent(correct = 0, answered = 0))
        assertNull(accuracyPercent(correct = 3, answered = -1))
    }

    @Test fun 一周圆点从右往左点亮() {
        assertEquals(List(7) { false }, streakWeek(0))
        assertEquals(List(7) { it >= 4 }, streakWeek(3))
        assertEquals(List(7) { true }, streakWeek(13))
    }
}
