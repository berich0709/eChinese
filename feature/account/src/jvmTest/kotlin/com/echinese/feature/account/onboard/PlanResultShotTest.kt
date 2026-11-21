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
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.v2.Coverage
import com.echinese.core.model.v2.CoverageCount
import com.echinese.core.model.v2.DrillQuota
import com.echinese.core.model.v2.PlacementResult
import com.echinese.core.model.v2.ScoreEstimate
import com.echinese.core.model.v2.WeeklyPlan
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/** V-18 截图：P04 快速测试结果与计划（预计 96 / 300、及格约 180、从第 1 课开始、每周 3 课）。 */
@OptIn(ExperimentalTestApi::class)
class PlanResultShotTest {
    private fun state(): PlanResultUiState = planResultState(
        result = PlacementResult(
            estimate = ScoreEstimate(
                level = 3,
                total = 96.0,
                totalMax = 300.0,
                passLine = 180.0,
                isEstimate = true,
                parts = mapOf("listening" to 38.0, "reading" to 41.0, "writing" to 17.0),
                coverage = Coverage(words = CoverageCount(mastered = 310, total = 1000)),
            ),
            startLessonId = "L-3-01",
            plan = WeeklyPlan(
                week = "2026-W47",
                lessonIds = listOf("L-3-01", "L-3-02", "L-3-03"),
                drills = listOf(DrillQuota(qtypeId = "Q-3-listening", count = 10)),
                projectedScoreAtExam = 195,
            ),
        ),
        courseId = "hsk3",
        unitTitle = LocalizedText.of(Langs.ID to "Perkenalan diri", Langs.ZH to "自我介绍"),
        lessonTitle = LocalizedText.of(Langs.ID to "Halo", Langs.ZH to "你好"),
    )

    @Test
    fun planResult() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(strings = Strings(Langs.ID, listOf(OnboardStrings, DesignStrings))) {
                    PlanResultScreen(state = state(), onStart = {})
                }
            }
        }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/plan_result.png")
    }
}
