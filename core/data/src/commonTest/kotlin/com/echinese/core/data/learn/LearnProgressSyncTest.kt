package com.echinese.core.data.learn

import com.echinese.core.data.api.LearnProgressApi
import com.echinese.core.data.study.LessonProgressMerger
import com.echinese.core.model.account.Session
import com.echinese.core.model.learn.LearnEvent
import com.echinese.core.model.learn.LearnEventResult
import com.echinese.core.model.learn.LearnLessonProgress
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 课级进度同步（CT-3 ④）：登录后对选课表里的每门课读进度并合并；游客不问。 */
class LearnProgressSyncTest {

    @Test
    fun 登录后对每门课读进度并合并() = runTest {
        val api = FakeApi(
            mapOf(
                "cr_a" to listOf(progress("ls_a1", completedAt = 100L)),
                "cr_b" to listOf(progress("ls_b1", completedAt = 200L)),
                "cr_missing" to null,
            ),
        )
        val merger = FakeMerger()
        val sync = LearnProgressSync(api, { listOf("cr_a", "cr_b", "cr_missing", "cr_a") }, merger, { session() })

        sync.sync()

        assertEquals(listOf("cr_a", "cr_b", "cr_missing"), api.requested)
        assertEquals(2, merger.merged.size)
        assertEquals("ls_a1", merger.merged[0].single().lessonId)
        assertEquals("ls_b1", merger.merged[1].single().lessonId)
    }

    @Test
    fun 游客不请求() = runTest {
        val api = FakeApi(emptyMap())
        val merger = FakeMerger()
        val sync = LearnProgressSync(api, { listOf("cr_a") }, merger, { Session("guest", guest = true) })

        sync.sync()

        assertTrue(api.requested.isEmpty())
        assertTrue(merger.merged.isEmpty())
    }

    @Test
    fun 单门课失败不阻塞其它课() = runTest {
        val api = FakeApi(
            mapOf("cr_a" to listOf(progress("ls_a1", completedAt = 100L)), "cr_b" to null),
        )
        val merger = FakeMerger()
        val sync = LearnProgressSync(api, { listOf("cr_a", "cr_b") }, merger, { session() })

        sync.sync()

        assertEquals(1, merger.merged.size)
        assertEquals("cr_a", api.requested.first())
    }

    private fun session() = Session(userId = "u-1", accessToken = "learn.session_token=tok")

    private fun progress(lessonId: String, completedAt: Long?) = LearnLessonProgress(
        lessonId = lessonId,
        startedAtMs = 10L,
        completedAtMs = completedAt,
        lastActivityAtMs = completedAt,
    )

    private class FakeMerger : LessonProgressMerger {
        val merged = mutableListOf<List<LearnLessonProgress>>()
        override suspend fun mergeCompleted(progress: List<LearnLessonProgress>) {
            merged += progress
        }
    }

    private class FakeApi(
        private val byCourse: Map<String, List<LearnLessonProgress>?>,
    ) : LearnProgressApi {
        val requested = mutableListOf<String>()

        override suspend fun sendEvents(events: List<LearnEvent>): LearnEventResult = LearnEventResult()

        override suspend fun progress(courseId: String): List<LearnLessonProgress>? {
            requested += courseId
            if (courseId == "cr_b" && byCourse[courseId] == null) throw IllegalStateException("network")
            return byCourse[courseId]
        }
    }
}
