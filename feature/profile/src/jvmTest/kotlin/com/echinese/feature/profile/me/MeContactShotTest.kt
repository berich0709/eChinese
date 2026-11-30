package com.echinese.feature.profile.me

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.api.ConfigRepository
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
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
import com.echinese.core.platform.api.Links
import com.echinese.core.platform.fake.FakeClock
import com.echinese.feature.profile.ProfileStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Y-05 截图 me_contact_sheet：「我的」页收藏下方出现「联系老师」，点开底部面板列出
 * WhatsApp / LINE / 邮箱三个渠道（support 里有才出现）。
 */
@OptIn(ExperimentalTestApi::class)
class MeContactShotTest {
    @Test
    fun meContactSheet() {
        System.setProperty("skiko.data.path", "build/skiko")
        val strings = Strings(Langs.ID, listOf(MeStrings, ProfileStrings, DesignStrings))
        val config = TestConfig(
            AppConfig(
                support = SupportContact(
                    whatsapp = "+6281234567890",
                    line = "@echinese",
                    email = "guru@echinese.app",
                ),
            ),
        )
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings, motion = MotionLevel.Off) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            val tab = remember {
                                MeTab(
                                    meRepositories(),
                                    mockAccount(FakeClock(TEST_NOW_MS)),
                                    mockSettings(),
                                    FakeClock(TEST_NOW_MS),
                                    config,
                                )
                            }
                            tab.Root(SilentNavigator)
                        }
                    }
                }
            }
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithText(strings["profile.me.footprint.title"]).fetchSemanticsNodes().isNotEmpty()
            }
            onNode(hasScrollAction()).performScrollToNode(hasText(strings["profile.me.row.contact"]))
            onNodeWithText(strings["profile.me.row.contact"]).performClick()
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText(strings["profile.me.contact.subtitle"]).fetchSemanticsNodes().isNotEmpty()
            }
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/me_contact_sheet.png")
        }
    }

    @Test
    fun contactOpenFailureReportsMessage() {
        System.setProperty("skiko.data.path", "build/skiko")
        val strings = Strings(Langs.ID, listOf(MeStrings, ProfileStrings, DesignStrings))
        val support = SupportContact(whatsapp = "+6281234567890")
        var missing: String? = null
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings, motion = MotionLevel.Off) {
                        ContactSheet(
                            support = support,
                            displayName = "Rina",
                            level = 3,
                            links = FailingLinks,
                            onDismiss = {},
                            onMissing = { missing = it },
                        )
                    }
                }
            }
            waitForIdle()
            onNodeWithText(strings["profile.me.contact.whatsapp"]).performClick()
            waitForIdle()
            assertEquals(strings["profile.me.contact.missing.whatsapp"], missing)
        }
    }

    private object SilentNavigator : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    private class TestConfig(config: AppConfig) : ConfigRepository {
        override val config = MutableStateFlow(config)
    }
}

private object FailingLinks : Links {
    override fun open(url: String): Boolean = false
}
