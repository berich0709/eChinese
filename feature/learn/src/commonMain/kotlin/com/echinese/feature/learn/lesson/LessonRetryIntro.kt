package com.echinese.feature.learn.lesson

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import com.echinese.core.designsystem.motion.popIn
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 课末错题重做的过渡屏（契约 repos 09 第二节 6 / 第四节）：🔁 图标 pop、标题「订正」、
 * 「本课有 N 道题答错了。把刚才做错的再做一遍，做对才算完成这一课」与「继续」。
 *
 * 纯界面：错题数由宿主按 [LessonFlowState.retryLesson] 传入，点继续交给宿主切到重做课时。
 * 文案走 LocalStrings，颜色 / 间距 / 字号走 LocalTokens；动效走 designsystem 的 pop 档位。
 */
@Composable
internal fun LessonRetryIntro(
    wrongCount: Int,
    onContinue: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(
        Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = t.spacing.page),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(128.dp)
                .popIn(visible = true)
                .background(t.colors.brandSoft, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            EIcon(
                icon = EIcons.Sync,
                tint = t.colors.brand,
                size = 64.dp,
            )
        }
        EText(
            text = s["lesson.retry_intro.title"],
            modifier = Modifier.padding(top = t.spacing.xxl),
            style = TextStyles.H1,
            color = t.colors.ink,
            align = TextAlign.Center,
        )
        EText(
            text = s.format("lesson.retry_intro.body", wrongCount),
            modifier = Modifier.padding(top = t.spacing.md),
            style = TextStyles.Body,
            color = t.colors.muted,
            align = TextAlign.Center,
        )
        PrimaryButton(
            text = s["ds.continue"],
            onClick = onContinue,
            modifier = Modifier.padding(top = t.spacing.xxl),
        )
    }
}
