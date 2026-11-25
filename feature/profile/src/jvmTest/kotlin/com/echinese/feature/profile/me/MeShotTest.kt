package com.echinese.feature.profile.me

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.LocalStrings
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
import kotlin.test.assertEquals

/**
 * 截图：
 * - me_home：P24 我的（Rina、HSK 3 目标、本周记录 6 天 / 80 分钟、8 周 +46、周报 / 收藏 / 设置）。
 * - weekly_share_card：Y-03 周报分享卡（360×450dp，+9 分、5 天 / 68 分钟 / 32 词、7 天分钟条、eChinese 页脚）。
 * - weekly_report：P25 周报（分享卡、WhatsApp 主按钮、家长提示）。
 * - me_demo_section：Q-02 演示专区（载入 3 周学习记录 / 清空记录 + 仅演示版说明）。
 * 另外覆盖：demo 为 null 时不显示演示专区、执行中按钮显示加载态。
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
    fun meDemoSection() {
        shot(name = "me_demo_section", expected = "Muat riwayat belajar 3 minggu") {
            DemoSection(
                demo = FakeDemoTools(),
                busy = null,
                onLoad = {},
                onClear = {},
                modifier = Modifier.padding(
                    horizontal = LocalTokens.current.spacing.page,
                    vertical = LocalTokens.current.spacing.md,
                ),
            )
        }
    }

    /** Q-02 验收：演示包为 null（正式包）时整块不渲染，页面上找不到专区标题与操作。 */
    @Test
    fun `demo 为 null 时不显示演示专区`() {
        val strings = demoTestStrings()
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings) {
                        DemoSection(demo = null, busy = null, onLoad = {}, onClear = {})
                    }
                }
            }
            waitForIdle()
            assertEquals(0, onAllNodesWithText(strings["profile.me.demo.title"]).fetchSemanticsNodes().size)
            assertEquals(0, onAllNodesWithText(strings["profile.me.demo.load"]).fetchSemanticsNodes().size)
        }
    }

    /** 执行中：该行按钮文案换成加载态，原操作文案不再出现（点击也被忽略）。 */
    @Test
    fun `执行中按钮显示加载态`() {
        val strings = demoTestStrings()
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings) {
                        DemoSection(demo = FakeDemoTools(), busy = DemoAction.Load, onLoad = {}, onClear = {})
                    }
                }
            }
            waitForIdle()
            assertEquals(1, onAllNodesWithText(strings["profile.me.demo.loading"]).fetchSemanticsNodes().size)
            assertEquals(0, onAllNodesWithText(strings["profile.me.demo.load_action"]).fetchSemanticsNodes().size)
        }
    }

    @Test
    fun weeklyShareCard() {
        shot(name = "weekly_share_card", expected = "eChinese") {
            val strings = LocalStrings.current
            val data = remember(strings) { weeklyShareCardUi(testWeeklyReport(), "", strings) }
            val layer = rememberGraphicsLayer()
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                WeeklyShareCard(data, layer)
            }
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

    private fun demoTestStrings(): Strings {
        System.setProperty("skiko.data.path", "build/skiko")
        return Strings(Langs.ID, listOf(MeStrings, ProfileStrings, DesignStrings))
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
