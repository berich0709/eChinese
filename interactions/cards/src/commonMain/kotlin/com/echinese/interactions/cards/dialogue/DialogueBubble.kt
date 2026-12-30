package com.echinese.interactions.cards.dialogue

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.ai.aiLongPress
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.core.designsystem.motion.popIn
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.course.MaterialLine
import com.echinese.core.model.syllabus.SentenceChar
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.stem.text.HanziTextChar
import com.echinese.engine.step.stem.text.HanziTextRow
import com.echinese.engine.step.stem.text.HanziTextSize
import com.echinese.engine.step.stem.text.PinyinMode

/** 气泡最大 / 最小宽度；宽度按字数估算，短句不会撑成一条长卡片。 */
private val BubbleMinWidth = 160.dp
private val BubbleMaxWidth = 300.dp
private const val BubbleCellWidthDp = 24
private const val BubbleExtraWidthDp = 40
private val SpeakerButtonSize = 20.dp

/**
 * 一句对话气泡。左右由 [right] 决定；说话人名 + 发音、逐字拼音与汉字、翻译、点字小气泡依次排列。
 * 背景和描边都来自 token；正在播放时描边用品牌色（[MotionSpec.select] 的颜色过渡）。
 */
@Composable
internal fun DialogueBubble(
    line: MaterialLine,
    index: Int,
    right: Boolean,
    host: StepHost,
    pinyinMode: PinyinMode,
    translationVisible: Boolean,
    playing: Boolean,
    selectedChar: SentenceChar?,
    selectedMeaning: String,
    onPlay: () -> Unit,
    onExplain: () -> Unit,
    onCharTap: (Int) -> Unit,
    onLookupMore: (() -> Unit)?,
    onDismissLookup: () -> Unit,
) {
    val t = LocalTokens.current
    val chars = remember(line.sentence.chars) {
        line.sentence.chars.map { HanziTextChar(it.c, it.pinyin.takeIf { pinyin -> pinyin.isNotBlank() }) }
    }
    val speaker = line.speaker[host.explainLang].trim()
    val rawSentence = remember(line.sentence.chars) { line.sentence.chars.joinToString("") { it.c }.trim() }
    val translation = remember(line.sentence.translation, host.explainLang, rawSentence) {
        val tr = line.sentence.translation
        if (host.explainLang == Langs.ZH) {
            val zh = tr.values[Langs.ZH]?.trim()
                ?: tr.values["zh-Hans"]?.trim()
                ?: tr.values["zh-CN"]?.trim()
            if (zh.isNullOrEmpty() || zh == rawSentence) "" else zh
        } else {
            tr[host.explainLang].trim()
        }
    }
    val audio = line.sentence.audio.playable()
    val level = LocalMotion.current
    val spec = remember(level) { MotionSpec.of(level) }
    val source = remember { MutableInteractionSource() }
    val restingBorder = if (right) t.colors.brandSoft else t.colors.line
    val border by animateColorAsState(
        targetValue = if (playing) t.colors.brand else restingBorder,
        animationSpec = if (spec.select.colorMillis > 0) tween(spec.select.colorMillis) else snap(),
        label = "dialogue.bubble.border",
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (right) Arrangement.End else Arrangement.Start,
    ) {
        ECard(
            modifier = Modifier
                .width(bubbleWidth(chars.size))
                .testTag(DialogueTags.line(index))
                .pressable(source)
                // 长按在 Initial 阶段识别，字格自己的点按（查词 / 播放）不受影响。
                .aiLongPress(onLongPress = onExplain)
                .clickable(
                    interactionSource = source,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = str("cards.dialogue.play_sentence"),
                    onClick = onPlay,
                ),
            borderColor = border,
            background = if (right) t.colors.brandSoft else t.colors.card,
            radius = t.radii.lg,
            padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.sm),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (speaker.isNotEmpty()) {
                        EText(speaker, style = TextStyles.Micro, color = t.colors.muted, maxLines = 1)
                    }
                    SpeakerButton(
                        index = index,
                        audio = audio,
                        playLabel = str("cards.dialogue.play_sentence"),
                        missingLabel = str("cards.dialogue.audio_missing"),
                        onPlay = onPlay,
                    )
                }
                HanziTextRow(
                    chars = chars,
                    pinyinMode = pinyinMode,
                    onCharTap = { tapped ->
                        val charIndex = chars.indexOfFirst { it === tapped }
                        if (charIndex >= 0) onCharTap(charIndex)
                    },
                    size = HanziTextSize.Small,
                    align = Alignment.Start,
                )
                if (translationVisible && translation.isNotEmpty()) {
                    EText(translation, style = TextStyles.Small, color = t.colors.muted)
                }
                if (selectedChar != null) {
                    LookupBubble(
                        char = selectedChar,
                        meaning = selectedMeaning,
                        onMore = onLookupMore,
                        onDismiss = onDismissLookup,
                    )
                }
            }
        }
    }
}

