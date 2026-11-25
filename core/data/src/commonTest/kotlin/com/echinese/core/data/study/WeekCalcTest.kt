package com.echinese.core.data.study

import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.study.ScoreEstimate
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** V-04：ISO 周、每日汇总、周计划、周报；跨时区边界用固定时区。 */
class WeekCalcTest {

    private val utc = TimeZone.UTC
    private val jakarta = TimeZone.of("Asia/Jakarta") // UTC+7

    private fun epoch(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0, zone: TimeZone = utc): Long =
        LocalDateTime(year, month, day, hour, minute).toInstant(zone).toEpochMilliseconds()

    // ── ISO 周 ──

    @Test
    fun ISO周编号与周一() {
        assertEquals("2026-W47", isoWeekOf(LocalDate(2026, 11, 21)))
        assertEquals(LocalDate(2026, 11, 16), isoWeekStart("2026-W47"))
        // 2027-01-01 是周五，属于 2026-W53。
        assertEquals("2026-W53", isoWeekOf(LocalDate(2027, 1, 1)))
        assertEquals(LocalDate(2026, 12, 28), isoWeekStart("2026-W53"))
        // 2025 年只有 52 周。
        assertNull(isoWeekStart("2025-W53"))
        assertNull(isoWeekStart("not-a-week"))
        assertTrue(weekContains("2026-W47", LocalDate(2026, 11, 22)))
        assertFalse(weekContains("2026-W47", LocalDate(2026, 11, 23)))
    }

    // ── 每日汇总 ──

    @Test
    fun 每日汇总按日历日算分钟_环节课数去重_连续天数() {
        val now = epoch(2026, 1, 2, 0, 30, jakarta)
        val attempts = listOf(
            attempt("before-midnight", listOf("W-1"), epoch(2026, 1, 1, 23, 30, jakarta), true, durationMs = 30_000),
            attempt("after-midnight", listOf("W-1"), epoch(2026, 1, 2, 0, 10, jakarta), true, durationMs = 61_000),
        )
        val completions = listOf(
            SectionCompletion("L-3-01", "dialogue", epoch(2026, 1, 1, 23, 40, jakarta)),
            // 同一课同一天完成两个环节只算 1 课。
            SectionCompletion("L-3-01", "words", epoch(2026, 1, 1, 23, 45, jakarta)),
            SectionCompletion("L-3-02", "dialogue", epoch(2026, 1, 2, 0, 20, jakarta)),
        )

        val summaries = buildDailySummaries(
            from = LocalDate(2026, 1, 1),
            to = LocalDate(2026, 1, 2),
            attempts = attempts,
            completions = completions,
            today = localDateOf(now, jakarta),
            zone = jakarta,
        )

        assertEquals(2, summaries.streakDays)
        assertEquals(listOf("2026-01-01", "2026-01-02"), summaries.days.map { it.date })
        val day1 = summaries.days[0]
        assertEquals(1, day1.minutes)
        assertEquals(1, day1.lessons)
        assertEquals(1, day1.attempts)
        assertTrue(day1.streakExtended)
        val day2 = summaries.days[1]
        assertEquals(2, day2.minutes)
        assertEquals(1, day2.lessons)
        assertEquals(1, day2.attempts)
    }

    @Test
    fun 同一个时刻按不同时区落在不同日历日() {
        val lateNight = epoch(2026, 1, 1, 23, 30, jakarta)
        val afterMidnight = epoch(2026, 1, 2, 0, 30, jakarta)
        val attempts = listOf(
            attempt("a", listOf("W-1"), lateNight, true, durationMs = 30_000),
            attempt("b", listOf("W-1"), afterMidnight, true, durationMs = 61_000),
        )
        val completions = emptyList<SectionCompletion>()

        val inJakarta = buildDailySummaries(
            LocalDate(2026, 1, 1), LocalDate(2026, 1, 2), attempts, completions,
            localDateOf(afterMidnight, jakarta), jakarta,
        )
        val inUtc = buildDailySummaries(
            LocalDate(2026, 1, 1), LocalDate(2026, 1, 2), attempts, completions,
            localDateOf(afterMidnight, utc), utc,
        )

        assertEquals(listOf(1, 2), inJakarta.days.map { it.minutes })
        assertEquals(2, inJakarta.streakDays)
        // UTC 下两个时刻都还是 1 月 1 日：91 秒 → 2 分钟，1 月 2 日没有活动。
        assertEquals(listOf(2, 0), inUtc.days.map { it.minutes })
        assertEquals(1, inUtc.streakDays)
    }

