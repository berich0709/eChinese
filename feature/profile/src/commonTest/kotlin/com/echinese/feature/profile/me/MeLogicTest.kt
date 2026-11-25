package com.echinese.feature.profile.me

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.study.DaySummary
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atStartOfDayIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** P24 / P25 的纯逻辑：分享文本、7 天柱状、8 周曲线、周次与考试日期。 */
class MeLogicTest {
    private val strings = Strings(Langs.ID, listOf(MeStrings))

    @Test
    fun `分享文本包含名字天数分钟词数与估算分数`() {
        val text = buildShareText(testWeeklyReport(), accountName = "", strings = strings)
        assertEquals(
            "Rina belajar 5 hari, 68 menit minggu ini, menguasai 32 kata. " +
                "Perkiraan skor HSK 3: 140 → 149 (estimasi). " +
                "https://echinese.app/share/weekly/2026-W47",
            text,
        )
    }

    @Test
    fun `中文分享文本带估算字样与链接`() {
        val zh = Strings(Langs.ZH, listOf(MeStrings))
        val text = buildShareText(testWeeklyReport(), accountName = "", strings = zh)
        assertEquals(
            "Rina 本周学了 5 天、68 分钟，学会 32 个词，HSK 3 预计分数 140 → 149（估算）" +
                "https://echinese.app/share/weekly/2026-W47",
            text,
        )
    }

    @Test
    fun `没有显示名时用账号昵称最后回退游客`() {
        val report = testWeeklyReport(displayName = "")
        assertTrue(buildShareText(report, "Ani", strings).startsWith("Ani belajar"))
        assertTrue(buildShareText(report, "  ", strings).startsWith("Tamu belajar"))
    }

    @Test
    fun `没有分享链接时结尾没有多余空白`() {
        val text = buildShareText(testWeeklyReport(shareUrl = null), accountName = "", strings = strings)
        assertTrue(text.endsWith("(estimasi)."), text)
        assertEquals(text.trim(), text)
    }

    @Test
    fun `7天柱状按日期补零并标记今天`() {
        val bars = weekBars(
            days = testDaySummaries(),
            weekStart = LocalDate(2026, 11, 16),
            todayIndex = 6,
        )
        assertEquals(7, bars.size)
        assertEquals(listOf(10, 18, 0, 12, 20, 8, 12), bars.map { it.minutes })
        assertEquals(listOf(false, false, false, false, false, false, true), bars.map { it.today })
    }

    @Test
    fun `7天柱状忽略缺的天和本周以外的天`() {
        val days = listOf(
            DaySummary(date = "2026-11-16", minutes = 6),
            DaySummary(date = "2026-11-23", minutes = 99),
            DaySummary(date = "not-a-date", minutes = 50),
        )
        val bars = weekBars(days, weekStart = LocalDate(2026, 11, 16), todayIndex = null)
        assertEquals(7, bars.size)
        assertEquals(6, bars[0].minutes)
        assertEquals(0, bars[6].minutes)
        assertEquals(6, bars.sumOf { it.minutes })
        assertTrue(bars.none { it.today })
    }

    @Test
    fun `今天的下标越界时没有高亮`() {
        val bars = weekBars(testDaySummaries(), weekStart = LocalDate(2026, 11, 16), todayIndex = 9)
        assertTrue(bars.none { it.today })
    }

    @Test
    fun `周报7天分钟不足补零多出截断`() {
        val short = reportBars(listOf(3, 4))
        assertEquals(7, short.size)
        assertEquals(listOf(3, 4, 0, 0, 0, 0, 0), short.map { it.minutes })

        val long = reportBars(List(10) { 1 })
        assertEquals(7, long.size)
        assertTrue(long.all { it.minutes == 1 })
    }

    @Test
    fun `近8周曲线归一化并计算首尾差与及格线`() {
        val curve = curveUi(
            history = testScoreHistory(),
            from = LocalDate(2026, 9, 28),
            to = LocalDate(2026, 11, 22),
        )
        assertEquals(8, curve.points.size)
        assertEquals(96.0, curve.points.first().total)
        assertEquals(142.0, curve.points.last().total)
        assertEquals(46, curve.delta)
        assertEquals(180, curve.passLine)
        assertEquals(0.6f, curve.passFraction ?: 0f, 0.001f)
        assertTrue(curve.points.all { it.x in 0f..1f && it.y in 0f..1f })
    }

    @Test
    fun `不足两个分数点时没有首尾差`() {
        val curve = curveUi(
            history = listOf(testScore(120.0, "2026-11-22")),
            from = LocalDate(2026, 9, 28),
            to = LocalDate(2026, 11, 22),
        )
        assertEquals(1, curve.points.size)
        assertNull(curve.delta)
    }

    @Test
    fun `周次从ISO周字符串解析`() {
        assertEquals(47, weekNumber("2026-W47"))
        assertEquals(3, weekNumber("2026-W03"))
        assertNull(weekNumber("2026-W99"))
        assertNull(weekNumber("not-a-week"))
    }

    @Test
    fun `考试日期按设备时区换算成当天0点`() {
        val expected = LocalDate(2027, 3, 12).atStartOfDayIn(TEST_ZONE).toEpochMilliseconds()
        assertEquals(expected, examDateMs("2027-03-12", TEST_ZONE))
        assertNull(examDateMs(null, TEST_ZONE))
        assertNull(examDateMs("2027-13-40", TEST_ZONE))
    }

    @Test
    fun `周报分数行带估算字样`() {
        assertTrue(reportScoreLine(testWeeklyReport(), strings).contains("Perkiraan skor (estimasi)"))
        val zh = Strings(Langs.ZH, listOf(MeStrings))
        assertTrue(reportScoreLine(testWeeklyReport(), zh).contains("（估算）"))
    }

    @Test
    fun `文案表三语完整`() {
        assertTrue(MeStrings.problems().isEmpty(), MeStrings.problems().toString())
    }
}
