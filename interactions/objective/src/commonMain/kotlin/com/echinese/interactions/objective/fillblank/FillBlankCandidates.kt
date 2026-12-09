package com.echinese.interactions.objective.fillblank

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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

/** 候选词区（原型 .fchips）：已填进空里的词从这里移走，取回后回到这里。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FillBlankCandidateBank(
    candidates: List<FillCandidate>,
    enabled: Boolean,
    placeLabel: String,
    onClick: (FillCandidate) -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        candidates.forEach { candidate ->
            CandidateChip(candidate, enabled, placeLabel) { onClick(candidate) }
        }
    }
}

/** 候选词卡片（原型 .wchip）：白底、2dp 描边、3dp 底边，汉字 + 拼音两行。 */
@Composable
private fun CandidateChip(
    candidate: FillCandidate,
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
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            EText(candidate.text, style = TextStyles.HanziS, maxLines = 1)
            candidate.pinyin?.let {
                EText(it, style = TextStyles.Micro, color = t.colors.muted, maxLines = 1)
            }
        }
    }
}
