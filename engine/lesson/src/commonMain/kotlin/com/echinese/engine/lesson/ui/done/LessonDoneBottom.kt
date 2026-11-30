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
 * 完成页底部：有下一课时主按钮「继续下一课」，次按钮「今天先到这里」；
 * 没有下一课时只留「今天先到这里」。游客在最下面看到注册引导。
 *
 * 旧版的「再练一遍本课」（[onRetryLesson]）与「回到学习路径」已按产品设计 v1 下线，
 * 参数保留只为不破坏已有调用方。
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
            PrimaryButton(s["lesson.done.next_continue"], onClick = onNext)
            GhostButton(s["lesson.done.today_here"], onClick = onContinue, modifier = Modifier.fillMaxWidth())
        } else {
            PrimaryButton(s["lesson.done.today_here"], onClick = onContinue)
        }
        if (isGuest) {
            GhostButton(s["lesson.done.signup"], onClick = onSignUp, modifier = Modifier.fillMaxWidth())
        }
    }
}
