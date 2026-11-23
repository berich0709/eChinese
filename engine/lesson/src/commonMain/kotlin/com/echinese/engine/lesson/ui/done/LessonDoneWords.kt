package com.echinese.engine.lesson.ui.done

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/** 「本课学到的词」区块标题；词行为 [LearnedWordRow]，由完成页的 LazyColumn 逐行渲染。 */
@Composable
internal fun LearnedWordsTitle(modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    EText(
        text = s["lesson.done.words"],
        modifier = modifier,
        style = TextStyles.H2,
        color = t.colors.ink,
        maxLines = 1,
    )
}

/**
 * 一个学到的词：汉字、拼音、释义、发音图标。整行可点（原型里点词就读），
 * [onPlay] 为空时只展示不响应（例如宿主没有音频能力）。
 */
@Composable
internal fun LearnedWordRow(word: LearnedWord, onPlay: (() -> Unit)?) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val shape = RoundedCornerShape(t.radii.lg)
    val label = s["lesson.done.play_word"]
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (onPlay != null) Modifier.clickable(onClickLabel = label, onClick = onPlay) else Modifier)
            .padding(horizontal = t.spacing.sm, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EText(
            text = word.hanzi,
            style = TextStyles.HanziS,
            color = t.colors.ink,
            maxLines = 1,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            EText(
                text = word.pinyin,
                style = TextStyles.Pinyin,
                color = t.colors.brandInk,
                maxLines = 1,
            )
            EText(
                text = word.meaning[LocalExplainLang.current],
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 2,
            )
        }
        if (onPlay != null) {
            EIcon(
                icon = EIcons.Speaker,
                tint = t.colors.brand,
                size = 22.dp,
                contentDescription = label,
            )
        }
    }
}
