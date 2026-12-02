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
import com.echinese.core.data.mock.MockConfigRepository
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
import com.echinese.core.platform.fake.FakeClock
import com.echinese.feature.profile.ProfileStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * B-8 截图 me_level：我的页头部「相当于 HSK 3 · 本级完成 80%」+ 这一级能做什么（LevelProfiles.canDo）。
 * 考纲用 8 个词 + 1 个汉字 + 1 个语法点，掌握状态里 8 个词已掌握，因此比例是 80%。
 */
@OptIn(ExperimentalTestApi::class)
class MeLevelShotTest {
    private object SilentNavigator : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    @Test
    fun meLevel() {
        System.setProperty("skiko.data.path", "build/skiko")
        val strings = Strings(Langs.ID, listOf(MeStrings, ProfileStrings, DesignStrings))
        val account = mockAccount(FakeClock(TEST_NOW_MS))
        val settings = mockSettings()
        val repos = meRepositories(syllabus = TestSyllabusRepository(testLevelPoints()))
        val config = MockConfigRepository()
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            val tab = remember(repos, account) {
                                MeTab(repos, account, settings, FakeClock(TEST_NOW_MS), config = config)
                            }
                            tab.Root(SilentNavigator)
                        }
                    }
                }
            }
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithText(strings["profile.me.footprint.title"]).fetchSemanticsNodes().isNotEmpty()
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/me_level.png")
        }
    }
}
