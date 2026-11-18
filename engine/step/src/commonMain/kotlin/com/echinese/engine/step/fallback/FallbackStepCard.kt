package com.echinese.engine.step.fallback

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.LineButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 整条降级链都不支持时显示的卡片（原型里没有单独页面，沿用课时页的卡片风格）。
 *
 * 学习 / 复习 / 预览：图标 + 标题 + 说明 + 「先跳过」按钮，点击后调用 [onSkip]；
 * 考试：显示不可开考的说明，不提供跳过入口（引擎应在预检阶段就拦截）。
 * [FallbackOutcome.Clear] 不渲染任何内容。
 */
@Composable
fun FallbackStepCard(
    outcome: FallbackOutcome,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (outcome is FallbackOutcome.Clear) return
    val t = LocalTokens.current
    val c = t.colors
    val s = LocalStrings.current
    val blocked = outcome is FallbackOutcome.ExamBlocked
    val accent = if (blocked) c.bad else c.gold
    val iconBackground = if (blocked) c.badBg else c.goldSoft
    val iconInk = if (blocked) c.badDark else c.goldDark

    ECard(
        modifier = modifier.fillMaxWidth(),
        raised = true,
        borderColor = accent,
        background = c.card,
        padding = PaddingValues(t.spacing.xl),
    ) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            Box(
                Modifier.size(64.dp).background(iconBackground, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = rememberVectorPainter(if (blocked) EIcons.Lock else EIcons.Download),
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                    colorFilter = ColorFilter.tint(iconInk),
                )
            }
            EText(
                text = s[if (blocked) "fallback.exam_title" else "fallback.title"],
                style = TextStyles.H2,
                color = c.ink,
                align = TextAlign.Center,
            )
            EText(
                text = s[if (blocked) "fallback.exam_body" else "fallback.body"],
                style = TextStyles.Body,
                color = c.muted,
                align = TextAlign.Center,
            )
            if (!blocked) LineButton(s["fallback.skip"], onClick = onSkip, modifier = Modifier.fillMaxWidth())
        }
    }
}
