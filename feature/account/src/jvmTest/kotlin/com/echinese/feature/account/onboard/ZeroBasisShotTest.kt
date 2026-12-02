package com.echinese.feature.account.onboard

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.test.onAllNodesWithText
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.syllabus.LevelProfiles
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.study.Purpose
import androidx.compose.ui.test.onNodeWithText
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * B-8 截图 onboard_zero：首次使用选完目的后的「完全零基础吗」二选一。
 * 印尼语界面，已选考级 + 职场；两张卡分别是「从零开始」和「我学过一些」。
 */
@OptIn(ExperimentalTestApi::class)
class ZeroBasisShotTest {
    @Test
    fun onboardZero() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(strings = Strings(Langs.ID, listOf(OnboardStrings, DesignStrings))) {
                    GoalPlanScreen(
                        state = GoalPlanUiState(loaded = true, level = 3),
                        onboarding = true,
                        step = OnboardStep.Zero,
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
                        onZeroBasis = {},
                        onSomeBasics = {},
                    )
                }
            }
        }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/onboard_zero.png")
    }

    /** 零基础结果页：不显示定级分数条，先推荐拼音表，再给第一课。 */
    @Test
    fun zeroBasisResultShowsPinyinFirst() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val strings = Strings(Langs.ID, listOf(OnboardStrings, DesignStrings))
        val state = PlacementResultUiState(
            loaded = true,
            zeroBasis = true,
            level = 1,
            canDo = LevelProfiles.of(1)?.canDo ?: LocalizedText.Empty,
            courseId = "hsk1",
            courseTitle = LocalizedText.of(Langs.ID to "Kursus HSK 1"),
            startLessonId = "L-1-01",
            dailyMinutes = 10,
        )
        setContent {
            PhoneFrame {
                ETheme(strings = strings) {
                    PlacementResultScreen(state = state, onStart = {}, onChangeCourse = {}, onOpenPinyin = {})
                }
            }
        }
        waitForIdle()
        onNodeWithText(strings["account.onboard.zero.pinyin_action"]).assertExists()
        onNodeWithText(strings["account.onboard.start_first"], ignoreCase = true).assertExists()
        assertEquals(0, onAllNodesWithText(strings["account.onboard.result_done"]).fetchSemanticsNodes().size)
    }
}
