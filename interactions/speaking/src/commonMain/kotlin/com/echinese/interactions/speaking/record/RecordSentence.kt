package com.echinese.interactions.speaking.record

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.str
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

/** 字下的小字批注（原型老师批改）：10sp，不带字距，声调变化这种稍长的说明也放得下。 */
private val IssueLabelStyle = TextStyles.Micro.copy(fontSize = 10.sp, lineHeight = 12.sp, letterSpacing = 0.sp)

/** 批注行固定高度：没有问题的字也占这一行，整句汉字基线才不会被批注顶上去。 */
private val IssueLabelHeight = 14.dp

/**
 * 句子区：未出分时直接复用 engine:step 的公共逐字排版 [HanziTextRow]；
 * 出分后如果有问题字，改用同尺寸的标注排版：问题字按类型着色（声调红、声母 / 韵母橙、流利度灰）
 * 并在字下加点；点问题字回调 [onIssueTap]，由上层弹出逐字反馈面板。
 * （HanziTextRow 目前没有逐字颜色 / 点击的公共参数，标注只能在同包内按同样数值复排。）
 */
@Composable
internal fun RecordSentence(
    payload: RecordPayload,
    score: RecordScore?,
    host: StepHost,
    selectedIndex: Int? = null,
    onIssueTap: (Int) -> Unit = {},
) {
    val pinyinMode = PinyinMode.from(host.pinyinDisplay)
    val hasProblem = score != null && payload.sentence.indices.any { index ->
        score.problemAt(index, payload.sentence[index].text)
    }
    if (hasProblem) {
        AnnotatedSentenceRow(payload.sentence, pinyinMode, score, selectedIndex, onIssueTap)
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
    selectedIndex: Int?,
    onIssueTap: (Int) -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val issueLabel = str("speaking.record.char_issue")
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
            val issue = score.issueAt(index, char.text)
            val note = if (problem) issueShortLabel(issue, strings) else null
            val tap = if (problem) {
                Modifier
                    .testTag(RecordTags.char(index))
                    .semantics { contentDescription = issueLabel }
                    .clickable(role = Role.Button) { onIssueTap(index) }
            } else {
                Modifier
            }
            val selected = problem && index == selectedIndex
            Column(
                modifier = Modifier
                    .widthIn(min = if (char.isPunctuation) 0.dp else 38.dp)
                    .then(
                        if (selected) {
                            Modifier.background(t.colors.bg, RoundedCornerShape(t.radii.sm))
                        } else {
                            Modifier
                        },
                    )
                    .then(tap),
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
                    color = t.colors.ink,
                    align = TextAlign.Center,
                    maxLines = 1,
                )
                // 错字：朱红下划线 + 字下小字说明错在声调 / 声母 / 韵母；对的字占同高的一行保持基线。
                if (problem) {
                    Box(
                        Modifier
                            .padding(top = 1.dp)
                            .width(24.dp)
                            .height(2.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(t.colors.bad),
                    )
                    if (note != null) {
                        EText(
                            text = note,
                            modifier = Modifier.height(IssueLabelHeight),
                            style = IssueLabelStyle,
                            color = t.colors.bad,
                            align = TextAlign.Center,
                            maxLines = 1,
                        )
                    } else {
                        Spacer(Modifier.height(IssueLabelHeight))
                    }
                } else {
                    Spacer(Modifier.height(IssueLabelHeight + 3.dp))
                }
            }
        }
    }
}

/** 字下小字：声调带「3→2」的变化，声母 / 韵母只写类别；没有具体说明时写「发音」。 */
private fun issueShortLabel(issue: RecordIssue?, strings: Strings): String? = when (issue?.kind) {
    RecordIssueKind.Tone -> if (issue.expectedTone != null && issue.heardTone != null) {
        strings.format("speaking.record.issue.tone.change", issue.expectedTone, issue.heardTone)
    } else {
        strings["speaking.record.issue.tone"]
    }
    RecordIssueKind.Initial -> strings["speaking.record.issue.initial"]
    RecordIssueKind.Final -> strings["speaking.record.issue.final"]
    RecordIssueKind.Fluency -> strings["speaking.record.issue.fluency"]
    RecordIssueKind.Unknown -> null
    null -> strings["speaking.record.issue.generic"]
}

private fun pinyinFor(char: HanziTextChar, mode: PinyinMode): String? = when {
    char.isPunctuation -> null
    mode == PinyinMode.Off -> null
    mode == PinyinMode.NewWords && !char.isNew -> null
    else -> char.pinyin
}
