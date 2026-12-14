package com.echinese.core.data.study

import com.echinese.core.model.learn.LearnLessonProgress
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 远端完成进度合并（CT-3 ④）：只补已完成、不覆盖本地更新的记录。 */
class LessonProgressMergeTest {

    @Test
    fun 本地没有进度时补成已完成() {
        val merged = mergedCompletedProgress(null, remote(completedAt = 1_700_000_000_000L))

        assertEquals("ls_a", merged?.lessonId)
        assertEquals(LessonStatus.DONE, merged?.state)
        assertEquals(1_700_000_000_000L, merged?.completedAt)
        assertEquals(emptyList(), merged?.sectionsDone)
    }

    @Test
    fun 本地已有环节进度时保留环节和星级只补完成时间() {
        val local = LessonProgress(
            lessonId = "ls_a",
            sectionsDone = listOf("se_1"),
            stars = 2,
            state = LessonStatus.IN_PROGRESS,
        )

        val merged = mergedCompletedProgress(local, remote(completedAt = 1_700_000_000_000L))

        assertEquals(listOf("se_1"), merged?.sectionsDone)
        assertEquals(2, merged?.stars)
        assertEquals(LessonStatus.DONE, merged?.state)
        assertEquals(1_700_000_000_000L, merged?.completedAt)
    }

    @Test
    fun 本地完成时间不被远端覆盖() {
        val local = LessonProgress(
            lessonId = "ls_a",
            state = LessonStatus.DONE,
            completedAt = 1_800_000_000_000L,
        )

        assertNull(mergedCompletedProgress(local, remote(completedAt = 1_700_000_000_000L)))
    }

    @Test
    fun 远端没有完成时间时不动() {
        assertNull(mergedCompletedProgress(null, remote(completedAt = null)))
    }

    @Test
    fun 本地仓库写回的是完成状态() = runTest {
        val store = MemoryStudyStore()
        val repo = LocalStudyRepository(
            store,
            FakeCourses(mapOf("cr_a" to testOutline("cr_a", listOf("ls_a")))),
            testSyllabus(),
            FakeClock(1_000L),
            TimeZone.UTC,
        )

        repo.mergeCompleted(listOf(remote(completedAt = 1_700_000_000_000L)))

        val saved = loadLessonProgress(store, "ls_a")
        assertEquals(LessonStatus.DONE, saved?.state)
        assertEquals(1_700_000_000_000L, saved?.completedAt)
    }

    @Test
    fun `P0-7 远端合并已完成后再完成环节仍为DONE且完成时间不变`() = runTest {
        val store = MemoryStudyStore()
        val repo = LocalStudyRepository(
            store,
            FakeCourses(mapOf("cr_a" to testOutline("cr_a", listOf("ls_a")))),
            testSyllabus(),
            FakeClock(1_000L),
            TimeZone.UTC,
        )

        repo.mergeCompleted(listOf(remote(completedAt = 1_700_000_000_000L)))
        val afterSection = repo.completeSection("ls_a", SectionKind.DIALOGUE, null)

        assertEquals(LessonStatus.DONE, afterSection.state)
        assertEquals(1_700_000_000_000L, afterSection.completedAt)
        assertEquals(listOf(SectionKind.DIALOGUE), afterSection.sectionsDone)
        val saved = loadLessonProgress(store, "ls_a")
        assertEquals(LessonStatus.DONE, saved?.state)
        assertEquals(1_700_000_000_000L, saved?.completedAt)

        // 再完成一个环节、quiz 拿星也保持 DONE 与最早的完成时间。
        val again = repo.completeSection("ls_a", SectionKind.QUIZ, 1.0)
        assertEquals(LessonStatus.DONE, again.state)
        assertEquals(1_700_000_000_000L, again.completedAt)
        assertEquals(3, again.stars)
        assertEquals(setOf(SectionKind.DIALOGUE, SectionKind.QUIZ), again.sectionsDone.toSet())
    }

    @Test
    fun `P0-7 远端合并后完成环节仍计入周报与连续天数`() = runTest {
        val fixture = StudyFixture()
        val store = MemoryStudyStore()
        val at = LocalDateTime(2026, 11, 21, 9, 0).toInstant(TimeZone.UTC).toEpochMilliseconds()
        val repo = LocalStudyRepository(store, fixture.courses, fixture.syllabus, FakeClock(at), TimeZone.UTC)

        repo.mergeCompleted(
            listOf(
                LearnLessonProgress(
                    lessonId = "L-3-01",
                    startedAtMs = at - 60_000L,
                    completedAtMs = at - 30_000L,
                    lastActivityAtMs = at - 30_000L,
                ),
            ),
        )
        val progress = repo.completeSection("L-3-01", SectionKind.DIALOGUE, null)

        assertEquals(LessonStatus.DONE, progress.state)
        val summaries = repo.dailySummaries("2026-11-21", "2026-11-21")
        assertEquals(1, summaries.streakDays)
        assertEquals(1, summaries.days.single().lessons)
        assertEquals(1, repo.weeklyReport("2026-W47").studyDays)
    }

    private fun remote(completedAt: Long?, lessonId: String = "ls_a") = LearnLessonProgress(
        lessonId = lessonId,
        startedAtMs = 1_600_000_000_000L,
        completedAtMs = completedAt,
        lastActivityAtMs = completedAt,
    )
}
