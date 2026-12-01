package com.echinese.core.designsystem.components.shelf

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens
import kotlin.math.roundToInt

/*
 * 书内页的列表行（原型 .li）。从 BookTemplate.kt 拆出来，给所有书共用：
 * - 默认行是词 / 字 / 语法：左侧宋体汉字、右侧「拼音 · 释义」、小字「第 n 课学过 / 会学」、四点掌握度；
 * - wide 行是训练书：题型名 / 试卷名占满整行（名称是界面语言的长句，放不进 46–88dp 的汉字列），
 *   可带一个行尾的次要动作（模考的「报告」）。
 */

/** 汉字列：最少 46dp、最多 88dp（词、字一行，语法句型两行），20sp 宋体。 */
private val RowHanziWidth = 46.dp
private val RowHanziMaxWidth = 88.dp
private val RowGap = 10.dp
private val RowPaddingVertical = 8.dp
private val RowHanziStyle = TextStyles.HanziS.copy(fontSize = 20.sp, lineHeight = 26.sp)
private val RowTitleStyle = TextStyles.Title
private val RowMetaStyle = TextStyles.Small
private val RowNoteStyle = TextStyles.Small.copy(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Normal)
private val MasteryDotSize = 7.dp
private val MasteryDotGap = 3.dp
private const val MASTERY_DOTS = 4

/**
 * 列表的一行。词：[hanzi] 汉字、[meta]「拼音 · 释义」；语法：[hanzi] 句型、[meta] 标题。
 * [note] 是「第 n 课学过 / 会学」「最弱」这类小字；[mastery] 0..1 画四点；[weak] 为 true 时实心点用朱红色
 * （wide 行的 [note] 也用朱红色，标出「最弱」）。
 *
 * [wide] 为 true 时 [hanzi] 是整行的主标题（训练书的题型名 / 试卷名），不按汉字列排版；
 * 此时 [mastery] 大于 0（或 [weak]）才画四点，避免没有掌握度的试卷出现四个空点。
 * [action] 是行尾的次要动作（模考的「报告」）：点它走 [BookTemplate] 的 onRowAction，点整行仍走 onRow。
 */
@Immutable
data class BookRowUi(
    val id: String,
    val hanzi: String,
    val meta: String,
    val note: String? = null,
    /** 行尾小标签（词典里同形的字 / 词）；调用方先本地化。 */
    val tag: String? = null,
    val mastery: Float = 0f,
    val weak: Boolean = false,
    val wide: Boolean = false,
    val action: String? = null,
)

/** 一行；[onAction] 只在 [BookRowUi.action] 不为 null 时被调用。 */
@Composable
internal fun BookRowItem(row: BookRowUi, onClick: () -> Unit, onAction: (String) -> Unit) {
    val t = LocalTokens.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = RowPaddingVertical),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        if (row.wide) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                EText(row.hanzi, style = RowTitleStyle, color = t.colors.ink, maxLines = 2)
                EText(row.meta, style = RowMetaStyle, color = t.colors.muted, maxLines = 2)
                if (row.note != null) {
                    EText(
                        text = row.note,
                        style = RowNoteStyle,
                        color = if (row.weak) t.colors.bad else t.colors.muted,
                        maxLines = 1,
                    )
                }
            }
        } else {
            EText(
                text = row.hanzi,
                modifier = Modifier.widthIn(min = RowHanziWidth, max = RowHanziMaxWidth),
                style = RowHanziStyle,
                color = t.colors.ink,
                maxLines = 2,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                EText(row.meta, style = RowMetaStyle, color = t.colors.ink, maxLines = 1)
                if (row.note != null) EText(row.note, style = RowNoteStyle, color = t.colors.muted, maxLines = 1)
            }
        }
        if (row.wide && (row.mastery > 0f || row.weak)) {
            MasteryDots(filled = masteryDots(row.mastery), weak = row.weak)
        } else if (!row.wide) {
            MasteryDots(filled = masteryDots(row.mastery), weak = row.weak)
        }
        if (row.tag != null) {
            Chip(text = row.tag, tone = ChipTone.Grey)
        }
        if (row.action != null) {
            Chip(
                text = row.action,
                tone = ChipTone.Brand,
                onClick = { onAction(row.id) },
            )
        }
    }
}

/** 四点掌握度（原型 .dots）：实心点数按 0..1 折算，薄弱时实心点用朱红。 */
@Composable
private fun MasteryDots(filled: Int, weak: Boolean) {
    val t = LocalTokens.current
    val fillColor = if (weak) t.colors.bad else t.colors.ok
    Row(horizontalArrangement = Arrangement.spacedBy(MasteryDotGap)) {
        repeat(MASTERY_DOTS) { index ->
            Box(
                Modifier
                    .size(MasteryDotSize)
                    .clip(CircleShape)
                    .background(if (index < filled) fillColor else t.colors.line),
            )
        }
    }
}

/** 掌握度 → 四点里实心的个数（0..4，四舍五入，越界和 NaN 收敛）。 */
internal fun masteryDots(mastery: Float): Int =
    if (mastery.isNaN()) 0 else (mastery.coerceIn(0f, 1f) * MASTERY_DOTS).roundToInt()
