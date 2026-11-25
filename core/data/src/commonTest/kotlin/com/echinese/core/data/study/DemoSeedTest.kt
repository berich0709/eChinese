package com.echinese.core.data.study

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.data.content.CachedCourseRepository
import com.echinese.core.data.content.CachedSyllabusRepository
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.course.SectionKind
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/*
 * Q-01：演示数据的单测。用 core/data/mock/repos 的真实演示内容（MockContentApi）、内存 store
 * 与固定时钟，不碰数据库（DbStudyStore 的 clear 由 jvmTest 覆盖）。
 */

internal val demoZone: TimeZone = TimeZone.of("Asia/Jakarta")
internal val demoToday: LocalDate = LocalDate(2026, 11, 22)

internal fun demoEpoch(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
    LocalDateTime(year, month, day, hour, minute).toInstant(demoZone).toEpochMilliseconds()

/** 演示内容仓库：与 AppGraph 的 Demo 装配一致（Mock 接口 + 进程内缓存，无数据库）。 */
internal fun demoContent(): Pair<CourseRepository, SyllabusRepository> {
    val api = MockContentApi()
    return CachedCourseRepository(api) to CachedSyllabusRepository(api)
}

internal fun newDemoClock(): FakeClock = FakeClock(demoEpoch(2026, 11, 22, 21, 0))

private data class Loaded(
    val goal: Goal?,
    val attempts: List<Attempt>,
    val history: List<ScoreEstimate>,
    val favorites: Set<String>,
    val progress: List<LessonProgress>,
    val papers: List<PaperResult>,
)

class DemoSeedTest {

    @Test
    fun 载入后首页需要的数据齐全() = runTest {
        val store = MemoryStudyStore()
        val (courses, syllabus) = demoContent()
        val clock = newDemoClock()
        val repo = LocalStudyRepository(store, courses, syllabus, clock, demoZone)
        val seed = DemoSeed(store, courses, syllabus, clock, demoZone)

        seed.loadDemoHistory()

        // 目标：HSK 3，今天 + 111 天，每天 15 分钟，从第 1 课开始。
        assertEquals(
            Goal(level = 3, examDate = "2027-03-13", dailyMinutes = 15, startLessonId = "L-3-01"),
            repo.goal().value,
        )

        // 连续天数与每日分钟：21 天里 17 天有学习，最近 6 天连续，每天 8–20 分钟。
        val summaries = repo.dailySummaries("2026-11-02", "2026-11-22")
        assertEquals(21, summaries.days.size)
        assertTrue(summaries.streakDays >= 6, "连续天数 ${summaries.streakDays}")
        val active = summaries.days.filter { it.minutes > 0 }
        assertEquals(17, active.size)
        assertTrue(active.all { it.minutes in 8..20 }, active.map { it.minutes }.toString())
        val thisWeek = repo.dailySummaries("2026-11-16", "2026-11-22")
        assertTrue(thisWeek.days.sumOf { it.minutes } > 0)
        val report = repo.weeklyReport("2026-W47")
        assertEquals(7, report.studyDays)
        assertTrue(report.minutes > 0)
        assertTrue(report.scoreTo > report.scoreFrom, "本周分数应上升：${report.scoreFrom} → ${report.scoreTo}")
        assertTrue(report.newWords > 0)

        // 作答：真实的题 id / 考点 id，每次学习多道判分题，整体正确率 70%–85%。
        val attempts = store.all()
        assertTrue(attempts.isNotEmpty())
        val itemIds = attempts.map { it.itemId }.distinct()
        val contentItems = courses.items(itemIds).associateBy { it.id }
        assertEquals(itemIds.size, contentItems.size, "每条作答都应来自演示内容")
        assertTrue(attempts.all { it.pointIds.isNotEmpty() && it.durationMs > 0 })
        assertTrue(attempts.all { contentItems.getValue(it.itemId).allPointIds == it.pointIds })
        val judged = attempts.filter { it.correct != null }
        assertTrue(judged.size >= 17 * 2, "每次学习不止一道判分题：${judged.size}")
        val accuracy = judged.count { it.correct == true }.toDouble() / judged.size
        assertTrue(accuracy in 0.70..0.85, "判分正确率 $accuracy")

        // 预计分数快照：21 天、约 95 → 140–150 单调升，当天快照与 scoreEstimate() 一致。
        val history = repo.scoreHistory("2026-11-02", "2026-11-22")
        assertEquals(21, history.size)
        assertTrue(history.first().total in 90.0..100.0, "3 周前约 95 分：${history.first().total}")
        assertTrue(history.zipWithNext().all { (before, after) -> after.total >= before.total })
        val estimate = assertNotNull(repo.scoreEstimate().first())
        assertEquals(estimate, history.last(), "当天快照必须与 scoreEstimate() 完全一致")
        assertEquals("2026-11-22", history.last().at)
        // Q-06 ①b/①c：rate 由覆盖率兜底（至少 40%），演示数据重新校准到今天 140–150。
        assertTrue(estimate.total in 140.0..150.0, "当前预计分数 ${estimate.total}")

        // 课进度：第 1–3 课 5 个环节完成，第 4 课只完成课文与生词。
        val progress = repo.lessonProgress("hsk3").first().associateBy { it.lessonId }
        listOf("L-3-01", "L-3-02", "L-3-03").forEach { lessonId ->
            val lesson = progress.getValue(lessonId)
            assertEquals(LessonStatus.DONE, lesson.state, lessonId)
            assertEquals(SectionKind.ALL.toSet(), lesson.sectionsDone.toSet(), lessonId)
            assertNotNull(lesson.completedAt)
        }
        assertEquals(listOf(SectionKind.DIALOGUE, SectionKind.WORDS), progress.getValue("L-3-04").sectionsDone)
        assertEquals(LessonStatus.IN_PROGRESS, progress.getValue("L-3-04").state)

        // 收藏 5 个词、两次模考成绩（14 天前 121、3 天前 138）。
        assertEquals(5, repo.favorites().first().size)
        val papers = (repo as PaperHistory).results("mock-hsk3-1")
        assertEquals(2, papers.size)
        assertEquals(138.0, papers[0].total)
        assertEquals(LocalDate(2026, 11, 19), localDateOf(papers[0].atMs, demoZone))
        assertEquals(121.0, papers[1].total)
        assertEquals(LocalDate(2026, 11, 8), localDateOf(papers[1].atMs, demoZone))
        listOf(papers[0], papers[1]).forEach { result ->
            assertEquals(300.0, result.totalMax)
            assertEquals(result.total, result.parts.values.sum(), "分项之和等于总分")
            assertTrue(result.weakPointIds.isNotEmpty())
        }
    }

    @Test
    fun 周一载入后本周分数仍有可比基线() = runTest {
        val store = MemoryStudyStore()
        val (courses, syllabus) = demoContent()
        // 周一 21:00：周初快照就是今天的，基线必须取前一天（周日）的快照。
        val clock = FakeClock(demoEpoch(2026, 11, 23, 21, 0))
        val repo = LocalStudyRepository(store, courses, syllabus, clock, demoZone)
        DemoSeed(store, courses, syllabus, clock, demoZone).loadDemoHistory()

        val report = repo.weeklyReport("2026-W48")
        assertTrue(report.scoreFrom > 0.0, "周日快照应存在：${report.scoreFrom}")
        assertTrue(report.scoreTo > report.scoreFrom, "周一也要有可比基线：${report.scoreFrom} → ${report.scoreTo}")
    }

    @Test
    fun clearAll清空学习记录且goal为空() = runTest {
        val store = MemoryStudyStore()
        val (courses, syllabus) = demoContent()
        val clock = newDemoClock()
        val repo = LocalStudyRepository(store, courses, syllabus, clock, demoZone)
        val seed = DemoSeed(store, courses, syllabus, clock, demoZone)
        seed.loadDemoHistory()

        // 不属于学习记录的 kv（设置 / 课时断点）不能被清掉。
        store.put("settings", "keep")
        store.put("resume:L-3-01", "3")

        seed.clearAll()

        assertNull(repo.goal().value)
        assertTrue(store.all().isEmpty())
        assertTrue(repo.knowledgeStates().first().isEmpty())
        assertNull(repo.scoreEstimate().first())
        assertTrue(repo.favorites().first().isEmpty())
        assertTrue(repo.scoreHistory("2026-11-02", "2026-11-22").isEmpty())
        assertTrue((repo as PaperHistory).results("mock-hsk3-1").isEmpty())
        assertTrue(repo.lessonProgress("hsk3").first().all { it.state == LessonStatus.AVAILABLE && it.sectionsDone.isEmpty() })
        assertEquals("keep", store.get("settings"))
        assertEquals("3", store.get("resume:L-3-01"))
    }

    @Test
    fun 重复载入结果一致() = runTest {
        val store = MemoryStudyStore()
        val (courses, syllabus) = demoContent()
        val clock = newDemoClock()
        val repo = LocalStudyRepository(store, courses, syllabus, clock, demoZone)
        val seed = DemoSeed(store, courses, syllabus, clock, demoZone)

        seed.loadDemoHistory()
        val first = loaded(repo, store)
        seed.loadDemoHistory()

        assertEquals(first, loaded(repo, store))
    }

    @Test
    fun 写入直接更新已有仓库的流() = runTest {
        val store = MemoryStudyStore()
        val (courses, syllabus) = demoContent()
        val clock = newDemoClock()
        // 仓库先创建：演示工具直接写 store，仓库的流要立刻看到（不需要重建仓库）。
        val repo = LocalStudyRepository(store, courses, syllabus, clock, demoZone)
        assertNull(repo.goal().value)

        DemoSeed(store, courses, syllabus, clock, demoZone).loadDemoHistory()

        assertNotNull(repo.goal().value)
        val states = repo.knowledgeStates().first()
        assertTrue(states.isNotEmpty())
        assertTrue(states.values.any { it.mastered })
        assertNotNull(repo.scoreEstimate().first())
        assertEquals(5, repo.favorites().first().size)
        assertEquals(
            LessonStatus.DONE,
            repo.lessonProgress("hsk3").first().single { it.lessonId == "L-3-01" }.state,
        )
    }

    private suspend fun loaded(repo: LocalStudyRepository, store: StudyStore): Loaded = Loaded(
        goal = repo.goal().value,
        attempts = store.all(),
        history = repo.scoreHistory("2026-11-02", "2026-11-22"),
        favorites = repo.favorites().first(),
        progress = repo.lessonProgress("hsk3").first(),
        papers = (repo as PaperHistory).results("mock-hsk3-1"),
    )
}
