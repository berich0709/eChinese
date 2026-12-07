package com.echinese.shell

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.data.content.CachedCourseRepository
import com.echinese.core.data.content.CachedSyllabusRepository
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.data.db.createDatabase
import com.echinese.core.data.study.DbStudyStore
import com.echinese.core.data.study.StudyStore
import com.echinese.core.data.study.computeScoreEstimate
import com.echinese.core.data.study.knowledgeStates
import com.echinese.core.model.EJson
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.Item
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.AttemptContext
import com.echinese.core.model.study.AttemptSource
import com.echinese.core.model.study.Coverage
import com.echinese.core.model.study.CoverageCount
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.syllabus.SyllabusLevel
import com.echinese.core.platform.api.Clock
import com.echinese.core.platform.api.PlatformServices
import kotlinx.coroutines.CancellationException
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
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlin.math.roundToInt
import kotlin.time.Instant

/**
 * 整机截图测试的演示学习记录夹具（Q-01 的 DemoSeed 在 Z-3 后只剩测试使用，AU-4 挪到测试源集）。
 * 数据按登录账号 [DEMO_STUDY_OWNER] 写入：截图测试随后用同一个 userId 登录，才看得到这份进度。
 */
internal const val DEMO_STUDY_OWNER = "u-demo"

internal suspend fun seedDemoStudyHistory(driver: JdbcSqliteDriver, platform: PlatformServices) {
    val db = createDatabase(driver)
    val content = MockContentApi()
    DemoSeed(
        store = DbStudyStore(db, owner = { DEMO_STUDY_OWNER }),
        courses = CachedCourseRepository(content, db),
        syllabus = CachedSyllabusRepository(content, db),
        clock = platform.clock,
    ).loadDemoHistory()
}

/*
 * Q-01 演示数据：一键载入「已学 3 周」，或清空回到新用户。
 *
 * 写入全部走 [StudyStore]（作答表 + kv），不依赖界面；日期按注入的 [zone] 算日历日，
 * 「今天」与时刻用注入的 [clock]，所以单测可以用固定的时钟与时区复现同一份数据。
 *
 * 数据口径（docs/tasks/Q-01.md、Q-06.md）：
 * - 过去 21 天里 17 天有学习，最近 6 天连续；
 * - 第 1–3 课 5 个环节全部完成，第 4 课完成课文与生词；
 * - 每次学习先复习几道已学过的题，再做当天环节的题：每次 3–17 道有判分结果的题，正确率先 75%、再 80%、最后约 83% 缓慢上升；全天 9–13 分钟；
 * - 每天一份预计分数快照（3 周前 95 → 当前估算 140–150）；当前快照与 scoreEstimate() 用同一个纯函数算，保证一致；
 * - 收藏 5 个词；模考 mock-hsk3-1 两次成绩（14 天前 121、3 天前 138）。
 *
 * 演示内容的题 id 是 core/data/mock/repos 里的真实 id；内容升级后找不到的题会跳过，不影响其余数据。
 */

/** 演示用课程级别与试卷。 */
private const val DEMO_LEVEL = 3
private const val DEMO_COURSE_LESSON = "L-3-01"
private const val DEMO_MOCK_PAPER = "mock-hsk3-1"

/** 快照从多少分开始、覆盖过去多少天（含今天）。 */
private const val START_SCORE = 95.0
private const val SNAPSHOT_DAYS = 20

/** 每天先复习几道已学过的题（从已学环节的判分题里轮换）。 */
private const val REVIEW_PER_DAY = 14

/**
 * 收藏的 5 个词（真实考点 id）。
 * 演示目标是 HSK 3，收藏页目前只取目标级别的考点再按收藏过滤，所以这里必须用 HSK 3 的词，
 * 否则「我的」页显示 5 个、收藏页却是空的（v0.3 真机走查发现）。
 */
private val DEMO_FAVORITES = listOf("W-结账", "W-便宜", "W-贵", "W-地铁", "W-辣")

/**
 * 演示数据工具。
 *
 * @param store 学习记录存储（Db 或 Memory）
 * @param courses 课程仓库（取真实的课、题与考点）
 * @param syllabus 考纲仓库（算当前预计分数）
 */
