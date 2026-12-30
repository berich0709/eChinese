package com.echinese.engine.step.stem.text

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.step.kit.PinyinLabel
import com.echinese.engine.step.kit.PinyinTextRules

/** 汉字 36sp / 行高 1.2（原型 .rc b）；大字用于单词题干（原型 .stem-word .hz）。 */
private val HanziStyle = TextStyles.HanziM.copy(fontSize = 36.sp, lineHeight = 43.sp)
private val HanziLargeStyle = TextStyles.HanziL.copy(fontSize = 54.sp, lineHeight = 60.sp)

/** 拼音字号 0.55em、全小写、默认 muted（规范第 4 节）。 */
private val PinyinStyle = PinyinTextRules.style(HanziStyle)
private val PinyinRowHeight = PinyinStyle.lineHeight.value.dp
private val HanziSmallStyle = TextStyles.HanziS.copy(fontSize = 19.sp, lineHeight = 26.sp, fontWeight = FontWeight.Normal)
private val SmallPinyinStyle = PinyinTextRules.style(HanziSmallStyle)
private val SmallPinyinRowHeight = SmallPinyinStyle.lineHeight.value.dp
private val LargePinyinStyle = PinyinTextRules.style(HanziLargeStyle)
private val LargePinyinRowHeight = LargePinyinStyle.lineHeight.value.dp

/**
 * hanzi_text 的逐字排版：每个字上方可显示拼音，汉字在下方；整行居中、可换行。
 * 标点只画汉字，不占拼音行，靠 [FlowRow] 的底部对齐落在汉字基线上。
 * 点击回调按字给出（[HanziTextChar]），本组件不做查词；T-02 传入 onCharTap 即可。
 */
@OptIn(ExperimentalLayoutApi::class)
/** Small 档的字间距与行间距：短文的点句命中测试（passage）要用同样的数值复算排版，公开出来避免两处不一致。 */
val HanziSmallCellGap = 4.dp
val HanziSmallLineGap = 10.dp

@Composable
fun HanziTextRow(
    chars: List<HanziTextChar>,
    pinyinMode: PinyinMode,
    modifier: Modifier = Modifier,
    onCharTap: ((HanziTextChar) -> Unit)? = null,
    size: HanziTextSize = HanziTextSize.Normal,
    /** 水平对齐：题干居中，例句、短文左对齐。 */
    align: Alignment.Horizontal = Alignment.CenterHorizontally,
) {
    val cellGap = if (size == HanziTextSize.Small) HanziSmallCellGap else 2.dp
    val clusters = remember(chars) { groupKinsokuClusters(chars) }
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(cellGap, align),
        verticalArrangement = Arrangement.spacedBy(if (size == HanziTextSize.Small) HanziSmallLineGap else 6.dp),
        itemVerticalAlignment = Alignment.Bottom,
    ) {
        clusters.forEach { cluster ->
            if (cluster.size == 1) {
                CharCell(cluster.first(), pinyinMode, size, onCharTap)
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(cellGap),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    cluster.forEach { char ->
                        CharCell(char, pinyinMode, size, onCharTap)
                    }
                }
            }
        }
    }
}

/** 避免开引号落在行尾或闭引号/句号/逗号孤立换行（CJK 行首行尾禁则）。 */
internal fun groupKinsokuClusters(chars: List<HanziTextChar>): List<List<HanziTextChar>> {
    if (chars.isEmpty()) return emptyList()
    val result = ArrayList<MutableList<HanziTextChar>>(chars.size)
    var glueToNext = false
    for (ch in chars) {
        val t = ch.text
        val isOpen = t.length == 1 && t[0] in KINSOKU_OPEN
        val isClose = t.length == 1 && t[0] in KINSOKU_CLOSE
        when {
            isClose && result.isNotEmpty() -> {
                result.last().add(ch)
                glueToNext = false
            }
            glueToNext && result.isNotEmpty() -> {
                result.last().add(ch)
                glueToNext = isOpen
            }
            else -> {
                result.add(mutableListOf(ch))
                glueToNext = isOpen
            }
        }
    }
    return result
}

private const val KINSOKU_OPEN = "「『（《“‘【〈([{"
private const val KINSOKU_CLOSE = "」』）》”’】〉。，、？！；：…·.,?!;:)]}"

@Composable
private fun CharCell(
    char: HanziTextChar,
    pinyinMode: PinyinMode,
    size: HanziTextSize,
    onCharTap: ((HanziTextChar) -> Unit)?,
) {
    val t = LocalTokens.current
    val pinyin = pinyinFor(char, pinyinMode)
    val reserve = reservesPinyinLine(char, pinyinMode)
    val pinyinStyle = when (size) {
        HanziTextSize.Large -> LargePinyinStyle
        HanziTextSize.Small -> SmallPinyinStyle
        HanziTextSize.Normal -> PinyinStyle
    }
    val pinyinRowHeight = when (size) {
        HanziTextSize.Large -> LargePinyinRowHeight
        HanziTextSize.Small -> SmallPinyinRowHeight
        HanziTextSize.Normal -> PinyinRowHeight
    }
    val clickable = if (!char.isPunctuation && onCharTap != null) {
        Modifier.clickable { onCharTap.invoke(char) }
    } else {
        Modifier
    }
    // 汉字格宽度固定，拼音只能借用相邻空白绘制，不能反过来把字距撑开。
    val cellWidth = when {
        char.isPunctuation -> null
        size == HanziTextSize.Large -> 56.dp
        size == HanziTextSize.Small -> 20.dp
        else -> 38.dp
    }
    val fitWidth = (cellWidth ?: 0.dp) + if (size == HanziTextSize.Small) HanziSmallCellGap else 2.dp
    Column(
        modifier = (cellWidth?.let { Modifier.width(it) } ?: Modifier).then(clickable),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (reserve) {
            // 固定高度的拼音槽：不同字的字形升降部不同，固定槽位才能保证汉字基线和
            // 拼音行都不跳动；标点不进入这里。
            Box(Modifier.height(pinyinRowHeight), contentAlignment = Alignment.BottomCenter) {
                if (pinyin != null) {
                    PinyinLabel(
                        text = pinyin,
                        style = pinyinStyle,
                        color = t.colors.muted,
                        fitWidth = fitWidth,
                    )
                }
            }
        }
        EText(
            text = char.text,
            style = when (size) {
                HanziTextSize.Large -> HanziLargeStyle
                HanziTextSize.Small -> HanziSmallStyle
                HanziTextSize.Normal -> HanziStyle
            },
            color = t.colors.ink,
            align = TextAlign.Center,
            maxLines = 1,
        )
    }
}
