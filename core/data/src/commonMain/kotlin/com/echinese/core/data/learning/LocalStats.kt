package com.echinese.core.data.learning

import com.echinese.core.model.learning.ItemRef
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.learning.ProgressSnapshot
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.platform.api.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlin.time.Instant

/*
 * 本机学习统计：XP、今日学习分钟、连续天数、已学词数、累计学习时长都从 learning_event 现算。
 * 日期按设备时区的日历日（印尼横跨多个时区，不能用 UTC 固定偏移）；当前时间由调用方传入。
 */

private const val MS_PER_MINUTE = 60_000L
private const val KIND_COMPLETE = "complete"
private const val KIND_ANSWER = "answer"
private const val EXTRA_XP = "xp"
private const val WORD_TAG_PREFIX = "word:"

/** 默认时钟只用于没有平台服务的单测 / 预览；生产环境由壳注入。 */
internal fun defaultStatsClock(): Clock =
    Clock { kotlin.time.Clock.System.now().toEpochMilliseconds() }

/**
 * 从本机事件算出学习快照：
 * - xpTotal / xpToday：complete 事件 extra.xp（今天只累加今天的）；
 * - minutesToday：今天全部事件的 durationMs 向上取整到分钟；studyMinutesTotal 在此基础上加 base；
 * - streakDays：从今天（今天还没学则从昨天）往前数，每天至少 1 条 complete 才算连续；
 * - wordsMastered：答对过的事件里不同 `word:` 标签的个数；
 * - 只统计 context.courseId 等于本课程或为空的事件，其余字段沿用 [base]。
 */
fun computeStats(
    events: List<LearningEvent>,
    now: Long,
    zone: TimeZone,
    base: ProgressSnapshot,
): ProgressSnapshot {
    val today = localDateOf(now, zone)
    val scoped = events.filter { event ->
        val courseId = event.context.courseId
        courseId.isNullOrBlank() || courseId == base.courseId
    }

    var xpTotalFromEvents = 0
    var xpToday = 0
    var todayMs = 0L
    var totalMs = 0L
    val completeDays = mutableSetOf<LocalDate>()
    val wordTags = mutableSetOf<String>()

    scoped.forEach { event ->
        val day = localDateOf(event.atMs, zone)
        val durationMs = (event.durationMs ?: 0L).coerceAtLeast(0L)
        totalMs += durationMs
        if (day == today) todayMs += durationMs

        if (event.kind == KIND_COMPLETE) {
            completeDays += day
            val xp = event.extra?.intField(EXTRA_XP) ?: 0
            xpTotalFromEvents += xp
            if (day == today) xpToday += xp
        }

        if ((event.result as? ScoreResult.Graded)?.correct == true) {
            event.knowledge.filterTo(wordTags) { it.startsWith(WORD_TAG_PREFIX) }
        }
    }

    return base.copy(
        xpTotal = base.xpTotal + xpTotalFromEvents,
        xpToday = xpToday,
        minutesToday = minutesRoundedUp(todayMs),
        studyMinutesTotal = base.studyMinutesTotal + minutesRoundedUp(totalMs),
        streakDays = maxOf(base.streakDays, streakLength(completeDays, today)),
        wordsMastered = base.wordsMastered + wordTags.size,
    )
}

internal fun localDateOf(epochMs: Long, zone: TimeZone): LocalDate =
    Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(zone).date

/** 不足一分钟按一分钟算（学了几十秒也要显示成 1 分钟）。 */
private fun minutesRoundedUp(durationMs: Long): Int =
    ((durationMs + MS_PER_MINUTE - 1) / MS_PER_MINUTE).toInt()

/** 从今天（今天没学则从昨天）往前数连续有 complete 的天数。 */
private fun streakLength(completeDays: Set<LocalDate>, today: LocalDate): Int {
    var day = if (today in completeDays) today else today.minus(1, DateTimeUnit.DAY)
    var streak = 0
    while (day in completeDays) {
        streak += 1
        day = day.minus(1, DateTimeUnit.DAY)
    }
    return streak
}

/** extra 里的数值字段可能是数字也可能是字符串（LessonSession 写的是字符串），两种都认。 */
private fun JsonObject.intField(key: String): Int? =
    (this[key] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()

/**
 * 本机错题：作答事件里按题目编号取最后一次判分结果，最后一次答错的算错题（之后答对就移出）。
 * 顺序按最近一次答错的时间从新到旧；没有题目编号或没有判分的事件忽略。
 */
fun localWrongItems(events: List<LearningEvent>): List<ItemRef> {
    val last = LinkedHashMap<String, LearningEvent>()
    events.filter { it.kind == KIND_ANSWER && it.itemId != null && it.result is ScoreResult.Graded }
        .sortedBy { it.atMs }
        .forEach { last[it.itemId!!] = it }
    return last.values
        .filter { (it.result as ScoreResult.Graded).correct.not() }
        .sortedByDescending { it.atMs }
        .map { ItemRef(it.itemId!!, it.itemVersion, it.knowledge) }
}
