package com.echinese.app.push

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * PU-1：未配置 JPUSH_APPKEY 时极光整套关闭——token() 返回 null，且一次都不访问极光 SDK
 * （与 FCM 没参数时的行为一致）；配置了 AppKey 才读 registrationId。
 *
 * 极光实现本身在 jpush 变体，这个单测跑在变体无关的 src/test 里（默认 fcm 变体也会编译），
 * 所以覆盖的是它调用的纯逻辑（JPushConfig / pushExtrasToMap，见 JPushConfig.kt）。
 */
class JPushConfigTest {

    @Test
    fun `未配置 AppKey 时 token 为 null 且不访问极光`() = runBlocking {
        var calls = 0
        val token = JPushConfig("").token {
            calls += 1
            "registration-id"
        }

        assertNull(token)
        assertEquals(0, calls)
        assertFalse(JPushConfig("").enabled)
    }

    @Test
    fun `配置 AppKey 后读取 registrationId`() = runBlocking {
        assertTrue(JPushConfig("test-appkey").enabled)
        assertEquals("registration-id", JPushConfig("test-appkey").token { "registration-id" })
    }
}
