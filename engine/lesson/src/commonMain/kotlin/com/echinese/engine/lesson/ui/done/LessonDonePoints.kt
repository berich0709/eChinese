package com.echinese.engine.lesson.ui.done

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText

/**
 * 完成页「这节课学会了」的一项。标签是内容（词 / 语法点），不是界面文案：
 * 词优先显示汉字，语法优先显示标题（缺失时退回 pattern），最后才退回考点 id。
 * [grammar] 标记语法点（只进语法一句，不画成词标签）；[pattern] 是语法结构一句话。
 */
data class LearnedPoint(
    val id: String,
    val hanzi: String = "",
    val title: LocalizedText = LocalizedText.Empty,
    val fallback: String = "",
    val grammar: Boolean = false,
    val pattern: String = "",
) {
    /** 当前界面语言下的标签；所有内容都为空时用 id 兜底，避免画出空标签。 */
    fun label(lang: LangCode): String = title[lang].ifBlank { hanzi }.ifBlank { fallback }.ifBlank { id }
}

/**
 * 完成页「下一课」卡的数据（原型 .next）：序号、课名、预计分钟数与副标题。
 * 副标题优先用课程大纲的 teaser，空时回退 scene（由宿主按大纲算好传入）。
 */
data class DoneNextLesson(
    val lessonId: String,
    val order: Int = 0,
    val title: String = "",
    val minutes: Int = 0,
    val subtitle: String = "",
)

/**
 * 「这节课学会了」卡：词 / 字考点画成墨绿标签（最多 [MAX_POINT_CHIPS] 个，多出的收成「+n」），
 * 语法点单独一句「语法：要 / 来 + 数量 + 菜」。没有可显示的考点时整块不渲染。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LearnedCard(points: List<LearnedPoint>) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val chips = points.filterNot { it.grammar }
    val grammar = points.firstOrNull { it.grammar }?.let { point ->
        point.pattern.ifBlank { point.title[s.lang] }.takeIf { it.isNotBlank() }
    }
    if (chips.isEmpty() && grammar == null) return
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.sm,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.sm),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs + 2.dp)) {
            EText(
                text = s["lesson.done.points"],
                style = TextStyles.Micro,
                color = t.colors.muted,
                maxLines = 1,
            )
            if (chips.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
                ) {
                    chips.take(MAX_POINT_CHIPS).forEach { point ->
                        Chip(text = point.label(s.lang), tone = ChipTone.Free)
                    }
                    val extra = chips.size - MAX_POINT_CHIPS
                    if (extra > 0) {
                        Chip(text = s.format("lesson.done.points_more", extra), tone = ChipTone.Free)
                    }
                }
            }
            if (grammar != null) {
                EText(
                    text = s.format("lesson.done.grammar_line", grammar),
                    modifier = Modifier.padding(top = t.spacing.xs),
                    style = TextStyles.Small,
                    color = t.colors.muted,
                )
            }
        }
    }
}

/** 标签最多显示 6 个，其余收成「+n」；原型 .tags 的换行密度。 */
private const val MAX_POINT_CHIPS = 6
