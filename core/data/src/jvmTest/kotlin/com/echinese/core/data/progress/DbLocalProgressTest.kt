package com.echinese.core.data.progress

import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.withDatabase
import com.echinese.core.data.mock.MockCourseRepository
import com.echinese.core.model.content.LockReason
import com.echinese.core.model.content.NodeState
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 本机进度：hasProgress、清空、按课程树顺序设定起点。 */
class DbLocalProgressTest {

    private fun repository(db: EchineseDb, delegate: MockCourseRepository = MockCourseRepository()) =
        OverlayCourseRepository(db, delegate, FakeClock())

    @Test
    fun 完成课时后hasProgress为真清空后回到初始状态() = runTest {
        withDatabase { db ->
            val delegate = MockCourseRepository()
            val repo = repository(db, delegate)
            val progress = DbLocalProgress(db, repo, FakeClock())
            val initialStates = delegate.tree("hsk2").first().states
            assertFalse(progress.hasProgress.value)

            repo.completeNode("hsk2", "u3l3", 3)
            assertTrue(progress.hasProgress.value)

            db.kvQueries.put("resume/ls-u3l3", "5|{}")
            db.kvQueries.put("settings", """{"uiLang":"zh"}""")
            db.kvQueries.put("session", """{"userId":"u-1"}""")

            progress.clear()

            assertFalse(progress.hasProgress.value)
            assertEquals(initialStates, repo.tree("hsk2").first().states)
            assertTrue(db.progressOverlayQueries.all().executeAsList().isEmpty())
            assertNull(db.kvQueries.get("resume/ls-u3l3").executeAsOneOrNull())
            assertNotNull(db.kvQueries.get("settings").executeAsOneOrNull())
            assertNotNull(db.kvQueries.get("session").executeAsOneOrNull())
        }
    }

    @Test
    fun 从指定节点开始之前的节点标为完成之后的锁定() = runTest {
        withDatabase { db ->
            val delegate = MockCourseRepository()
            val repo = repository(db, delegate)
            val progress = DbLocalProgress(db, repo, FakeClock())

            progress.startFrom("hsk2", "u3l4")

            val tree = repo.tree("hsk2").first()
            assertEquals(NodeState.Done(3), tree.stateOf("u3l1"))
            assertEquals(NodeState.Done(3), tree.stateOf("u3l2"))
            assertEquals(NodeState.Done(3), tree.stateOf("u3l3"))
            assertEquals(NodeState.Available, tree.stateOf("u3l4"))
            assertEquals(NodeState.Locked(LockReason.Prerequisite), tree.stateOf("u3c1"))
            assertEquals(NodeState.Locked(LockReason.Prerequisite), tree.stateOf("u3l5"))
            assertEquals(NodeState.Locked(LockReason.Prerequisite), tree.stateOf("u3t"))
            assertEquals(NodeState.Locked(LockReason.Prerequisite), tree.stateOf("u4l1"))
            assertEquals(NodeState.Locked(LockReason.Prerequisite), tree.stateOf("x1"))
            assertTrue(progress.hasProgress.value)

            // 起点本身是 Available，之前的是 Done(3)，都写 source = optimistic。
            assertEquals("optimistic", db.progressOverlayQueries.get("u3l1").executeAsOne().source)
            assertEquals("optimistic", db.progressOverlayQueries.get("u3l4").executeAsOne().source)
        }
    }

    @Test
    fun 从第一个节点开始只解锁第一个() = runTest {
        withDatabase { db ->
            val repo = repository(db)
            val progress = DbLocalProgress(db, repo, FakeClock())

            progress.startFrom("hsk2", "u3l1")

            val tree = repo.tree("hsk2").first()
            assertEquals(NodeState.Available, tree.stateOf("u3l1"))
            assertEquals(NodeState.Locked(LockReason.Prerequisite), tree.stateOf("u3l2"))
            assertEquals(NodeState.Locked(LockReason.Prerequisite), tree.stateOf("u3l3"))
            assertEquals(NodeState.Locked(LockReason.Prerequisite), tree.stateOf("u3l4"))
        }
    }

    @Test
    fun 已同步的学习事件也算本机有进度清空后消失() = runTest {
        withDatabase { db ->
            db.learningEventQueries.put(
                id = "e-1",
                ts = 1_000L,
                kind = "answer",
                itemId = null,
                itemVersion = null,
                contextJson = "{}",
                responseJson = null,
                resultJson = null,
                synced = 1L,
            )
            val progress = DbLocalProgress(db, MockCourseRepository(), FakeClock())
            assertTrue(progress.hasProgress.value)

            progress.clear()

            assertFalse(progress.hasProgress.value)
            assertNull(db.learningEventQueries.get("e-1").executeAsOneOrNull())
        }
    }

    @Test
    fun 从第一课开始也算设定过起点清空后恢复() = runTest {
        withDatabase { db ->
            val repo = repository(db)
            val progress = DbLocalProgress(db, repo, FakeClock())
            val first = repo.tree("hsk2").first().nodes.first { it.type != "group" }.id

            progress.startFrom("hsk2", first)
            assertTrue(progress.hasProgress.value)

            progress.clear()
            assertFalse(progress.hasProgress.value)
        }
    }
}
