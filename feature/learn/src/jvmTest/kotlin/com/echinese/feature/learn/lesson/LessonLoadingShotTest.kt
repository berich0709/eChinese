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
 * M-24 截图：lesson_loading_skeleton —— 课时加载超过 150ms 时的骨架。
 * 直接走 [LessonLoadingReveal]，验证「慢加载才显示骨架」这条路径。
 */
@OptIn(ExperimentalTestApi::class)
class LessonLoadingShotTest {
    @Test
    fun lessonLoadingSkeleton() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(
                    strings = Strings(Langs.ID, listOf(DesignStrings, LessonStrings)),
                    motion = MotionLevel.Off,
                ) {
                    LessonLoadingReveal(
                        loaded = false,
                        skeleton = { LessonLoadingSkeleton() },
                        content = {},
                    )
                }
            }
        }
        // 超过 150ms 的慢加载：骨架已经出现。
        mainClock.advanceTimeBy(400)
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/lesson_loading_skeleton.png")
    }
}
