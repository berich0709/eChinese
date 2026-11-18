package com.echinese.interactions.speaking.record

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.stem.text.HanziTextChar
import com.echinese.engine.step.stem.text.HanziTextRow
import com.echinese.engine.step.stem.text.HanziTextSize
import com.echinese.engine.step.stem.text.PinyinMode

/** 与 engine:step 的 HanziTextRow 普通档一致（原型 .rc b / .rc i）。 */
private val SentenceHanziStyle = TextStyles.HanziM.copy(fontSize = 36.sp, lineHeight = 43.sp)
private val SentencePinyinStyle = TextStyles.Pinyin.copy(fontSize = 12.sp, lineHeight = 15.sp)
private val SentenceTranslationStyle = TextStyles.Small.copy(fontSize = 14.sp, lineHeight = 20.sp)

/**
 * 句子区：未出分时直接复用 engine:step 的公共逐字排版 [HanziTextRow]；
 * 出分后如果有问题字，改用同尺寸的标注排版，把问题字标红并在字下加点。
 * （HanziTextRow 目前没有逐字颜色 / 下标的公共参数，标注只能在同包内按同样数值复排。）
 */
@Composable
internal fun RecordSentence(payload: RecordPayload, score: RecordScore?, host: StepHost) {
    val pinyinMode = PinyinMode.from(host.pinyinDisplay)
    val hasProblem = score != null && payload.sentence.indices.any { index ->
        score.problemAt(index, payload.sentence[index].text)
    }
    if (hasProblem) {
        AnnotatedSentenceRow(payload.sentence, pinyinMode, score)
    } else {
        HanziTextRow(
            chars = payload.sentence,
            pinyinMode = pinyinMode,
            size = HanziTextSize.Normal,
            align = Alignment.CenterHorizontally,
        )
    }
    val translation = payload.translation?.get(host.explainLang)?.trim().orEmpty()
    if (translation.isNotEmpty()) {
        val t = LocalTokens.current
        Spacer(Modifier.height(t.spacing.sm))
        EText(
            text = translation,
            modifier = Modifier.fillMaxWidth(),
            style = SentenceTranslationStyle,
            color = t.colors.muted,
            align = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnnotatedSentenceRow(
    chars: List<HanziTextChar>,
    pinyinMode: PinyinMode,
    score: RecordScore,
) {
    val t = LocalTokens.current
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.Bottom,
    ) {
        chars.forEachIndexed { index, char ->
            val pinyin = pinyinFor(char, pinyinMode)
            val reserve = !char.isPunctuation && pinyinMode != PinyinMode.Off
            val problem = score.problemAt(index, char.text)
            Column(
                modifier = Modifier.widthIn(min = if (char.isPunctuation) 0.dp else 38.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (reserve) {
                    Box(Modifier.height(15.dp), contentAlignment = Alignment.BottomCenter) {
                        if (pinyin != null) {
                            EText(
                                text = pinyin,
                                style = SentencePinyinStyle,
                                color = if (char.isNew) t.colors.brandInk else t.colors.muted,
                                align = TextAlign.Center,
                                maxLines = 1,
                            )
                        }
                    }
                }
                EText(
                    text = char.text,
                    style = SentenceHanziStyle,
                    color = if (problem) t.colors.bad else t.colors.ink,
                    align = TextAlign.Center,
                    maxLines = 1,
                )
                if (problem) {
                    Box(
                        Modifier
                            .padding(top = 3.dp)
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(t.colors.bad),
                    )
                } else {
                    Spacer(Modifier.height(7.dp))
                }
            }
        }
    }
}

private fun pinyinFor(char: HanziTextChar, mode: PinyinMode): String? = when {
    char.isPunctuation -> null
    mode == PinyinMode.Off -> null
    mode == PinyinMode.NewWords && !char.isNew -> null
    else -> char.pinyin
}
