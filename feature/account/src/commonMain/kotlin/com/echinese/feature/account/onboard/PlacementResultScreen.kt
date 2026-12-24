package com.echinese.feature.account.onboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 定级结果与推荐课程（原型 sop/19 第 03 节的第二张手机图）：
 * 印章样式「相当于 HSK n」、听读写说四条、为你推荐（课程名 + 起点课 + 每周计划），主按钮开始第一课。
 *
 * 整页只读 [PlacementResultUiState]；主按钮由调用方决定去哪（学习 Tab + 起点课），
 * 「换一门课」打开推荐课程的目录。没有结果时显示空状态，不编造级别。
 */
@Composable
internal fun PlacementResultScreen(
    state: PlacementResultUiState,
    onStart: () -> Unit,
    onChangeCourse: () -> Unit,
    onOpenPinyin: () -> Unit = {},
    onPurposeAction: (() -> Unit)? = null,
    aiDiagnosis: PlacementAiDiagnosisUiState = PlacementAiDiagnosisUiState.Hidden,
    onGenerateDiagnosis: () -> Unit = {},
    onOpenRemedialLesson: ((courseId: String, lessonId: String) -> Unit)? = null,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Column(
        Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = t.spacing.page)
            .padding(top = t.spacing.xl, bottom = t.spacing.xxl),
    ) {
        if (!state.zeroBasis) {
            EText(
                text = strings["account.onboard.result_done"],
                modifier = Modifier.fillMaxWidth(),
                style = TextStyles.Small,
                color = t.colors.muted,
                align = TextAlign.Center,
            )
            Spacer(Modifier.height(t.spacing.lg))
        }
        when {
            !state.loaded -> Unit
            state.zeroBasis -> ZeroBasisResult(state = state, onStart = onStart, onOpenPinyin = onOpenPinyin)
            !state.hasResult -> EmptyResult(onStart)
            else -> {
                LevelSeal(level = state.level)
                Spacer(Modifier.height(t.spacing.xl))
                FourSkillBars(state)
                Spacer(Modifier.height(t.spacing.xl))
                RecommendCard(state)
                Spacer(Modifier.height(t.spacing.md))
                PurposeOutcomeCard(state = state, onAction = onPurposeAction)
                if (aiDiagnosis !is PlacementAiDiagnosisUiState.Hidden) {
                    Spacer(Modifier.height(t.spacing.md))
                    PlacementAiDiagnosisCard(
                        state = aiDiagnosis,
                        onGenerate = onGenerateDiagnosis,
                        onOpenRemedialLesson = onOpenRemedialLesson,
                    )
                }
                Spacer(Modifier.height(t.spacing.xl))
                PrimaryButton(
                    text = if (state.hasStartLesson) {
                        strings["account.onboard.start_first"]
                    } else {
                        strings["account.onboard.start_learning"]
                    },
                    onClick = onStart,
                )
                if (state.courseId.isNotEmpty()) {
                    GhostButton(
                        text = strings["account.onboard.result_change_course"],
                        onClick = onChangeCourse,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** 没有定级结果（例如直接打开结果页）：说明文案 + 回学习页的按钮。 */
@Composable
private fun EmptyResult(onStart: () -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.xl,
        padding = PaddingValues(t.spacing.lg),
    ) {
        Column {
            EText(
                text = strings["account.onboard.result_empty"],
                style = TextStyles.Title,
                color = t.colors.ink,
            )
            EText(
                text = strings["account.onboard.result_empty_hint"],
                modifier = Modifier.padding(top = t.spacing.xs),
                style = TextStyles.Body,
                color = t.colors.muted,
            )
        }
    }
    Spacer(Modifier.height(t.spacing.xl))
    PrimaryButton(strings["account.onboard.start_learning"], onStart)
}
