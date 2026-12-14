package com.echinese.shell

import com.echinese.core.model.account.Session
import com.echinese.core.platform.api.CrashReporter
import com.echinese.core.platform.fake.fakePlatform
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Z-11：AppGraph 在会话变化时把 userId 交给平台 CrashReporter（未登录传 null，
 * Android 壳的 BuglyCrashReporter 会写成 guest）。
 */
class CrashUserWiringTest {

    @Test
    fun `会话变化时同步崩溃上报用户 id`() = runTest {
        val crash = RecordingCrash()
        withGraph(
            AppGraph(
                fakePlatform().copy(crash = crash),
                mode = DataSourceMode.Demo,
                scope = backgroundScope,
            )
        ) { graph ->
            runCurrent()
            assertEquals(listOf<String?>(null), crash.userIds)

            graph.repos.account.signIn(Session("u-100"))
            runCurrent()
            assertEquals(listOf(null, "u-100"), crash.userIds)

            graph.repos.account.signOut()
            runCurrent()
            assertEquals(listOf(null, "u-100", null), crash.userIds)
        }
    }

    private class RecordingCrash : CrashReporter {
        val userIds = mutableListOf<String?>()

        override fun record(t: Throwable, context: Map<String, String>) {}

        override fun breadcrumb(message: String) {}

        override fun setUser(id: String?) {
            userIds += id
        }
    }
}
