package com.echinese.feature.exam.placement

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
import com.echinese.feature.exam.ExamStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * K-09 截图：placement_result。建议等级 HSK 2、起始单元 3，能力条 70 / 58 / 64，
 * 与原型 #s-place 的印尼语界面一致；数据直接构造，不联网。
 */
@OptIn(ExperimentalTestApi::class)
class PlacementResultShotTest {
    private val outcome = PlacementOutcome(
        level = "HSK 2",
        courseId = "hsk2",
        unitNo = 3,
        startNodeId = "u3l3",
        abilities = mapOf("vocab" to 0.70f, "listening" to 0.58f, "reading" to 0.64f),
    )

    @Test
    fun placementResult() = runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(
                    tokens = Skins.byId("jade"),
                    strings = Strings(Langs.ID, listOf(ExamStrings, DesignStrings)),
                    motion = MotionLevel.Off,
                ) {
                    PlacementResultScreen(
                        outcome = outcome,
                        onClose = {},
                        onStart = {},
                        onPickCourse = {},
                    )
                }
            }
        }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/placement_result.png")
    }
}