    @Test
    fun 今天没活动时连续天数从昨天数() {
        val attempts = listOf(
            attempt("yesterday", listOf("W-1"), epoch(2026, 3, 9, 9), true),
            attempt("day-before", listOf("W-1"), epoch(2026, 3, 8, 9), true),
        )

        val summaries = buildDailySummaries(
            from = LocalDate(2026, 3, 8),
            to = LocalDate(2026, 3, 10),
            attempts = attempts,
            completions = emptyList(),
            today = LocalDate(2026, 3, 10),
            zone = utc,
        )

        assertEquals(2, summaries.streakDays)
        assertEquals(listOf(true, true, false), summaries.days.map { it.streakExtended })
    }

    // ── 周计划 ──

    @Test
    fun 周计划按考试周数分摊剩余课_落后判定与预计分数() {
        val outline = testOutline(TEST_COURSE_ID, listOf("L-3-01", "L-3-02", "L-3-03", "L-3-04", "L-3-05", "L-3-06"), unitSize = 3)
        val today = LocalDate(2026, 11, 18) // 周三
        // 11-18 → 12-16 是 4 周；剩余 6 课 → 本周 2 课（时间上限也是 2）。
        val plan = buildWeeklyPlan(
            today = today,
            goal = Goal(level = 3, examDate = "2026-12-16", dailyMinutes = 10),
            outline = outline,
            progress = emptyMap(),
            currentScore = 100,
            totalMax = 300,
            zone = utc,
        )

        assertEquals("2026-W47", plan.week)
        assertEquals(listOf("L-3-01", "L-3-02"), plan.lessonIds)
        // 够时间：f = 1 → projected = 0.85 × 300 = 255；已过及格线，不需要额外分钟。
        assertEquals(255, plan.projectedScoreAtExam)
        assertNull(plan.requiredDailyMinutes)
        // 0 < 2 × 3 / 7 → 落后。
        assertTrue(plan.behind)
    }

    @Test
    fun 本周完成课数达到进度后不再落后_预计分数不超过满分() {
        val outline = testOutline(TEST_COURSE_ID, listOf("L-3-01", "L-3-02", "L-3-03", "L-3-04", "L-3-05", "L-3-06"), unitSize = 3)
        val monday = epoch(2026, 11, 16, 10)
        val progress = mapOf(
            "L-3-01" to LessonProgress(lessonId = "L-3-01", state = LessonStatus.DONE, completedAt = monday),
            "L-3-02" to LessonProgress(lessonId = "L-3-02", state = LessonStatus.DONE, completedAt = monday + 1_000),
        )
        val plan = buildWeeklyPlan(
            today = LocalDate(2026, 11, 18),
            goal = Goal(level = 3, examDate = "2026-12-16", dailyMinutes = 10),
            outline = outline,
            progress = progress,
            currentScore = 299,
            totalMax = 300,
            zone = utc,
        )

        assertFalse(plan.behind)
        // 剩余 4 课、4 周 → f = 1；投影收敛到 0.85 × 300，且不超过满分、不低于 0。
        assertEquals(255, plan.projectedScoreAtExam)
        assertTrue(plan.projectedScoreAtExam!! <= 300)
    }

