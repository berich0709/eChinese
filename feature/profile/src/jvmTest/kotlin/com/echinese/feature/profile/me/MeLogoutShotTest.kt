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
import com.echinese.core.data.mock.MockAuthApi
import com.echinese.core.data.mock.MockConfigRepository
import com.echinese.core.data.settings.MemoryOnboardingStore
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
import kotlin.test.assertFalse

/**
 * AU-2 退出登录（设置页「账号与安全」）：
 * - settings_logout_row：设置页滚动到账号组的「退出登录」行。
 * - settings_logout_confirm：确认退出面板。
 * 另外覆盖：没有会话时入口不渲染；确认后本地登出、清掉各 Tab 的返回栈，并清掉欢迎页标记（AU-4）。
 */
@OptIn(ExperimentalTestApi::class)
class MeLogoutShotTest {
    private val strings = Strings(Langs.ID, listOf(MeStrings, SettingsStrings, ProfileStrings, DesignStrings))

    @Test
    fun settingsLogoutRow() {
        showSettings {
            onNode(hasScrollAction()).performScrollToNode(hasText(strings["profile.logout"]))
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/settings_logout_row.png")
        }
    }

    @Test
    fun settingsLogoutConfirm() {
        showSettings {
            onNode(hasScrollAction()).performScrollToNode(hasText(strings["profile.logout"]))
            onNodeWithText(strings["profile.logout"]).performClick()
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText(strings["profile.logout.message"]).fetchSemanticsNodes().isNotEmpty()
            }
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/settings_logout_confirm.png")
        }
    }

    /** 没有会话（还没登录）时整个退出入口不渲染；滚到最后一屏也不应出现。 */
    @Test
    fun 没有会话时不显示退出登录() {
        val account = MockAccountRepository(FakeClock(TEST_NOW_MS), null)
        showSettings(account = account) {
            onNode(hasScrollAction()).performScrollToNode(hasText(strings["profile.settings.about.version"]))
            waitForIdle()
            assertEquals(0, onAllNodesWithText(strings["profile.logout"]).fetchSemanticsNodes().size)
        }
    }

    /** 确认退出：本地会话清空、欢迎页标记清除，然后清掉各 Tab 的返回栈（App 会回到欢迎页）。 */
    @Test
    fun 确认退出后清栈并回到欢迎页() {
        val account = MockAccountRepository(FakeClock(TEST_NOW_MS), Session("u-1", displayName = "Rina"))
        val nav = RecordingNavigator()
        val onboarding = MemoryOnboardingStore(initial = true)
        showSettings(account = account, nav = nav, onboarding = onboarding) {
            onNode(hasScrollAction()).performScrollToNode(hasText(strings["profile.logout"]))
            onNodeWithText(strings["profile.logout"]).performClick()
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText(strings["profile.logout.message"]).fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText(strings["profile.logout.confirm"].uppercase()).performClick()
            waitUntil(timeoutMillis = 5_000) { nav.replaceAlls.isNotEmpty() }
            assertEquals(listOf(LEARN_TAB), nav.replaceAlls)
            assertEquals(null, account.session.value)
            assertFalse(onboarding.done.value, "退出后清掉 onboarding/done，App 回到欢迎页")
        }
    }

    /** 渲染设置页；[nav] 默认是记录用的桩（截图不真的退出）。 */
    private fun showSettings(
        account: MockAccountRepository = mockAccount(FakeClock(TEST_NOW_MS)),
        nav: RecordingNavigator = RecordingNavigator(),
        onboarding: MemoryOnboardingStore? = null,
        content: ComposeUiTest.() -> Unit,
    ) {
        System.setProperty("skiko.data.path", "build/skiko")
        val repos = meRepositories().copy(
            account = account,
            settings = mockSettings(),
            config = MockConfigRepository(),
        )
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings, motion = MotionLevel.Off) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            val entry = remember(repos) {
                                SettingsEntry(repos, MockAuthApi(), NoopLinks, versionCode = 6, onboarding = onboarding)
                            }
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
