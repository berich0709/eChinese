package com.echinese.core.data.learning

import com.echinese.core.model.learning.EventContext
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.score.ScoreResult
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 本机掌握度：答对 / 答错、跨天加成、上下夹紧、只算有判分的 answer 事件。 */
class LocalMasteryTest {
    @Test
    fun 每个知识点从零开始答对加四分之一并夹紧到一() {
        val now = epoch(2026, 3, 10, 12)
        val events = List(5) { index -> answer("c$index", now, correct = true, knowledge = listOf("word:你好")) }

        val mastery = computeMastery(events, TimeZone.UTC)

        // 同一天答对 4 次到 1.0；第 5 次仍停在 1.0。
        assertEquals(1f, mastery["word:你好"])
    }

    @Test
    fun 跨天答对加得更多同一天不重复加成() {
        val day1 = epoch(2026, 3, 10, 9)
        val day1Later = epoch(2026, 3, 10, 18)
        val day2 = epoch(2026, 3, 11, 9)

        val sameDay = computeMastery(
            listOf(
                answer("d1a", day1, correct = true, knowledge = listOf("word:茶")),
                answer("d1b", day1Later, correct = true, knowledge = listOf("word:茶")),
            ),
            TimeZone.UTC,
        )
        assertEquals(0.5f, sameDay["word:茶"])

        val acrossDay = computeMastery(
            listOf(
                answer("d1", day1, correct = true, knowledge = listOf("word:茶")),
                answer("d2", day2, correct = true, knowledge = listOf("word:茶")),
            ),
            TimeZone.UTC,
        )
        assertEquals(0.6f, acrossDay["word:茶"])
    }

    @Test
    fun 答错减五分之一并夹紧到零() {
        val now = epoch(2026, 3, 10, 12)
        val events = listOf(
            answer("right", now, correct = true, knowledge = listOf("word:水")),
            answer("wrong-1", now + 1, correct = false, knowledge = listOf("word:水")),
            answer("wrong-2", now + 2, correct = false, knowledge = listOf("word:水")),
            answer("wrong-3", now + 3, correct = false, knowledge = listOf("word:水")),
        )

        val mastery = computeMastery(events, TimeZone.UTC)

        // 0.25 → 0.05 → 0 → 0，不会变成负数。
        assertEquals(0f, mastery["word:水"])
    }

    @Test
    fun 只看answer且有判分的事件() {
        val now = epoch(2026, 3, 10, 12)
        val events = listOf(
            answer("complete", now, correct = true, knowledge = listOf("word:忽略")),
            answer("pending", now, correct = null, knowledge = listOf("word:待出分")),
            answer("ungraded", now, correct = null, knowledge = listOf("word:不判分")),
            answer("graded", now, correct = true, knowledge = listOf("word:算分")),
        ).mapIndexed { index, event ->
            when (index) {
                0 -> event.copy(kind = "complete")
                1 -> event.copy(result = ScoreResult.Pending(com.echinese.core.model.score.Grader.Remote))
                2 -> event.copy(result = ScoreResult.Ungraded)
                else -> event
            }
        }

        val mastery = computeMastery(events, TimeZone.UTC)

        assertEquals(setOf("word:算分"), mastery.keys)
        assertEquals(0.25f, mastery["word:算分"])
    }

    @Test
    fun 同一道题的多个知识点分别累计() {
        val now = epoch(2026, 3, 10, 12)
        val events = listOf(
            answer("a", now, correct = true, knowledge = listOf("word:苹果", "word:香蕉")),
            answer("b", now + 1, correct = false, knowledge = listOf("word:香蕉", "grammar:把字句")),
        )

        val mastery = computeMastery(events, TimeZone.UTC)

        assertEquals(0.25f, mastery["word:苹果"])
        assertEquals(0.05f, mastery.getValue("word:香蕉"), 0.0001f)
        // 只答错过一次的知识点也留在表里（0），后面会被当成薄弱点。
        assertEquals(0f, mastery["grammar:把字句"])
    }

    @Test
    fun 跨天按设备时区的日历日判断() {
        val jakarta = TimeZone.of("Asia/Jakarta") // UTC+7，无夏令时
        val lateNight = epoch(2026, 1, 1, 23, 30, jakarta)
        val afterMidnight = epoch(2026, 1, 2, 0, 30, jakarta)
        val events = listOf(
            answer("before", lateNight, correct = true, knowledge = listOf("word:晚安")),
            answer("after", afterMidnight, correct = true, knowledge = listOf("word:晚安")),
        )

        // 雅加达跨了两个日历日：0.25 + 0.35。
        assertEquals(0.6f, computeMastery(events, jakarta)["word:晚安"])
        // 同一时刻按 UTC 还是同一天：0.25 + 0.25。
        assertEquals(0.5f, computeMastery(events, TimeZone.UTC)["word:晚安"])
    }

    private fun answer(
        id: String,
        atMs: Long,
        correct: Boolean?,
        knowledge: List<String>,
    ): LearningEvent = LearningEvent(
        id = id,
        atMs = atMs,
        kind = "answer",
        context = EventContext("lesson", "ls-1"),
        itemId = "q-$id",
        knowledge = knowledge,
        result = correct?.let { ScoreResult.Graded(score = if (it) 1.0 else 0.0) },
    )

    private fun epoch(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int = 0,
        zone: TimeZone = TimeZone.UTC,
    ): Long = LocalDateTime(year, month, day, hour, minute).toInstant(zone).toEpochMilliseconds()

    @Test
    fun 没有事件时为空表() {
        assertTrue(computeMastery(emptyList(), TimeZone.UTC).isEmpty())
    }
}
