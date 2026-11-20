package com.echinese.feature.ai.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.SmallButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.ai.AiAction
import com.echinese.core.model.ai.AiAdvice

/** 老师头像 36dp（原型 .ai .ai-i），圆角取 token 的 md。 */
private val AvatarSize = 36.dp

/** 骨架条：两行文字 + 一个按钮位，尺寸与加载完成后的内容接近，避免跳版。 */
private val SkeletonLineHeight = 10.dp
private val SkeletonActionWidth = 108.dp
private val SkeletonActionHeight = 28.dp

/** 建议最多 3 行，动作最多 2 个（任务卡 1–2 个按钮）。 */
private const val AdviceMaxLines = 3
private const val MaxActions = 2

/**
 * 「AI 今日建议」卡片：林老师头像 + 名字 + AI 标记 + 一句建议（最多 3 行）+ 1–2 个动作按钮。
 * [state] 来自 [AdviceModel]；[onAction] 由模块接到 [com.echinese.core.model.ext.Navigator.go]。
 * 加载中（还没有建议）时正文位置显示静态骨架，不做持续动画。
 */
@Composable
internal fun AdviceCard(
    state: AdviceUiState,
    onAction: (AiAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val advice = state.advice
    if (advice == null && !state.loading) return
    val t = LocalTokens.current
    val strings = LocalStrings.current
    ECard(
        modifier = modifier,
        background = t.colors.card,
        borderColor = t.colors.brandSoft,
        radius = t.radii.lg,
        padding = PaddingValues(t.spacing.md),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.md)) {
            TeacherAvatar()
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
                ) {
                    EText(
                        strings["ai.teacher.name"],
                        modifier = Modifier.weight(1f, fill = false),
                        style = TextStyles.Title,
                        color = t.colors.brandInk,
                        maxLines = 1,
                    )
                    if (state.online) Chip(strings["ai.home.badge"], tone = ChipTone.Brand)
                }
                if (advice == null) AdviceSkeleton() else AdviceBody(advice, state.lang, onAction)
            }
        }
    }
}

/** 头像：品牌色圆角方块 + 白色「林」字（老师形象的占位，后续换插画只改这里）。 */
@Composable
private fun TeacherAvatar() {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Box(
        Modifier.size(AvatarSize).clip(RoundedCornerShape(t.radii.md)).background(t.colors.brand),
        contentAlignment = Alignment.Center,
    ) {
        EText(strings["ai.home.avatar"], style = TextStyles.Title, color = t.colors.onBrand, maxLines = 1)
    }
}

/** 建议正文 + 动作按钮；按钮文案按界面语言从 AiAction.label 里取，点击回调交给模块导航。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdviceBody(advice: AiAdvice, lang: LangCode, onAction: (AiAction) -> Unit) {
    val t = LocalTokens.current
    EText(advice.text, style = TextStyles.Body, color = t.colors.ink2, maxLines = AdviceMaxLines)
    if (advice.actions.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        advice.actions.take(MaxActions).forEachIndexed { index, action ->
            SmallButton(
                text = action.label[lang],
                onClick = { onAction(action) },
                primary = index == 0,
            )
        }
    }
}

/** 加载骨架：两条正文占位 + 一个按钮占位，颜色取 token，静止不动。 */
@Composable
private fun AdviceSkeleton() {
    val t = LocalTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
        SkeletonBar(Modifier.fillMaxWidth(0.94f).height(SkeletonLineHeight))
        SkeletonBar(Modifier.fillMaxWidth(0.68f).height(SkeletonLineHeight))
        SkeletonBar(Modifier.width(SkeletonActionWidth).height(SkeletonActionHeight))
    }
}

@Composable
private fun SkeletonBar(modifier: Modifier) {
    val t = LocalTokens.current
    Box(modifier.clip(RoundedCornerShape(t.radii.xs)).background(t.colors.line))
}
