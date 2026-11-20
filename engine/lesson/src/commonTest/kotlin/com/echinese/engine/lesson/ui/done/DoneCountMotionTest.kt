package com.echinese.engine.lesson.ui.done

import kotlin.test.Test
import kotlin.test.assertEquals

/** M-25：完成页三项统计的滚动节奏，以及用时从 0 滚到终值时用的整秒换算。 */
class DoneCountMotionTest {
    @Test
    fun 三项统计按一百二十毫秒依次启动() {
        assertEquals(0, statCountDelay(0))
        assertEquals(120, statCountDelay(1))
        assertEquals(240, statCountDelay(2))
    }

    @Test
    fun 负下标不产生负延迟() {
        assertEquals(0, statCountDelay(-1))
    }

    @Test
    fun 用时按整秒滚动() {
        assertEquals(252, durationSeconds(252_000))
        assertEquals(0, durationSeconds(-1))
        assertEquals("4:12", formatSeconds(252))
        assertEquals("0:00", formatSeconds(-1))
    }
}
