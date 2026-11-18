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

    @Test fun 星期短日期与时刻() {
        val mon = 1_795_399_200_000L // 2026-11-23 09:00 WIB（周一）
        assertEquals("Sen, 23 Nov", Strings("id", listOf(DesignStrings)).formatShortDate(mon, jakarta))
        assertEquals("09:00", formatClock(mon, jakarta))
    }

    @Test fun 倒计时() {
        val s = Strings("id", listOf(DesignStrings))
        val h = 3_600_000L
        assertEquals("2 hari 14 jam", s.formatCountdown(0, 62 * h))
        assertEquals("3 jam 5 menit", s.formatCountdown(0, 3 * h + 5 * 60_000))
        assertEquals("1 menit", s.formatCountdown(0, 10_000))
    }
}
