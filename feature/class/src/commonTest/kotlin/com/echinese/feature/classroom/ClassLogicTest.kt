package com.echinese.feature.classroom

import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.classroom.Assignment
import com.echinese.core.model.classroom.ClassInfo
import com.echinese.core.model.classroom.ScheduledExam
import com.echinese.core.model.route.Route
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 统一考试按钮状态、作业胶囊状态和文案表完整性。 */
class ClassLogicTest {
    private val en = Strings(Langs.EN, listOf(ClassStrings, DesignStrings))

    private val exam = ScheduledExam(
        id = "ex-1",
        classId = "c-1",
        paperId = "p-1",
        title = LocalizedText.of("en" to "Mock"),
        opensAtMs = 1_000L,
        closesAtMs = 2_000L,
    )

    @Test
    fun `开考前未开放`() {
        assertEquals(ExamAvailability.NotOpen, examAvailability(1_000L, 2_000L, 999L))
        assertEquals("class.exam.button_not_open", examButtonKey(ExamAvailability.NotOpen))
    }

    @Test
    fun `开考时刻到结束前进行中`() {
        assertEquals(ExamAvailability.Open, examAvailability(1_000L, 2_000L, 1_000L))
        assertEquals(ExamAvailability.Open, examAvailability(1_000L, 2_000L, 1_999L))
        assertEquals("class.exam.button_start", examButtonKey(ExamAvailability.Open))
    }

    @Test
    fun `结束时刻起已结束`() {
        assertEquals(ExamAvailability.Closed, examAvailability(1_000L, 2_000L, 2_000L))
        assertEquals(ExamAvailability.Closed, examAvailability(1_000L, 2_000L, 9_999L))
        assertEquals("class.exam.button_closed", examButtonKey(ExamAvailability.Closed))
    }

    @Test
    fun `只有进行中的统一考试能进入作答页`() {
        assertNull(examRoute(exam, ExamAvailability.NotOpen))
        assertEquals(Route.PaperRoute("p-1", "exam"), examRoute(exam, ExamAvailability.Open))
        assertNull(examRoute(exam, ExamAvailability.Closed))
    }

    @Test
    fun `老师评分优先于进度和已完成`() {
        val graded = Assignment(
            id = "a-1",
            classId = "c-1",
            title = "Writing",
            kind = "writing",
            progressDone = 1,
            progressTotal = 3,
            teacherScore = 85,
            done = true,
        )
        assertEquals(AssignmentBadge.TeacherScore(85), assignmentBadge(graded))
    }

    @Test
    fun `未完成作业显示进度`() {
        val lesson = Assignment(
            id = "a-2",
            classId = "c-1",
            title = "Lesson",
            kind = "lesson",
            progressDone = 2,
            progressTotal = 3,
        )
        assertEquals(AssignmentBadge.Progress(2, 3), assignmentBadge(lesson))
    }

    @Test
    fun `进度越界时收敛到合法范围`() {
        val lesson = Assignment(
            id = "a-3",
            classId = "c-1",
            title = "Lesson",
            kind = "lesson",
            progressDone = 5,
            progressTotal = 3,
        )
        assertEquals(AssignmentBadge.Progress(3, 3), assignmentBadge(lesson))
    }

    @Test
    fun `已完成且没有评分显示已完成`() {
        val lesson = Assignment(
            id = "a-4",
            classId = "c-1",
            title = "Lesson",
            kind = "lesson",
            progressDone = 3,
            progressTotal = 3,
            done = true,
        )
        assertEquals(AssignmentBadge.Done, assignmentBadge(lesson))
    }

    @Test
    fun `没有进度和评分时不显示胶囊`() {
        val assignment = Assignment(id = "a-5", classId = "c-1", title = "Task", kind = "speaking")
        assertNull(assignmentBadge(assignment))
    }

    @Test
    fun `机构行副标题省略缺失字段`() {
        val info = ClassInfo(
            id = "c-1",
            orgId = "o-1",
            orgName = "Acme",
            name = "HSK 4",
            teacherName = "Lin",
            schedule = "Sat",
        )
        assertEquals("HSK 4 · Sat · Teacher Lin", classMeta(info, en))
        assertEquals("HSK 4", classMeta(info.copy(schedule = null, teacherName = null), en))
    }

    @Test
    fun `截止提示按日历日计算`() {
        val day = 86_400_000L
        assertEquals("Due tomorrow", assignmentDueLabel(day, 0L, en, TimeZone.UTC))
        assertEquals("Due today", assignmentDueLabel(3_600_000L, 0L, en, TimeZone.UTC))
        assertEquals("Due in 2 days", assignmentDueLabel(2 * day, 0L, en, TimeZone.UTC))
        assertEquals("Overdue", assignmentDueLabel(-day, 0L, en, TimeZone.UTC))
    }

    @Test
    fun `作业副标题组合类型和截止提示`() {
        val lesson = Assignment(
            id = "a-6",
            classId = "c-1",
            title = "Lesson",
            kind = "lesson",
            dueAtMs = 86_400_000L,
        )
        assertEquals("Lesson · Due tomorrow", assignmentSubtitle(lesson, 0L, en, TimeZone.UTC))
        assertEquals("Lesson", assignmentSubtitle(lesson.copy(dueAtMs = null), 0L, en, TimeZone.UTC))
    }

    @Test
    fun `老师评语带作者`() {
        assertEquals("Lin: Good", commentText("Good", "Lin", en))
        assertEquals("Good", commentText("Good", null, en))
    }

    @Test
    fun `文案表三种语言完整`() {
        assertEquals(emptyList(), ClassStrings.problems())
    }
}
