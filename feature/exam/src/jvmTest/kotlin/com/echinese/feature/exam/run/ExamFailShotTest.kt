package com.echinese.feature.exam.run

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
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
import com.echinese.feature.exam.ExamStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * RB-5 截图：
 * - exam_preflight_failed：含不支持题型的试卷在开考前被拦，显示「需要新版 App」并可返回；
 * - exam_result_save_failed：交卷写成绩失败，显示「成绩保存失败」+「重试」。
 */
@OptIn(ExperimentalTestApi::class)
class ExamFailShotTest {
    private val strings = Strings(Langs.ID, listOf(ExamStrings, DesignStrings))

    @Test
    fun examPreflightFailed() {
        var backed = false
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        tokens = Skins.byId("jade"),
                        strings = strings,
                        motion = MotionLevel.Off,
                    ) {
                        ExamPreflightFailedScreen(onBack = { backed = true })
                    }
                }
            }
            waitForIdle()
            onNodeWithText(strings["exam.preflight.title"]).assertExists()
            onRoot().captureRoboImage("build/outputs/roborazzi/exam_preflight_failed.png")
            onNodeWithText(strings["exam.result.back"]).performClick()
            waitForIdle()
        }
        assertTrue(backed)
    }

    @Test
    fun examResultSaveFailed() {
        var retried = false
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        tokens = Skins.byId("jade"),
                        strings = strings,
                        motion = MotionLevel.Off,
                    ) {
                        ExamResultSaveFailedOverlay(onRetry = { retried = true })
                    }
                }
            }
            waitForIdle()
            onNodeWithText(strings["exam.result.save_failed"]).assertExists()
            onRoot().captureRoboImage("build/outputs/roborazzi/exam_result_save_failed.png")
            onNodeWithText(strings["exam.result.retry"]).performClick()
            waitForIdle()
        }
        assertTrue(retried)
    }
}
