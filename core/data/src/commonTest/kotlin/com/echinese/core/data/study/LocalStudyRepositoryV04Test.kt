package com.echinese.core.data.study

import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.Item
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.study.AttemptSource
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.study.TodayKind
import com.echinese.core.model.study.TodayReason
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * V-04：LocalStudyRepository 的预计分数 / 今日计划 / 周计划 / 每日汇总 / 周报 / 定级 / 交卷。
 * 用 MemoryStudyStore + 内存内容夹具，不碰数据库、不联网。
 */
class LocalStudyRepositoryV04Test {

    private val utc = TimeZone.UTC
    private val jakarta = TimeZone.of("Asia/Jakarta")
    private val t = epoch(2026, 11, 21, 9, zone = utc)
    private val dayMs = 24 * 60 * 60 * 1_000L

    private fun repository(
        fixture: StudyFixture = StudyFixture(),
        store: StudyStore = MemoryStudyStore(),
        clock: FakeClock = FakeClock(t),
        zone: TimeZone = utc,
    ): LocalStudyRepository = LocalStudyRepository(store, fixture.courses, fixture.syllabus, clock, zone)

    // ── 预计分数与快照 ──

    @Test
    fun 没有目标时预计分数为null_有目标后按先验算并覆盖当天快照() = runTest {
        val store = MemoryStudyStore()
        val clock = FakeClock(t)
        val repo = repository(store = store, clock = clock)

        assertNull(repo.scoreEstimate().first())
        assertTrue(store.all().isEmpty())

        repo.setGoal(Goal(level = 3, dailyMinutes = 10))
        val prior = assertNotNull(repo.scoreEstimate().first())
        assertEquals(75.0, prior.total)
        assertEquals(180.0, prior.passLine)
        assertNotNull(store.get(scoreKey("2026-11-21")))

        // 答对一道阅读题：分数上升；Q-06 ② 当天快照跟着覆盖成最新值。
        repo.record(listOf(attempt("a1", listOf("W-1"), t, true, itemId = "it-w1")))
        val after = assertNotNull(repo.scoreEstimate().first())
        assertEquals(79.0, after.total)
        val sameDay = repo.scoreHistory("2026-11-21", "2026-11-21")
        assertEquals(1, sameDay.size)
        assertEquals(79.0, sameDay.single().total)

        // 第二天再算：新增一份快照。
        clock.now = epoch(2026, 11, 22, 9, zone = utc)
        repo.record(listOf(attempt("a2", listOf("W-1"), clock.now, true, itemId = "it-w1")))
        val nextDay = assertNotNull(repo.scoreEstimate().first())
        assertEquals(82.0, nextDay.total)
        val history = repo.scoreHistory("2026-11-21", "2026-11-22")
        assertEquals(listOf("2026-11-21", "2026-11-22"), history.map { it.at })
        assertEquals(2, history.size)
        assertEquals(79.0, history.first().total, "昨天的快照保持当天最后一次的结果")
    }

    @Test
    fun 预计分数流随作答重新发射() = runTest {
        val repo = repository()
        repo.setGoal(Goal(level = 3, dailyMinutes = 10))

        assertEquals(75.0, repo.scoreEstimate().first()?.total)
        repo.record(listOf(attempt("a1", listOf("W-1"), t, true, itemId = "it-w1")))
        assertEquals(79.0, repo.scoreEstimate().first()?.total)
    }

    // ── 今日计划 / 周计划 / 周报 ──

