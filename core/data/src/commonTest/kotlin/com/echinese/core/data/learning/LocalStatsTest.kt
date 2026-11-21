package com.echinese.core.data.learning

import com.echinese.core.model.learning.EventContext
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.learning.ProgressSnapshot
import com.echinese.core.model.score.ScoreResult
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals

/** 本机学习统计：XP、今日分钟、连续天数、时区边界、课程过滤、已学词数。 */
class LocalStatsTest {
    private val base = ProgressSnapshot(
        courseId = "hsk1",
        xpTotal = 100,
        xpToday = 30,
        streakDays = 0,
        dailyGoalMinutes = 15,
        minutesToday = 6,
        reviewDue = 3,
        completion = 0.5f,
        wordsMastered = 7,
        studyMinutesTotal = 600,
        mastery = mapOf("vocab" to 0.5f),
    )

    @Test
    fun XP与学习分钟按事件汇总() {
        val now = epoch(2026, 3, 10, 12)
        val events = listOf(
            event(id = "today-complete", atMs = epoch(2026, 3, 10, 9), kind = "complete", xp = 30, durationMs = 65_000),
            event(id = "yesterday-complete", atMs = epoch(2026, 3, 9, 9), kind = "complete", xp = 20, durationMs = 10_000),
            event(id = "today-answer", atMs = epoch(2026, 3, 10, 10), kind = "answer", durationMs = 61_000),
        )

        val stats = computeStats(events, now, TimeZone.UTC, base)

        // XP：base + 全部 complete；今日只算今天的 complete（base.xpToday 不叠加）。
        assertEquals(150, stats.xpTotal)
        assertEquals(30, stats.xpToday)
        // 今天 65s + 61s = 126s → 3 分钟；累计 65+10+61 = 136s → 3 分钟。
        assertEquals(3, stats.minutesToday)
        assertEquals(603, stats.studyMinutesTotal)
        // 其他字段沿用 base。
        assertEquals(15, stats.dailyGoalMinutes)
        assertEquals(3, stats.reviewDue)
        assertEquals(0.5f, stats.completion)
        assertEquals(mapOf("vocab" to 0.5f), stats.mastery)
    }

    @Test
    fun 只统计本课程与没有课程的事件() {
        val now = epoch(2026, 3, 10, 12)
        val events = listOf(
            event(id = "mine", atMs = now, kind = "complete", xp = 10, courseId = "hsk1"),
            event(id = "other", atMs = now, kind = "complete", xp = 100, courseId = "hsk2"),
            event(id = "global", atMs = now, kind = "complete", xp = 1_000, courseId = null),
            event(
                id = "other-correct",
                atMs = now,
                kind = "answer",
                courseId = "hsk2",
                correct = true,
                knowledge = listOf("word:面条"),
            ),
        )

        val stats = computeStats(events, now, TimeZone.UTC, base)

        // 本课程 10 + 没有 courseId 的 1000 都算；别的课程 100 不算。
        assertEquals(1_110, stats.xpTotal)
        assertEquals(1_010, stats.xpToday)
        assertEquals(7, stats.wordsMastered)
    }

    @Test
    fun 连续天数从今天或昨天往前数且遇断档停止() {
        val now = epoch(2026, 3, 10, 12)
        fun complete(id: String, dayOffset: Long) =
            event(id = id, atMs = now - dayOffset * DAY_MS, kind = "complete", xp = 10)

        // 今天、昨天、前天 → 3 天；大前天缺了不算。
        val latest = computeStats(listOf(complete("d0", 0), complete("d1", 1), complete("d2", 2), complete("d4", 4)), now, TimeZone.UTC, base)
        assertEquals(3, latest.streakDays)

        // 今天还没学：从昨天往前数，仍然是 2 天。
        val notToday = computeStats(listOf(complete("d1", 1), complete("d2", 2)), now, TimeZone.UTC, base)
        assertEquals(2, notToday.streakDays)

        // 昨天断档：今天学过也只有 1 天。
        val broken = computeStats(listOf(complete("d0", 0), complete("d2", 2)), now, TimeZone.UTC, base)
        assertEquals(1, broken.streakDays)

        // 今天和昨天都没学 → 0。
        val none = computeStats(listOf(complete("d3", 3)), now, TimeZone.UTC, base)
        assertEquals(0, none.streakDays)

        // 与 base 取较大值。
        val keepBase = computeStats(emptyList(), now, TimeZone.UTC, base.copy(streakDays = 12))
        assertEquals(12, keepBase.streakDays)
    }

