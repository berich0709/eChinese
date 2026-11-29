package com.echinese.feature.account.onboard

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.study.Purpose
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * RV-01 截图：首次使用第一步「为什么学中文」。
 * - onboard_purpose_zh：中文界面，已选考级 + 职场（顺序 1 / 2，第一项为主）；
 * - onboard_purpose_id：印尼语界面，同一份问卷。
 */
@OptIn(ExperimentalTestApi::class)
class PurposeShotTest {
    private fun run(lang: LangCode, name: String) {
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings(lang, listOf(OnboardStrings, DesignStrings))) {
                        GoalPlanScreen(
                            state = GoalPlanUiState(loaded = true, level = 3),
                            onboarding = true,
                            step = OnboardStep.Purpose,
                            purpose = PurposeUiState(selected = listOf(Purpose.EXAM, Purpose.WORK)),
                            onBack = {},
                            onPurpose = {},
                            onPurposeContinue = {},
                            onLevel = {},
                            onDailyMinutes = {},
                            onPickExamDate = {},
                            onOpenDateSheet = {},
                            onCloseDateSheet = {},
                            onStepDate = { _, _ -> },
                            onConfirmDate = {},
                            onClearDate = {},
                            onContinue = {},
                        )
                    }
                }
            }
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun onboardPurposeZh() = run(Langs.ZH, "onboard_purpose_zh")

    @Test
    fun onboardPurposeId() = run(Langs.ID, "onboard_purpose_id")
}
