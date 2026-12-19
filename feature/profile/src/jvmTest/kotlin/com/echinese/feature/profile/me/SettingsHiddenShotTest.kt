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
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.mock.MockAuthApi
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
import com.echinese.core.platform.api.NoopLinks
import com.echinese.core.platform.fake.FakeClock
import com.echinese.feature.profile.ProfileStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * P1-11 ④ 截图 settings_hidden：还没有接线的字号 / 繁简 / 视频清晰度 / 复习提醒
 * 不再出现在设置页；接上的语速、自动发音、仅 Wi-Fi 下载与深色模式（XLG-CS-1）仍保留。
 */
@OptIn(ExperimentalTestApi::class)
class SettingsHiddenShotTest {
    private val strings = Strings(Langs.ID, listOf(MeStrings, SettingsStrings, ProfileStrings, DesignStrings))

    @Test
    fun `P1-11 设置页隐藏后截图`() {
        showSettings {
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/settings_hidden.png")
        }
    }

    @Test
    fun `P1-11 设置页不渲染未接线选项_接线的选项仍在`() {
        showSettings {
            scrollToGroup("profile.settings.group.learning")
            assertAbsent(listOf("profile.settings.script"))
            assertPresent("profile.settings.audio_rate")
            assertPresent("profile.settings.autoplay")

            scrollToGroup("profile.settings.group.reminder")
            assertAbsent(listOf("profile.settings.reminder.review"))

            scrollToGroup("profile.settings.group.offline")
            assertAbsent(listOf("profile.settings.offline.video_quality"))
            assertPresent("profile.settings.offline.wifi_only")

            scrollToGroup("profile.settings.group.appearance")
            assertAbsent(listOf("profile.settings.appearance.font_size"))
            assertPresent("profile.settings.appearance.dark")
            assertPresent("profile.settings.dark.system")
        }
    }

    private fun ComposeUiTest.scrollToGroup(key: String) {
        onNode(hasScrollAction()).performScrollToNode(hasText(strings[key]))
        waitForIdle()
    }

    private fun ComposeUiTest.assertPresent(key: String) {
        assertEquals(1, onAllNodesWithText(strings[key]).fetchSemanticsNodes().size, "应渲染 ${strings[key]}")
    }

    private fun ComposeUiTest.assertAbsent(keys: List<String>) {
        keys.forEach { key ->
            assertEquals(0, onAllNodesWithText(strings[key]).fetchSemanticsNodes().size, "不应渲染 ${strings[key]}")
        }
    }

    private fun showSettings(content: ComposeUiTest.() -> Unit) {
        System.setProperty("skiko.data.path", "build/skiko")
        val repos = meRepositories().copy(
            account = mockAccount(FakeClock(TEST_NOW_MS)),
            settings = mockSettings(),
            config = MockConfigRepository(),
        )
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings, motion = MotionLevel.Off) {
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
