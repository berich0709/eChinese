package com.echinese.shell.links

import com.echinese.core.model.ext.RouteHandler
import com.echinese.core.model.route.Route
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LinkRouterTest {
    @Test
    fun `第一个命中的 handler 胜出`() {
        val calls = mutableListOf<String>()
        val first = RouteHandler {
            calls += "first"
            Route.CourseRoute("first")
        }
        val second = RouteHandler {
            calls += "second"
            Route.CourseRoute("second")
        }

        assertEquals(Route.CourseRoute("first"), LinkRouter(listOf(first, second)).route("anything"))
        assertEquals(listOf("first"), calls)
    }

    @Test
    fun `未命中的 handler 继续尝试`() {
        val router = LinkRouter(
            listOf(
                RouteHandler { null },
                RouteHandler { Route.DownloadsRoute },
            ),
        )
        assertEquals(Route.DownloadsRoute, router.route("anything"))
    }

    @Test
    fun `没有 handler 命中时返回 null`() {
        val router = LinkRouter(listOf(RouteHandler { null }, RouteHandler { null }))
        assertNull(router.route("anything"))
    }

    @Test
    fun `空链接直接返回 null 且不调用 handler`() {
        var called = false
        val router = LinkRouter(
            listOf(
                RouteHandler {
                    called = true
                    Route.DownloadsRoute
                },
            ),
        )
        assertNull(router.route(""))
        assertNull(router.route("   "))
        assertTrue(!called)
    }

    @Test
    fun `handler 抛异常按未命中处理`() {
        val router = LinkRouter(
            listOf(
                RouteHandler { error("boom") },
                RouteHandler { Route.DownloadsRoute },
            ),
        )
        assertEquals(Route.DownloadsRoute, router.route("anything"))
    }

    @Test
    fun `所有 handler 都抛异常时返回 null`() {
        val router = LinkRouter(listOf(RouteHandler { error("boom") }))
        assertNull(router.route("anything"))
    }

    @Test
    fun `内置 handler 覆盖六种链接`() {
        assertEquals(6, builtInLinkHandlers().size)
        val router = LinkRouter(builtInLinkHandlers())
        assertEquals(Route.JoinClassRoute("A"), router.route("echinese://join/a"))
        assertEquals(Route.RedeemRoute("B"), router.route("echinese://redeem/b"))
        assertEquals(Route.CourseRoute("c"), router.route("echinese://course/c"))
        assertEquals(Route.LessonRoute("c", "n", "l"), router.route("echinese://lesson/c/n/l"))
        assertEquals(Route.PaperRoute("p"), router.route("echinese://paper/p"))
        assertEquals(Route.AssignmentRoute("d"), router.route("echinese://assignment/d"))
    }
}
