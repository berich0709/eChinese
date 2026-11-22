package com.echinese.core.data.study

import com.echinese.core.data.api.CourseRepositoryV2
import com.echinese.core.data.api.DemoDataTools
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.model.EJson
import com.echinese.core.model.v2.Attempt
import com.echinese.core.model.v2.AttemptContext
import com.echinese.core.model.v2.AttemptSource
import com.echinese.core.model.v2.CourseLesson
import com.echinese.core.model.v2.CourseOutline
import com.echinese.core.model.v2.Coverage
import com.echinese.core.model.v2.CoverageCount
import com.echinese.core.model.v2.Goal
import com.echinese.core.model.v2.Item
import com.echinese.core.model.v2.LessonProgress
import com.echinese.core.model.v2.LessonState
import com.echinese.core.model.v2.PaperResult
import com.echinese.core.model.v2.ScoreEstimate
import com.echinese.core.model.v2.SectionKind
import com.echinese.core.model.v2.SyllabusLevel
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.flow.first
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlin.math.roundToInt

/*
 * Q-01 演示数据：一键载入「已学 3 周」，或清空回到新用户。
 *
 * 写入全部走 [StudyStore]（作答表 + kv），不依赖界面；日期按注入的 [zone] 算日历日，
 * 「今天」与时刻用注入的 [clock]，所以单测可以用固定的时钟与时区复现同一份数据。
 *
 * 数据口径（docs/tasks/Q-01.md）：
 * - 过去 21 天里 17 天有学习，最近 6 天连续；
 * - 第 1–3 课 5 个环节全部完成，第 4 课完成课文与生词；
 * - 每个学习日写真实题 id / 考点 id 的 Attempt，全天 9–13 分钟；15 道有判分结果的题里 11 道答对（73%）；
 * - 每天一份预计分数快照（96 → 当前估算），当前快照与 scoreEstimate() 用同一个纯函数算，保证一致；
 * - 收藏 5 个词；模考 mock-hsk3-1 两次成绩（14 天前 121、3 天前 138）。
 *
 * 演示内容的题 id 是 core/data/mock/v2 里的真实 id；内容升级后找不到的题会跳过，不影响其余数据。
 */

/** 演示用课程级别与试卷。 */
private const val DEMO_LEVEL = 3
private const val DEMO_COURSE_LESSON = "L-3-01"
private const val DEMO_MOCK_PAPER = "mock-hsk3-1"

/** 快照从多少分开始、覆盖过去多少天（含今天）。 */
private const val START_SCORE = 96.0
private const val SNAPSHOT_DAYS = 20

/** 收藏的 5 个词（真实考点 id）。 */
private val DEMO_FAVORITES = listOf("W-你好", "W-老师", "W-名字", "W-中国", "W-菜单")

/** 答错的题：第 1 课对话题 / 语法题，第 2、3 课小测听力。其余有判分的题答对。 */
private val WRONG_ITEMS = setOf("it-3-01-02", "it-3-01-06", "it-3-02-11", "it-3-03-11")

/**
 * 演示数据工具。
 *
 * @param store 学习记录存储（Db 或 Memory）
 * @param courses 课程仓库（取真实的课、题与考点）
 * @param syllabus 考纲仓库（算当前预计分数）
 */