/** 说话人行的 🔊：有音频时可点播放，缺失时置灰且不可点。 */
@Composable
private fun SpeakerButton(
    index: Int,
    audio: MediaRef?,
    playLabel: String,
    missingLabel: String,
    onPlay: () -> Unit,
) {
    val t = LocalTokens.current
    val source = remember { MutableInteractionSource() }
    val enabled = audio != null
    Box(
        modifier = Modifier
            .size(SpeakerButtonSize)
            .testTag(DialogueTags.speaker(index))
            .pressable(source, enabled = enabled)
            .clip(RoundedCornerShape(t.radii.xs))
            .then(
                if (enabled) {
                    Modifier.clickable(
                        interactionSource = source,
                        indication = null,
                        role = Role.Button,
                        onClick = onPlay,
                    )
                } else {
                    Modifier
                },
            )
            .semantics { contentDescription = if (enabled) playLabel else missingLabel },
        contentAlignment = Alignment.Center,
    ) {
        EIcon(
            icon = EIcons.Speaker,
            tint = if (enabled) t.colors.brandInk else t.colors.lockInk,
            size = 14.dp,
        )
    }
}

/** 点字后的黑色小气泡：「字 拼音 · 释义（若有）」+「更多 ›」；点气泡收起，点「更多」打开查词面板。 */
@Composable
private fun LookupBubble(
    char: SentenceChar,
    meaning: String,
    onMore: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val t = LocalTokens.current
    val source = remember { MutableInteractionSource() }
    val label = buildString {
        append(char.c)
        val pinyin = char.pinyin.trim()
        if (pinyin.isNotEmpty()) {
            append(' ')
            append(pinyin)
        }
        if (meaning.isNotEmpty()) {
            append(" · ")
            append(meaning)
        }
    }
    Box(
        modifier = Modifier
            .testTag(DialogueTags.LookupBubble)
            .popIn(visible = true)
            .clip(RoundedCornerShape(t.radii.sm))
            .background(t.colors.ink)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onDismiss)
            .padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EText(
                text = label,
                modifier = Modifier.weight(1f, fill = false),
                style = TextStyles.Small,
                color = t.colors.onBrand,
                maxLines = 3,
            )
            if (onMore != null) {
                EText(
                    text = str("cards.dialogue.more"),
                    modifier = Modifier
                        .clip(RoundedCornerShape(t.radii.xs))
                        .clickable(role = Role.Button, onClick = onMore)
                        .padding(horizontal = t.spacing.xs, vertical = t.spacing.xs),
                    style = TextStyles.Micro,
                    color = t.colors.ok,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 气泡宽度：按字数估算，短句窄、长句到上限后换行。 */
private fun bubbleWidth(charCount: Int): Dp =
    (charCount * BubbleCellWidthDp + BubbleExtraWidthDp).dp.coerceIn(BubbleMinWidth, BubbleMaxWidth)
