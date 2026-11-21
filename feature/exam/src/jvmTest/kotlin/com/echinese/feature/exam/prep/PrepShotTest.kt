package com.echinese.feature.exam.prep

import androidx.compose.runtime.Composable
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
 * V-15 截图：
 * - prep_home：备考首页（142 / 300、分项 52 / 61 / 29、考纲覆盖、模考 1 上次 138 分、提分建议）；
 * - score_detail：预计分数详情（大号分数、听 / 读 / 写分项与题型正确率、覆盖、建议、近 4 周曲线）。
 * 数据用 [fullPrepRepositories] 的假仓库，不联网。
 */
@OptIn(ExperimentalTestApi::class)
class PrepShotTest {
    @Test
    fun prepHome() = capture("prep_home") {
        PrepHomeScreen(prepState(), NoopNavigator)
    }

    @Test
    fun scoreDetail() = capture("score_detail") {
        ScoreScreen(scoreState(), NoopNavigator)
    }

    private fun prepState(): PrepHomeUiState = runBlocking {
        PrepModel(fullPrepRepositories(), FakeClock(TEST_NOW), JAKARTA).state.first()
    }

    private fun scoreState(): ScoreDetailUiState = runBlocking {
        ScoreDetailModel(fullPrepRepositories(), FakeClock(TEST_NOW), JAKARTA).state.first()
    }

    private fun capture(name: String, content: @Composable () -> Unit) =
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        tokens = Skins.byId("jade"),
                        strings = Strings(Langs.ID, listOf(PrepStrings, DesignStrings)),
                        motion = MotionLevel.Off,
                    ) {
                        content()
                    }
                }
            }
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
}

private object NoopNavigator : Navigator {
    override fun go(route: Route) = Unit
    override fun back() = Unit
    override fun switchTab(tab: String) = Unit
}