    @Test
    fun 时间不够时按上限排课并给出每天需要多少分钟() {
        val outline = testOutline(TEST_COURSE_ID, listOf("L-3-01", "L-3-02", "L-3-03", "L-3-04", "L-3-05", "L-3-06"), unitSize = 3)
        // 11-18 → 12-02 是 2 周；每天 5 分钟、每课 21 分钟 → 每周上限 1 课，学不完 6 课。
        val plan = buildWeeklyPlan(
            today = LocalDate(2026, 11, 18),
            goal = Goal(level = 3, examDate = "2026-12-02", dailyMinutes = 5),
            outline = outline,
            progress = emptyMap(),
            currentScore = 75,
            totalMax = 300,
            zone = utc,
        )

        assertEquals(listOf("L-3-01"), plan.lessonIds)
        // f = 1 × 2 / 6 = 1/3 → projected = 75 + (255 − 75) / 3 = 135。
        assertEquals(135, plan.projectedScoreAtExam)
        // 到 180 分需要每周 2 课 → 每天 10 分钟（5 的倍数）。
        assertEquals(10, plan.requiredDailyMinutes)
        assertTrue(plan.behind)
    }

    @Test
    fun 已过及格线时不需要额外分钟() {
        val outline = testOutline(TEST_COURSE_ID, listOf("L-3-01", "L-3-02", "L-3-03", "L-3-04", "L-3-05", "L-3-06"), unitSize = 3)
        val plan = buildWeeklyPlan(
            today = LocalDate(2026, 11, 18),
            goal = Goal(level = 3, examDate = "2026-12-02", dailyMinutes = 5),
            outline = outline,
            progress = emptyMap(),
            currentScore = 200,
            totalMax = 300,
            zone = utc,
        )

        assertEquals(218, plan.projectedScoreAtExam)
        assertNull(plan.requiredDailyMinutes)
    }

    @Test
    fun 考纲及格线高到追不上时给上限六十分钟() {
        val outline = testOutline(TEST_COURSE_ID, listOf("L-3-01", "L-3-02", "L-3-03", "L-3-04", "L-3-05", "L-3-06"), unitSize = 3)
        val plan = buildWeeklyPlan(
            today = LocalDate(2026, 11, 18),
            goal = Goal(level = 3, examDate = "2026-12-02", dailyMinutes = 5),
            outline = outline,
            progress = emptyMap(),
            currentScore = 75,
            totalMax = 300,
            passLine = 270.0,
            zone = utc,
        )

        // 0.85 × 300 = 255 < 270：再多课也追不上，按上限 60 分钟提示。
        assertEquals(60, plan.requiredDailyMinutes)
    }

    @Test
    fun 周计划从startLessonId开始算剩余课() {
        val outline = testOutline(TEST_COURSE_ID, listOf("L-3-01", "L-3-02", "L-3-03", "L-3-04"), unitSize = 2)
        val plan = buildWeeklyPlan(
            today = LocalDate(2026, 11, 16),
            goal = Goal(level = 3, examDate = "2026-12-14", dailyMinutes = 10, startLessonId = "L-3-03"),
            outline = outline,
            progress = emptyMap(),
            currentScore = 100,
            totalMax = 300,
            zone = utc,
        )

        assertEquals(listOf("L-3-03"), plan.lessonIds)
        assertEquals(255, plan.projectedScoreAtExam)
    }

    // ── 周报 ──

