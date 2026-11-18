package com.echinese.feature.account.goal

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
import com.echinese.feature.account.login.AccountStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlin.test.Test

/** A-02 截图：备考、日常学习、日期面板。 */
@OptIn(ExperimentalTestApi::class)
class GoalShotTest {
    private val zone = TimeZone.currentSystemDefault()
    private val examDateMs = LocalDate(2027, 3, 12).atStartOfDayIn(zone).toEpochMilliseconds()
    private val nowMs = LocalDate(2026, 11, 18).atStartOfDayIn(zone).toEpochMilliseconds()

    private fun run(name: String, state: GoalUiState) {
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings(Langs.ID, listOf(AccountStrings, DesignStrings))) {
                        GoalScreen(
                            state = state,
                            onBack = {},
                            onPurpose = {},
                            onLevel = {},
                            onDailyMinutes = {},
                            onPlacement = {},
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
    fun goal() = run(
        "goal",
        GoalUiState(
            purpose = PURPOSE_EXAM,
            targetLevel = "HSK 4",
            examDateMs = examDateMs,
            dailyMinutes = 10,
            nowMs = nowMs,
        ),
    )

    @Test
    fun goalDaily() = run(
        "goal_daily",
        GoalUiState(
            purpose = PURPOSE_DAILY,
            targetLevel = "HSK 4",
            examDateMs = examDateMs,
            dailyMinutes = 10,
            nowMs = nowMs,
        ),
    )

    @Test
    fun goalDateSheet() = run(
        "goal_date_sheet",
        GoalUiState(
            purpose = PURPOSE_EXAM,
            targetLevel = "HSK 4",
            examDateMs = examDateMs,
            dailyMinutes = 10,
            nowMs = nowMs,
            dateDraft = LocalDate(2027, 3, 12),
        ),
    )
}
