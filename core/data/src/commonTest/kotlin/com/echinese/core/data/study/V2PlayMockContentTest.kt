package com.echinese.core.data.study

import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.data.content.v2.CachedCourseRepositoryV2
import com.echinese.core.data.content.v2.CachedSyllabusRepository
import com.echinese.core.data.content.v2.MockContentApiV2
import com.echinese.core.data.mock.v2.MockSpeechRepository
import com.echinese.core.model.v2.PlayIds
import com.echinese.core.model.v2.TodayPlanV2
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** V-05：用 V-01 的演示内容（不是手写夹具）验证播放仓库能真的把一课展开。 */
class V2PlayMockContentTest {

    private fun play(): ContentPlayRepository {
        val api = MockContentApiV2()
        val courses = CachedCourseRepositoryV2(api)
        val repositories = RepositoriesV2(
            syllabus = CachedSyllabusRepository(api),
            courses = courses,
            study = todayStudy(TodayPlanV2(date = PLAY_DATE, minutes = 0)),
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
    }
}
