package com.echinese.core.data.study

import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.study.MemoryState
import com.echinese.core.model.EJson
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.course.SectionOutline
import com.echinese.core.model.study.TodayKind
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * V-03：LocalStudyRepository 的本机实现（目标、作答 / 掌握度、课进度、已熟悉、收藏）。
 * 用 MemoryStudyStore + 假课程大纲，不碰数据库、不联网；数据库实现由 DbStudyStoreTest 覆盖。
 */
class LocalStudyRepositoryTest {

    private val t = 1_000_000_000_000L
    private val courseId = "course-hsk3"
    private val outline = testOutline(courseId, listOf("L-3-04", "L-3-05"))

    private fun repository(store: StudyStore = MemoryStudyStore(), clock: FakeClock = FakeClock(t)): LocalStudyRepository =
        LocalStudyRepository(store, FakeCourses(mapOf(courseId to outline)), testSyllabus(), clock, TimeZone.UTC, io = Dispatchers.Unconfined)

    private fun repositoryWithSections(
        lessonId: String,
        sections: List<SectionOutline>,
        clock: FakeClock = FakeClock(t),
    ): LocalStudyRepository {
        val course = testOutline(courseId, listOf(lessonId), sections = sections)
        return LocalStudyRepository(
            MemoryStudyStore(),
            FakeCourses(mapOf(courseId to course)),
            testSyllabus(),
            clock,
            TimeZone.UTC,
            io = Dispatchers.Unconfined,
        )
    }

    private fun backendSections(vararg kinds: String): List<SectionOutline> = kinds.map { SectionOutline(kind = it) }

    @Test
    fun goal初次为空_写入后持久化() = runTest {
        val store = MemoryStudyStore()
        val repo = repository(store)
        assertNull(repo.goal().value)

        val goal = Goal(level = 3, examDate = "2026-12-13", dailyMinutes = 15, startLessonId = "L-3-04")
        repo.setGoal(goal)

        assertEquals(goal, repo.goal().value)
        // 新实例（模拟重启）从同一个 store 读回。
        assertEquals(goal, repository(store).goal().value)
    }

    @Test
    fun `⑤ reload 读到旧目标后 setGoal 写入_旧值不覆盖新目标`() = runTest {
        val base = MemoryStudyStore()
        val oldGoal = Goal(level = 3, examDate = "2026-12-13", dailyMinutes = 15)
        val newGoal = Goal(level = 3, dailyMinutes = 20, examDate = "2027-01-10")
        base.put(KEY_GOAL, EJson.encodeToString(Goal.serializer(), oldGoal))
        lateinit var repo: LocalStudyRepository
        var armed = false
        var injected = false
        val store = object : StudyStore by base {
            override fun get(key: String): String? {
                val value = base.get(key)
                if (armed && key == KEY_GOAL && !injected) {
                    injected = true
                    // 模拟「reload 读到旧目标后，setGoal 立刻写入新值」：Unconfined 让它在本次 get 内同步跑完。
                    launch(UnconfinedTestDispatcher(testScheduler)) { repo.setGoal(newGoal) }
                }
                return value
            }
        }
        repo = LocalStudyRepository(store, FakeCourses(), testSyllabus(), FakeClock(t), TimeZone.UTC, io = UnconfinedTestDispatcher(testScheduler))
        assertEquals(oldGoal, repo.goal().value)
        armed = true

        base.notifyChanged()

        assertEquals(newGoal, repo.goal().value)
        assertEquals(newGoal, loadGoal(base))
    }

    @Test
    fun record写入作答_返回受影响考点的新状态() = runTest {
        val store = MemoryStudyStore()
        val repo = repository(store)

        val states = repo.record(listOf(attempt("a", listOf("W-1", "G-1"), t, true)))

        assertEquals(listOf("W-1", "G-1"), states.map { it.pointId })
        assertTrue(states.all { it.reps == 1 && it.state == MemoryState.LEARNING })
        assertEquals(listOf("a"), store.all().map { it.id })
        assertEquals(setOf("W-1", "G-1"), repo.knowledgeStates().first().keys)
    }

    @Test
    fun record的跳过和展示类作答不算对错() = runTest {
        val repo = repository()

        val states = repo.record(
            listOf(
                attempt("skip", listOf("W-1"), t, null),
                attempt("view", listOf("W-1"), t + 1, null),
            ),
        )

        assertTrue(states.isEmpty())
        assertTrue(repo.knowledgeStates().first().isEmpty())
    }

