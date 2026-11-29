package com.echinese.feature.profile.me

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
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
import com.echinese.core.model.study.Purpose
import com.echinese.core.platform.fake.FakeClock
import com.echinese.feature.profile.ProfileStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/** RV-01 截图：me_purpose_row —— 「我的」页目标行下面的「学习目的」行（主目的 = 职场）。 */
@OptIn(ExperimentalTestApi::class)
class MePurposeShotTest {
    private object SilentNavigator : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    @Test
    fun mePurposeRow() {
        System.setProperty("skiko.data.path", "build/skiko")
        val strings = Strings(Langs.ID, listOf(MeStrings, ProfileStrings, DesignStrings))
        val account = mockAccount(FakeClock(TEST_NOW_MS))
        val repos = meRepositories(goal = testGoal.copy(purposes = listOf(Purpose.WORK)))
        val settings = mockSettings()
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            val tab = remember(repos, account) {
                                MeTab(repos, account, settings, FakeClock(TEST_NOW_MS))
                            }
                            tab.Root(SilentNavigator)
                        }
                    }
                }
            }
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithText(strings["profile.me.row.purpose"]).fetchSemanticsNodes().isNotEmpty()
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/me_purpose_row.png")
        }
    }
}