class DemoSeed(
    private val store: StudyStore,
    private val courses: CourseRepositoryV2,
    private val syllabus: SyllabusRepository,
    private val clock: Clock = defaultStudyClock(),
    private val zone: TimeZone = TimeZone.currentSystemDefault(),
) : DemoDataTools {

    override suspend fun clearAll() {
        store.clear()
    }

    override suspend fun loadDemoHistory() {
        // 载入前先清空：重复载入不会叠加，也不会留下上一次的收藏 / 成绩。
        clearAll()

        val now = clock.nowMs()
        val today = localDateOf(now, zone)
        val level = tryOrNull { syllabus.levels() }?.firstOrNull { it.level == DEMO_LEVEL } ?: return
        val course = tryOrNull { courses.courseForLevel(DEMO_LEVEL) }
            ?: tryOrNull { courses.courses() }?.firstOrNull { it.level == DEMO_LEVEL }
            ?: return
        val outline = tryOrNull { courses.outline(course.id) } ?: return
        val items = loadItems()

        store.put(KEY_GOAL, EJson.encodeToString(Goal.serializer(), demoGoal(today)))

        val completedAt = LinkedHashMap<Pair<String, String>, Long>()
        val completions = mutableListOf<SectionCompletion>()
        DEMO_DAYS.forEachIndexed { index, plan ->
            val date = today.minus(plan.daysAgo, DateTimeUnit.DAY)
            val finish = sessionEnd(date, now)
            val start = sessionStart(finish, date, demoMinutes(plan.daysAgo), now)
            writeAttempts(plan, outline, items, start, finish, index)
            completedAt[plan.lessonId to plan.sectionKind] = finish
            completions += SectionCompletion(plan.lessonId, plan.sectionKind, finish)
        }
        saveSectionLog(store, completions)

        writeLessonProgress(completedAt)
        store.put(KEY_FAVORITES, encodeStrings(DEMO_FAVORITES))
        writePaperResults(today, level.totalMax.toDouble())
        writeScoreSnapshots(today, level, items)
    }

    // ── 目标 / 进度 ──

    private fun demoGoal(today: LocalDate): Goal = Goal(
        level = DEMO_LEVEL,
        examDate = today.plusDays(EXAM_DAYS).toString(),
        dailyMinutes = 15,
        startLessonId = DEMO_COURSE_LESSON,
    )

    private fun LocalDate.plusDays(days: Int): LocalDate = this.plus(days, DateTimeUnit.DAY)

    private fun writeLessonProgress(completedAt: Map<Pair<String, String>, Long>) {
        val stars = mapOf("L-3-01" to 3, "L-3-02" to 2, "L-3-03" to 2) // 小测 0.9 / 0.8 / 0.85
        for ((lessonId, star) in stars) {
            val doneAt = completedAt[lessonId to SectionKind.QUIZ] ?: continue
            saveLessonProgress(
                store,
                LessonProgress(
                    lessonId = lessonId,
                    sectionsDone = SectionKind.ALL,
                    stars = star,
                    state = LessonState.DONE,
                    completedAt = doneAt,
                ),
            )
        }
        // 第 4 课只学了课文与生词，还没做语法 / 练习 / 小测。
        val lesson4 = DEMO_DAYS.filter { it.lessonId == "L-3-04" }
        val sections = lesson4.map { it.sectionKind }
        val lastAt = lesson4.mapNotNull { completedAt[it.lessonId to it.sectionKind] }.maxOrNull()
        if (sections.isNotEmpty()) {
            saveLessonProgress(
                store,
                LessonProgress(
                    lessonId = "L-3-04",
                    sectionsDone = sections,
                    state = LessonState.IN_PROGRESS,
                    completedAt = lastAt?.takeIf { sections.size == SectionKind.ALL.size },
                ),
            )
        }
    }

    // ── 作答 ──

    private fun writeAttempts(
        plan: DemoDay,
        outline: CourseOutline,
        items: Map<String, Item>,
        start: Long,
        finish: Long,
        dayIndex: Int,
    ) {
        val graded = plan.gradedItemId?.let(items::get)
        val views = plan.viewItemIds.mapNotNull(items::get)
        val script = listOfNotNull(graded) + views
        if (script.isEmpty()) return
        val date = localDateString(start, zone)
        val totalMs = (finish - start).coerceAtLeast(1)
        val base = totalMs / script.size
        var at = start
        script.forEachIndexed { index, item ->
            val last = index == script.lastIndex
            val duration = if (last) finish - at else base
            val correct = if (item.id == graded?.id) item.id !in WRONG_ITEMS else null
            store.put(
                Attempt(
                    id = "demo-$date-${dayIndex.toString().padStart(2, '0')}-$index",
                    atMs = at,
                    itemId = item.id,
                    itemVersion = item.version,
                    pointIds = item.allPointIds,
                    correct = correct,
                    durationMs = duration.coerceAtLeast(1),
                    context = AttemptContext(
                        source = AttemptSource.LESSON,
                        id = plan.lessonId,
                        courseId = outline.id,
                        sectionKind = plan.sectionKind,
                    ),
                ),
            )
            at += duration
        }
    }

    private suspend fun loadItems(): Map<String, Item> {
        val lessonIds = DEMO_DAYS.map { it.lessonId }.distinct()
        val lessons: Map<String, CourseLesson> = lessonIds.associateWith { lessonId ->
            tryOrNull { courses.lesson(lessonId) } ?: CourseLesson(id = lessonId)
        }
        return lessons.values
            .flatMap { lesson -> lesson.sections.flatMap { it.items } }
            .associateBy { it.id }
    }

    // ── 模考成绩 / 预计分数快照 ──

    private fun writePaperResults(today: LocalDate, totalMax: Double) {
        val old = paperResult(
            total = 121.0,
            listening = 44.0,
            reading = 42.0,
            writing = 35.0,
            atMs = atLocalMinute(today.minus(14, DateTimeUnit.DAY), 20 * 60),
            weak = listOf("G-3-量词-01", "W-菜单", "W-服务员"),
            totalMax = totalMax,
        )
        val recent = paperResult(
            total = 138.0,
            listening = 49.0,
            reading = 47.0,
            writing = 42.0,
            atMs = atLocalMinute(today.minus(3, DateTimeUnit.DAY), 20 * 60),
            weak = listOf("G-3-量词-01", "W-结账", "C-钱"),
            totalMax = totalMax,
        )
        savePaperResult(store, DEMO_MOCK_PAPER, old)
        savePaperResult(store, DEMO_MOCK_PAPER, recent)
    }

    private fun paperResult(
        total: Double,
        listening: Double,
        reading: Double,
        writing: Double,
        atMs: Long,
        weak: List<String>,
        totalMax: Double,
    ): PaperResult = PaperResult(
        paperId = DEMO_MOCK_PAPER,
        total = total,
        totalMax = totalMax,
        parts = linkedMapOf("listening" to listening, "reading" to reading, "writing" to writing),
        atMs = atMs,
        isEstimate = true,
        weakPointIds = weak,
    )

    /**
     * 每天一份预计分数快照。今天用 [computeScoreEstimate] 的真值（与 scoreEstimate() 同一条公式），
     * 过去 20 天从 96 线性升到今天；分项分与题型正确率按同一比例缩放。
     */
    private suspend fun writeScoreSnapshots(
        today: LocalDate,
        level: SyllabusLevel,
        items: Map<String, Item>,
    ) {
        val attempts = store.all()
        val points = (1..DEMO_LEVEL)
            .flatMap { value -> tryOrNull { syllabus.points(value).first() }.orEmpty() }
            .distinctBy { it.id }
        val qtypeOfItem = attempts
            .filter { it.correct != null }
            .map { it.itemId }
            .distinct()
            .mapNotNull(items::get)
            .associate { it.id to it.qtypeId }
        val estimate = computeScoreEstimate(
            level = level,
            points = points,
            states = knowledgeStates(attempts, emptySet(), clock.nowMs()),
            attempts = attempts,
            qtypeOfItem = qtypeOfItem,
            at = today.toString(),
        )
        saveScoreSnapshot(store, estimate)
        for (daysAgo in SNAPSHOT_DAYS downTo 1) {
            val ratio = (SNAPSHOT_DAYS - daysAgo).toDouble() / SNAPSHOT_DAYS
            val snapshot = interpolatedSnapshot(estimate, today.minus(daysAgo, DateTimeUnit.DAY), ratio)
            saveScoreSnapshot(store, snapshot)
        }
    }

    private fun interpolatedSnapshot(template: ScoreEstimate, date: LocalDate, ratio: Double): ScoreEstimate {
        val total = START_SCORE + (template.total - START_SCORE) * ratio
        val scale = if (template.total <= 0.0) 0.0 else total / template.total
        return template.copy(
            total = roundTenth(total),
            parts = template.parts.mapValues { (_, value) -> roundTenth(value * scale) },
            qtypes = template.qtypes.map { it.copy(rate = it.rate * scale) },
            coverage = Coverage(
                words = scaledCount(template.coverage.words, ratio),
                grammar = scaledCount(template.coverage.grammar, ratio),
                chars = scaledCount(template.coverage.chars, ratio),
            ),
            suggestion = template.suggestion?.let { it.copy(expectedGain = roundTenth(it.expectedGain * scale)) },
            at = date.toString(),
        )
    }

    private fun scaledCount(count: CoverageCount, ratio: Double): CoverageCount = count.copy(
        mastered = (count.mastered * ratio).roundToInt().coerceAtMost(count.total),
    )

    private fun roundTenth(value: Double): Double = (value * 10).roundToInt() / 10.0

    // ── 时间 ──

    /** 当天学习时段结束：默认 21:00；今天不晚于「现在 − 1 分钟」，避免写入未来时间。 */
    private fun sessionEnd(date: LocalDate, now: Long): Long {
        val at21 = atLocalMinute(date, 21 * 60)
        return if (date == localDateOf(now, zone)) minOf(at21, now - 60_000L) else at21
    }

    /** 学习时段开始：结束时间往前推 [minutes] 分钟；时钟很早时兜底不跨过当地零点。 */
    private fun sessionStart(end: Long, date: LocalDate, minutes: Int, now: Long): Long {
        val dayStart = date.atStartOfDayIn(zone).toEpochMilliseconds()
        val span = minutes * 60_000L
        val flooredEnd = maxOf(end, dayStart + span + 60_000L)
        return maxOf(dayStart + 60_000L, minOf(flooredEnd, now - 60_000L) - span)
    }

    private fun demoMinutes(daysAgo: Int): Int = 9 + (SNAPSHOT_DAYS - daysAgo) / 5

    private fun atLocalMinute(date: LocalDate, minuteOfDay: Int): Long =
        LocalDateTime(date, LocalTime(minuteOfDay / 60, minuteOfDay % 60)).toInstant(zone).toEpochMilliseconds()

    private companion object {
        const val EXAM_DAYS = 111
    }
}

