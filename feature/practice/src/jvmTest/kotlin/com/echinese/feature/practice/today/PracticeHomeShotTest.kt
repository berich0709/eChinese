package com.echinese.feature.practice.today

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.Langs
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.fake.FakeClock
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test

/**
 * V-13 截图：
 * - practice_home：今天的提分清单、复习到期 18、错题 7、知识库 410 / 1000 等、收藏 5；
 * - practice_home_empty：今天已完成、没有到期 / 错题、知识库 0 / 0、没有收藏（入口卡置灰）。
 * 数据用 [fullPracticeHomeRepositories] / [emptyPracticeHomeRepositories] 的假仓库，不联网。
 */
@OptIn(ExperimentalTestApi::class)
class PracticeHomeShotTest {
    private val nav = object : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    @Test
    fun practiceHome() = capture("practice_home", fullState())

    @Test
    fun practiceHomeEmpty() = capture("practice_home_empty", emptyState())

    private fun fullState(): PracticeHomeUiState = runBlocking {
        PracticeHomeModel(fullPracticeHomeRepositories(), FakeClock(TEST_NOW), JAKARTA).state.first()
    }

    private fun emptyState(): PracticeHomeUiState = runBlocking {
        PracticeHomeModel(emptyPracticeHomeRepositories(), FakeClock(TEST_NOW), JAKARTA).state.first()
    }

    private fun capture(name: String, state: PracticeHomeUiState) =
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        tokens = Skins.byId("jade"),
                        strings = Strings(Langs.ID, listOf(PracticeHomeStrings, DesignStrings)),
                        motion = MotionLevel.Off,
                    ) {
                        PracticeHomeScreen(state, nav)
                    }
                }
            }
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
}
