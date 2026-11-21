package com.echinese.engine.lesson.ui.done

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 完成页底部：有下一课时主按钮直接进入下一课，原来的「继续」降为「回到学习路径」；
 * 没有下一课时维持只有「继续」。游客一直在最下面看到注册引导。
 * [onRetryLesson] 不为空时（小测正确率 < 60%）次按钮换成「再练一遍本课」。
 */
@Composable
internal fun DoneBottom(
    isGuest: Boolean,
    onNext: (() -> Unit)?,
    onContinue: () -> Unit,
    onSignUp: () -> Unit,
    onRetryLesson: (() -> Unit)? = null,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = t.spacing.page, vertical = t.spacing.md)
            .padding(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (onNext != null) {
            PrimaryButton(s["lesson.done.next"], onClick = onNext)
            if (onRetryLesson != null) {
                GhostButton(s["lesson.done.again"], onClick = onRetryLesson)
            } else {
                GhostButton(s["lesson.done.back_to_path"], onClick = onContinue)
            }
        } else {
            PrimaryButton(s["ds.continue"], onClick = onContinue)
            if (onRetryLesson != null) GhostButton(s["lesson.done.again"], onClick = onRetryLesson)
        }
        if (isGuest) {
            GhostButton(s["lesson.done.signup"], onClick = onSignUp)
        }
    }
}