/** 一天的学习安排：完成哪个环节、哪道题有判分结果、哪些题只是查看。 */
private data class DemoDay(
    val daysAgo: Int,
    val lessonId: String,
    val sectionKind: String,
    val gradedItemId: String?,
    val viewItemIds: List<String>,
)

/**
 * 17 个学习日（最近 6 天连续）：第 1–3 课各 5 个环节，第 4 课课文 / 生词。
 * 有判分结果的题分布在第 1–3 课每个环节各一道，其余为查看类 Attempt（correct = null，不计正确率）。
 */
private val DEMO_DAYS = listOf(
    DemoDay(20, "L-3-01", SectionKind.DIALOGUE, "it-3-01-02", listOf("it-3-01-01", "it-3-01-03")),
    DemoDay(18, "L-3-01", SectionKind.WORDS, "it-3-01-04", listOf("it-3-01-03", "it-3-01-05", "it-3-01-01")),
    DemoDay(17, "L-3-01", SectionKind.GRAMMAR, "it-3-01-06", listOf("it-3-01-07", "it-3-01-04", "it-3-01-05")),
    DemoDay(16, "L-3-01", SectionKind.PRACTICE, "it-3-01-08", listOf("it-3-01-09", "it-3-01-06", "it-3-01-03")),
    DemoDay(15, "L-3-01", SectionKind.QUIZ, "it-3-01-10", listOf("it-3-01-11", "it-3-01-12", "it-3-01-01")),
    DemoDay(13, "L-3-02", SectionKind.DIALOGUE, "it-3-02-02", listOf("it-3-02-01", "it-3-01-02", "it-3-01-03")),
    DemoDay(11, "L-3-02", SectionKind.WORDS, "it-3-02-04", listOf("it-3-02-03", "it-3-02-05", "it-3-01-04")),
    DemoDay(10, "L-3-02", SectionKind.GRAMMAR, "it-3-02-06", listOf("it-3-02-07", "it-3-01-06", "it-3-02-04")),
    DemoDay(9, "L-3-02", SectionKind.PRACTICE, "it-3-02-09", listOf("it-3-02-08", "it-3-01-08", "it-3-02-03")),
    DemoDay(8, "L-3-02", SectionKind.QUIZ, "it-3-02-11", listOf("it-3-02-10", "it-3-02-12", "it-3-02-04")),
    DemoDay(6, "L-3-03", SectionKind.DIALOGUE, "it-3-03-02", listOf("it-3-03-01", "it-3-02-02", "it-3-02-03")),
    DemoDay(5, "L-3-03", SectionKind.WORDS, "it-3-03-04", listOf("it-3-03-03", "it-3-03-05", "it-3-03-02")),
    DemoDay(4, "L-3-03", SectionKind.GRAMMAR, "it-3-03-06", listOf("it-3-03-07", "it-3-02-06", "it-3-03-03")),
    DemoDay(3, "L-3-03", SectionKind.PRACTICE, "it-3-03-08", listOf("it-3-03-09", "it-3-01-08", "it-3-03-05")),
    DemoDay(2, "L-3-03", SectionKind.QUIZ, "it-3-03-11", listOf("it-3-03-10", "it-3-03-12", "it-3-03-04")),
    DemoDay(1, "L-3-04", SectionKind.DIALOGUE, null, listOf("it-3-04-01", "it-3-04-02", "it-3-03-08")),
    DemoDay(0, "L-3-04", SectionKind.WORDS, null, listOf("it-3-04-03", "it-3-04-04", "it-3-04-05", "it-3-04-06")),
)
