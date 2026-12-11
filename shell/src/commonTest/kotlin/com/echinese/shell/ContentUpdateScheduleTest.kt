package com.echinese.shell

import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * PF-2 ⑦：后台检查课程新版本的时机（docs/sop/25 第 2.2 节）。
 *
 * 冷启动 / 登录 / 切换账号无条件检查；回到前台只有距上次检查 ≥ 30 分钟才检查。
 * 检查 / 清缓存都在后台协程里跑，不阻塞调用方。
 */
class ContentUpdateScheduleTest {

    private var nowMs = 1_000_000L
    private val clock = Clock { nowMs }

    @Test
    fun 冷启动无条件检查() = runTest {
        var checks = 0
        val schedule = schedule { checks++; false }
        schedule.coldStart()
        advanceUntilIdle()
        assertEquals(1, checks)
    }

    @Test
    fun 回到前台不足30分钟不重复检查() = runTest {
        var checks = 0
        val schedule = schedule { checks++; false }
        schedule.coldStart()
        advanceUntilIdle()
        nowMs += 29 * 60 * 1000L
        schedule.foreground()
        advanceUntilIdle()
        assertEquals(1, checks)
    }

    @Test
    fun 回到前台超过30分钟再检查() = runTest {
        var checks = 0
        val schedule = schedule { checks++; false }
        schedule.coldStart()
        advanceUntilIdle()
        nowMs += 30 * 60 * 1000L
        schedule.foreground()
        advanceUntilIdle()
        assertEquals(2, checks)
    }

    @Test
    fun 登录或切换账号无条件检查并清旧转换缓存() = runTest {
        var checks = 0
        var updated = 0
        val schedule = ContentUpdateSchedule(
            clock = clock,
            scope = this,
            check = { checks++; true },
            onUpdated = { updated++ },
        )
        schedule.coldStart()
        advanceUntilIdle()
        // 不足 30 分钟，前台不检查；但登录 / 切账号强制检查。
        schedule.foreground()
        advanceUntilIdle()
        assertEquals(1, checks)
        schedule.signedIn()
        advanceUntilIdle()
        assertEquals(2, checks)
        assertEquals(2, updated, "每次真的下载到新内容才清旧转换缓存")
    }

    private fun TestScope.schedule(check: suspend () -> Boolean): ContentUpdateSchedule =
        ContentUpdateSchedule(
            clock = this@ContentUpdateScheduleTest.clock,
            scope = this,
            check = check,
            onUpdated = {},
        )
}
