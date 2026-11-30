package com.echinese.feature.profile.me

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/*
 * 学习足迹卡（原型 .got）：连续天数 / 本周分钟 / 学会的词三项数字 + 最近 14 天日历 + 周报入口。
 * 静态布局，不做动画；颜色、圆角、间距全部来自 LocalTokens。
 */

private val HeatGap = 3.dp
private val HeatRadius = 2.dp
private val ReportChevron = 18.dp

/**
 * 学习足迹卡。日历按 [MeUiState.calendar] 的 14 格画：实心 = 达到每日目标，浅色 = 学了但没到，
 * 描边底线 = 没学。周报入口只在有周次时显示，点击交给 [onReport]。
 */
@Composable
internal fun FootprintCard(
    state: MeUiState,
    onReport: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val shape = RoundedCornerShape(t.radii.sm)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(t.colors.card)
            .border(1.dp, t.colors.line, shape)
            .padding(horizontal = t.spacing.md, vertical = t.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        EText(
            text = s["profile.me.footprint.title"],
            style = TextStyles.Micro,
            color = t.colors.muted,
            maxLines = 1,
        )
        Row(Modifier.fillMaxWidth()) {
            FootprintStat(
                value = state.streakDays.coerceAtLeast(0),
                label = s["profile.me.footprint.streak"],
                modifier = Modifier.weight(1f),
            )
            FootprintStat(
                value = state.weekMinutes.coerceAtLeast(0),
                label = s["profile.me.footprint.minutes"],
                modifier = Modifier.weight(1f),
            )
            FootprintStat(
                value = state.wordsLearned.coerceAtLeast(0),
                label = s["profile.me.footprint.words"],
                modifier = Modifier.weight(1f),
            )
        }
        FootprintCalendar(state.calendar)
        if (onReport != null) {
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onReport),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                EText(
                    text = s["profile.me.footprint.report"],
                    modifier = Modifier.weight(1f),
                    style = TextStyles.Small,
                    color = t.colors.brandInk,
                    maxLines = 2,
                )
                EIcon(EIcons.ChevR, t.colors.brandInk, size = ReportChevron)
            }
        }
    }
}

/** 一项数字：上面 19sp 宋体数字，下面 11sp 灰色说明。 */
@Composable
private fun FootprintStat(value: Int, label: String, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        EText(value.toString(), style = TextStyles.SerifTitle, color = t.colors.ink, maxLines = 1)
        EText(label, style = TextStyles.Micro, color = t.colors.muted, maxLines = 1)
    }
}

/**
 * 14 格日历（原型 .heat）：等宽方格、3dp 间距；没有记录的格子是分隔线色，
 * 学了但没到每日目标是浅色 + 1dp 描边，达到目标是实心品牌色。
 */
@Composable
private fun FootprintCalendar(days: List<FootprintDay>) {
    val t = LocalTokens.current
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(HeatGap),
    ) {
        days.forEach { day ->
            val shape = RoundedCornerShape(HeatRadius)
            val color = when (day.level) {
                FootprintLevel.Full -> t.colors.brand
                FootprintLevel.Light -> t.colors.brandSoft
                FootprintLevel.None -> t.colors.line
            }
            Box(
                Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .clip(shape)
                    .background(color)
                    .then(
                        if (day.level == FootprintLevel.Light) {
                            Modifier.border(1.dp, t.colors.line, shape)
                        } else {
                            Modifier
                        },
                    ),
            )
        }
    }
}
