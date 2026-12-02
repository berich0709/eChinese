package com.echinese.feature.exam.run

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 模考模式选择面板（B-7）：点开一套试卷先选「练习模式 / 正式模式」。
 *
 * - 练习模式：可暂停、交卷前可以看提示；
 * - 正式模式：计时不停、不能暂停（退出时作答会保存，计时继续）。
 *
 * 面板只回调选中的模式字符串（见 [PAPER_MODES]），跳转由页面负责；文案全部来自 LocalStrings。
 * 试卷标题是内容（[paperTitle]），由调用方按界面语言取好传入。
 */
@Composable
internal fun PaperModeSheet(
    paperTitle: String,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    BottomSheet(onDismiss = onDismiss) {
        EText(
            text = s["exam.mode.title"],
            style = TextStyles.H2,
            color = t.colors.ink,
            maxLines = 1,
        )
        if (paperTitle.isNotBlank()) {
            Spacer(Modifier.height(t.spacing.xs))
            EText(
                text = paperTitle,
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 2,
            )
        }
        Spacer(Modifier.height(t.spacing.md))
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            PAPER_MODES.forEach { mode ->
                PaperModeOption(
                    title = s[paperModeTitleKey(mode)],
                    description = s[paperModeDescKey(mode)],
                    onClick = { onPick(mode) },
                )
            }
        }
        Spacer(Modifier.height(t.spacing.sm))
        GhostButton(
            text = s["exam.mode.cancel"],
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** 一个模式选项：标题 + 说明，整块可点。 */
@Composable
private fun PaperModeOption(title: String, description: String, onClick: () -> Unit) {
    val t = LocalTokens.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        borderColor = t.colors.line,
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
            EText(
                text = title,
                style = TextStyles.Body.copy(fontWeight = FontWeight.Bold),
                color = t.colors.ink,
                maxLines = 1,
            )
            EText(
                text = description,
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 3,
            )
        }
    }
}
