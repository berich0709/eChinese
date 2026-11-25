package com.echinese.engine.lesson.ui.done

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.CountingText
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText

/**
 * 完成页「学会的考点」的一项。标签是内容（词 / 语法点），不是界面文案：
 * 词优先显示汉字，语法优先显示标题（缺失时退回 pattern），最后才退回考点 id。
 */
data class LearnedPoint(
    val id: String,
    val hanzi: String = "",
    val title: LocalizedText = LocalizedText.Empty,
    val fallback: String = "",
) {
    /** 当前界面语言下的标签；所有内容都为空时用 id 兜底，避免画出空标签。 */
    fun label(lang: LangCode): String = title[lang].ifBlank { hanzi }.ifBlank { fallback }.ifBlank { id }
}

/**
 * 预计分数变化（原型 P14 的绿色卡）：「142 → 146 +4」。数字滚动跟随 [LocalMotion]，Off 档直接显示终值。
 * 界面文案自带「估算」字样（[com.echinese.core.model.study.ScoreEstimate.isEstimate] 在演示阶段恒为 true）。
 */
@Composable
internal fun EstimatedScoreCard(scoreFrom: Int, scoreTo: Int) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val gain = scoreTo - scoreFrom
    ECard(
        modifier = Modifier.fillMaxWidth().padding(top = t.spacing.lg),
        background = t.colors.brand,
        borderColor = t.colors.brand,
        radius = t.radii.lg,
        padding = PaddingValues(t.spacing.lg),
    ) {
        Column {
            EText(
                text = s["lesson.done.score"],
                style = TextStyles.Micro,
                color = t.colors.onBrand.copy(alpha = 0.8f),
                maxLines = 1,
            )
            Row(
                Modifier.fillMaxWidth().padding(top = t.spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EText(
                    text = scoreFrom.toString(),
                    style = TextStyles.PageTitle,
                    color = t.colors.onBrand,
                    maxLines = 1,
                )
                EText(
                    text = s["lesson.done.score_arrow"],
                    style = TextStyles.Question,
                    color = t.colors.onBrand,
                    maxLines = 1,
                )
                CountingText(
                    value = scoreTo,
                    from = scoreFrom,
                    style = TextStyles.PageTitle,
                    color = t.colors.gold,
                    maxLines = 1,
                )
                Spacer(Modifier.weight(1f))
                if (gain > 0) {
                    Box(
                        Modifier
                            .background(t.colors.onBrand.copy(alpha = 0.2f), RoundedCornerShape(t.radii.pill))
                            .padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
                    ) {
                        EText(
                            text = s.format("lesson.done.score_gain", gain),
                            style = TextStyles.Micro,
                            color = t.colors.onBrand,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** 「学会的考点」：本课新考点里此刻已经掌握的，用标签列出（最多两行由 FlowRow 自然换行）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LearnedPointsCard(points: List<LearnedPoint>) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    if (points.isEmpty()) return
    ECard(
        modifier = Modifier.fillMaxWidth().padding(top = t.spacing.lg),
        radius = t.radii.lg,
        padding = PaddingValues(t.spacing.lg),
    ) {
        Column {
            EText(
                text = s["lesson.done.points"],
                style = TextStyles.H2,
                color = t.colors.ink,
                maxLines = 1,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = t.spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                points.forEach { point ->
                    Chip(text = point.label(s.lang), tone = ChipTone.Brand)
                }
            }
        }
    }
}
