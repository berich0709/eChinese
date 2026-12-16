package com.echinese.core.data.study

import com.echinese.core.data.api.Repositories
import com.echinese.core.data.content.CachedCourseRepository
import com.echinese.core.data.content.CachedSyllabusRepository
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.data.mock.MockSpeechRepository
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.study.TodayPlan
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** V-05：用 V-01 的演示内容（不是手写夹具）验证播放仓库能真的把一课展开。 */
class PlayMockContentTest {

    private fun play(): ContentPlayRepository {
        val api = MockContentApi()
        val courses = CachedCourseRepository(api)
        val repositories = Repositories(
            syllabus = CachedSyllabusRepository(api),
            courses = courses,
            study = todayStudy(TodayPlan(date = PLAY_DATE, minutes = 0)),
            speech = MockSpeechRepository(),
        )
        return ContentPlayRepository(repositories.courses, repositories.syllabus, repositories.study)
    }

    @Test
    fun 演示内容整课展开_词卡与语法卡都有内容() = runTest {
        val lesson = assertNotNull(play().lesson(PlayIds.lesson("L-3-04")))

        assertEquals("在饭馆", lesson.title["zh"])
        assertTrue(lesson.steps.size > 10, "一课应该展开出全部步骤")
        assertEquals(1, lesson.steps.count { it.type == "dialogue" })
        assertEquals(1, lesson.steps.count { it.type == "explain_card" })
        assertEquals(3, lesson.steps.count { it.type == "word_card" })
        assertTrue(lesson.steps.filter { it.type == "word_card" }.all { it.payload["word"] != null })

        val grammarCard = lesson.steps.first { it.type == "explain_card" }.payload
        val types = grammarCard.getValue("blocks").jsonArray.map {
            it.jsonObject.getValue("type").jsonPrimitive.content
        }
        assertEquals(listOf("badge", "pattern", "p", "contrast"), types.take(4))
        assertEquals(2, types.count { it == "pitfall" })
        assertTrue(types.count { it == "example" } >= 1, "语法例句要进讲解卡")
        // CC-0：演示内容没有 hints / 题组字段，旧数据解码后取默认值，播放步骤与原来一致。
        assertTrue(lesson.steps.all { it.hints.isEmpty() && it.group == null })
    }
}
