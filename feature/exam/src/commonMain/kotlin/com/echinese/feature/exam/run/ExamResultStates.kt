package com.echinese.feature.exam.run

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.ExamButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/*
 * RB-5 的两种失败态（P1-15 预检 / P0-5 交卷写成绩）：
 * - 预检失败：整页提示「这份试卷需要新版 App」，可返回，不进入作答；
 * - 交卷写成绩失败：盖在已交卷作答页上的提示卡，只有「重试」，成绩已经放进待提交。
 */

private const val SAVE_FAILED_SCRIM_ALPHA = 0.96f

@Composable
internal fun ExamPreflightFailedScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Box(
        modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(t.spacing.page),
        contentAlignment = Alignment.Center,
    ) {
        ECard(
            modifier = Modifier.fillMaxWidth(),
            raised = true,
            padding = PaddingValues(t.spacing.xxl),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(t.spacing.lg),
            ) {
                Box(
                    Modifier.size(72.dp).clip(CircleShape).background(t.colors.exam),
                    contentAlignment = Alignment.Center,
                ) {
                    EIcon(EIcons.Exam, t.colors.onBrand, size = 36.dp)
                }
                EText(
                    text = s["exam.preflight.title"],
                    modifier = Modifier.fillMaxWidth(),
                    style = TextStyles.H2,
                    color = t.colors.ink,
                    align = TextAlign.Center,
                )
                ExamButton(
                    text = s["exam.result.back"],
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth(),
                    primary = true,
                )
            }
        }
    }
}

@Composable
internal fun ExamResultSaveFailedOverlay(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Box(
        modifier
            .fillMaxSize()
            .background(t.colors.bg.copy(alpha = SAVE_FAILED_SCRIM_ALPHA)),
        contentAlignment = Alignment.Center,
    ) {
        ECard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = t.spacing.page),
            raised = true,
            padding = PaddingValues(t.spacing.xxl),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(t.spacing.lg),
            ) {
                Box(
                    Modifier.size(72.dp).clip(CircleShape).background(t.colors.exam),
                    contentAlignment = Alignment.Center,
                ) {
                    EIcon(EIcons.X, t.colors.onBrand, size = 34.dp)
                }
                EText(
                    text = s["exam.result.save_failed"],
                    modifier = Modifier.fillMaxWidth(),
                    style = TextStyles.H2,
                    color = t.colors.ink,
                    align = TextAlign.Center,
                )
                ExamButton(
                    text = s["exam.result.retry"],
                    onClick = onRetry,
                    modifier = Modifier.fillMaxWidth(),
                    primary = true,
                )
            }
        }
    }
}
