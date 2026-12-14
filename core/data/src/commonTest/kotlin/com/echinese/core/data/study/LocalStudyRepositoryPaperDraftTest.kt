package com.echinese.core.data.study

import com.echinese.core.model.account.LocalOwner
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * RB-5：试卷草稿 / 待提交成绩在本机 kv 的读写（按 owner 隔离）。
 * 内容 JSON 由考试板块定义，仓库只原样存取。
 */
class LocalStudyRepositoryPaperDraftTest {
    private val t = 1_000_000_000_000L

    private fun repository(store: StudyStore): LocalStudyRepository =
        LocalStudyRepository(store, FakeCourses(), testSyllabus(), FakeClock(t), TimeZone.UTC)

    @Test
    fun 草稿按试卷存取_删除后读不到() = runTest {
        val store = MemoryStudyStore()
        val repo = repository(store)

        assertNull(repo.paperDraft("mock-1"))
        repo.putPaperDraft("mock-1", """{"startedAtMs":1}""")
        repo.putPaperDraft("mock-2", """{"startedAtMs":2}""")

        assertEquals("""{"startedAtMs":1}""", repo.paperDraft("mock-1"))
        assertEquals("""{"startedAtMs":2}""", repo.paperDraft("mock-2"))
        // 新实例（模拟重启）从同一 store 读回。
        assertEquals("""{"startedAtMs":1}""", repository(store).paperDraft("mock-1"))

        repo.putPaperDraft("mock-1", null)

        assertNull(repo.paperDraft("mock-1"))
        assertEquals("""{"startedAtMs":2}""", repo.paperDraft("mock-2"))
    }

    @Test
    fun 待提交成绩按试卷读写_删除后读不到() = runTest {
        val store = MemoryStudyStore()
        val repo = repository(store)

        assertTrue(repo.pendingPaperResults().isEmpty())
        repo.putPendingPaperResult("mock-1", """{"total":1}""")
        repo.putPendingPaperResult("mock-2", """{"total":2}""")

        assertEquals(
            mapOf("mock-1" to """{"total":1}""", "mock-2" to """{"total":2}"""),
            repo.pendingPaperResults(),
        )
        assertEquals(
            mapOf("mock-1" to """{"total":1}""", "mock-2" to """{"total":2}"""),
            repository(store).pendingPaperResults(),
        )

        repo.putPendingPaperResult("mock-1", null)

        assertEquals(mapOf("mock-2" to """{"total":2}"""), repo.pendingPaperResults())
    }

    @Test
    fun 草稿与待提交按owner隔离() = runTest {
        var owner = "u-a"
        val store = MemoryStudyStore(owner = { owner })
        val repo = repository(store)

        repo.putPaperDraft("mock-1", "a-draft")
        repo.putPendingPaperResult("mock-1", "a-pending")

        owner = "u-b"
        store.notifyChanged()
        assertNull(repo.paperDraft("mock-1"))
        assertTrue(repo.pendingPaperResults().isEmpty())

        repo.putPaperDraft("mock-1", "b-draft")
        repo.putPendingPaperResult("mock-1", "b-pending")

        owner = "u-a"
        store.notifyChanged()
        assertEquals("a-draft", repo.paperDraft("mock-1"))
        assertEquals(mapOf("mock-1" to "a-pending"), repo.pendingPaperResults())

        owner = LocalOwner.GUEST
        store.notifyChanged()
        assertNull(repo.paperDraft("mock-1"))
        assertTrue(repo.pendingPaperResults().isEmpty())
    }
}
