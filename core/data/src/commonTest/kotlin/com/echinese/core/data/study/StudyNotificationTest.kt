package com.echinese.core.data.study

import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.Goal
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * P1-13：只有学习键（目标 / 收藏 / 练熟 / 环节 / 作答）变化才通知学习仓库；
 * 一批写入合并成一次通知；视频续播位置写入不触发学习仓库重算；读写都切到注入的调度器。
 */
class StudyNotificationTest {

    private val t = 1_000_000_000_000L

    @Test
    fun P1_13_只有学习键写入才通知() {
        val store = MemoryStudyStore()
        var notifications = 0
        store.observe { notifications++ }

        // 非学习键：设置 / 视频续播 / 分数快照都不通知。
        store.put("app.config", "{}")
        store.put(VIDEO_POSITION_PREFIX + "video_a", "12000")
        store.put(scoreKey("2026-11-21"), "{}")
        assertEquals(0, notifications)

        // 学习键逐个通知。
        store.put(KEY_GOAL, "{}")
        store.put(KEY_FAVORITES, "[]")
        store.put(KEY_FAMILIAR, "[]")
        store.put(KEY_SECTION_LOG, "[]")
        store.put(lessonProgressKey("L-3-04"), "{}")
        assertEquals(5, notifications)
    }

    @Test
    fun P1_13_同一批写入只通知一次() {
        val store = MemoryStudyStore()
        var notifications = 0
        store.observe { notifications++ }

        store.transaction {
            store.put(attempt("a", listOf("W-1"), t, true))
            store.put(attempt("b", listOf("W-2"), t + 1, true))
            store.put(KEY_GOAL, "{}")
            store.put(KEY_FAVORITES, "[]")
        }

        assertEquals(1, notifications, "同一批写入只通知一次")
    }

    @Test
    fun P1_13_视频续播位置写入不触发学习仓库重算() = runTest {
        val store = MemoryStudyStore()
        val repo = LocalStudyRepository(
            store,
            FakeCourses(),
            testSyllabus(),
            FakeClock(t),
            TimeZone.UTC,
            io = Dispatchers.Unconfined,
        )
        var emissions = 0
        val job = launch(Dispatchers.Unconfined) { repo.hasAttempts().collect { emissions++ } }
        runCurrent()
        val before = emissions
        assertTrue(before >= 1, "订阅时应先发一次当前值")

        store.put(VIDEO_POSITION_PREFIX + "video_a", "12000")
        runCurrent()

        assertEquals(before, emissions, "视频续播位置不是学习键，不应让学习仓库的流重算")
        job.cancel()
    }

    @Test
    fun P1_13_仓库读写切到注入的调度器() = runTest {
        val io = FlagDispatcher(StandardTestDispatcher(testScheduler))
        val base = MemoryStudyStore()
        var checking = false
        var touchedOffDispatcher = false
        fun check() {
            if (checking && !io.inDispatch) touchedOffDispatcher = true
        }
        val store = object : StudyStore by base {
            override fun get(key: String): String? {
                check()
                return base.get(key)
            }

            override fun put(key: String, value: String) {
                check()
                base.put(key, value)
            }

            override fun put(attempt: Attempt) {
                check()
                base.put(attempt)
            }
        }
        val repo = LocalStudyRepository(
            store,
            FakeCourses(),
            testSyllabus(),
            FakeClock(t),
            TimeZone.UTC,
            io = io,
        )

        checking = true
        repo.setGoal(Goal(level = 3))
        repo.record(listOf(attempt("a", listOf("W-1"), t, true)))

        assertTrue(io.dispatches > 0, "读写应经过注入的调度器")
        assertFalse(touchedOffDispatcher, "store 的读写都必须在注入的调度器上执行")
    }

    @Test
    fun P1_13_启动快照也在注入的调度器上读取() = runTest {
        val io = FlagDispatcher(StandardTestDispatcher(testScheduler))
        val base = MemoryStudyStore()
        var checking = false
        var touchedOffDispatcher = false
        val store = object : StudyStore by base {
            override fun get(key: String): String? {
                if (checking && !io.inDispatch) touchedOffDispatcher = true
                return base.get(key)
            }
        }
        val scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        val repo = LocalStudyRepository(
            store,
            FakeCourses(),
            testSyllabus(),
            FakeClock(t),
            TimeZone.UTC,
            io = io,
            scope = scope,
        )
        checking = true
        advanceUntilIdle()
        checking = false
        scope.cancel()

        assertTrue(repo.ready.value, "启动快照读完")
        assertTrue(io.dispatches > 0)
        assertFalse(touchedOffDispatcher, "启动快照读取也必须在注入的调度器上")
    }

    /** 包装 StandardTestDispatcher，记录 block 执行期间是否在注入的调度器上。 */
    private class FlagDispatcher(private val delegate: CoroutineDispatcher) : CoroutineDispatcher() {
        var dispatches = 0
        var inDispatch = false

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            dispatches++
            delegate.dispatch(context) {
                inDispatch = true
                try {
                    block.run()
                } finally {
                    inDispatch = false
                }
            }
        }
    }
}
