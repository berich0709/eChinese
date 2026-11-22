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

/**
 * Q-07 截图：P04 结果页的两种计划状态。
 * - plan_result_behind：按每天 15 分钟考前约 137 分，计划卡提示每天 20 分钟可到及格线；
 * - plan_result_ok：按计划考前可到 195 分（已过线），不显示需要每天多少分钟的提示。
 */
@OptIn(ExperimentalTestApi::class)
class PlanResultShotTest {
    private fun state(plan: WeeklyPlan): PlanResultUiState = planResultState(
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
            plan = plan,
        ),
        courseId = "hsk3",
        unitTitle = LocalizedText.of(Langs.ID to "Perkenalan diri", Langs.ZH to "自我介绍"),
        lessonTitle = LocalizedText.of(Langs.ID to "Halo", Langs.ZH to "你好"),
        dailyMinutes = 15,
    )

    private fun weeklyPlan(projectedScore: Int, requiredDailyMinutes: Int?): WeeklyPlan = WeeklyPlan(
        week = "2026-W47",
        lessonIds = listOf("L-3-01", "L-3-02", "L-3-03"),
        drills = listOf(DrillQuota(qtypeId = "Q-3-listening", count = 10)),
        projectedScoreAtExam = projectedScore,
        requiredDailyMinutes = requiredDailyMinutes,
    )

    private fun shot(name: String, plan: WeeklyPlan) = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(strings = Strings(Langs.ID, listOf(OnboardStrings, DesignStrings))) {
                    PlanResultScreen(
                        state = state(plan),
                        onStart = {},
                        onChangeDailyMinutes = {},
                    )
                }
            }
        }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test
    fun planResultBehind() = shot("plan_result_behind", weeklyPlan(projectedScore = 137, requiredDailyMinutes = 20))

    @Test
    fun planResultOk() = shot("plan_result_ok", weeklyPlan(projectedScore = 195, requiredDailyMinutes = null))
}
