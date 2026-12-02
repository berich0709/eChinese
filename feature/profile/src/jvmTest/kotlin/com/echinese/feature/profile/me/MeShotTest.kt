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
import com.echinese.core.data.mock.MockAuthApi
import com.echinese.core.data.mock.MockConfigRepository
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.config.SupportContact
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.NoopLinks
import com.echinese.core.platform.api.NoopShare
import com.echinese.core.platform.fake.FakeClock
import com.echinese.feature.profile.ProfileStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 截图：
 * - me_home：我的页（Rina、考试 · 职场 · 相当于 HSK 3、足迹 6 天 / 80 分钟 / 214 词、14 天日历、周报）。
 * - settings：设置页 7 组（学习 / AI / 提醒 / 离线与存储 / 外观 / 账号与安全 / 关于与帮助）。
 * - weekly_share_card / weekly_report：周报与分享卡（沿用 Y-03）。
 * - me_demo_section：Q-02 演示专区。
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
        val account = mockAccount(FakeClock(TEST_NOW_MS))
        val settings = mockSettings()
        shot(name = "me_home", expected = profileStrings()["profile.me.footprint.title"]) {
            val config = remember {
                MockConfigRepository(AppConfig(support = SupportContact(whatsapp = "+6281234567890")))
            }
            val tab = remember(account) {
                MeTab(meRepositories(), account, settings, FakeClock(TEST_NOW_MS), config = config)
            }
            tab.Root(SilentNavigator)
        }
    }

    @Test
    fun settings() {
        val repos = meRepositories().copy(
            account = mockAccount(FakeClock(TEST_NOW_MS)),
            settings = mockSettings(),
            config = MockConfigRepository(
                AppConfig(support = SupportContact(whatsapp = "+6281234567890")),
            ),
        )
        shot(name = "settings", expected = profileStrings()["profile.settings.title"]) {
            val entry = remember(repos) { SettingsEntry(repos, MockAuthApi(), NoopLinks, versionCode = 6) }
            entry.Content(Route.SettingsRoute, SilentNavigator)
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
        val account = mockAccount(FakeClock(TEST_NOW_MS))
        shot(name = "weekly_report", expected = "Belajar") {
            val entry = remember(account) { WeeklyReportEntry(meRepositories(), account, NoopShare) }
            entry.Content(Route.WeeklyReportRoute(TEST_WEEK), SilentNavigator)
        }
    }

    private fun profileStrings(): Strings = Strings(
        Langs.ID,
        listOf(MeStrings, SettingsStrings, ProfileStrings, DesignStrings),
    )

    private fun demoTestStrings(): Strings {
        System.setProperty("skiko.data.path", "build/skiko")
        return Strings(Langs.ID, listOf(MeStrings, SettingsStrings, ProfileStrings, DesignStrings))
    }

    /** 直接渲染页面（MeTab / SettingsEntry 已注册，但截图只画单页）。 */
    private fun shot(name: String, expected: String, content: @Composable () -> Unit) {
        System.setProperty("skiko.data.path", "build/skiko")
        val strings = profileStrings()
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
