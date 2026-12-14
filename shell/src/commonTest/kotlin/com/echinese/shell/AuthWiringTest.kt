package com.echinese.shell

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.mock.MockAuthApi
import com.echinese.core.data.net.HttpAuthApi
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.feature.account.login.providers.EmailProvider
import com.echinese.feature.account.login.providers.GoogleProvider
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs

/** AU-2：AppGraph 按 ApiConfig 选 AuthApi，Plugins 只注册邮箱与 Google。 */
class AuthWiringTest {
    @Test
    fun `没配后端时使用 MockAuthApi`() {
        withGraph(AppGraph(fakePlatform())) { graph ->
            assertIs<MockAuthApi>(graph.authApi)
        }
    }

    @Test
    fun `配了后端时创建 HttpAuthApi`() {
        withGraph(
            AppGraph(
                fakePlatform(),
                apiConfig = ApiConfig(
                    baseUrl = "http://127.0.0.1:3000",
                    origin = "http://127.0.0.1:5173",
                ),
            )
        ) { graph ->
            assertIs<HttpAuthApi>(graph.authApi)
        }
    }

    @Test
    fun `演示包邮箱登录可用`() = runTest {
        // 演示包 / 没配 API_BASE_URL：AppGraph 注入 MockAuthApi，邮箱注册与登录走本机内存账号。
        withGraph(AppGraph(fakePlatform(), mode = DataSourceMode.Demo)) { graph ->

            val signedUp = graph.authApi.signUpEmail("rina@example.com", "secret-password-12", "Rina")
            val signedIn = graph.authApi.signInEmail("rina@example.com", "secret-password-12")

            assertEquals("rina@example.com", signedUp.email)
            assertEquals(signedUp.userId, signedIn.userId)
        }
    }

    @Test
    fun `只注册邮箱与 Google 登录`() {
        withGraph(AppGraph(fakePlatform())) { graph ->
            val providers = Plugins.authProviders(graph)

            assertEquals(listOf(GoogleProvider.TYPE, EmailProvider.TYPE), providers.map { it.type })
            assertIs<EmailProvider>(providers.single { it.type == EmailProvider.TYPE })
        }
    }

    @Test
    fun `google登录未配 client id 时隐藏`() = withGraph(AppGraph(fakePlatform())) { graph ->

        val google = Plugins.authProviders(graph).single { it.type == GoogleProvider.TYPE }

        assertEquals("account.provider.google", google.labelKey)
        assertFalse(google.enabled)
    }
}