    @Test
    fun 周报统计学习天数分钟新词与分数快照() {
        val attempts = listOf(
            // 两次答对 W-1：stability 1 → 2.5 天，mastery ≈ 0.807，本周首次掌握。
            attempt("a1", listOf("W-1"), epoch(2026, 11, 16, 9), true, durationMs = 30_000),
            attempt("a2", listOf("W-1"), epoch(2026, 11, 17, 9), true, durationMs = 61_000),
        )
        val completions = listOf(SectionCompletion("L-3-01", "dialogue", epoch(2026, 11, 18, 9)))
        val snapshots = mapOf(
            "2026-11-16" to ScoreEstimate(level = 3, total = 100.0, totalMax = 300.0),
            "2026-11-22" to ScoreEstimate(level = 3, total = 149.0, totalMax = 300.0),
        )

        val report = buildWeeklyReport(
            week = "2026-W47",
            goal = Goal(level = 3, examDate = "2026-12-16"),
            level = testLevel(),
            points = testPoints(),
            attempts = attempts,
            completions = completions,
            familiar = emptySet(),
            snapshots = snapshots,
            nowMs = epoch(2026, 11, 22, 23),
            zone = utc,
        )

        assertEquals(3, report.studyDays)
        assertEquals(3, report.minutes) // 1 + 2 + 0 ...
        assertEquals(1, report.newWords)
        assertEquals(100.0, report.scoreFrom)
        assertEquals(149.0, report.scoreTo)
        assertEquals(180.0, report.passLine)
        assertEquals(7, report.dailyMinutes.size)
        assertEquals(listOf(1, 2, 0, 0, 0, 0, 0), report.dailyMinutes)
        assertEquals("https://echinese.app/share/weekly/2026-W47", report.shareUrl)
        assertEquals(3, report.level)
    }

    @Test
    fun 周初已掌握的词不算新学_没有快照时为零() {
        val attempts = listOf(
            // 上周就答对两次。
            attempt("a1", listOf("W-1"), epoch(2026, 11, 10, 9), true),
            attempt("a2", listOf("W-1"), epoch(2026, 11, 11, 9), true),
        )
        val report = buildWeeklyReport(
            week = "2026-W47",
            goal = Goal(level = 3),
            level = testLevel(),
            points = testPoints(),
            attempts = attempts,
            completions = emptyList(),
            familiar = emptySet(),
            snapshots = emptyMap(),
            nowMs = epoch(2026, 11, 22, 23),
            zone = utc,
        )

        assertEquals(0, report.newWords)
        assertEquals(0, report.studyDays)
        assertEquals(0.0, report.scoreFrom)
        assertEquals(0.0, report.scoreTo)
        assertEquals(7, report.dailyMinutes.size)
    }

    @Test
    fun 周报基线取周一前一天的快照_周一当天的快照只算周末() {
        // 2026-W48 是 11-23（周一）到 11-29（周日）；11-22 是周一前一天。
        val snapshots = mapOf(
            "2026-11-22" to ScoreEstimate(level = 3, total = 100.0, totalMax = 300.0),
            "2026-11-23" to ScoreEstimate(level = 3, total = 120.0, totalMax = 300.0),
        )
        val report = buildWeeklyReport(
            week = "2026-W48",
            goal = Goal(level = 3),
            level = testLevel(),
            points = testPoints(),
            attempts = emptyList(),
            completions = emptyList(),
            familiar = emptySet(),
            snapshots = snapshots,
            nowMs = epoch(2026, 11, 23, 21),
            zone = utc,
        )

        assertEquals(100.0, report.scoreFrom)
        assertEquals(120.0, report.scoreTo)
    }

    @Test
    fun 没有前一天快照时周报基线退回周一() {
        val snapshots = mapOf(
            "2026-11-23" to ScoreEstimate(level = 3, total = 120.0, totalMax = 300.0),
            "2026-11-25" to ScoreEstimate(level = 3, total = 135.0, totalMax = 300.0),
        )
        val report = buildWeeklyReport(
            week = "2026-W48",
            goal = Goal(level = 3),
            level = testLevel(),
            points = testPoints(),
            attempts = emptyList(),
            completions = emptyList(),
            familiar = emptySet(),
            snapshots = snapshots,
            nowMs = epoch(2026, 11, 23, 21),
            zone = utc,
        )

        assertEquals(120.0, report.scoreFrom)
        assertEquals(135.0, report.scoreTo)
    }
}
