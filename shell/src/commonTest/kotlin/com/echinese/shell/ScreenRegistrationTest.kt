package com.echinese.shell

import com.echinese.core.model.route.Route
import com.echinese.core.platform.fake.fakePlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Z-2：零基础结果页是独立路由（ZeroStartRoute），定级结果页只给定级结果用。 */
class ScreenRegistrationTest {
    @Test
    fun `零基础结果页注册在 ZeroStartRoute`() = withGraph(AppGraph(fakePlatform())) { graph ->
        val routes = Plugins.screens(graph).map { it.route }

        assertEquals(routes.size, routes.distinct().size, "一种 Route 只能注册一个 ScreenEntry")
        assertTrue(Route.ZeroStartRoute::class in routes)
        assertTrue(Route.PlanResultRoute::class in routes)
    }
}
