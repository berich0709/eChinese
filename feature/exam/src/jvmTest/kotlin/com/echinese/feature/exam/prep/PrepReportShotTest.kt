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
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import kotlin.test.Test

/**
 * V-16 / RV-05 截图：
 * - drills：分项练习（听 / 读 / 写三组题型，题数 + 正确率，最弱题型，每组底部整套练习）；
 * - paper_report：模考报告（138 / 300 估算、上次 121 · ↑+17、听 / 读 / 写得分条、三个薄弱考点）。
 * 数据用 V-15 / V-16 的假仓库，不联网。
 */
@OptIn(ExperimentalTestApi::class)
class PrepReportShotTest {
    @Test
    fun drills() = capture("drills") {
        DrillsScreen(drillsState(), PrepNoopNavigator)
    }

    @Test
    fun paperReport() = capture("paper_report") {
        PaperReportScreen(reportState(), PrepNoopNavigator)
    }

    private fun drillsState(): DrillsUiState = runBlocking {
        DrillsModel(fullPrepRepositories()).load(3)
    }

    private fun reportState(): PaperReportUiState = prepReportState()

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

private object PrepNoopNavigator : Navigator {
    override fun go(route: Route) = Unit
    override fun back() = Unit
    override fun switchTab(tab: String) = Unit
}
