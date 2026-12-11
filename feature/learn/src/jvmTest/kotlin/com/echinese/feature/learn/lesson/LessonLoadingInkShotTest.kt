package com.echinese.feature.learn.lesson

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
import com.echinese.core.model.Langs
import com.echinese.engine.lesson.LessonStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * PF-3 截图：课时加载骨架 + 写字叠加。
 * 骨架立即出现，超过 400ms 在中央叠加带底板的写字动画；截图取第 4 笔附近的一帧。
 */
@OptIn(ExperimentalTestApi::class)
class LessonLoadingInkShotTest {
    @Test
    fun lessonLoadingInk() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        // 写字动画随骨架立即开始，必须在 setContent 前关掉自动推进，否则截图时已经写完。
        mainClock.autoAdvance = false
        setContent {
            PhoneFrame {
                ETheme(
                    strings = Strings(Langs.ID, listOf(DesignStrings, LessonStrings)),
                    motion = MotionLevel.Full,
                ) {
                    LessonLoadingReveal(
                        loaded = false,
                        skeleton = { LessonLoadingSkeleton() },
                        content = {},
                    )
                }
            }
        }
        // 400ms 后写字，1000ms 时写到第 4 笔附近。
        mainClock.advanceTimeBy(1_000)
        onRoot().captureRoboImage("build/outputs/roborazzi/lesson_loading_ink.png")
    }
}
