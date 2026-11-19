package com.echinese.core.data.progress

import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.withDatabase
import com.echinese.core.data.mock.MockCourseRepository
import com.echinese.core.model.content.LockReason
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.content.NodeTree
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 乐观进度：completion 写 overlay、解锁下一节、重启后仍生效、服务端纠正。 */
class OverlayCourseRepositoryTest {

    private fun repository(db: EchineseDb, delegate: MockCourseRepository = MockCourseRepository()) =
        OverlayCourseRepository(db, delegate, FakeClock())

    @Test
    fun 完成课时后下一节解锁且重启后仍然有效() = runTest {
        withDatabase { db ->
            val repo = repository(db)
            repo.completeNode("hsk2", "u3l3", 3)

            val tree = repo.tree("hsk2").first()
            assertEquals(NodeState.Done(3), tree.stateOf("u3l3"))
            assertEquals(NodeState.Available, tree.stateOf("u3l4"))
            assertEquals("optimistic", db.progressOverlayQueries.get("u3l3").executeAsOne().source)
            assertEquals("optimistic", db.progressOverlayQueries.get("u3l4").executeAsOne().source)

            // 重启：新建仓库读同一个数据库（delegate 也重新创建，模拟进程重启）。
            val reopened = repository(db)
            val afterRestart = reopened.tree("hsk2").first()
            assertEquals(NodeState.Done(3), afterRestart.stateOf("u3l3"))
            assertEquals(NodeState.Available, afterRestart.stateOf("u3l4"))
        }
    }

    @Test
    fun 星级只升不降() = runTest {
        withDatabase { db ->
            val repo = repository(db)
            // 初始 u3l2 是 Done(2)。
            repo.completeNode("hsk2", "u3l2", 3)
            assertEquals(NodeState.Done(3), repo.tree("hsk2").first().stateOf("u3l2"))

            repo.completeNode("hsk2", "u3l2", 1)
            assertEquals(NodeState.Done(3), repo.tree("hsk2").first().stateOf("u3l2"))
        }
    }

    @Test
    fun 已完成的后续节点不被解锁提示回退() = runTest {
        withDatabase { db ->
            val repo = repository(db)
            repo.completeNode("hsk2", "u3l3", 3)
            repo.completeNode("hsk2", "u3l4", 2)
            assertEquals(NodeState.Done(2), repo.tree("hsk2").first().stateOf("u3l4"))

            // 再完成 u3l3 会再次解锁 u3l4；已 Done 的节点不能退回 Available。
            repo.completeNode("hsk2", "u3l3", 1)
            val tree = repo.tree("hsk2").first()
            assertEquals(NodeState.Done(3), tree.stateOf("u3l3"))
            assertEquals(NodeState.Done(2), tree.stateOf("u3l4"))
        }
    }

    @Test
    fun 已订阅的树在完成节点后刷新() = runTest {
        withDatabase { db ->
            val repo = repository(db)
            val values = mutableListOf<NodeTree>()
            val job = launch { repo.tree("hsk2").toList(values) }
            advanceUntilIdle()
            assertTrue(values.isNotEmpty())

            repo.completeNode("hsk2", "u3l3", 3)
            advanceUntilIdle()

            assertEquals(NodeState.Done(3), values.last().stateOf("u3l3"))
            assertEquals(NodeState.Available, values.last().stateOf("u3l4"))
            job.cancel()
        }
    }

    @Test
    fun 服务端状态覆盖乐观状态() = runTest {
        withDatabase { db ->
            val repo = repository(db)
            repo.completeNode("hsk2", "u3l3", 3)
            repo.applyServerStates(
                "hsk2",
                mapOf(
                    "u3l3" to NodeState.Done(1),
                    "u3l4" to NodeState.Locked(LockReason.Prerequisite),
                ),
            )

            val tree = repo.tree("hsk2").first()
            assertEquals(NodeState.Done(1), tree.stateOf("u3l3"))
            assertEquals(NodeState.Locked(LockReason.Prerequisite), tree.stateOf("u3l4"))
            assertEquals("server", db.progressOverlayQueries.get("u3l3").executeAsOne().source)
            assertEquals("server", db.progressOverlayQueries.get("u3l4").executeAsOne().source)
        }
    }
}
