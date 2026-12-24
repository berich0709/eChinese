package com.echinese.shell

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.data.api.MemoryAccount
import com.echinese.core.model.account.Session
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 启动续期三个分支（sop/22）：新会话写回 / 失效登出 / 网络错误保留本地会话。 */
class SessionRenewalTest {
    private val config = ApiConfig("http://127.0.0.1:3000", "http://127.0.0.1:5173")
    private val session = Session(
        userId = "u-1",
        displayName = "Rina",
        email = "rina@example.com",
        accessToken = "learn.session_token=a.b",
        expiresAtMs = 1_000L,
    )

    @Test
    fun `返回新会话时写回并续期`() = runTest {
        val renewed = session.copy(expiresAtMs = 2_000L)
        val account = MemoryAccount(session)
        val api = FakeRenewalApi(result = renewed)

        val result = renewSession(account, api, config)

        assertEquals(SessionRenewalResult.Renewed, result)
        assertEquals(renewed, account.session.value)
        assertEquals(session, api.requested)
    }

    @Test
    fun `返回 null 时本地登出并标记过期`() = runTest {
        val account = MemoryAccount(session)
        val api = FakeRenewalApi(result = null)

        val result = renewSession(account, api, config)

        assertEquals(SessionRenewalResult.Expired, result)
        assertNull(account.session.value)
        assertEquals(session, api.requested)
    }

    @Test
    fun `网络错误保留本地会话`() = runTest {
        val account = MemoryAccount(session)
        val api = FakeRenewalApi(failure = AuthException(AuthError.Network))

        val result = renewSession(account, api, config)

        assertEquals(SessionRenewalResult.Unchanged, result)
        assertEquals(session, account.session.value)
    }

    @Test
    fun `服务端明确未认证时登出`() = runTest {
        val account = MemoryAccount(session)
        val api = FakeRenewalApi(failure = AuthException(AuthError.Unauthenticated))

        val result = renewSession(account, api, config)

        assertEquals(SessionRenewalResult.Expired, result)
        assertNull(account.session.value)
    }

    @Test
    fun `没配后端或没有凭证时跳过`() = runTest {
        val account = MemoryAccount(session)
        val api = FakeRenewalApi(result = session)

        assertEquals(SessionRenewalResult.Skipped, renewSession(account, api, ApiConfig()))
        assertEquals(
            SessionRenewalResult.Skipped,
            renewSession(MemoryAccount(session.copy(accessToken = null)), api, config),
        )
        assertEquals(SessionRenewalResult.Skipped, renewSession(MemoryAccount(null), api, config))
        assertEquals(
            SessionRenewalResult.Skipped,
            renewSession(MemoryAccount(session.copy(guest = true)), api, config),
        )
        assertNull(api.requested)
    }

    /** 假 AuthApi：currentSession 返回固定结果或抛异常，并记录入参。 */
    private class FakeRenewalApi(
        private val result: Session? = null,
        private val failure: AuthException? = null,
    ) : AuthApi {
        var requested: Session? = null

        override suspend fun exchangeExternal(provider: String, idToken: String): Session = error("unused")

        override suspend fun registerPushToken(token: String, platform: String) = Unit

        override suspend fun currentSession(session: Session): Session? {
            requested = session
            failure?.let { throw it }
            return result
        }
    }
}
