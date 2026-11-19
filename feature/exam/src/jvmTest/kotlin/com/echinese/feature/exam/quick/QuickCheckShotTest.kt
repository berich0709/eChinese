package com.echinese.feature.exam.quick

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
import com.echinese.core.model.exam.PlacementOutcome
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/** A-06 截图：快速水平测试的开场与结果页。 */
@OptIn(ExperimentalTestApi::class)
class QuickCheckShotTest {
    private val outcome = PlacementOutcome(
        level = "HSK 1",
        courseId = "hsk1",
        unitNo = 2,
        startNodeId = "u2l1",
        abilities = mapOf("vocab" to 0.82f, "listening" to 0.78f, "reading" to 0.80f),
    )

    @Composable
    private fun content(block: @Composable () -> Unit) = PhoneFrame {
        ETheme(
            tokens = Skins.byId("jade"),
            strings = Strings(Langs.ID, listOf(QuickCheckStrings, DesignStrings)),
            motion = MotionLevel.Off,
        ) {
            block()
        }
    }

    @Test
    fun quickCheckIntro() = runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
        setContent { content { QuickCheckIntroScreen(count = 5, onStart = {}, onSkip = {}) } }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/quick_check_intro.png")
    }

    @Test
    fun quickCheckResult() = runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
        setContent { content { QuickCheckResultScreen(outcome = outcome, onStart = {}) } }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/quick_check_result.png")
    }
}
