package com.echinese.feature.exam.run

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.ExamButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens

/*
 * 练习模式的暂停 UI（B-7）：头部有一个「暂停 / 继续」胶囊，暂停时作答区盖一层薄纸色遮罩。
 * 正式模式不会出现这些（计时不停、不能暂停）；暂停只改引擎计时状态，不碰作答内容。
 */

/** 暂停遮罩的底色透明度（纸色几乎不透明，避免作答内容透出来）。 */
private const val PAUSED_SCRIM_ALPHA = 0.96f

/** 练习模式的暂停 / 继续胶囊；正式模式这个按钮不出现。 */
@Composable
internal fun ExamPauseChip(paused: Boolean, onPause: () -> Unit, onResume: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Chip(
        text = s[if (paused) "exam.run.resume" else "exam.run.pause"],
        tone = if (paused) ChipTone.Brand else ChipTone.Grey,
        onClick = { if (paused) onResume() else onPause() },
        modifier = Modifier.padding(end = t.spacing.xs),
    )
}

/** 暂停遮罩：练习模式下盖住作答区，点「继续」恢复计时；正式模式不会出现。 */
@Composable
internal fun ExamPausedOverlay(onResume: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Box(
        Modifier
            .fillMaxSize()
            .background(t.colors.bg.copy(alpha = PAUSED_SCRIM_ALPHA)),
        contentAlignment = Alignment.Center,
    ) {
        ECard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = t.spacing.page),
            raised = true,
            padding = PaddingValues(t.spacing.xxl),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                EText(
                    text = s["exam.run.paused_title"],
                    style = TextStyles.H2,
                    color = t.colors.ink,
                    align = TextAlign.Center,
                )
                EText(
                    text = s["exam.run.paused_body"],
                    style = TextStyles.Body,
                    color = t.colors.muted,
                    align = TextAlign.Center,
                )
                ExamButton(
                    text = s["exam.run.resume"],
                    onClick = onResume,
                    modifier = Modifier.fillMaxWidth(),
                    primary = true,
                )
            }
        }
    }
}
