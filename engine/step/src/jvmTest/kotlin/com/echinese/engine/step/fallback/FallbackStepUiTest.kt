package com.echinese.engine.step.fallback

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.content.Step
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepMode
import kotlin.test.Test
import kotlin.test.assertTrue

/** 未知步骤卡片的模式差异：学习模式有跳过入口，考试模式没有。 */
@OptIn(ExperimentalTestApi::class)
class FallbackStepUiTest {
    private fun outcome(mode: StepMode) = FallbackPolicy.forResolution(
        Resolution.Unsupported(Step(id = "s-unknown", type = "drag_classify"), "drag_classify: not registered"),
        mode,
    )

    private fun show(mode: StepMode, block: androidx.compose.ui.test.ComposeUiTest.() -> Unit) {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(FallbackStrings))) {
                        FallbackStepCard(outcome = outcome(mode), onSkip = {})
                    }
                }
            }
            block()
        }
    }

    @Test
    fun 学习模式显示更新提示和跳过按钮() = show(StepMode.Learn) {
        onNodeWithText("Perlu pembaruan aplikasi").fetchSemanticsNode()
        onNodeWithText("Lewati dulu").fetchSemanticsNode()
    }

    @Test
    fun 考试模式只显示不可开考且没有跳过按钮() = show(StepMode.Exam) {
        onNodeWithText("Ujian belum bisa dimulai").fetchSemanticsNode()
        assertTrue(onAllNodesWithText("Lewati dulu").fetchSemanticsNodes().isEmpty())
    }
}
