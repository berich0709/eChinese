package com.echinese.app.platform

import java.util.Calendar
import java.util.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** P-11：每天在设定时间提醒，下一次触发时间按设备时区计算（今天已过则明天）。 */
class ReminderScheduleTest {
    private val jakarta = TimeZone.getTimeZone("Asia/Jakarta")
    private val utc = TimeZone.getTimeZone("UTC")

    @Test
    fun `今天还没到设定时间时排今天`() {
        val now = at(2026, 11, 20, 19, 30)
        assertEquals(at(2026, 11, 20, 20, 0), nextTriggerAt(now, 20 * 60, jakarta))
    }

    @Test
    fun `今天已过设定时间时排明天`() {
        val now = at(2026, 11, 20, 21, 15)
        assertEquals(at(2026, 11, 21, 20, 0), nextTriggerAt(now, 20 * 60, jakarta))
    }

    @Test
    fun `正好到设定时间也算今天已过`() {
        val now = at(2026, 11, 20, 20, 0)
        assertEquals(at(2026, 11, 21, 20, 0), nextTriggerAt(now, 20 * 60, jakarta))
        assertEquals(
            at(2026, 11, 21, 20, 0),
            nextTriggerAt(at(2026, 11, 20, 20, 0, second = 1), 20 * 60, jakarta),
        )
    }

    @Test
    fun `跨月跨年按日历日加一天`() {
        assertEquals(
            at(2026, 12, 1, 7, 0),
            nextTriggerAt(at(2026, 11, 30, 8, 0), 7 * 60, jakarta),
        )
        assertEquals(
            at(2027, 1, 1, 20, 0),
            nextTriggerAt(at(2026, 12, 31, 21, 0), 20 * 60, jakarta),
        )
    }

    @Test
    fun `按传入时区计算本地时刻`() {
        // 同一时刻在雅加达是 19:30、在 UTC 是 12:30；两地的下一个 20:00 不是同一时刻。
        val now = at(2026, 11, 20, 19, 30)
        val jakartaTrigger = nextTriggerAt(now, 20 * 60, jakarta)
        val utcTrigger = nextTriggerAt(now, 20 * 60, utc)

        assertEquals(at(2026, 11, 20, 20, 0), jakartaTrigger)
        assertEquals(atUtc(2026, 11, 20, 20, 0), utcTrigger)
        assertTrue(utcTrigger > jakartaTrigger)
    }

    @Test
    fun `结果永远在当前时刻之后且不超过一天`() {
        val samples = listOf(
            at(2026, 11, 20, 0, 0),
            at(2026, 11, 20, 6, 59),
            at(2026, 11, 20, 20, 0),
            at(2026, 11, 20, 23, 59),
        )
        samples.forEach { now ->
            val next = nextTriggerAt(now, 20 * 60, jakarta)
            assertTrue(next > now)
            assertTrue(next - now <= 24 * 60 * 60 * 1000L)
        }
    }

    @Test
    fun `非法分钟数收敛后仍然有效`() {
        val now = at(2026, 11, 20, 12, 0)
        // 1440 收敛为 23:59，-1 收敛为 00:00。
        assertEquals(at(2026, 11, 20, 23, 59), nextTriggerAt(now, 24 * 60, jakarta))
        assertEquals(at(2026, 11, 21, 0, 0), nextTriggerAt(now, -1, jakarta))
    }

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int = 0): Long =
        calendar(jakarta, year, month, day, hour, minute, second)

    private fun atUtc(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int = 0): Long =
        calendar(utc, year, month, day, hour, minute, second)

    private fun calendar(
        zone: TimeZone,
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        second: Int,
    ): Long = Calendar.getInstance(zone).apply {
        clear()
        set(year, month - 1, day, hour, minute, second)
    }.timeInMillis
}
