package com.echinese.shell

import com.echinese.core.data.mock.content.MockAuthApi
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.feature.account.login.providers.GoogleProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs

/** Y-04：AppGraph 暴露 AuthApi，Plugins 注册 GoogleProvider（未配 client id 时不可用）。 */
class AuthWiringTest {
    @Test
    fun authApi暴露演示实现() {
        val graph = AppGraph(fakePlatform())

        assertIs<MockAuthApi>(graph.authApi)
    }

    @Test
    fun google登录已注册且默认平台不可用时隐藏() {
        val graph = AppGraph(fakePlatform())

        val google = Plugins.authProviders(graph).single { it.type == GoogleProvider.TYPE }

        assertEquals("account.provider.google", google.labelKey)
        assertFalse(google.enabled)
    }
}
