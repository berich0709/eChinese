package com.echinese.feature.profile.me

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.fake.FakeClock
import com.echinese.feature.profile.ProfileStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AU-5：游客「我的」页点头像 / 名字整块进登录页（[Route.LoginRoute] reason = save_progress）；
 * 已登录时头部保持原样不可点，也不显示登录理由。
 */
@OptIn(ExperimentalTestApi::class)
class MeGuestLoginTest {
    private val strings = Strings(Langs.ID, listOf(MeStrings, ProfileStrings, DesignStrings))

    @Test
    fun 游客点头像名字整块发出登录路由() {
        val nav = RecordingNavigator()
        val expected: Route = Route.LoginRoute("save_progress")
        showMe(account = MockAccountRepository(FakeClock(TEST_NOW_MS), null), nav = nav) {
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithText(strings["profile.me.guest.login_hint"]).fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText(strings["profile.me.guest"]).performClick()
        }
        assertEquals(listOf(expected), nav.routes)
    }

    @Test
    fun 已登录头部不显示登录理由也不可点() {
        val nav = RecordingNavigator()
        showMe(account = mockAccount(FakeClock(TEST_NOW_MS)), nav = nav) {
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithText("Rina").fetchSemanticsNodes().isNotEmpty()
            }
            assertTrue(
                onAllNodesWithText(strings["profile.me.guest.login_hint"]).fetchSemanticsNodes().isEmpty(),
                "已登录不显示登录理由",
            )
            onNodeWithText("Rina").assertHasNoClickAction()
        }
        assertTrue(nav.routes.isEmpty())
    }

    /** 渲染「我的」Tab；账号决定游客 / 已登录。 */
    private fun showMe(
        account: MockAccountRepository,
        nav: RecordingNavigator,
        content: ComposeUiTest.() -> Unit,
    ) {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings, motion = MotionLevel.Off) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            val tab = remember(account) {
                                MeTab(
                                    meRepositories(),
                                    account,
                                    mockSettings(),
                                    FakeClock(TEST_NOW_MS),
                                    MockConfigRepository(),
                                )
                            }
                            tab.Root(nav)
                        }
                    }
                }
            }
            content()
        }
    }

    private class RecordingNavigator : Navigator {
        val routes = mutableListOf<Route>()

        override fun go(route: Route) {
            routes += route
        }

        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }
}
