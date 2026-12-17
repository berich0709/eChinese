package com.echinese.feature.learn.lessonpage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.tokens.LocalTokens

/** 底部按钮：主按钮开始学习 / 继续：语法 / 从头再上一遍 / 从第 N 题继续；有断点时加次按钮「从头再上一遍」。 */
@Composable
internal fun CourseLessonBottom(action: CourseLessonAction, onPrimary: () -> Unit, onSecondary: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = t.spacing.page, vertical = t.spacing.md),
        verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        PrimaryButton(text = primaryLabel(action, s), onClick = onPrimary)
        if (action.kind == CourseLessonActionKind.Resume) {
            GhostButton(
                text = s["learn.lessonpage.replay"],
                onClick = onSecondary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** 主按钮文案：开始学习 / 继续：<环节名> / 从头再上一遍 / 从第 N 题继续。 */
internal fun primaryLabel(action: CourseLessonAction, strings: Strings): String = when (action.kind) {
    CourseLessonActionKind.Start -> strings["learn.lessonpage.start"]
    CourseLessonActionKind.Replay -> strings["learn.lessonpage.replay"]
    CourseLessonActionKind.Resume -> strings.format("learn.lessonpage.resume", action.step)
    CourseLessonActionKind.Continue -> strings.format(
        "learn.lessonpage.continue",
        action.section?.let { sectionLabel(it, action.sectionSummary, strings) } ?: "",
    )
}

/** 整页提示（课时取不到）：居中一句，不显示假内容。 */
@Composable
internal fun CourseLessonEmpty(text: String, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        EText(
            text = text,
            modifier = Modifier.padding(horizontal = t.spacing.page),
            style = TextStyles.Body,
            color = t.colors.muted,
            align = TextAlign.Center,
        )
    }
}
