package com.echinese.shell

import com.echinese.core.model.route.Route
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.feature.profile.security.AccountSecurityStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Z-2 / REQ-003：核心二级页（零基础结果页、定级结果页、账号安全中心）与文案表注册检查。 */
class ScreenRegistrationTest {
    @Test
    fun `零基础结果页与账号安全中心已正确注册`() = withGraph(AppGraph(fakePlatform())) { graph ->
        val routes = Plugins.screens(graph).map { it.route }

        assertEquals(routes.size, routes.distinct().size, "一种 Route 只能注册一个 ScreenEntry")
        assertTrue(Route.ZeroStartRoute::class in routes)
        assertTrue(Route.PlanResultRoute::class in routes)
        assertTrue(Route.AccountSecurityRoute::class in routes)
        assertTrue(AccountSecurityStrings in Plugins.strings)
    }
}
