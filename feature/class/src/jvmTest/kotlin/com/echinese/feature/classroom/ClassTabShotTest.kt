package com.echinese.feature.classroom

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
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
 * B-01 截图 class_tab：机构行、统一考试卡（2 天 14 小时后开放）、
 * 作业（进度 2/3、老师评分 85 + 评语、已完成）和通知。
 */
@OptIn(ExperimentalTestApi::class)
class ClassTabShotTest {
    private val clock = FakeClock(NOW_MS)

    private fun state(): ClassUiState = runBlocking {
        ClassModel(mockRepositories(clock), clock).state.first()
    }

    @Test
    fun classTab() {
        val state = state()
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        tokens = Skins.byId("jade"),
                        strings = Strings(Langs.ID, listOf(ClassStrings, DesignStrings)),
                    ) {
                        ClassScreen(state, NoopNavigator)
                    }
                }
            }
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/class_tab.png")
        }
    }

    private companion object {
        /** 统一考试 opensAtMs = 1_795_800_000_000，提前 2 天 14 小时。 */
        const val NOW_MS = 1_795_576_800_000L
    }
}

private object NoopNavigator : Navigator {
    override fun go(route: Route) = Unit
    override fun back() = Unit
    override fun switchTab(tab: String) = Unit
}
