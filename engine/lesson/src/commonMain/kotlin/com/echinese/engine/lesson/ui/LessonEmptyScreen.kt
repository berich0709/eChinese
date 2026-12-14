package com.echinese.engine.lesson.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 空课时页（P1-16）：内容解析后一个步骤都没有时显示「本课暂无可学内容」+ 返回。
 * feature:learn 的课时宿主在进入播放器前显示它；播放器内部遇到空会话也用它兜底。
 */
@Composable
fun LessonEmptyScreen(onBack: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Box(
        Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .padding(horizontal = t.spacing.page),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(96.dp).background(t.colors.brandSoft, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                EIcon(EIcons.Book, t.colors.brandInk, size = 42.dp)
            }
            EText(
                text = s["lesson.empty_title"],
                modifier = Modifier.padding(top = t.spacing.lg),
                style = TextStyles.H2,
                color = t.colors.ink,
                align = TextAlign.Center,
            )
            Box(Modifier.padding(top = t.spacing.xxl).widthIn(max = 280.dp).fillMaxWidth()) {
                PrimaryButton(s["lesson.empty_back"], onClick = onBack)
            }
        }
    }
}