class DemoSeed(
    private val store: StudyStore,
    private val courses: CourseRepository,
    private val syllabus: SyllabusRepository,
    private val clock: Clock,
    private val zone: TimeZone = TimeZone.currentSystemDefault(),
) {

    suspend fun clearAll() {
        store.clear()
    }

    suspend fun loadDemoHistory() {
        // 载入前先清空：重复载入不会叠加，也不会留下上一次的收藏 / 成绩。
        clearAll()

        val now = clock.nowMs()
        val today = seededDateOf(now, zone)
        val level = attempt { syllabus.levels() }?.firstOrNull { it.level == DEMO_LEVEL } ?: return
        val course = attempt { courses.courseForLevel(DEMO_LEVEL) }
            ?: attempt { courses.courses() }?.firstOrNull { it.level == DEMO_LEVEL }
            ?: return
        val outline = attempt { courses.outline(course.id) } ?: return
        val lessons = loadLessons()

        store.put(KEY_GOAL, EJson.encodeToString(Goal.serializer(), demoGoal(today)))

        val completedAt = LinkedHashMap<Pair<String, String>, Long>()
        val completions = mutableListOf<SeedSectionCompletion>()
        // 已经学过的判分题：后面每天从这里抽几道复习，作答量接近真实「复习 + 新课」的节奏。
        val studied = mutableListOf<Item>()
        DEMO_DAYS.forEachIndexed { index, plan ->
            val date = today.minus(plan.daysAgo, DateTimeUnit.DAY)
            val finish = sessionEnd(date, now)
            val start = sessionStart(finish, date, demoMinutes(plan.daysAgo), now)
            val section = lessons[plan.lessonId]?.section(plan.sectionKind).orEmpty()
            writeAttempts(plan, reviewItems(studied, index), section, outline, start, finish, index)
            studied += section.filter { it.qtypeId != null }
            completedAt[plan.lessonId to plan.sectionKind] = finish
            completions += SeedSectionCompletion(plan.lessonId, plan.sectionKind, finish)
        }
        saveSectionLog(store, completions)

        writeLessonProgress(completedAt)
        store.put(KEY_FAVORITES, encodeStrings(DEMO_FAVORITES))
        writePaperResults(today, level.totalMax.toDouble())
        writeScoreSnapshots(today, level, lessons.values.allItems())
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
                    state = LessonStatus.DONE,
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
                    state = LessonStatus.IN_PROGRESS,
                    completedAt = lastAt?.takeIf { sections.size == SectionKind.ALL.size },
                ),
            )
        }
    }

    // ── 作答 ──

    /**
     * 一个学习日的作答：先 [review]（复习，来源 review），再当天环节的题（来源 lesson）。
     * 判分题按 [wrongEvery] 的节奏答错（正确率随天数上升），词卡 / 跟读等展示类 correct 为 null。
     */
    private fun writeAttempts(
        plan: DemoDay,
        review: List<Item>,
        section: List<Item>,
        outline: CourseOutline,
        start: Long,
        finish: Long,
        dayIndex: Int,
    ) {
        val script = review + section
        if (script.isEmpty()) return
        val date = seededDateOf(start, zone).toString()
        val totalMs = (finish - start).coerceAtLeast(1)
        val base = totalMs / script.size
        val everyWrong = wrongEvery(dayIndex)
        var at = start
        var sequence = 0
        script.forEachIndexed { index, item ->
            sequence += 1
            val fromReview = index < review.size
            val last = index == script.lastIndex
            val duration = if (last) finish - at else base
            store.put(
                Attempt(
                    id = "demo-$date-${dayIndex.toString().padStart(2, '0')}-$index",
                    atMs = at,
                    itemId = item.id,
                    itemVersion = item.version,
                    pointIds = item.allPointIds,
                    correct = if (item.qtypeId == null) null else sequence % everyWrong != 0,
                    durationMs = duration.coerceAtLeast(1),
                    context = AttemptContext(
                        source = if (fromReview) AttemptSource.REVIEW else AttemptSource.LESSON,
                        id = plan.lessonId,
                        courseId = outline.id,
                        sectionKind = if (fromReview) null else plan.sectionKind,
                    ),
                ),
            )
            at += duration
        }
    }

    /** 判错节奏：前 6 次学习每 4 题错 1（75%），之后每 5 题（80%），最后每 6 题（约 83%）。 */
    private fun wrongEvery(dayIndex: Int): Int = when {
        dayIndex < 6 -> 4
        dayIndex < 12 -> 5
        else -> 6
    }

    /** 当天的复习题：从已学环节的判分题里按天轮换，同一天不重复抽同一道题。 */
    private fun reviewItems(studied: List<Item>, dayIndex: Int): List<Item> {
        val pool = studied.distinctBy { it.id }
        if (pool.isEmpty()) return emptyList()
        val startIndex = dayIndex * REVIEW_PER_DAY
        return (0 until minOf(REVIEW_PER_DAY, pool.size)).map { pool[(startIndex + it) % pool.size] }
    }

    private suspend fun loadLessons(): Map<String, CourseLesson> =
        DEMO_DAYS.map { it.lessonId }.distinct().associateWith { lessonId ->
            attempt { courses.lesson(lessonId) } ?: CourseLesson(id = lessonId)
        }

    private fun CourseLesson.section(kind: String): List<Item> =
        sections.firstOrNull { it.kind == kind }?.items.orEmpty()

    private fun Collection<CourseLesson>.allItems(): Map<String, Item> =
        flatMap { lesson -> lesson.sections.flatMap { it.items } }.associateBy { it.id }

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
            .flatMap { value -> attempt { syllabus.points(value).first() }.orEmpty() }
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
        return if (date == seededDateOf(now, zone)) minOf(at21, now - 60_000L) else at21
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

