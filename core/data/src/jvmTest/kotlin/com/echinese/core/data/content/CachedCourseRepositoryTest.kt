package com.echinese.core.data.content

import com.echinese.core.data.api.ContentApi
import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.withDatabase
import com.echinese.core.data.mock.MockContentApi
import com.echinese.core.data.mock.MockCourseRepository
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.content.NodeTree
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 缓存优先的课程仓库：JVM 内存数据库 + MockContentApi + runTest。
 * 后台刷新跑在 TestScope 上，用 advanceUntilIdle 推进；长期订阅在断言后取消。
 */
class CachedCourseRepositoryTest {

    private fun TestScope.newRepository(
        db: EchineseDb,
        api: ContentApi,
        delegate: CourseRepository = MockCourseRepository(),
    ) = CachedCourseRepository(db, api, this, delegate, FakeClock())

    @Test
    fun 缓存命中时只做版本确认不再发内容() = runTest {
        withDatabase { db ->
            val api = MockContentApi()
            val repo = newRepository(db, api)
            repo.tree("hsk2").first()
            advanceUntilIdle()
            val callsAfterLoad = api.calls
            assertEquals(1, callsAfterLoad)

            val values = mutableListOf<NodeTree>()
            val job = launch { repo.tree("hsk2").toList(values) }
            advanceUntilIdle()

            // 只发出缓存；服务端 knownVersion 一致返回 null，不产生新内容。
            assertEquals(1, values.size)
            assertEquals(1, values.single().version)
            assertEquals(callsAfterLoad + 1, api.calls)
            assertEquals(1, db.contentBlobQueries.byKind(KIND_TREE).executeAsList().size)
            job.cancel()
        }
    }

    @Test
    fun 服务端版本更新后先发缓存再发新值() = runTest {
        withDatabase { db ->
            val api = MockContentApi()
            val repo = newRepository(db, api)
            repo.tree("hsk2").first()
            advanceUntilIdle()

            api.version = 2
            val values = repo.tree("hsk2").take(2).toList()

            assertEquals(listOf(1, 2), values.map { it.version })
            assertEquals(
                listOf(2L),
                db.contentBlobQueries.byKind(KIND_TREE).executeAsList().map { it.version },
            )
        }
    }

    @Test
    fun 离线时只用缓存且不崩溃() = runTest {
        withDatabase { db ->
            val api = MockContentApi()
            val repo = newRepository(db, api)
            repo.tree("hsk2").first()
            advanceUntilIdle()

            api.failNext = 1
            val values = mutableListOf<NodeTree>()
            val job = launch { repo.tree("hsk2").toList(values) }
            advanceUntilIdle()

            assertEquals(1, values.size)
            assertEquals(1, values.single().version)
            job.cancel()
        }
    }

    @Test
    fun 正在学的课时固定旧版本() = runTest {
        withDatabase { db ->
            val api = MockContentApi()
            val repo = newRepository(db, api)
            assertEquals(1, repo.lesson("ls-u3l3").version)
            advanceUntilIdle()
            repo.pin("ls-u3l3")

            api.version = 2
            assertEquals(1, repo.lesson("ls-u3l3").version)
            advanceUntilIdle()

            // 后台刷新已经把新版本写进缓存，但固定中的课时继续返回旧版本。
            assertEquals(
                setOf(1L, 2L),
                db.contentBlobQueries.byKind(KIND_LESSON).executeAsList().map { it.version }.toSet(),
            )
            assertEquals(1, repo.lesson("ls-u3l3").version)
            advanceUntilIdle()

            repo.unpin("ls-u3l3")
            assertEquals(2, repo.lesson("ls-u3l3").version)
            advanceUntilIdle()
        }
    }

    @Test
    fun 无缓存且网络失败时用delegate兜底() = runTest {
        withDatabase { db ->
            val api = MockContentApi().apply { failNext = 2 }
            val delegate = MockCourseRepository()
            val repo = newRepository(db, api, delegate)

            val tree = repo.tree("hsk2").first()
            assertEquals(delegate.tree("hsk2").first().nodes.size, tree.nodes.size)
            assertTrue(db.contentBlobQueries.byKind(KIND_TREE).executeAsList().isEmpty())

            val lesson = repo.lesson("ls-u3l3")
            assertEquals(delegate.lesson("ls-u3l3"), lesson)
            assertTrue(db.contentBlobQueries.byKind(KIND_LESSON).executeAsList().isEmpty())
        }
    }

    @Test
    fun 完成节点后已订阅的tree流随之更新() = runTest {
        withDatabase { db ->
            val api = MockContentApi()
            val repo = newRepository(db, api)
            val values = mutableListOf<NodeTree>()
            val job = launch { repo.tree("hsk2").toList(values) }
            advanceUntilIdle()
            assertEquals(NodeState.Available, values.last().stateOf("u3l3"))

            repo.completeNode("hsk2", "u3l3", 3)
            advanceUntilIdle()

            assertEquals(NodeState.Done(3), values.last().stateOf("u3l3"))
            assertEquals(NodeState.Available, values.last().stateOf("u3l4"))
            job.cancel()
        }
    }

    @Test
    fun 课程列表缓存优先() = runTest {
        withDatabase { db ->
            val api = MockContentApi()
            val repo = newRepository(db, api)
            val first = repo.courses("hsk").first()
            assertEquals(7, first.count { it.kind == "main" })
            assertEquals(1, db.contentBlobQueries.byKind(KIND_COURSE_LIST).executeAsList().size)

            // 缓存命中且网络失败时仍然返回缓存列表。
            api.failNext = 1
            assertEquals(first, repo.courses("hsk").first())
        }
    }
}
