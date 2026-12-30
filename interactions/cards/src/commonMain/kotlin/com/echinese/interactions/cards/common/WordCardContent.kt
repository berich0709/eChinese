package com.echinese.interactions.cards.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.SmallButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs
import com.echinese.core.model.play.Example
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.play.Word
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.stem.LocalAutoplayAudio
import com.echinese.engine.step.stem.autoplayAudioOnce
import com.echinese.engine.step.stem.lookup.LocalLookupController
import com.echinese.engine.step.stem.text.HanziTextChar
import com.echinese.engine.step.stem.text.HanziTextRow
import com.echinese.engine.step.stem.text.HanziTextSize
import com.echinese.engine.step.stem.text.PinyinMode

/** 例句多于一条才显示「展开更多」；否则不占位。 */
internal fun hasMoreExamples(examples: List<Example>): Boolean = examples.size > 1

/** 展开前只显示第一条例句，展开后显示其余例句。 */
internal fun visibleExamples(examples: List<Example>, expanded: Boolean): List<Example> =
    if (expanded) examples else examples.take(1)

/**
 * 字词卡的展示（XLG-CS-5 对齐网页 TermStudyCard）：只用 Word 现有字段，四块结构：
 * head（StrokeBox + 大字拼音 / 发音 + 词性全称）→ sense（释义）→ examples（「例句」+ 首条例句
 * 原文 / 译文 + 独立发音钮）→ 例句多于一条时「展开更多」，展开后显示其余例句。
 * 配图、量词、搭配本期不显示、不占位。
 *
 * 词卡插件和组合讲解卡的 entry 块共用这一份；插件子包之间不互相引用，所以放在 cards 的公共包里。
 * 只负责展示，不判分、不上报。
 */
@Composable
internal fun WordCardContent(word: Word, host: StepHost, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val meaning = word.meaning[host.explainLang].trim()
    val partOfSpeech = PartOfSpeechLabels.label(
        raw = word.partOfSpeech?.get(host.explainLang),
        lookup = { strings[it] },
    )
    val examples = remember(word) { word.examples.filter { it.chars.isNotEmpty() } }
    var expanded by remember(word) { mutableStateOf(false) }
    val autoplay = LocalAutoplayAudio.current
    val audio = word.audio
    LaunchedEffect(audio) { autoplayAudioOnce(autoplay, host.audio, audio) }

    ECard(
        modifier = modifier.fillMaxWidth(),
        raised = true,
        radius = t.radii.card,
        padding = PaddingValues(horizontal = t.spacing.xl, vertical = t.spacing.xxl),
    ) {
        Column(Modifier.fillMaxWidth()) {
            HeadBlock(
                hanzi = word.hanzi,
                pinyin = word.pinyin,
                partOfSpeech = partOfSpeech,
                audio = word.audio,
                host = host,
            )
            if (meaning.isNotEmpty()) {
                DashedDivider(Modifier.padding(top = t.spacing.lg))
                EText(
                    text = meaning,
                    modifier = Modifier.padding(top = t.spacing.lg),
                    style = MeaningStyle,
                    color = t.colors.ink,
                )
            }
            if (examples.isNotEmpty()) {
                DashedDivider(Modifier.padding(top = t.spacing.lg))
                ExamplesBlock(
                    examples = examples,
                    expanded = expanded,
                    onToggle = { expanded = !expanded },
                    host = host,
                    modifier = Modifier.padding(top = t.spacing.lg),
                )
            }
        }
    }
}

/** head 块：左边米字格，右边大字拼音 + 发音钮 + 词性全称。 */
@Composable
private fun HeadBlock(
    hanzi: String,
    pinyin: String,
    partOfSpeech: String,
    audio: MediaRef?,
    host: StepHost,
) {
    val t = LocalTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StrokeBox(text = hanzi)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (pinyin.isNotBlank()) {
                    EText(
                        text = pinyin,
                        modifier = Modifier.weight(1f),
                        style = WordPinyinStyle,
                        color = t.colors.brandInk,
                        maxLines = 1,
                    )
                }
                audio?.let { SpeakButton(audio = it, host = host, label = str("wordcard.play_audio")) }
            }
            if (partOfSpeech.isNotEmpty()) {
                EText(text = partOfSpeech, style = TextStyles.Small, color = t.colors.muted)
            }
        }
    }
}

