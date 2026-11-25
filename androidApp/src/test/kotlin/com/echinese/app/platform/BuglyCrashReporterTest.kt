package com.echinese.app.platform

import com.echinese.core.platform.api.CrashReporter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Z-11：BuglyCrashReporter 的本地照写、开关、隐私过滤与 userId 兜底。
 * 通过 [BuglyGateway] 假实现验证，单测不加载腾讯 Bugly SDK。
 */
class BuglyCrashReporterTest {

    @Test
    fun `enabled 为 false 时只写本地，一次都不调用 Bugly`() {
        val local = FakeLocal()
        val bugly = FakeBugly()
        val reporter = BuglyCrashReporter(local, enabled = false, bugly = bugly)

        val error = IllegalStateException("boom")
        reporter.record(error, mapOf("screen" to "lesson"))
        reporter.breadcrumb("lesson.step")
        reporter.setUser("u-1")

        assertEquals(1, local.records.size)
        assertEquals(error, local.records.single().first)
        assertEquals(listOf("lesson.step"), local.breadcrumbs)
        assertEquals(listOf<String?>("u-1"), local.users)
        assertTrue(bugly.userData.isEmpty())
        assertTrue(bugly.exceptions.isEmpty())
        assertTrue(bugly.userIds.isEmpty())
    }

    @Test
    fun `enabled 时本地照写并上报上下文与异常`() {
        val local = FakeLocal()
        val bugly = FakeBugly()
        val reporter = BuglyCrashReporter(local, enabled = true, bugly = bugly)
        val error = IllegalArgumentException("bad")

        reporter.record(error, mapOf("screen" to "lesson", "step" to "s1"))

        assertEquals(1, local.records.size)
        assertEquals(error, local.records.single().first)
        assertEquals(mapOf("screen" to "lesson", "step" to "s1"), local.records.single().second)
        assertEquals(listOf("screen" to "lesson", "step" to "s1"), bugly.userData)
        assertEquals(listOf<Throwable>(error), bugly.exceptions)
    }

    @Test
    fun `敏感键不上报`() {
        val bugly = FakeBugly()
        val reporter = BuglyCrashReporter(FakeLocal(), enabled = true, bugly = bugly)

        reporter.record(
            IllegalStateException("boom"),
            mapOf(
                "phone" to "+62812",
                "sms_code" to "123456",
                "access_token" to "secret",
                "loginCode" to "654321",
                "screen" to "login",
            ),
        )

        assertEquals(listOf("screen" to "login"), bugly.userData)
        assertEquals(1, bugly.exceptions.size)
    }

    @Test
    fun `键只保留字母数字并截断到 50`() {
        val bugly = FakeBugly()
        val reporter = BuglyCrashReporter(FakeLocal(), enabled = true, bugly = bugly)
        val longKey = "a".repeat(60)

        reporter.record(
            IllegalStateException("boom"),
            mapOf("screen-name" to "lesson", "  " to "blank", longKey to "value"),
        )

        assertEquals(listOf("screenname" to "lesson", "a".repeat(50) to "value"), bugly.userData)
    }

    @Test
    fun `breadcrumb 写 last_step 并截断到 200`() {
        val local = FakeLocal()
        val bugly = FakeBugly()
        val reporter = BuglyCrashReporter(local, enabled = true, bugly = bugly)
        val message = "x".repeat(250)

        reporter.breadcrumb(message)

        assertEquals(listOf(message), local.breadcrumbs)
        assertEquals(listOf("last_step" to "x".repeat(200)), bugly.userData)
    }

    @Test
    fun `userId 为空时写 guest`() {
        val local = FakeLocal()
        val bugly = FakeBugly()
        val reporter = BuglyCrashReporter(local, enabled = true, bugly = bugly)

        reporter.setUser(null)
        reporter.setUser("")
        reporter.setUser("  ")
        reporter.setUser("u-9")

        assertEquals(listOf(null, "", "  ", "u-9"), local.users)
        assertEquals(listOf("guest", "guest", "guest", "u-9"), bugly.userIds)
    }
}

private class FakeLocal : CrashReporter {
    val records = mutableListOf<Pair<Throwable, Map<String, String>>>()
    val breadcrumbs = mutableListOf<String>()
    val users = mutableListOf<String?>()

    override fun record(t: Throwable, context: Map<String, String>) {
        records += t to context
    }

    override fun breadcrumb(message: String) {
        breadcrumbs += message
    }

    override fun setUser(id: String?) {
        users += id
    }
}

private class FakeBugly : BuglyGateway {
    val userData = mutableListOf<Pair<String, String>>()
    val exceptions = mutableListOf<Throwable>()
    val userIds = mutableListOf<String>()

    override fun putUserData(key: String, value: String) {
        userData += key to value
    }

    override fun postCaughtException(t: Throwable) {
        exceptions += t
    }

    override fun setUserId(id: String) {
        userIds += id
    }
}
