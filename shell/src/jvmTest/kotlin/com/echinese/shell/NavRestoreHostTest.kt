package com.echinese.shell

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.model.account.Session
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.shell.nav.NavState
import com.echinese.shell.nav.restoreFromJson
import com.echinese.shell.nav.saveToJson
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * P1-14 宿主回归：Activity 重建（进程恢复）恢复出来的导航不能被「登录后回学习 Tab」清掉。
 * 旧实现在首次组合就 switchTab(LEARN_TAB)：学习 Tab 的二级页被清栈，「我的」Tab 被切走。
 */
@OptIn(ExperimentalTestApi::class)
class NavRestoreHostTest {
    private val graphs = GraphScope()

    @AfterTest
    fun closeGraphs() = graphs.closeAll()

    @Test
    fun `P1-14 已登录恢复到学习 Tab 二级页重建后仍在二级页`() =
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            val graph = signedInGraph()
            val saved = NavState().apply { go(Route.SettingsRoute) }.saveToJson()
            assertTrue(graph.nav.restoreFromJson(saved), "模拟重建前保存的导航快照")

            setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
            waitForIdle()

            assertEquals(NavState.LEARN_TAB, graph.nav.currentTab)
            assertEquals(Route.SettingsRoute, graph.nav.snapshot.top, "恢复出来的二级页不能被清掉")
        }

    @Test
    fun `P1-14 已登录恢复到我的 Tab 不被切走`() =
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            val graph = signedInGraph()
            val saved = NavState().apply { switchTab("me") }.saveToJson()
            assertTrue(graph.nav.restoreFromJson(saved), "模拟重建前保存的导航快照")

            setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
            waitForIdle()

            assertEquals("me", graph.nav.currentTab, "首次组合不能把「我的」Tab 切回学习")
        }

    /** 已登录 + 有目标（不走首次引导）+ 不走欢迎页（Mock 模式 welcomeEnabled = false）。 */
    private fun signedInGraph(): AppGraph {
        val graph = graphs.track(AppGraph(fakePlatform()))
        runBlocking {
            graph.repos.account.signIn(Session("u-restore", displayName = "Restore"))
            graph.repos.study.setGoal(Goal(level = 3, purposes = listOf(Purpose.EXAM), dailyMinutes = 10))
        }
        return graph
    }
}
