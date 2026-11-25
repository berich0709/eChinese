package com.echinese.app.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * Y-06：本机没有 Firebase 参数（local.properties 为空）时，推送所有路径都必须关闭——
 * token() 返回 null，且一次都不调用 Firebase / 权限请求。
 */
class FcmPushServiceTest {

    @Test
    fun `四个参数都为空时 token 为 null 且不调用 Firebase`() = runBlocking {
        val gateway = RecordingGateway("fcm-token")
        val permission = RecordingPermission(true)
        val service = FcmPushService(FirebaseConfig("", "", "", ""), gateway, permission)

        assertNull(service.token())
        assertEquals(0, gateway.calls)

        assertFalse(service.requestPermission())
        assertEquals(0, permission.calls)
    }

    @Test
    fun `缺任一参数都关闭推送`() = runBlocking {
        val configs = listOf(
            FirebaseConfig(projectId = "", appId = "app", apiKey = "key", senderId = "sender"),
            FirebaseConfig(projectId = "project", appId = "", apiKey = "key", senderId = "sender"),
            FirebaseConfig(projectId = "project", appId = "app", apiKey = "", senderId = "sender"),
            FirebaseConfig(projectId = "project", appId = "app", apiKey = "key", senderId = ""),
        )
        configs.forEach { config ->
            val gateway = RecordingGateway("fcm-token")
            val service = FcmPushService(config, gateway, RecordingPermission(true))
            assertNull(service.token())
            assertEquals(0, gateway.calls)
        }
    }

    @Test
    fun `参数齐全时读取 token 并转发权限请求`() = runBlocking {
        val gateway = RecordingGateway("fcm-token")
        val permission = RecordingPermission(true)
        val service = FcmPushService(FirebaseConfig("project", "app", "key", "sender"), gateway, permission)

        assertEquals("fcm-token", service.token())
        assertEquals(1, gateway.calls)
        assertTrue(service.requestPermission())
        assertEquals(1, permission.calls)
    }

    @Test
    fun `读取 token 抛异常时返回 null 而不是崩溃`() = runBlocking {
        var calls = 0
        val service = FcmPushService(
            FirebaseConfig("project", "app", "key", "sender"),
            FcmGateway {
                calls += 1
                error("firebase unavailable")
            },
            RecordingPermission(false),
        )

        assertNull(service.token())
        assertEquals(1, calls)
        assertFalse(service.requestPermission())
    }

    @Test
    fun `权限被拒绝时 requestPermission 返回 false`() = runBlocking {
        val service = FcmPushService(
            FirebaseConfig("project", "app", "key", "sender"),
            RecordingGateway("fcm-token"),
            RecordingPermission(false),
        )

        assertFalse(service.requestPermission())
    }
}

private class RecordingGateway(private val result: String?) : FcmGateway {
    var calls = 0
    override suspend fun token(): String? {
        calls += 1
        return result
    }
}

private class RecordingPermission(private val granted: Boolean) : NotificationPermission {
    var calls = 0
    override suspend fun request(): Boolean {
        calls += 1
        return granted
    }
}
