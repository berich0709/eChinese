package com.echinese.feature.account.login.providers

import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.mock.MockAccountRepository
import com.echinese.core.model.account.Session
import com.echinese.core.model.ext.AuthInput
import com.echinese.core.model.ext.AuthKind
import com.echinese.core.model.ext.AuthResult
import com.echinese.core.model.ext.AuthStep
import com.echinese.core.platform.api.SocialCredential
import com.echinese.core.platform.api.SocialSignIn
import com.echinese.core.platform.fake.FakeClock
import com.echinese.feature.account.login.AccountStrings
import com.echinese.feature.account.login.LoginFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 平台登录桩：可用性可控，凭据可为 null（模拟用户取消）。 */
class FakeSocialSignIn(
    var availableValue: Boolean = true,
    var credential: SocialCredential? = SocialCredential(provider = "google", idToken = "fake-id-token"),
) : SocialSignIn {
    var availableFor: String? = null
    var signedInFor: String? = null

    override fun available(provider: String): Boolean {
        availableFor = provider
        return availableValue
    }

    override suspend fun signIn(provider: String): SocialCredential? {
        signedInFor = provider
        return credential
    }
}

/** AuthApi 桩：记录换会话的入参，返回固定会话。 */
class RecordingAuthApi(
    private val session: Session = Session(
        userId = "u-google-exchanged",
        displayName = "rina",
        accessToken = "mock-google-access",
    ),
) : AuthApi {
    var exchanged: Pair<String, String>? = null
    private val registered = mutableListOf<Pair<String, String>>()
    val pushTokens: List<Pair<String, String>> get() = registered

    override suspend fun exchangeExternal(provider: String, idToken: String): Session {
        exchanged = provider to idToken
        return session
    }

    override suspend fun registerPushToken(token: String, platform: String) {
        registered += token to platform
    }
}

class GoogleProviderTest {
    @Test
    fun 身份字段与原型一致() {
        val provider = GoogleProvider(FakeSocialSignIn(), RecordingAuthApi())

        assertEquals("google", provider.type)
        assertEquals(AuthKind.External, provider.kind)
        assertEquals("account.provider.google", provider.labelKey)
        assertEquals("globe", provider.icon)
    }

    @Test
    fun enabled跟随平台可用性() {
        val social = FakeSocialSignIn(availableValue = true)
        val provider = GoogleProvider(social, RecordingAuthApi())

        assertTrue(provider.enabled)
        assertEquals("google", social.availableFor)

        social.availableValue = false
        assertFalse(provider.enabled)
    }

    @Test
    fun 用户取消返回cancelled且不换会话() = runTest {
        val auth = RecordingAuthApi()
        val social = FakeSocialSignIn(credential = null)
        val provider = GoogleProvider(social, auth)

        assertEquals(AuthStep.Failed("account.error.cancelled"), provider.start(AuthInput()))
        assertEquals("google", social.signedInFor)
        assertNull(auth.exchanged)
    }

    @Test
    fun start用idToken换会话complete原样交回() = runTest {
        val expected = Session(
            userId = "u-google-exchange-result",
            displayName = "rina",
            accessToken = "session-from-auth-api",
        )
        val auth = RecordingAuthApi(expected)
        val provider = GoogleProvider(FakeSocialSignIn(), auth)

        assertEquals(AuthStep.NeedInput("account.provider.google", emptyList()), provider.start(AuthInput()))
        assertEquals("google" to "fake-id-token", auth.exchanged)
        assertEquals(AuthResult.Success(expected), provider.complete(AuthInput()))
        // 会话只消费一次：重复 complete 不应再签发。
        assertEquals(AuthResult.Failed("account.error.cancelled"), provider.complete(AuthInput()))
    }

    @Test
    fun 外部登录成功写入exchangeExternal返回的会话() = runTest {
        val expected = Session(
            userId = "u-google-exchanged",
            displayName = "rina",
            accessToken = "mock-google-access",
        )
        val account = MockAccountRepository(FakeClock())
        val auth = RecordingAuthApi(expected)
        val google = GoogleProvider(FakeSocialSignIn(), auth)
        val flow = LoginFlow("save_progress", account, listOf(google))

        assertTrue(flow.externalSignIn(google))

        assertEquals(expected, account.session.value)
        assertEquals("google" to "fake-id-token", auth.exchanged)
        assertTrue(flow.state.value.done)
        assertNull(flow.state.value.errorKey)
    }

    @Test
    fun 外部登录取消显示cancelled文案() = runTest {
        val account = MockAccountRepository(FakeClock())
        val google = GoogleProvider(FakeSocialSignIn(credential = null), RecordingAuthApi())
        val flow = LoginFlow("save_progress", account, listOf(google))

        assertFalse(flow.externalSignIn(google))

        assertEquals("account.error.cancelled", flow.state.value.errorKey)
        assertNull(account.session.value)
    }

    @Test
    fun 登录页只保留enabled的Provider() {
        val social = FakeSocialSignIn(availableValue = false)
        val google = GoogleProvider(social, RecordingAuthApi())
        val flow = LoginFlow(
            reason = "save_progress",
            account = MockAccountRepository(FakeClock()),
            providers = listOf(google, EmailProvider(RecordingAuthApi())),
        )

        assertTrue(flow.providers.none { it.type == GoogleProvider.TYPE })
        assertTrue(flow.providers.any { it.type == EmailProvider.TYPE })
    }

    @Test
    fun cancelled文案三语齐全() {
        listOf(AccountStrings.id, AccountStrings.en, AccountStrings.zh).forEach { table ->
            assertTrue(
                table.containsKey(GoogleProvider.ERROR_CANCELLED),
                "缺少 ${GoogleProvider.ERROR_CANCELLED}",
            )
        }
    }
}
