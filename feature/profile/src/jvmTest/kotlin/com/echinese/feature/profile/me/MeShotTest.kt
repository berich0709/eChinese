package com.echinese.feature.profile.me

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.NoopShare
import com.echinese.core.platform.fake.FakeClock
import com.echinese.feature.profile.ProfileStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * V-17 截图：
 * - me_home：P24 我的（Rina、HSK 3 目标、本周记录 6 天 / 80 分钟、8 周 +46、周报 / 收藏 / 设置）。
 * - weekly_report：P25 周报（+9 分、5 天 / 68 分钟 / 32 词、7 天分钟条、WhatsApp 主按钮）。
 */
@OptIn(ExperimentalTestApi::class)
class MeShotTest {
    private object SilentNavigator : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    @Test
    fun meHome() {
        val v1 = mockRepositories(FakeClock(TEST_NOW_MS))
        shot(name = "me_home", expected = "Rekap minggu ini") {
            val tab = remember(v1) { MeTab(meRepositories(), v1.account, v1.settings, FakeClock(TEST_NOW_MS)) }
            tab.Root(SilentNavigator)
        }
    }

    @Test
    fun weeklyReport() {
        val v1 = mockRepositories(FakeClock(TEST_NOW_MS))
        shot(name = "weekly_report", expected = "Belajar") {
            val entry = remember(v1) { WeeklyReportEntry(meRepositories(), v1.account, NoopShare) }
            entry.Content(Route.WeeklyReportRoute(TEST_WEEK), SilentNavigator)
        }
    }

    /** 直接渲染页面（本卡 MeTab 先不注册到 Plugins.tabs）。 */
    private fun shot(name: String, expected: String, content: @Composable () -> Unit) {
        System.setProperty("skiko.data.path", "build/skiko")
        val strings = Strings(Langs.ID, listOf(MeStrings, ProfileStrings, DesignStrings))
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            content()
                        }
                    }
                }
            }
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithText(expected).fetchSemanticsNodes().isNotEmpty()
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }
}