/** 一天的学习安排：哪天学了哪一课的哪个环节（题从真实内容里取）。 */
private data class DemoDay(
    val daysAgo: Int,
    val lessonId: String,
    val sectionKind: String,
)

/**
 * 17 个学习日（最近 6 天连续）：第 1–3 课各 5 个环节，第 4 课课文 / 生词。
 * 每个环节的判分题全做，另外复习已学过的题（见 [reviewItems]），展示类题 correct = null。
 */
private val DEMO_DAYS = listOf(
    DemoDay(20, "L-3-01", SectionKind.DIALOGUE),
    DemoDay(18, "L-3-01", SectionKind.WORDS),
    DemoDay(17, "L-3-01", SectionKind.GRAMMAR),
    DemoDay(16, "L-3-01", SectionKind.PRACTICE),
    DemoDay(15, "L-3-01", SectionKind.QUIZ),
    DemoDay(13, "L-3-02", SectionKind.DIALOGUE),
    DemoDay(11, "L-3-02", SectionKind.WORDS),
    DemoDay(10, "L-3-02", SectionKind.GRAMMAR),
    DemoDay(9, "L-3-02", SectionKind.PRACTICE),
    DemoDay(8, "L-3-02", SectionKind.QUIZ),
    DemoDay(6, "L-3-03", SectionKind.DIALOGUE),
    DemoDay(5, "L-3-03", SectionKind.WORDS),
    DemoDay(4, "L-3-03", SectionKind.GRAMMAR),
    DemoDay(3, "L-3-03", SectionKind.PRACTICE),
    DemoDay(2, "L-3-03", SectionKind.QUIZ),
    DemoDay(1, "L-3-04", SectionKind.DIALOGUE),
    DemoDay(0, "L-3-04", SectionKind.WORDS),
)

// ── 测试夹具的 kv 写入（学习键与 app 的 StudyStorage 约定一致；DbStudyStore 会按 owner 加前缀）──

private const val KEY_GOAL = "study.goal"
private const val KEY_FAVORITES = "study.favorites"
private const val KEY_SECTION_LOG = "study.section_log"
private const val LESSON_PROGRESS_PREFIX = "study.lesson_progress/"
private const val PAPER_RESULT_PREFIX = "study.paper_result/"
private const val PAPER_RESULT_PREV_PREFIX = "study.paper_result_prev/"
private const val SCORE_KEY_PREFIX = "score:"

/** 与 SectionCompletion 的 JSON 字段一致；这个数据类只在测试里用来写环节日志。 */
@Serializable
private data class SeedSectionCompletion(
    val lessonId: String,
    val sectionKind: String,
    val atMs: Long,
)

private fun encodeStrings(values: Collection<String>): String =
    EJson.encodeToString(ListSerializer(String.serializer()), values.sorted())

private fun saveSectionLog(store: StudyStore, log: List<SeedSectionCompletion>) {
    store.put(KEY_SECTION_LOG, EJson.encodeToString(ListSerializer(SeedSectionCompletion.serializer()), log))
}

private fun saveLessonProgress(store: StudyStore, progress: LessonProgress) {
    store.put(
        LESSON_PROGRESS_PREFIX + progress.lessonId,
        EJson.encodeToString(LessonProgress.serializer(), progress),
    )
}

private fun savePaperResult(store: StudyStore, paperId: String, result: PaperResult) {
    store.get(PAPER_RESULT_PREFIX + paperId)?.let { previous ->
        store.put(PAPER_RESULT_PREV_PREFIX + paperId, previous)
    }
    store.put(PAPER_RESULT_PREFIX + paperId, EJson.encodeToString(PaperResult.serializer(), result))
}

private fun saveScoreSnapshot(store: StudyStore, estimate: ScoreEstimate) {
    store.put(SCORE_KEY_PREFIX + estimate.at, EJson.encodeToString(ScoreEstimate.serializer(), estimate))
}

private fun seededDateOf(epochMs: Long, zone: TimeZone): LocalDate =
    Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(zone).date

private suspend fun <T> attempt(block: suspend () -> T): T? = try {
    block()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null
}
