package com.echinese.core.data.content

import com.echinese.core.data.api.ContentApi
import com.echinese.core.data.api.PaperRepository
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.withDatabase
import com.echinese.core.data.mock.MockContentApi
import com.echinese.core.data.mock.MockPaperRepository
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 缓存优先的试卷仓库：缓存命中直接返回并后台刷新；其余方法原样转给 delegate。 */
class CachedPaperRepositoryTest {

    private fun TestScope.newRepository(
        db: EchineseDb,
        api: ContentApi,
        delegate: PaperRepository = MockPaperRepository(),
    ) = CachedPaperRepository(db, api, this, delegate, FakeClock())

    @Test
    fun 缓存命中后后台刷新新版本() = runTest {
        withDatabase { db ->
            val api = MockContentApi()
            val repo = newRepository(db, api)
            assertEquals(1, repo.paper("pp-hsk4-m1").version)
            advanceUntilIdle()

            api.version = 2
            // 缓存优先：当前读到的仍是旧版本，刷新在后台完成。
            assertEquals(1, repo.paper("pp-hsk4-m1").version)
            advanceUntilIdle()
            assertEquals(
                listOf(2L),
                db.contentBlobQueries.byKind(KIND_PAPER).executeAsList().map { it.version },
            )

            assertEquals(2, repo.paper("pp-hsk4-m1").version)
            advanceUntilIdle()
        }
    }

    @Test
    fun 离线时试卷仍用缓存() = runTest {
        withDatabase { db ->
            val api = MockContentApi()
            val repo = newRepository(db, api)
            repo.paper("pp-hsk4-m1")
            advanceUntilIdle()

            api.failNext = 1
            assertEquals(1, repo.paper("pp-hsk4-m1").version)
            advanceUntilIdle()
        }
    }

    @Test
    fun 无缓存且网络失败时用delegate兜底() = runTest {
        withDatabase { db ->
            val api = MockContentApi().apply { failNext = 1 }
            val delegate = MockPaperRepository()
            val repo = newRepository(db, api, delegate)

            assertEquals(delegate.paper("pp-hsk4-m1"), repo.paper("pp-hsk4-m1"))
            assertTrue(db.contentBlobQueries.byKind(KIND_PAPER).executeAsList().isEmpty())
        }
    }

    @Test
    fun 其余方法转给delegate() = runTest {
        withDatabase { db ->
            val api = MockContentApi()
            val delegate = MockPaperRepository()
            val repo = newRepository(db, api, delegate)

            assertEquals(
                delegate.papers("hsk", "HSK 4").first(),
                repo.papers("hsk", "HSK 4").first(),
            )

            repo.recordResult("pp-hsk4-m2", 190, true)
            assertEquals(
                delegate.predictedScore("HSK 4").first(),
                repo.predictedScore("HSK 4").first(),
            )
            assertEquals("pp-placement", repo.placementPaper().id)
            assertEquals(
                delegate.placementOutcome("pp-placement", mapOf("listening" to 0.9f)),
                repo.placementOutcome("pp-placement", mapOf("listening" to 0.9f)),
            )
        }
    }
}