    @Test
    fun 今日计划三段_周计划与周报能从仓库算出() = runTest {
        val repo = repository()
        repo.setGoal(Goal(level = 3, examDate = "2026-12-19", dailyMinutes = 10))
        repo.record(
            listOf(
                attempt("due", listOf("W-1"), t - 8 * dayMs, true, itemId = "it-w1"),
                attempt("wrong", listOf("G-1"), t - 60_000, false, itemId = "it-g1"),
            ),
        )

        val plan = repo.today("2026-11-21")
        assertEquals(
            listOf(TodayKind.REVIEW, TodayKind.LESSON_SECTION, TodayKind.DRILL),
            plan.parts.map { it.kind },
        )
        val review = plan.parts[0]
        assertEquals(TodayReason.DUE, review.reason)
        assertEquals(listOf("it-w1", "it-g1"), review.itemIds)
        assertEquals("L-3-01", plan.parts[1].lessonId)
        assertEquals(SectionKind.DIALOGUE, plan.parts[1].sectionKind)
        assertEquals(TodayReason.WEAK_QTYPE, plan.parts[2].reason)
        assertEquals(3, plan.parts[2].itemIds.size)
        assertEquals(7, plan.minutes)
        assertTrue(plan.expectedGain > 0.0)

        val weekly = repo.weeklyPlan()
        assertEquals("2026-W47", weekly.week)
        assertEquals(listOf("L-3-01"), weekly.lessonIds)
        assertTrue(weekly.behind)
        assertNotNull(weekly.projectedScoreAtExam)

        val report = repo.weeklyReport("2026-W47")
        assertEquals("2026-W47", report.week)
        assertEquals(3, report.level)
        assertEquals(1, report.studyDays)
        assertEquals(7, report.dailyMinutes.size)
        assertEquals("https://echinese.app/share/weekly/2026-W47", report.shareUrl)
        assertEquals(180.0, report.passLine)
    }

    @Test
    fun 每日汇总从仓库算_环节完成记录跨重启保留() = runTest {
        val store = MemoryStudyStore()
        val clock = FakeClock(epoch(2026, 1, 1, 23, 0, jakarta))
        val fixture = StudyFixture()
        val repo = repository(fixture = fixture, store = store, clock = clock, zone = jakarta)

        repo.completeSection("L-3-01", SectionKind.DIALOGUE)
        clock.now = epoch(2026, 1, 2, 0, 30, jakarta)
        repo.completeSection("L-3-02", SectionKind.DIALOGUE)
        repo.record(listOf(attempt("a1", listOf("W-1"), epoch(2026, 1, 1, 23, 30, jakarta), true, durationMs = 30_000)))
        repo.record(listOf(attempt("a2", listOf("W-1"), epoch(2026, 1, 2, 0, 10, jakarta), true, durationMs = 61_000)))

        val summaries = repo.dailySummaries("2026-01-01", "2026-01-02")
        assertEquals(2, summaries.streakDays)
        assertEquals(listOf(1, 2), summaries.days.map { it.minutes })
        assertEquals(listOf(1, 1), summaries.days.map { it.lessons })
        assertEquals(listOf(1, 1), summaries.days.map { it.attempts })

        // 新实例（模拟重启）从同一个 store 读回环节完成记录。
        val reopened = repository(fixture = fixture, store = store, clock = clock, zone = jakarta)
        val reopenedSummaries = reopened.dailySummaries("2026-01-01", "2026-01-02")
        assertEquals(listOf(1, 1), reopenedSummaries.days.map { it.lessons })
    }

    // ── 定级 ──

    @Test
    fun 定级正确率达到八成从第二单元第一课开始() = runTest {
        val fixture = StudyFixture(
            lessonIds = listOf("L-3-01", "L-3-02", "L-3-03", "L-3-04", "L-3-05", "L-3-06"),
            unitSize = 3,
        )
        val store = MemoryStudyStore()
        val repo = repository(fixture = fixture, store = store)
        repo.setGoal(Goal(level = 3, dailyMinutes = 10))

        val attempts = (1..5).map { index ->
            attempt(
                id = "p$index",
                pointIds = listOf("W-$index"),
                atMs = t + index,
                correct = index <= 4,
                itemId = "q$index",
            )
        }
        // 播放时 AttemptRecorder 已按事件写过这些作答（id 是播放事件 id，与交卷时还原的不同）。
        val bridged = attempts.map { it.copy(id = "v2:items:placement:quick-hsk3|${it.id}") }
        repo.record(
            bridged.map { it.copy(context = it.context.copy(source = AttemptSource.PLACEMENT, id = "quick-hsk3")) },
        )

        val result = repo.submitPlacement("quick-hsk3", attempts)

        assertEquals("L-3-04", result.startLessonId)
        assertEquals("L-3-04", repo.goal().value?.startLessonId)
        assertEquals("L-3-04", repo.lastPlacement()?.startLessonId)
        assertNotNull(result.plan)
        assertEquals("2026-W47", result.plan?.week)
        // Q-06 ⑤：定级只做计算，不再写库——store 里还是桥接写的那 5 条，没有重复计入。
        val stored = store.all()
        assertEquals(5, stored.size)
        assertEquals(listOf(AttemptSource.PLACEMENT), stored.map { it.context.source }.distinct())
        assertTrue(stored.all { it.id.startsWith("v2:items:placement:") })
        assertEquals(result, repo.lastPlacement())
        // 新实例从 kv 读回定级结果。
        assertEquals(result, repository(fixture = fixture, store = store).lastPlacement())
    }

