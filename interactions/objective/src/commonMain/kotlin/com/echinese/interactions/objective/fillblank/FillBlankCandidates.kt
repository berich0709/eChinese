package com.echinese.interactions.objective.fillblank

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 候选词区（原型 .fchips）。
 * - 池布局：传还留在池里的词（已填进空里的词移走）；
 * - cloze 布局：传共享词库（候选可复用、一直留在词库里），[usedCounts] 显示已用次数角标「·N」；
 * - select 空的候选也用它渲染，只在点中那个空时显示。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FillBlankCandidateBank(
    candidates: List<FillCandidate>,
    enabled: Boolean,
    placeLabel: String,
    usedCounts: Map<String, Int> = emptyMap(),
    onClick: (FillCandidate) -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        candidates.forEach { candidate ->
            CandidateChip(candidate, usedCounts[candidate.id] ?: 0, enabled, placeLabel) { onClick(candidate) }
        }
    }
}

/** 候选词卡片（原型 .wchip）：白底、2dp 描边、3dp 底边，汉字 + 拼音两行；可复用时带已用次数角标。 */
@Composable
private fun CandidateChip(
    candidate: FillCandidate,
    used: Int,
    enabled: Boolean,
    placeLabel: String,
    onClick: () -> Unit,
) {
    val t = LocalTokens.current
    val radius = t.radii.md
    val shape = RoundedCornerShape(radius)
    Box(
        Modifier
            .padding(bottom = 3.dp)
            .drawBehind {
                drawRoundRect(
                    color = t.colors.line,
                    topLeft = Offset(0f, 3.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(radius.toPx()),
                )
            }
            .clip(shape)
            .background(t.colors.card, shape)
            .border(2.dp, t.colors.line, shape)
            .clickable(enabled = enabled, onClickLabel = placeLabel, onClick = onClick)
            .widthIn(min = 54.dp)
            .padding(horizontal = 14.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                EText(candidate.text, style = TextStyles.HanziS, maxLines = 1)
                candidate.pinyin?.let {
                    EText(it, style = TextStyles.Micro, color = t.colors.muted, maxLines = 1)
                }
            }
            if (used > 0) {
                Spacer(Modifier.width(t.spacing.xs))
                Box(
                    Modifier
                        .background(t.colors.bg, RoundedCornerShape(t.radii.sm))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    EText("·$used", style = TextStyles.Micro, color = t.colors.muted, maxLines = 1)
                }
            }
        }
    }
}
