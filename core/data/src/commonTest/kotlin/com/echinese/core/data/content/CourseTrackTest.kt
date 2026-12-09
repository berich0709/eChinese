package com.echinese.core.data.content

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.model.Langs
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.study.Purpose
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.fail

/** RV-01：courseForLevel 按学习目的（track）选课、回退规则，以及三门演示课的大纲。 */
class CourseTrackTest {
    @Test
    fun 演示内容三门课按目的选课() = runTest {
        val repo = CachedCourseRepository(MockContentApi())

        assertEquals("hsk3", repo.courseForLevel(3, Purpose.EXAM)?.id)
        assertEquals("hsk3-work", repo.courseForLevel(3, Purpose.WORK)?.id)
        assertEquals("hsk3-heritage", repo.courseForLevel(3, Purpose.DAILY)?.id)
        assertEquals("hsk3-heritage", repo.courseForLevel(3, Purpose.HERITAGE)?.id)
        assertEquals("hsk3", repo.courseForLevel(3)?.id)
    }

    @Test
    fun 演示内容三门课的大纲都能解析且共用同一批课() = runTest {
        val repo = CachedCourseRepository(MockContentApi())
        val lessonIds = mutableListOf<List<String>>()
        listOf(Purpose.EXAM, Purpose.WORK, Purpose.HERITAGE).forEach { purpose ->
            val course = repo.courseForLevel(3, purpose) ?: fail("$purpose 没有课程")
            val outline = repo.outline(course.id)
            assertEquals(course.id, outline.id)
            assertEquals(3, outline.units.size)
            lessonIds += outline.units.flatMap { unit -> unit.lessons.map { it.id } }
        }

        assertEquals(9, lessonIds.first().size)
        assertEquals(lessonIds.first(), lessonIds[1])
        assertEquals(lessonIds.first(), lessonIds[2])
    }

    @Test
    fun 演示课程标题三语齐全() = runTest {
        val courses = CachedCourseRepository(MockContentApi()).courses()
        val work = courses.single { it.id == "hsk3-work" }
        val heritage = courses.single { it.id == "hsk3-heritage" }

        assertEquals("HSK 3 职场中文", work.title[Langs.ZH])
        assertEquals("日常中文 3", heritage.title[Langs.ZH])
        assertEquals("exam", courses.single { it.id == "hsk3" }.track)
    }

    @Test
    fun 没有对应路线时只退通用课不退别的目的() = runTest {
        val fallback = StubCourses(
            listOf(
                CourseSummary(id = "hsk3-exam", level = 3, track = Purpose.EXAM),
                CourseSummary(id = "hsk3-generic", level = 3, track = ""),
                CourseSummary(id = "hsk3-work", level = 3, track = Purpose.WORK),
            ),
        )

        assertEquals("hsk3-work", fallback.courseForLevel(3, Purpose.WORK)?.id)
        assertEquals("hsk3-generic", fallback.courseForLevel(3, Purpose.HERITAGE)?.id)
        assertEquals("hsk3-generic", fallback.courseForLevel(3, "server_new")?.id)
        assertEquals("hsk3-exam", fallback.courseForLevel(3)?.id)
        assertNull(fallback.courseForLevel(4, Purpose.WORK))

        val onlyExam = StubCourses(listOf(CourseSummary(id = "hsk3-exam", level = 3, track = Purpose.EXAM)))
        assertEquals("hsk3-exam", onlyExam.courseForLevel(3, Purpose.EXAM)?.id)
        // docs/sop/24：这一格没课就是没课，不拿别的目的的课顶替
        assertNull(onlyExam.courseForLevel(3, Purpose.HERITAGE))
    }
}

/** 只实现 read 方法的内存课程仓库；[CourseRepository.courseForLevel] 用接口的默认实现。 */
private class StubCourses(private val list: List<CourseSummary>) : CourseRepository {
    override suspend fun courses(): List<CourseSummary> = list
    override suspend fun outline(courseId: String): CourseOutline = error("outline() is not used")
    override suspend fun lesson(lessonId: String): CourseLesson = error("lesson() is not used")
    override suspend fun items(ids: List<String>): List<com.echinese.core.model.course.Item> = emptyList()
    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = error("papers() is not used")
    override suspend fun paper(paperId: String): PaperContent = error("paper() is not used")
}
