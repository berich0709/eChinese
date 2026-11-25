package com.echinese.core.data.study

import com.echinese.core.model.Langs
import com.echinese.core.model.v2.PlayIds
import com.echinese.core.model.v2.TodayPlanV2
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** V-05：今日计划三段展开与题组播放。 */
class V2PlayTodayTest {

    private fun play(plan: TodayPlanV2 = threePartPlan()): ContentPlayRepository {
        val repos = playRepositories(plan)
        return ContentPlayRepository(repos.courses, repos.syllabus, repos.study)
    }

    @Test
    fun 今天按复习_环节_练习依次展开() = runTest {
        val playId = PlayIds.today(PLAY_DATE)
        val lesson = assertNotNull(play().lesson(playId))

        assertEquals(playId, lesson.id)
        assertEquals("今天的学习", lesson.title[Langs.ZH])
        assertEquals(
            listOf("single_choice", "single_choice", "explain_card", "fill_blank", "single_choice"),
            lesson.steps.map { it.type },
        )
        assertEquals(listOf(null, null, "grammar", "grammar", null), lesson.steps.map { it.section })
        // 只有复习段的题带 review 标签；今日环节里的题按课内规则展开。
        assertEquals(listOf("review", "review", null, null, null), lesson.steps.map { it.tag })
        assertEquals(reviewItemIds, lesson.steps.take(2).map { it.itemId })
        assertEquals(drillItemIds, lesson.steps.takeLast(1).map { it.itemId })
    }

    @Test
    fun 今天没有段落时是空课时() = runTest {
        val lesson = assertNotNull(play(TodayPlanV2(date = PLAY_DATE, minutes = 0)).lesson(PlayIds.today(PLAY_DATE)))

        assertTrue(lesson.steps.isEmpty())
        assertEquals("Today's study", lesson.title[Langs.EN])
    }

    @Test
    fun 环节段内容不存在时跳过该段() = runTest {
        val plan = TodayPlanV2(
            date = PLAY_DATE,
            minutes = 0,
            parts = threePartPlan().parts.map {
                if (it.lessonId != null) it.copy(lessonId = "L-missing") else it
            },
        )
        val lesson = assertNotNull(play(plan).lesson(PlayIds.today(PLAY_DATE)))

        // 缺课内容时 FakeCourses 返回空课，环节段没有步骤；复习与练习段照常。
        assertEquals(listOf("single_choice", "single_choice", "single_choice"), lesson.steps.map { it.type })
    }

    @Test
    fun 题组按itemIds顺序播放_未知题跳过() = runTest {
        val ids = listOf("it-drill-1", "it-missing", "it-review-2")
        val lesson = assertNotNull(play().lesson(PlayIds.items("weak", ids)))

        assertEquals(ids.filter { it != "it-missing" }, lesson.steps.map { it.itemId })
        assertTrue(lesson.steps.all { it.section == null && it.tag == null })
        assertEquals("今天的学习", lesson.title[Langs.ZH])
    }
}