    @Test
    fun knowledgeStates流在record后重新发射() = runTest {
        val repo = repository()
        val seen = mutableListOf<Map<String, KnowledgeState>>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            repo.knowledgeStates().collect { seen += it }
        }
        assertTrue(seen.isNotEmpty() && seen.last().isEmpty(), "订阅时先发当前状态（空）")

        repo.record(listOf(attempt("a", listOf("W-1"), t, true)))

        assertEquals(setOf("W-1"), seen.last().keys)
        job.cancel()
    }

    @Test
    fun completeSection按quiz正确率给星_五个环节到齐变done() = runTest {
        val clock = FakeClock(t)
        val repo = repository(clock = clock)

        // quiz 正确率 100% → 三星。
        val quiz = repo.completeSection("L-3-04", SectionKind.QUIZ, 1.0)
        assertEquals(3, quiz.stars)
        assertEquals(listOf(SectionKind.QUIZ), quiz.sectionsDone)
        assertEquals(LessonStatus.IN_PROGRESS, quiz.state)
        assertNull(quiz.completedAt)

        // 重新完成 quiz 时星级只升不降。
        assertEquals(3, repo.completeSection("L-3-04", SectionKind.QUIZ, 0.5).stars)

        // 其余 4 个环节补齐 → done，completedAt 用注入时钟。
        SectionKind.ALL.filter { it != SectionKind.QUIZ }.forEach { kind ->
            repo.completeSection("L-3-04", kind, null)
        }

        val done = repo.lessonProgress(courseId).first().single { it.lessonId == "L-3-04" }
        assertEquals(LessonStatus.DONE, done.state)
        assertEquals(SectionKind.ALL.toSet(), done.sectionsDone.toSet())
        assertEquals(t, done.completedAt)
        assertEquals(3, done.stars)
        // 另一课不受影响。
        assertEquals(
            LessonStatus.AVAILABLE,
            repo.lessonProgress(courseId).first().single { it.lessonId == "L-3-05" }.state,
        )
    }

    @Test
    fun 星级边界_90和70() = runTest {
        assertEquals(3, repository().completeSection("L-3-04", SectionKind.QUIZ, 0.9).stars)
        assertEquals(2, repository().completeSection("L-3-04", SectionKind.QUIZ, 0.7).stars)
        assertEquals(1, repository().completeSection("L-3-04", SectionKind.QUIZ, 0.69).stars)
    }

    @Test
    fun 两环节的后端课_完成最后一个环节立即done() = runTest {
        val clock = FakeClock(t)
        val kinds = listOf("se_h1l1s1000000", "se_h1l1s2000000")
        val repo = repositoryWithSections("L-se-2", backendSections(*kinds.toTypedArray()), clock)

        val first = repo.completeSection("L-se-2", kinds[0], null)
        assertEquals(LessonStatus.IN_PROGRESS, first.state)
        assertNull(first.completedAt)

        val done = repo.completeSection("L-se-2", kinds[1], null)
        assertEquals(LessonStatus.DONE, done.state)
        assertEquals(t, done.completedAt)
        assertEquals(kinds, done.sectionsDone)
    }

    @Test
    fun 三环节的后端课_完成最后一个环节立即done() = runTest {
        val clock = FakeClock(t)
        val kinds = listOf("se_h1l1s1000000", "se_h1l1s2000000", "se_h1l1s3000000")
        val repo = repositoryWithSections("L-se-3", backendSections(*kinds.toTypedArray()), clock)

        kinds.dropLast(1).forEach { kind ->
            assertEquals(LessonStatus.IN_PROGRESS, repo.completeSection("L-se-3", kind, null).state)
        }

        val done = repo.completeSection("L-se-3", kinds.last(), null)
        assertEquals(LessonStatus.DONE, done.state)
        assertEquals(t, done.completedAt)
        assertEquals(kinds, done.sectionsDone)
    }

    @Test
    fun 五环节的后端课_完成最后一个环节立即done() = runTest {
        val clock = FakeClock(t)
        val kinds = (1..5).map { "se_h1l1s${it}000000" }
        val repo = repositoryWithSections("L-se-5", backendSections(*kinds.toTypedArray()), clock)

        kinds.dropLast(1).forEach { kind ->
            assertEquals(LessonStatus.IN_PROGRESS, repo.completeSection("L-se-5", kind, null).state)
        }

        val done = repo.completeSection("L-se-5", kinds.last(), null)
        assertEquals(LessonStatus.DONE, done.state)
        assertEquals(t, done.completedAt)
        assertEquals(kinds, done.sectionsDone)
    }

    @Test
    fun 大纲取不到时完成判断回退固定五环节() = runTest {
        val repo = LocalStudyRepository(
            MemoryStudyStore(),
            FakeCourses(),
            testSyllabus(),
            FakeClock(t),
            TimeZone.UTC,
            io = Dispatchers.Unconfined,
        )

        assertEquals(
            LessonStatus.IN_PROGRESS,
            repo.completeSection("L-3-04", SectionKind.DIALOGUE, null).state,
        )
        val last = SectionKind.ALL.filter { it != SectionKind.DIALOGUE }
            .map { repo.completeSection("L-3-04", it, null) }
            .last()
        assertEquals(LessonStatus.DONE, last.state)
        assertEquals(t, last.completedAt)
    }

    @Test
    fun lessonProgress课程大纲里每课一条_没学过是available() = runTest {
        val progress = repository().lessonProgress(courseId).first()

        assertEquals(listOf("L-3-04", "L-3-05"), progress.map { it.lessonId })
        assertTrue(progress.all { it.state == LessonStatus.AVAILABLE })
        assertTrue(progress.all { it.sectionsDone.isEmpty() && it.stars == 0 && it.completedAt == null })
    }

    @Test
    fun setFamiliar_掌握度为1且不再安排复习() = runTest {
        val repo = repository()
        repo.record(listOf(attempt("a", listOf("W-1"), t, true)))

        repo.setFamiliar("W-1", true)
        val familiar = repo.knowledgeStates().first().getValue("W-1")
        assertTrue(familiar.familiar)
        assertEquals(1.0, familiar.mastery)
        assertNull(familiar.due)

        repo.setFamiliar("W-1", false)
        val normal = repo.knowledgeStates().first().getValue("W-1")
        assertFalse(normal.familiar)
        assertTrue(normal.due != null)
    }

    @Test
    fun favorites收藏与取消_持久化() = runTest {
        val store = MemoryStudyStore()
        val repo = repository(store)

        assertTrue(repo.favorites().first().isEmpty())
        repo.setFavorite("W-1", true)
        repo.setFavorite("W-2", true)
        repo.setFavorite("W-1", false)

        assertEquals(setOf("W-2"), repo.favorites().first())
        assertEquals(setOf("W-2"), repository(store).favorites().first())
    }

    @Test
    fun 没有目标时预计分数为null_计划仍按本机内容生成() = runTest {
        val repo = repository()

        assertNull(repo.scoreEstimate().first())
        assertTrue(repo.scoreHistory("2026-11-01", "2026-11-21").isEmpty())
        assertNull(repo.lastPlacement())

        val today = repo.today("2026-11-21")
        assertEquals("2026-11-21", today.date)
        assertEquals(listOf(TodayKind.LESSON_SECTION), today.parts.map { it.kind })
        assertEquals("L-3-04", today.parts.single().lessonId)
        assertEquals(4, today.minutes)

        val weekly = repo.weeklyPlan()
        assertEquals(listOf("L-3-04", "L-3-05"), weekly.lessonIds)

        val daily = repo.dailySummaries("2026-11-01", "2026-11-21")
        assertEquals(21, daily.days.size)
        assertTrue(daily.days.all { it.minutes == 0 && it.attempts == 0 && it.lessons == 0 })

        val report = repo.weeklyReport("2026-W47")
        assertEquals(7, report.dailyMinutes.size)
        assertEquals("https://echinese.app/share/weekly/2026-W47", report.shareUrl)
    }

    @Test
    fun `REQ-015 hasAttempts走轻量count查询而不触发store全量all读取`() = runTest {
        val base = MemoryStudyStore()
        var allCalls = 0
        var hasCalls = 0
        val countingStore = object : StudyStore by base {
            override fun all(): List<com.echinese.core.model.study.Attempt> {
                allCalls++
                return base.all()
            }

            override fun hasAttempts(): Boolean {
                hasCalls++
                return base.hasAttempts()
            }
        }
        val repo = repository(countingStore)

        assertFalse(repo.hasAttempts().first())
        assertEquals(0, allCalls, "hasAttempts() 不应扫描全表 store.all()")
        assertTrue(hasCalls >= 1)

        base.put(attempt("a1", listOf("W-1"), t, true))
        assertTrue(repo.hasAttempts().first())
        assertEquals(0, allCalls, "写入后再次检查 hasAttempts() 仍不调用 store.all()")
    }
}
