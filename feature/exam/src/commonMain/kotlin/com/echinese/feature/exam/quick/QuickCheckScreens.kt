package com.echinese.feature.exam.quick

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.exam.PlacementOutcome

private val BadgeSize = 104.dp
private val BadgeIcon = 48.dp
private val ActionGap = 6.dp
private const val INTRO_MINUTES = 3

/**
 * 快速水平测试开场页：说明会做几道题、不限时，主按钮开始，文字按钮跳过（从第一课开始）。
 * 文案由 [QuickCheckStrings] 提供，本页只渲染并向上回调。
 */
@Composable
internal fun QuickCheckIntroScreen(
    count: Int,
    onStart: () -> Unit,
    onSkip: () -> Unit,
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
    ) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier
                    .padding(top = t.spacing.xl)
                    .size(BadgeSize)
                    .background(t.colors.brandSoft, RoundedCornerShape(t.radii.pill)),
                contentAlignment = Alignment.Center,
            ) {
                EIcon(EIcons.Spark, t.colors.brand, size = BadgeIcon)
            }
            EText(
                text = s["exam.quick.intro_tag"],
                modifier = Modifier.padding(top = t.spacing.xl),
                style = TextStyles.Label,
                color = t.colors.brandInk,
                align = TextAlign.Center,
                maxLines = 1,
            )
            EText(
                text = s.format("exam.quick.intro_title", count),
                modifier = Modifier.padding(top = t.spacing.sm),
                style = TextStyles.H1,
                color = t.colors.ink,
                align = TextAlign.Center,
            )
            EText(
                text = s["exam.quick.intro_body"],
                modifier = Modifier.padding(top = t.spacing.sm).padding(horizontal = t.spacing.sm),
                style = TextStyles.Body,
                color = t.colors.muted,
                align = TextAlign.Center,
            )
            ECard(
                modifier = Modifier.padding(top = t.spacing.xl),
                padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    EIcon(EIcons.Clock, t.colors.muted, size = 18.dp)
                    Spacer(Modifier.width(t.spacing.sm))
                    EText(
                        text = s.format("exam.quick.intro_meta", count, INTRO_MINUTES),
                        style = TextStyles.Small,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(top = t.spacing.md, bottom = t.spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ActionGap),
        ) {
            PrimaryButton(text = s["exam.quick.start"], onClick = onStart, modifier = Modifier.fillMaxWidth())
            GhostButton(text = s["exam.quick.skip"], onClick = onSkip, modifier = Modifier.fillMaxWidth())
        }
    }
}

/**
 * 结果页：建议等级、建议起始单元（没有单元号时只说从第一课开始）和「开始学习」。
 * 结果由服务端 [PlacementOutcome] 提供，本页不计算分数。
 */
@Composable
internal fun QuickCheckResultScreen(outcome: PlacementOutcome, onStart: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val level = outcome.level.trim()
    // 从第 1 单元开始时前面没有内容可标记，统一说「从第一课开始」
    val subtitle = outcome.unitNo?.takeIf { it > 1 }?.let { s.format("exam.quick.result_unit", it) }
        ?: s["exam.quick.result_first"]
    Column(
        Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = t.spacing.page),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier
                    .padding(top = t.spacing.xl)
                    .size(BadgeSize)
                    .background(t.colors.brandSoft, RoundedCornerShape(t.radii.pill)),
                contentAlignment = Alignment.Center,
            ) {
                EIcon(EIcons.Trophy, t.colors.brand, size = BadgeIcon)
            }
            EText(
                text = s["exam.quick.result_tag"],
                modifier = Modifier.padding(top = t.spacing.xl),
                style = TextStyles.Label,
                color = t.colors.brandInk,
                align = TextAlign.Center,
                maxLines = 1,
            )
            EText(
                text = s.format("exam.quick.result_title", level),
                modifier = Modifier.padding(top = t.spacing.sm),
                style = TextStyles.H1,
                color = t.colors.ink,
                align = TextAlign.Center,
            )
            EText(
                text = subtitle,
                modifier = Modifier.padding(top = t.spacing.sm).padding(horizontal = t.spacing.sm),
                style = TextStyles.Body,
                color = t.colors.muted,
                align = TextAlign.Center,
            )
        }
        PrimaryButton(
            text = s["exam.quick.begin"],
            onClick = onStart,
            modifier = Modifier.fillMaxWidth().padding(bottom = t.spacing.lg),
        )
    }
}

/** 加载 / 计算中的过渡页：关闭按钮 + 居中提示；不做持续动画。 */
@Composable
internal fun QuickCheckStatusScreen(messageKey: String, onClose: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(Modifier.fillMaxSize().background(t.colors.bg)) {
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = t.spacing.lg, end = t.spacing.page, top = t.spacing.xs, bottom = t.spacing.sm),
        ) {
            IconButton(icon = EIcons.X, contentDescription = s["exam.quick.close"], onClick = onClose)
        }
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = t.spacing.page),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                EText(
                    text = s[messageKey],
                    style = TextStyles.Title,
                    color = t.colors.muted,
                    align = TextAlign.Center,
                )
                Spacer(Modifier.height(t.spacing.lg))
                GhostButton(text = s["exam.quick.close"], onClick = onClose)
            }
        }
    }
}
