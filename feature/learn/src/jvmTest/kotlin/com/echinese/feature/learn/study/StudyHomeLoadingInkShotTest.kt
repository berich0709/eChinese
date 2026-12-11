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
import com.echinese.core.designsystem.motion.MotionLevel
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
 * PF-3 ⑥ 截图：学习页骨架 + 写字叠加。
 * 数据没到时先画 PF-1 的静态骨架，超过 400ms 在中央叠加写字动画；截图取第 4 笔附近的一帧。
 */
@OptIn(ExperimentalTestApi::class)
class StudyHomeLoadingInkShotTest {
    private object SilentNavigator : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    @Test
    fun studyHomeLoadingInk() {
        System.setProperty("skiko.data.path", "build/skiko")
        val strings = Strings(Langs.ID, listOf(StudyStrings, DesignStrings))
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            mainClock.autoAdvance = false
            setContent {
                PhoneFrame {
                    ETheme(strings = strings, motion = MotionLevel.Full) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            StudyHomeScreen(
                                state = StudyHomeUiState(loaded = false),
                                nav = SilentNavigator,
                            )
                        }
                    }
                }
            }
            // 骨架立即出现；400ms 后写字，1000ms 时写到第 4 笔附近。
            mainClock.advanceTimeBy(1_000)
            onRoot().captureRoboImage("build/outputs/roborazzi/study_home_loading_ink.png")
        }
    }
}