/** examples 块：「例句」+ 首条例句 / 展开后的其余例句 + 多于一条时的展开 / 收起。 */
@Composable
private fun ExamplesBlock(
    examples: List<Example>,
    expanded: Boolean,
    onToggle: () -> Unit,
    host: StepHost,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        EText(text = str("wordcard.examples"), style = TextStyles.Small, color = t.colors.muted)
        visibleExamples(examples, expanded).forEach { example -> ExampleRow(example, host) }
        if (hasMoreExamples(examples)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                SmallButton(
                    text = str(if (expanded) "wordcard.less" else "wordcard.more"),
                    onClick = onToggle,
                    primary = true,
                )
            }
        }
    }
}

/** 拼音行（原型 .vcard .pyb）：22sp 加粗、品牌墨绿。 */
private val WordPinyinStyle = TextStyles.Pinyin.copy(
    fontSize = 22.sp,
    lineHeight = 28.sp,
    fontWeight = FontWeight.ExtraBold,
)

/** 释义（原型 .vcard .vmean）：20sp 加粗。 */
private val MeaningStyle = TextStyles.H2.copy(fontSize = 20.sp, lineHeight = 26.sp)

/** 发音按钮（原型 .vcard .spk）：品牌色方块 + 厚度，不用阴影。 */
@Composable
private fun SpeakButton(
    audio: MediaRef,
    host: StepHost,
    label: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
) {
    val t = LocalTokens.current
    val depth = 3.dp
    val shape = RoundedCornerShape(t.radii.md)
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(t.colors.brandDark)
            .semantics { contentDescription = label }
            .clickable(onClickLabel = label) { host.audio.play(audio, 1f) },
    ) {
        Box(
            Modifier.fillMaxWidth().height(size - depth).clip(shape).background(t.colors.brand),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = rememberVectorPainter(EIcons.Speaker),
                contentDescription = null,
                modifier = Modifier.size(iconSize),
                colorFilter = ColorFilter.tint(t.colors.onBrand),
            )
        }
    }
}

/** 虚线分隔（原型 .vmean 的 border-top: 2px dashed）。组件库里没有分隔线组件，这里按 token 画。 */
@Composable
private fun DashedDivider(modifier: Modifier = Modifier) {
    val line = LocalTokens.current.colors.line
    Box(
        modifier
            .fillMaxWidth()
            .height(2.dp)
            .drawBehind {
                val y = size.height / 2
                drawLine(
                    color = line,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = size.height,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
                )
            },
    )
}

/** 例句（原型 .vcard .vex）：逐字拼音用 T-01 的 [HanziTextRow]，下面是讲解语言译文，右侧独立发音钮。 */
@Composable
private fun ExampleRow(example: Example, host: StepHost) {
    val t = LocalTokens.current
    val chars = remember(example.chars) {
        example.chars.map { HanziTextChar(text = it.c, pinyin = it.pinyin, isNew = it.isNew) }
    }
    val rawSentence = remember(example.chars) { example.chars.joinToString("") { it.c }.trim() }
    val translation = remember(example.translation, host.explainLang, rawSentence) {
        val tr = example.translation ?: return@remember ""
        if (host.explainLang == Langs.ZH) {
            val zh = tr.values[Langs.ZH]?.trim()
                ?: tr.values["zh-Hans"]?.trim()
                ?: tr.values["zh-CN"]?.trim()
            if (zh.isNullOrEmpty() || zh == rawSentence) "" else zh
        } else {
            tr[host.explainLang].trim()
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
        ) {
            val lookupController = LocalLookupController.current
            HanziTextRow(
                chars = chars,
                pinyinMode = PinyinMode.from(host.pinyinDisplay),
                onCharTap = { char ->
                    // 页面提供了查词能力就弹出面板，否则只记事件
                    val lookup = lookupController
                    if (lookup != null) lookup.onCharTap(host, chars.indexOf(char), char) else host.event("lookup", mapOf("char" to char.text))
                },
                size = HanziTextSize.Small,
                align = Alignment.Start,
            )
            if (translation.isNotEmpty()) {
                EText(text = translation, style = TextStyles.Small, color = t.colors.muted)
            }
        }
        example.audio?.let { audio ->
            SpeakButton(
                audio = audio,
                host = host,
                label = str("wordcard.play_example"),
                size = 40.dp,
                iconSize = 20.dp,
            )
        }
    }
}
