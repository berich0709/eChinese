package com.echinese.engine.step.stem.text

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens

/** 汉字 36sp / 行高 1.2（原型 .rc b）；大字用于单词题干（原型 .stem-word .hz）。 */
private val HanziStyle = TextStyles.HanziM.copy(fontSize = 36.sp, lineHeight = 43.sp)
private val HanziLargeStyle = TextStyles.HanziL.copy(fontSize = 54.sp, lineHeight = 60.sp)

/** 拼音 12sp / 行高 15sp（原型 .tc::before，任务卡要求 12sp）。 */
private val PinyinStyle = TextStyles.Pinyin.copy(fontSize = 12.sp, lineHeight = 15.sp)
private val PinyinRowHeight = PinyinStyle.lineHeight.value.dp
private val HanziSmallStyle = TextStyles.HanziS.copy(fontSize = 19.sp, lineHeight = 26.sp, fontWeight = FontWeight.Normal)
private val SmallPinyinStyle = TextStyles.Pinyin.copy(fontSize = 10.sp, lineHeight = 12.sp)
private val SmallPinyinRowHeight = SmallPinyinStyle.lineHeight.value.dp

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
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (size == HanziTextSize.Small) HanziSmallCellGap else 2.dp, align),
        verticalArrangement = Arrangement.spacedBy(if (size == HanziTextSize.Small) HanziSmallLineGap else 6.dp),
        itemVerticalAlignment = Alignment.Bottom,
    ) {
        chars.forEach { char ->
            CharCell(char, pinyinMode, size, onCharTap)
        }
    }
}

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
    val clickable = if (!char.isPunctuation && onCharTap != null) {
        Modifier.clickable { onCharTap.invoke(char) }
    } else {
        Modifier
    }
    val minWidth = when {
        char.isPunctuation -> 0.dp
        size == HanziTextSize.Large -> 56.dp
        size == HanziTextSize.Small -> 20.dp
        else -> 38.dp
    }
    Column(
        modifier = Modifier.widthIn(min = minWidth).then(clickable),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (reserve) {
            // 固定高度的拼音槽：不同字的字形升降部不同，固定槽位才能保证汉字基线和
            // 拼音行都不跳动；标点不进入这里。
            Box(Modifier.height(if (size == HanziTextSize.Small) SmallPinyinRowHeight else PinyinRowHeight), contentAlignment = Alignment.BottomCenter) {
                if (pinyin != null) {
                    EText(
                        text = pinyin,
                        style = if (size == HanziTextSize.Small) SmallPinyinStyle else PinyinStyle,
                        color = if (char.isNew) t.colors.brandInk else t.colors.muted,
                        align = TextAlign.Center,
                        maxLines = 1,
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