    @Test
    fun 定级正确率不足八成从第一课开始() = runTest {
        val fixture = StudyFixture(
            lessonIds = listOf("L-3-01", "L-3-02", "L-3-03", "L-3-04", "L-3-05", "L-3-06"),
            unitSize = 3,
        )
        val repo = repository(fixture = fixture)
        repo.setGoal(Goal(level = 3, dailyMinutes = 10))

        val attempts = (1..5).map { index ->
            attempt(
                id = "p$index",
                pointIds = listOf("W-$index"),
                atMs = t + index,
                correct = index <= 3,
                itemId = "q$index",
            )
        }
        val result = repo.submitPlacement("quick-hsk3", attempts)

        assertEquals("L-3-01", result.startLessonId)
        assertEquals("L-3-01", repo.goal().value?.startLessonId)
    }

    // ── 交卷 ──

    @Test
    fun 交卷按部分算分并取答错最多的三个考点() = runTest {
        val store = MemoryStudyStore()
        val repo = repository(store = store)
        val attempts = listOf(
            attempt("m1", listOf("W-1"), t, true, itemId = "m1"),
            attempt("m2", listOf("W-2"), t + 1, false, itemId = "m2"),
            attempt("m3", listOf("W-3"), t + 2, true, itemId = "m3"),
            attempt("m4", listOf("G-1"), t + 3, true, itemId = "m4"),
            attempt("m5", listOf("G-2"), t + 4, false, itemId = "m5"),
        )

        val result = repo.submitPaper("mock-hsk3-1", attempts, startedAt = t - 1_000, finishedAt = t + 5_000)

        assertEquals("mock-hsk3-1", result.paperId)
        assertEquals(150.0, result.total)
        assertEquals(300.0, result.totalMax)
        assertEquals(50.0, result.parts.getValue("listening"))
        assertEquals(100.0, result.parts.getValue("reading"))
        assertEquals(0.0, result.parts.getValue("writing"))
        assertEquals(listOf("W-2", "G-2"), result.weakPointIds)
        assertTrue(result.isEstimate)
        assertEquals(t + 5_000, result.atMs)
        assertEquals(result, loadPaperResult(store, "mock-hsk3-1"))
        assertEquals(5, store.all().size)
    }

    @Test
    fun 漏答的题计错_成绩不再虚高() = runTest {
        val store = MemoryStudyStore()
        val repo = repository(store = store)
        // mock-hsk3-1 共 5 题：只答了 m1 / m3 / m5，m2（听力）和 m4（阅读）漏答。
        val attempts = listOf(
            attempt("m1", listOf("W-1"), t, true, itemId = "m1"),
            attempt("m3", listOf("W-3"), t + 2, true, itemId = "m3"),
            attempt("m5", listOf("G-2"), t + 4, true, itemId = "m5"),
        )

        val result = repo.submitPaper("mock-hsk3-1", attempts, startedAt = t - 1_000, finishedAt = t + 5_000)

        // 补成 2/2、2/2、1/1 之后：听 50、读 50、写 100，总分 200（漏答不再各自算满分 300）。
        assertEquals(200.0, result.total)
        assertEquals(50.0, result.parts.getValue("listening"))
        assertEquals(50.0, result.parts.getValue("reading"))
        assertEquals(100.0, result.parts.getValue("writing"))
        assertEquals(listOf("W-2", "G-1"), result.weakPointIds)
        // 漏答的两条也写进作答表：correct = false、考点取题目的考点、来源 paper。
        val stored = store.all()
        assertEquals(5, stored.size)
        val missing = stored.filter { it.correct == false }.associateBy { it.itemId }
        assertEquals(setOf("m2", "m4"), missing.keys)
        assertEquals(listOf("W-2"), missing.getValue("m2").pointIds)
        assertEquals(listOf("G-1"), missing.getValue("m4").pointIds)
        assertTrue(stored.filter { it.itemId in setOf("m2", "m4") }.all { it.context.source == AttemptSource.PAPER })
    }

