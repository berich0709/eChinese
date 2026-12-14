package com.echinese.engine.lesson.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.engine.lesson.LessonStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/** P1-16 截图 lesson_empty：空步骤课时显示「本课暂无可学内容」与返回按钮。 */
@OptIn(ExperimentalTestApi::class)
class LessonEmptyShotTest {
    @Test
    fun `P1-16 空步骤课时显示空态`() = runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(
                    strings = Strings("id", listOf(LessonStrings, DesignStrings)),
                    motion = MotionLevel.Off,
                ) {
                    LessonEmptyScreen(onBack = {})
                }
            }
        }
        onNodeWithText("Belum ada materi untuk dipelajari").assertExists()
        onNodeWithText("KEMBALI").assertExists()
        onRoot().captureRoboImage("build/outputs/roborazzi/lesson_empty.png")
    }
}