    @Test
    fun 时区边界按设备时区的日历日算今天() {
        val jakarta = TimeZone.of("Asia/Jakarta") // UTC+7，无夏令时
        // 雅加达 2026-01-01 23:30 = UTC 16:30；雅加达 2026-01-02 00:30 = UTC 17:30。
        val lateNight = epoch(2026, 1, 1, 23, 30, jakarta)
        val afterMidnight = epoch(2026, 1, 2, 0, 30, jakarta)
        val events = listOf(
            event(id = "before-midnight", atMs = lateNight, kind = "complete", xp = 10),
            event(id = "after-midnight", atMs = afterMidnight, kind = "complete", xp = 20),
        )

        // 23:30 时「今天」还是 1 月 1 日：只算 10 XP。
        val before = computeStats(events, lateNight, jakarta, base)
        assertEquals(10, before.xpToday)
        assertEquals(1, before.streakDays)

        // 过了零点「今天」变成 1 月 2 日：今日 20 XP，连续天数跨成 2 天。
        val after = computeStats(events, afterMidnight, jakarta, base)
        assertEquals(20, after.xpToday)
        assertEquals(2, after.streakDays)

        // 同样的时刻按 UTC 算还是 1 月 1 日：两条都算今天（证明用的是设备时区，不是固定 UTC）。
        val utc = computeStats(events, lateNight, TimeZone.UTC, base)
        assertEquals(30, utc.xpToday)
    }

    @Test
    fun 已学词数只算答对过的word标签且去重() {
        val now = epoch(2026, 3, 10, 12)
        val events = listOf(
            event(
                id = "correct-1",
                atMs = now,
                kind = "answer",
                correct = true,
                knowledge = listOf("word:茶", "word:米饭", "grammar:量词"),
            ),
            event(id = "correct-2", atMs = now, kind = "answer", correct = true, knowledge = listOf("word:茶")),
            event(id = "wrong", atMs = now, kind = "answer", correct = false, knowledge = listOf("word:咖啡")),
            event(id = "other-course", atMs = now, kind = "answer", courseId = "hsk2", correct = true, knowledge = listOf("word:面条")),
        )

        val stats = computeStats(events, now, TimeZone.UTC, base)

        // 只有茶、米饭；错题和别的课程不算。
        assertEquals(9, stats.wordsMastered)
    }

    @Test
    fun extra里的数字与字符串XP都能读() {
        val now = epoch(2026, 3, 10, 12)
        val numeric = LearningEvent(
            id = "numeric",
            atMs = now,
            kind = "complete",
            context = EventContext("lesson", "ls-1", "hsk1"),
            extra = buildJsonObject { put("xp", 12) },
        )
        val text = LearningEvent(
            id = "text",
            atMs = now,
            kind = "complete",
            context = EventContext("lesson", "ls-1", "hsk1"),
            extra = buildJsonObject { put("xp", "8") },
        )

        val stats = computeStats(listOf(numeric, text), now, TimeZone.UTC, base)

        assertEquals(120, stats.xpTotal)
        assertEquals(20, stats.xpToday)
    }

    @Test
    fun 错题取每题最后一次结果_后来答对就移出() {
        val events = listOf(
            event("a1", 1, "answer", correct = false).copy(itemId = "q1"),
            event("a2", 2, "answer", correct = false).copy(itemId = "q2"),
            event("a3", 3, "answer", correct = true).copy(itemId = "q1"),
            event("a4", 4, "answer", correct = false).copy(itemId = "q3"),
            event("a5", 5, "answer", correct = null).copy(itemId = "q4"),
            event("c1", 6, "complete", xp = 10).copy(itemId = "q5"),
        )
        assertEquals(listOf("q3", "q2"), localWrongItems(events).map { it.itemId })
    }

    private fun event(
        id: String,
        atMs: Long,
        kind: String,
        courseId: String? = "hsk1",
        xp: Int? = null,
        durationMs: Long? = null,
        correct: Boolean? = null,
        knowledge: List<String> = emptyList(),
    ): LearningEvent = LearningEvent(
        id = id,
        atMs = atMs,
        kind = kind,
        context = EventContext("lesson", "ls-1", courseId),
        durationMs = durationMs,
        knowledge = knowledge,
        result = correct?.let { ScoreResult.Graded(score = if (it) 1.0 else 0.0) },
        // LessonSession 写的是字符串；数字形式也一起覆盖。
        extra = xp?.let { buildJsonObject { put("xp", it.toString()) } },
    )

    private fun epoch(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0, zone: TimeZone = TimeZone.UTC): Long =
        LocalDateTime(year, month, day, hour, minute).toInstant(zone).toEpochMilliseconds()

    private companion object {
        const val DAY_MS = 24 * 60 * 60 * 1000L
    }
}
