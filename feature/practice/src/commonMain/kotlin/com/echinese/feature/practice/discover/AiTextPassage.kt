package com.echinese.feature.practice.discover

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ai.AiText
import com.echinese.core.model.ai.AiTextSentence

/** 正文：一句一块，点句子展开拼音和翻译；新词在句内描金线；汉字长按查词。 */
@Composable
internal fun AiTextPassage(
    state: AiTextUiState,
    text: AiText,
    onSentenceClick: (Int) -> Unit,
    lookup: LongPressLookupState,
) {
    val t = LocalTokens.current
    Column(Modifier.fillMaxWidth()) {
        text.sentences.forEachIndexed { index, sentence ->
            PassageSentence(
                sentence = sentence,
                newWords = text.newWords,
                expanded = state.expandedSentence == index,
                showPinyin = state.showPinyin || state.expandedSentence == index,
                onClick = { onSentenceClick(index) },
                lookup = lookup,
            )
        }
    }
}

@Composable
private fun PassageSentence(
    sentence: AiTextSentence,
    newWords: List<String>,
    expanded: Boolean,
    showPinyin: Boolean,
    onClick: () -> Unit,
    lookup: LongPressLookupState,
) {
    val t = LocalTokens.current
    val annotated = remember(sentence.zh, newWords, t.colors.gold) {
        annotateNewWords(sentence.zh, newWords, t.colors.gold)
    }
    val source = remember { MutableInteractionSource() }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.xs))
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(vertical = t.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (showPinyin && sentence.pinyin.isNotBlank()) {
            EText(
                text = sentence.pinyin,
                style = TextStyles.Pinyin,
                color = t.colors.ai,
                maxLines = 2,
            )
        }
        LookupText(
            text = annotated,
            lookup = lookup,
            style = TextStyles.SerifSmall.copy(
                fontSize = 19.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Normal,
            ),
            color = t.colors.ink,
            onClick = onClick,
        )
        if (expanded && sentence.translation.isNotBlank()) {
            EText(
                text = sentence.translation,
                modifier = Modifier.padding(top = 2.dp),
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 4,
            )
        }
    }
}

/** 新词金线：句子里出现的新词逐个加金色下划线；其余文字保持墨色。 */
private fun annotateNewWords(sentence: String, newWords: List<String>, gold: Color): AnnotatedString {
    val words = newWords
        .filter { it.isNotBlank() && sentence.contains(it) }
        .sortedByDescending { it.length }
    if (words.isEmpty()) return AnnotatedString(sentence)
    val highlight = SpanStyle(
        color = gold,
        fontWeight = FontWeight.SemiBold,
        textDecoration = TextDecoration.Underline,
    )
    val builder = AnnotatedString.Builder()
    var index = 0
    while (index < sentence.length) {
        val word = words.firstOrNull { sentence.startsWith(it, index) }
        if (word == null) {
            builder.append(sentence[index])
            index += 1
        } else {
            builder.pushStyle(highlight)
            builder.append(word)
            builder.pop()
            index += word.length
        }
    }
    return builder.toAnnotatedString()
}
