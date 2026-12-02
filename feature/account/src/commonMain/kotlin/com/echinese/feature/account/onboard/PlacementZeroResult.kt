package com.echinese.feature.account.onboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.button.SmallButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 「完全零基础」的结果页（sop/21 第 05 节）：不考定级，直接按 HSK 1 起步。
 * 先推荐书房的拼音表（声调 / 声母 / 韵母），再给推荐课程和第一课；没有定级分数条。
 */
@Composable
internal fun ZeroBasisResult(
    state: PlacementResultUiState,
    onStart: () -> Unit,
    onOpenPinyin: () -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    EText(
        text = strings["account.onboard.zero.result_kicker"],
        modifier = Modifier.fillMaxWidth(),
        style = TextStyles.Small,
        color = t.colors.brandInk,
        align = TextAlign.Center,
    )
    Spacer(Modifier.height(t.spacing.lg))
    LevelSeal(level = state.level)
    canDoLine(state)
    Spacer(Modifier.height(t.spacing.lg))
    PinyinFirstCard(onOpenPinyin)
    Spacer(Modifier.height(t.spacing.lg))
    RecommendCard(state)
    Spacer(Modifier.height(t.spacing.xl))
    PrimaryButton(
        text = if (state.hasStartLesson) {
            strings["account.onboard.start_first"]
        } else {
            strings["account.onboard.start_learning"]
        },
        onClick = onStart,
    )
}

/** 这一级能做什么：LevelProfiles.canDo，按界面语言；没有数据时不占位。 */
@Composable
private fun canDoLine(state: PlacementResultUiState) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val canDo = state.canDo[strings.lang].trim()
    if (canDo.isEmpty()) return
    Column(
        Modifier.fillMaxWidth().padding(top = t.spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        EText(
            text = strings["account.onboard.zero.can_do"],
            style = TextStyles.Micro,
            color = t.colors.muted,
            align = TextAlign.Center,
            maxLines = 1,
        )
        EText(
            text = canDo,
            style = TextStyles.Small,
            color = t.colors.ink2,
            align = TextAlign.Center,
            maxLines = 2,
        )
    }
}

/** 拼音表推荐卡：左侧墨绿线 + 声调 / 声母 / 韵母说明 + 「翻一翻拼音表」。 */
@Composable
private fun PinyinFirstCard(onOpenPinyin: () -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.lg,
        padding = PaddingValues(0.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(Modifier.width(AccentWidth).fillMaxHeight().background(t.colors.brand))
            Column(
                Modifier.weight(1f).padding(t.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EIcon(EIcons.Tone, t.colors.brandInk, size = 18.dp)
                    EText(
                        text = strings["account.onboard.zero.pinyin_title"],
                        style = TextStyles.SerifTitle,
                        color = t.colors.ink,
                        maxLines = 2,
                    )
                }
                EText(
                    text = strings["account.onboard.zero.pinyin_body"],
                    style = TextStyles.Small,
                    color = t.colors.muted,
                )
                SmallButton(
                    text = strings["account.onboard.zero.pinyin_action"],
                    onClick = onOpenPinyin,
                    primary = true,
                    modifier = Modifier.padding(top = t.spacing.xs),
                )
            }
        }
    }
}

/** 推荐卡左侧的墨绿粗线，与 [RecommendCard] 同一视觉（原型 .lesson-next 的 5px 线）。 */
private val AccentWidth = 5.dp
