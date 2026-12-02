package com.echinese.shell

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.mock.MockAuthApi
import com.echinese.core.data.net.HttpAuthApi
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.feature.account.login.providers.EmailProvider
import com.echinese.feature.account.login.providers.GoogleProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs

/** AU-2：AppGraph 按 ApiConfig 选 AuthApi，Plugins 只注册邮箱与 Google。 */
class AuthWiringTest {
    @Test
    fun `没配后端时使用 MockAuthApi`() {
        val graph = AppGraph(fakePlatform())

        assertIs<MockAuthApi>(graph.authApi)
    }

    @Test
    fun `配了后端时创建 HttpAuthApi`() {
        val graph = AppGraph(
            fakePlatform(),
            apiConfig = ApiConfig(
                baseUrl = "http://127.0.0.1:3000",
                origin = "http://127.0.0.1:5173",
            ),
        )

        assertIs<HttpAuthApi>(graph.authApi)
    }

    @Test
    fun `只注册邮箱与 Google 登录`() {
        val graph = AppGraph(fakePlatform())

        val providers = Plugins.authProviders(graph)

        assertEquals(listOf(GoogleProvider.TYPE, EmailProvider.TYPE), providers.map { it.type })
        assertIs<EmailProvider>(providers.single { it.type == EmailProvider.TYPE })
    }

    @Test
    fun `google登录未配 client id 时隐藏`() {
        val graph = AppGraph(fakePlatform())

        val google = Plugins.authProviders(graph).single { it.type == GoogleProvider.TYPE }

        assertEquals("account.provider.google", google.labelKey)
        assertFalse(google.enabled)
    }
}
