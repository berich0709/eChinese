package com.echinese.feature.profile.me

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.echinese.core.data.mock.MockAuthApi
import com.echinese.core.data.mock.MockConfigRepository
import com.echinese.core.data.mock.MockSettingsRepository
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.Langs
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.NoopLinks
import com.echinese.core.platform.fake.FakeClock
import com.echinese.feature.profile.ProfileStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * XLG-CS-1 ③ 深色模式开关：外观组「深色模式」行 → 跟随系统 / 浅色 / 深色三选一面板 →
 * 写回 UserSettings.darkMode，设置页按深色模式重算皮肤。
 * 截图 settings_dark_mode：选「深色」后的设置页（暗色皮肤 + 外观组）。
 */
@OptIn(ExperimentalTestApi::class)
class SettingsDarkModeShotTest {
    private val strings = Strings(Langs.ID, listOf(MeStrings, SettingsStrings, ProfileStrings, DesignStrings))

    @Test
    fun `深色模式行打开三选一面板并写回深色`() {
        val settings = mockSettings()
        showSettings(settings) {
            scrollToAppearance()
            assertEquals(
                1,
                onAllNodesWithText(strings["profile.settings.appearance.dark"]).fetchSemanticsNodes().size,
                "外观组应渲染深色模式行",
            )
            assertPresent("profile.settings.dark.system")

            onNodeWithText(strings["profile.settings.appearance.dark"]).performClick()
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText(strings["profile.settings.dark.light"]).fetchSemanticsNodes().isNotEmpty()
            }
            assertPresent("profile.settings.dark.light")
            assertPresent("profile.settings.dark.dark")

            onNodeWithText(strings["profile.settings.dark.dark"]).performClick()
            waitUntil(timeoutMillis = 5_000) {
                settings.settings.value.darkMode == DarkModeSetting.Dark.value
            }
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText(strings["profile.settings.dark.light"]).fetchSemanticsNodes().isEmpty()
            }
            waitForIdle()
            assertPresent("profile.settings.dark.dark")
            onRoot().captureRoboImage("build/outputs/roborazzi/settings_dark_mode.png")
        }
    }

    private fun ComposeUiTest.scrollToAppearance() {
        onNode(hasScrollAction()).performScrollToNode(hasText(strings["profile.settings.group.appearance"]))
        waitForIdle()
    }

    private fun ComposeUiTest.assertPresent(key: String) {
        assertEquals(1, onAllNodesWithText(strings[key]).fetchSemanticsNodes().size, "应渲染 ${strings[key]}")
    }

    private fun showSettings(settings: MockSettingsRepository, content: ComposeUiTest.() -> Unit) {
        System.setProperty("skiko.data.path", "build/skiko")
        val repos = meRepositories().copy(
            account = mockAccount(FakeClock(TEST_NOW_MS)),
            settings = settings,
            config = MockConfigRepository(),
        )
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                val current by repos.settings.settings.collectAsState()
                val config by repos.config.config.collectAsState()
                PhoneFrame {
                    ETheme(
                        tokens = Skins.resolve(current.skinId, config.skinThemes, current.darkMode, systemDark = false),
                        strings = strings,
                        motion = MotionLevel.Off,
                    ) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            val entry = remember(repos) {
                                SettingsEntry(repos, MockAuthApi(), NoopLinks, versionCode = 6)
                            }
                            entry.Content(Route.SettingsRoute, SilentNavigator)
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

    private object SilentNavigator : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }
}
