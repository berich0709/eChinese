package com.echinese.feature.profile.me

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.study.DaySummary
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.syllabus.KnowledgePoint
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atStartOfDayIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 我的 / 周报的纯逻辑：14 天足迹、本周分钟、学会的词、头部文案、课程选择与分享文本。 */
class MeLogicTest {
    private val strings = Strings(Langs.ID, listOf(MeStrings))

    @Test
    fun `14天足迹按日期补零并标记深浅`() {
        val days = footprintDays(
            days = testDaySummaries(),
            today = LocalDate(2026, 11, 22),
            goalMinutes = 15,
        )

        assertEquals(14, days.size)
        assertEquals(LocalDate(2026, 11, 9), days.first().date)
        assertEquals(LocalDate(2026, 11, 22), days.last().date)
        assertEquals(
            listOf(10, 18, 0, 20, 15, 8, 0, 10, 18, 0, 12, 20, 8, 12),
            days.map { it.minutes },
        )
        assertEquals(FootprintLevel.Light, days[0].level)
        assertEquals(FootprintLevel.Full, days[1].level)
        assertEquals(FootprintLevel.None, days[2].level)
        assertEquals(FootprintLevel.Full, days[4].level, "正好达到每日目标算实心")
    }

    @Test
    fun `14天足迹忽略范围外与格式不对的日期`() {
        val days = footprintDays(
            days = listOf(
                DaySummary(date = "2026-11-08", minutes = 99),
                DaySummary(date = "2026-11-22", minutes = 30),
                DaySummary(date = "not-a-date", minutes = 50),
            ),
            today = LocalDate(2026, 11, 22),
            goalMinutes = 15,
        )

        assertEquals(14, days.size)
        assertEquals(30, days.sumOf { it.minutes })
        assertEquals(30, days.last().minutes)
        assertTrue(days.dropLast(1).all { it.level == FootprintLevel.None })
    }

    @Test
    fun `每日目标非法时任意有记录的一天都算实心`() {
        assertEquals(FootprintLevel.None, footprintLevel(0, 15))
        assertEquals(FootprintLevel.Full, footprintLevel(1, 0))
        assertEquals(FootprintLevel.Full, footprintLevel(1, -5))
        assertEquals(FootprintLevel.Light, footprintLevel(14, 15))
    }

    @Test
    fun `本周分钟只加周一到今天`() {
        val calendar = footprintDays(testDaySummaries(), LocalDate(2026, 11, 22), goalMinutes = 15)
        assertEquals(80, weekMinutes(calendar, weekStartDate(LocalDate(2026, 11, 22))))
        assertEquals(0, weekMinutes(calendar, weekStartDate(LocalDate(2026, 12, 1))), "未来的一周为 0")
    }

    @Test
    fun `学会的词只数已掌握的词考点`() {
        val states = mapOf(
            "W-1" to KnowledgeState(pointId = "W-1", mastery = 0.9),
            "W-2" to KnowledgeState(pointId = "W-2", mastery = 0.2),
            "W-3" to KnowledgeState(pointId = "W-3", mastery = 0.0, familiar = true),
            "G-1" to KnowledgeState(pointId = "G-1", mastery = 0.9),
            "C-1" to KnowledgeState(pointId = "C-1", mastery = 0.9),
        )

        assertEquals(2, wordsLearned(states), "W-1 掌握 + W-3 已熟悉；语法 / 汉字不算词")
        assertEquals(0, wordsLearned(emptyMap()))
    }

    @Test
    fun `头部第二行显示水平与本级完成比例`() {
        assertEquals("Setara HSK 3 · Level 42% selesai", headerLevelLine(3, 42, strings))
        assertEquals("Setara HSK 3", headerLevelLine(3, null, strings))
        assertEquals("", headerLevelLine(0, 42, strings))
    }

    @Test
    fun `本级完成比例只算词字语法且忽略不认识的考点`() {
        val points = listOf(
            KnowledgePoint.Word(id = "W-1", level = 3, hanzi = "茶", pinyin = "chá"),
            KnowledgePoint.Word(id = "W-2", level = 3, hanzi = "水", pinyin = "shuǐ"),
            KnowledgePoint.Char(id = "C-1", level = 3, char = "茶"),
            KnowledgePoint.Grammar(id = "G-1", level = 3, pattern = "因为…所以…"),
            KnowledgePoint.Topic(id = "T-1", level = 3),
        )
        val states = mapOf(
            "W-1" to KnowledgeState(pointId = "W-1", mastery = 0.9),
            "W-2" to KnowledgeState(pointId = "W-2", mastery = 0.2),
            "C-1" to KnowledgeState(pointId = "C-1", mastery = 0.0, familiar = true),
            "G-1" to KnowledgeState(pointId = "G-1", mastery = 0.1),
            "T-1" to KnowledgeState(pointId = "T-1", mastery = 1.0),
        )

        assertEquals(50, levelCompletionPercent(points, states), "W-1 + C-1 已掌握；话题不计")
        assertEquals(null, levelCompletionPercent(emptyList(), states))
    }

    @Test
    fun `学习目的列表去掉不认识的目的`() {
        assertEquals(
            "Ujian HSK / studi · Karier",
            purposeLabels(listOf("server_new", Purpose.EXAM, Purpose.WORK, Purpose.EXAM), strings),
        )
        assertEquals("", purposeLabels(emptyList(), strings))
    }

    @Test
    fun `当前课程优先设置再按等级与主目的`() {
        val courses = listOf(
            CourseSummary(id = "c1", level = 2, track = Purpose.EXAM),
            CourseSummary(id = "c2", level = 3, track = Purpose.WORK),
            CourseSummary(id = "c3", level = 3, track = Purpose.EXAM),
            CourseSummary(id = "c4", level = 3),
        )
        val goal = Goal(level = 3, purposes = listOf(Purpose.EXAM))

        assertEquals("c1", pickCourse(courses, "c1", goal)?.id, "设置里选过的优先")
        assertEquals("c3", pickCourse(courses, null, goal)?.id, "目标等级 + 主目的")
        assertEquals("c4", pickCourse(courses, null, goal.copy(purposes = listOf(Purpose.HERITAGE)))?.id, "没有该路线时退回通用课")
        assertEquals("c1", pickCourse(courses, null, null)?.id, "没有目标时取第一门")
        assertNull(pickCourse(emptyList(), "c1", goal))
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
    fun `周报7天分钟不足补零多出截断`() {
        val short = reportBars(listOf(3, 4))
        assertEquals(7, short.size)
        assertEquals(listOf(3, 4, 0, 0, 0, 0, 0), short.map { it.minutes })

        val long = reportBars(List(10) { 1 })
        assertEquals(7, long.size)
        assertTrue(long.all { it.minutes == 1 })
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
        assertTrue(SettingsStrings.problems().isEmpty(), SettingsStrings.problems().toString())
    }
}
