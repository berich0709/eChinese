package com.echinese.feature.profile.me

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.mock.MockAccountRepository
import com.echinese.core.data.mock.MockConfigRepository
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs
import com.echinese.core.model.account.Session
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.NoopLinks
import com.echinese.core.platform.fake.FakeClock
import com.echinese.feature.profile.ProfileStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Z-15 退出登录（产品设计 v1 后入口在设置页「账号与安全」）：
 * - settings_logout_row：设置页滚动到账号组的「退出登录」行。
 * - settings_logout_demo_sheet：演示账号点开后的保存进度 / 清空进度面板。
 * 另外覆盖：没有会话时入口不渲染；演示账号「保存进度并退出」只 signOut 并清掉各 Tab 的返回栈。
 */
@OptIn(ExperimentalTestApi::class)
class MeLogoutShotTest {
    private val strings = Strings(Langs.ID, listOf(MeStrings, SettingsStrings, ProfileStrings, DesignStrings))

    @Test
    fun settingsLogoutRow() {
        showSettings(demo = FakeDemoTools()) {
            onNode(hasScrollAction()).performScrollToNode(hasText(strings["profile.logout"]))
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/settings_logout_row.png")
        }
    }

    @Test
    fun settingsLogoutDemoSheet() {
        showSettings(demo = FakeDemoTools()) {
            onNode(hasScrollAction()).performScrollToNode(hasText(strings["profile.logout"]))
            onNodeWithText(strings["profile.logout"]).performClick()
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText(strings["profile.logout.demo.title"]).fetchSemanticsNodes().isNotEmpty()
            }
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/settings_logout_demo_sheet.png")
        }
    }

    /** 没有会话（演示包里还没登录）时整个退出入口不渲染；滚到最后一屏也不应出现。 */
    @Test
    fun 没有会话时不显示退出登录() {
        val account = MockAccountRepository(FakeClock(TEST_NOW_MS), null)
        showSettings(demo = FakeDemoTools(), account = account) {
            onNode(hasScrollAction()).performScrollToNode(hasText(strings["profile.settings.about.version"]))
            waitForIdle()
            assertEquals(0, onAllNodesWithText(strings["profile.logout"]).fetchSemanticsNodes().size)
        }
    }

    /** 演示账号选「保存进度并退出」：不清空记录，只 signOut，然后清掉各 Tab 的返回栈回学习页。 */
    @Test
    fun 演示账号保存进度退出后清栈() {
        val account = MockAccountRepository(FakeClock(TEST_NOW_MS), Session("u-demo", displayName = "Rina"))
        val demo = FakeDemoTools()
        val nav = RecordingNavigator()
        showSettings(demo = demo, account = account, nav = nav) {
            onNode(hasScrollAction()).performScrollToNode(hasText(strings["profile.logout"]))
            onNodeWithText(strings["profile.logout"]).performClick()
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText(strings["profile.logout.demo.save"], ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText(strings["profile.logout.demo.save"], ignoreCase = true).performClick()
            waitUntil(timeoutMillis = 5_000) { nav.replaceAlls.isNotEmpty() }
            assertEquals(0, demo.clearCalls)
            assertEquals(listOf(LEARN_TAB), nav.replaceAlls)
            assertEquals(null, account.session.value)
        }
    }

    /** 渲染设置页；[nav] 默认是记录用的桩（截图不真的退出）。 */
    private fun showSettings(
        demo: FakeDemoTools,
        account: MockAccountRepository = mockAccount(FakeClock(TEST_NOW_MS)),
        nav: RecordingNavigator = RecordingNavigator(),
        content: ComposeUiTest.() -> Unit,
    ) {
        System.setProperty("skiko.data.path", "build/skiko")
        val repos = meRepositories(demo = demo).copy(
            account = account,
            settings = mockSettings(),
            config = MockConfigRepository(),
        )
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings, motion = MotionLevel.Off) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            val entry = remember(repos) { SettingsEntry(repos, NoopLinks, versionCode = 6) }
                            entry.Content(Route.SettingsRoute, nav)
                        }
                    }
                }
            }
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithText(strings["profile.settings.title"]).fetchSemanticsNodes().isNotEmpty()
            }
            content()
        }
    }

    private class RecordingNavigator : Navigator {
        val replaceAlls = mutableListOf<String>()

        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit

        override fun replaceAll(tab: String, routes: List<Route>) {
            replaceAlls += tab
        }
    }
}
