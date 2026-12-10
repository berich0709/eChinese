package com.echinese.feature.learn.study

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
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
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * PF-1 ① 截图 study_home_skeleton：数据还没回来时的学习页本地框架
 * （顶部课程标题位 +「今天这一课」卡骨架 + 课程表 3 行），不再是白屏。
 */
@OptIn(ExperimentalTestApi::class)
class StudyHomeSkeletonShotTest {
    private object SilentNavigator : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    @Test
    fun studyHomeSkeleton() {
        System.setProperty("skiko.data.path", "build/skiko")
        val strings = Strings(Langs.ID, listOf(StudyStrings, DesignStrings))
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            StudyHomeScreen(
                                state = StudyHomeUiState(loaded = false),
                                nav = SilentNavigator,
                            )
                        }
                    }
                }
            }
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/study_home_skeleton.png")
        }
    }
}
