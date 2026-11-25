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
import com.echinese.core.model.syllabus.SyllabusLevel
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlin.test.Test

/**
 * V-18 / Q-07 截图：P02 目标页。
 * - goal_plan：等级 3、近期考试日、每天 15 分钟（七个快捷项）；
 * - goal_plan_minutes：七个每天分钟快捷项排成 4 + 3 两行，选中 30。
 */
@OptIn(ExperimentalTestApi::class)
class GoalPlanShotTest {
    private val zone = TimeZone.currentSystemDefault()
    private val now = LocalDate(2026, 11, 21)
    private val examDate = LocalDate(2027, 3, 13)

    private fun level(level: Int, words: Int, grammar: Int, canDo: String): SyllabusLevel = SyllabusLevel(
        level = level,
        wordCount = words,
        grammarCount = grammar,
        canDo = LocalizedText.of(Langs.ID to canDo, Langs.EN to canDo),
        totalMax = 300,
    )

    private val levels = listOf(
        level(1, 300, 48, "Bisa bertanya jawab informasi pribadi dasar seperti nama, kebangsaan, waktu, dan cuaca."),
        level(2, 500, 129, "Bisa berbicara tentang kehidupan sehari-hari, belanja, berobat, dan jadwal belajar."),
        level(
            3,
            1000,
            210,
            "Bisa mendeskripsikan orang dan tempat, menjelaskan alasan, serta berkomunikasi di bandara, " +
                "rumah sakit, dan restoran.",
        ),
        level(4, 2000, 286, "Bisa membahas pekerjaan, kehidupan, dan minat; memahami pengumuman dan teks pendek."),
        level(5, 3600, 357, "Bisa berdiskusi lebih dalam tentang topik yang dikenal dan membaca berita serta artikel."),
        level(6, 5400, 424, "Bisa menyampaikan pendapat dengan lancar dan menulis esai 300 karakter."),
        level(7, 11000, 572, "Bisa menyelesaikan tugas akademik dan profesional serta memahami teks kompleks."),
        level(8, 11000, 572, "Bisa menyelesaikan tugas akademik dan profesional serta memahami teks kompleks."),
        level(9, 11000, 572, "Bisa menyelesaikan tugas akademik dan profesional serta memahami teks kompleks."),
    )

    private fun run(name: String, state: GoalPlanUiState) {
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings(Langs.ID, listOf(OnboardStrings, DesignStrings))) {
                        GoalPlanScreen(
                            state = state,
                            onboarding = true,
                            onBack = {},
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
    fun goalPlan() = run(
        "goal_plan",
        GoalPlanUiState(
            loaded = true,
            levels = levels,
            level = 3,
            examDateMs = examDate.atStartOfDayIn(zone).toEpochMilliseconds(),
            dailyMinutes = 15,
            nowMs = now.atStartOfDayIn(zone).toEpochMilliseconds(),
        ),
    )

    @Test
    fun goalPlanMinutes() = run(
        "goal_plan_minutes",
        GoalPlanUiState(
            loaded = true,
            levels = levels,
            level = 3,
            examDateMs = examDate.atStartOfDayIn(zone).toEpochMilliseconds(),
            dailyMinutes = 30,
            nowMs = now.atStartOfDayIn(zone).toEpochMilliseconds(),
        ),
    )
}
