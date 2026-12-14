package com.echinese.shell

import com.echinese.core.model.route.Route
import com.echinese.core.platform.fake.fakePlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Z-13：前台推送 Toast 的点击动作——App 把它作为 Toast 的 onClick。
 * route 能解析时提示条可点，点后跳到目标页；route 为空或解析失败时不可点（不传 onClick）。
 */
class PushToastClickTest {

    @Test
    fun `route 能解析时提示条可点并跳转`() = withGraph(AppGraph(fakePlatform())) { graph ->
        val toast = PushToast(id = 1, title = "Waktunya review", route = "echinese://lesson/hsk2/u1/l1")

        val onClick = pushToastOnClick(graph, toast)

        assertNotNull(onClick)
        onClick()
        assertEquals(Route.LessonRoute(courseId = "hsk2", nodeId = "u1", lessonId = "l1"), graph.nav.top)
    }

    @Test
    fun `route 为空时提示条不可点`() = withGraph(AppGraph(fakePlatform())) { graph ->

        assertNull(pushToastOnClick(graph, PushToast(id = 1, title = "Waktunya review")))
        assertNull(pushToastOnClick(graph, PushToast(id = 2, title = "Waktunya review", route = "")))
        assertNull(pushToastOnClick(graph, PushToast(id = 3, title = "Waktunya review", route = "   ")))
        assertNull(graph.nav.top)
    }

    @Test
    fun `route 解析失败时提示条不可点`() = withGraph(AppGraph(fakePlatform())) { graph ->

        // 未知 scheme / 未知路径 / 段数不对（内置 handler 都解析不了）。
        assertNull(pushToastOnClick(graph, PushToast(id = 1, title = "Info kelas", route = "https://example.com/lesson/hsk2/u1/l1")))
        assertNull(pushToastOnClick(graph, PushToast(id = 2, title = "Info kelas", route = "echinese://tidak-dikenal/x")))
        assertNull(pushToastOnClick(graph, PushToast(id = 3, title = "Info kelas", route = "echinese://lesson/hsk2/u1")))
        assertNull(graph.nav.top)
    }
}
