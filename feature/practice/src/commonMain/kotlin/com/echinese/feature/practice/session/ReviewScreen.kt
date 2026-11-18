package com.echinese.feature.practice.session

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
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.ui.done.LessonDoneScreen

/**
 * 空态页：服务端编排出的课时没有步骤时显示（「暂时没有要复习的内容」+ 返回）。
 * 只用 designsystem 的卡片 / 按钮 / 文本组件，不额外造组件。
 */
@Composable
internal fun ReviewEmptyScreen(onBack: () -> Unit) {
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
                text = s["practice.review.empty.title"],
                modifier = Modifier.padding(top = t.spacing.lg),
                style = TextStyles.H2,
                color = t.colors.ink,
                align = TextAlign.Center,
            )
            Box(Modifier.padding(top = t.spacing.xxl).widthIn(max = 280.dp).fillMaxWidth()) {
                PrimaryButton(s["practice.review.empty.back"], onClick = onBack)
            }
        }
    }
}

/**
 * 完成页：直接复用 engine:lesson 的 [LessonDoneScreen]，只补上「按来源显示副标题」。
 * 播放器已经按复习模式判分，所以 XP 为 0；错题再练入口由宿主传入（没有错题时为 null）。
 */
@Composable
internal fun ReviewDoneScreen(
    state: LessonState,
    source: String,
    streakDays: Int,
    isGuest: Boolean,
    motion: MotionLevel,
    onRetryWrong: (() -> Unit)?,
    onContinue: () -> Unit,
    onSignUp: () -> Unit,
) {
    LessonDoneScreen(
        state = state,
        streakDays = streakDays,
        isGuest = isGuest,
        motion = motion,
        onRetryWrong = onRetryWrong,
        onContinue = onContinue,
        onSignUp = onSignUp,
        subtitle = LocalStrings.current[reviewSubtitleKey(source)],
    )
}
