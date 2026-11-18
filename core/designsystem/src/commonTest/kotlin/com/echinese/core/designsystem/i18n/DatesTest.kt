package com.echinese.core.designsystem.i18n

import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DatesTest {
    private val jakarta = TimeZone.of("Asia/Jakarta")
    // 2027-03-12 00:00 WIB
    private val examDay = 1_804_784_400_000L

    @Test fun 按设备时区算日历日() {
        val lateNight = examDay - 60_000            // 3 月 11 日 23:59 WIB（UTC 已是 11 日 16:59）
        assertEquals(1, calendarDaysBetween(lateNight, examDay, jakarta))
        assertEquals(0, calendarDaysBetween(examDay, examDay + 23 * 3_600_000L, jakarta))
    }

    @Test fun 三种语言的日期格式() {
        assertEquals("12 Mar 2027", Strings("id", listOf(DesignStrings)).formatDate(examDay, jakarta))
        assertEquals("Mar 12, 2027", Strings("en", listOf(DesignStrings)).formatDate(examDay, jakarta))
        assertEquals("2027年3月12日", Strings("zh", listOf(DesignStrings)).formatDate(examDay, jakarta))
    }

    @Test fun 天数文案() {
        val s = Strings("id", listOf(DesignStrings))
        assertEquals("Hari ini", s.formatDaysLeft(0))
        assertEquals("114 hari lagi", s.formatDaysLeft(114))
        assertEquals("1 hari lalu", s.formatDaysAgo(1))
    }

    @Test fun 文案三语一致() {
        assertTrue(DesignStrings.problems().isEmpty(), DesignStrings.problems().toString())
    }
}
