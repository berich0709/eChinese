package com.echinese.feature.profile.me

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.mock.MockAccountRepository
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

/**
 * 截图：
 * - me_home：我的页（Rina、考试 · 职场 · 相当于 HSK 3、足迹 6 天 / 80 分钟 / 214 词、14 天日历、周报）。
 * - me_guest_header / me_signed_in_header：AU-5 游客头部（名字 + 登录理由）与已登录头部（不可点）。
 * - settings：设置页 7 组（学习 / AI / 提醒 / 离线与存储 / 外观 / 账号与安全 / 关于与帮助）。
 * - weekly_share_card / weekly_report：周报与分享卡（沿用 Y-03）。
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

    /** AU-5：游客态——名字下方出现「登录 / 注册 · 换手机进度也在」。 */
    @Test
    fun meGuestHeader() {
        val account = MockAccountRepository(FakeClock(TEST_NOW_MS), null)
        val settings = mockSettings()
        shot(name = "me_guest_header", expected = profileStrings()["profile.me.guest.login_hint"]) {
            val config = remember {
                MockConfigRepository(AppConfig(support = SupportContact(whatsapp = "+6281234567890")))
            }
            val tab = remember(account) {
                MeTab(meRepositories(), account, settings, FakeClock(TEST_NOW_MS), config = config)
            }
            tab.Root(SilentNavigator)
        }
    }

    /** AU-5：已登录态——头部保持原样，不出现登录理由。 */
    @Test
    fun meSignedInHeader() {
        val account = mockAccount(FakeClock(TEST_NOW_MS))
        val settings = mockSettings()
        shot(name = "me_signed_in_header", expected = "Rina") {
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