    @Test
    fun `REQ-014 全部答错或全点还不认识提交定级稳定落为HSK1`() = runTest {
        val fixture = StudyFixture(
            lessonIds = listOf("L-3-01", "L-3-02"),
            unitSize = 2,
        )
        val repo = repository(fixture = fixture)
        repo.setGoal(Goal(level = 3, dailyMinutes = 10))

        val allWrong = (1..5).map { index ->
            attempt(
                id = "dk-$index",
                pointIds = emptyList(),
                atMs = t + index,
                correct = false,
                itemId = "q$index",
            )
        }
        val result = repo.submitPlacement("quick-hsk3", allWrong)

        assertEquals(1, result.estimate.level, "全部点还不认识 / 全错时定级必须落为最低级别 HSK 1")
        assertEquals(0.0, result.estimate.total)
        assertEquals("L-3-01", result.startLessonId)
    }

    @Test
    fun `REQ-015 outlineFor优先按goal主目的匹配对应track课程_找不到时回退同级课程`() = runTest {
        val examOutline = testOutline("hsk3-exam", listOf("L-EXAM-1")).copy(level = 3)
        val workOutline = testOutline("hsk3-work", listOf("L-WORK-1")).copy(level = 3)
        val dailyOutline = testOutline("hsk3-daily", listOf("L-DAILY-1")).copy(level = 3)
        val courses = object : com.echinese.core.data.api.CourseRepository {
            private val all = listOf(
                CourseSummary(id = "hsk3-exam", level = 3, track = Purpose.EXAM),
                CourseSummary(id = "hsk3-work", level = 3, track = Purpose.WORK),
                CourseSummary(id = "hsk3-daily", level = 3, track = Purpose.DAILY),
            )
            private val outlines = mapOf(
                "hsk3-exam" to examOutline,
                "hsk3-work" to workOutline,
                "hsk3-daily" to dailyOutline,
            )
            override suspend fun courses(): List<CourseSummary> = all
            override suspend fun outline(courseId: String): CourseOutline = outlines.getValue(courseId)
            override suspend fun lesson(lessonId: String): CourseLesson = CourseLesson(id = lessonId)
            override suspend fun items(ids: List<String>): List<Item> = emptyList()
            override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = emptyList()
            override suspend fun paper(paperId: String): PaperContent = PaperContent(id = paperId, kind = "mock", level = 3)
        }
        val loader = StudyContentLoader(MemoryStudyStore(), courses, testSyllabus())

        assertEquals("hsk3-work", loader.outlineFor(3, Purpose.WORK)?.id)
        assertEquals("hsk3-daily", loader.outlineFor(3, Purpose.DAILY)?.id)
        assertEquals("hsk3-exam", loader.outlineFor(3, Purpose.EXAM)?.id)
        // 旧值 heritage 归一化为 daily，精确命中 daily 课程；同级找不到对应 track 时回退同级课程。
        assertEquals("hsk3-daily", loader.outlineFor(3, Purpose.HERITAGE)?.id)
        assertEquals("hsk3-exam", loader.outlineFor(3, "travel")?.id)

        // 验证 LocalStudyRepository 的 weeklyPlan 同样遵循 goal.purposes 主目的。
        val repo = LocalStudyRepository(MemoryStudyStore(), courses, testSyllabus(), FakeClock(t), utc)
        repo.setGoal(Goal(level = 3, purposes = listOf(Purpose.WORK), dailyMinutes = 10))
        assertEquals(listOf("L-WORK-1"), repo.weeklyPlan().lessonIds)
    }

    private fun epoch(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0, zone: TimeZone = utc): Long =
        LocalDateTime(year, month, day, hour, minute).toInstant(zone).toEpochMilliseconds()
}
