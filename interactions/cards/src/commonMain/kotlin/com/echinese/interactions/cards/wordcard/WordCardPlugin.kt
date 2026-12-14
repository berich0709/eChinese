package com.echinese.interactions.cards.wordcard

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.EJson
import com.echinese.core.model.LangCode
import com.echinese.core.model.play.Example
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.play.Word
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.stem.text.HanziTextChar
import com.echinese.engine.step.stem.LocalAutoplayAudio
import com.echinese.engine.step.stem.autoplayAudioOnce
import com.echinese.engine.step.stem.lookup.LocalLookupController
import com.echinese.engine.step.stem.text.HanziTextRow
import com.echinese.engine.step.stem.text.HanziTextSize
import com.echinese.engine.step.stem.text.PinyinMode
import kotlinx.serialization.json.JsonObject

/** 词卡数据：直接复用协议里的 [Word]（词条、释义、词性、HSK 等级、音频、例句）。 */
data class WordCardPayload(val word: Word)

/**
 * 词卡（word_card）：展示类步骤，`answerable = false`，引擎底部直接显示「继续」。
 *
 * 插件只负责词卡本身：汉字、拼音、发音、释义（讲解语言）、词性、HSK 等级、例句。
 * 例句用 T-01 的 `hanzi_text` 逐字排版（[HanziTextRow]），保留点字回调；
 * 查词面板属于 T-02，这里只把点击通过 [StepHost.event] 上报，T-02 接管后即可复用。
 * 作答为空：展示类步骤不需要作答，`R = Unit` 只是接口占位。
 */
object WordCardPlugin : StepPlugin<WordCardPayload, Unit> {
    override val type = "word_card"
    override val answerable = false

    override fun decode(payload: JsonObject): WordCardPayload {
        val raw = payload["word"] as? JsonObject ?: throw PayloadException("missing word")
        val word = runCatching { EJson.decodeFromJsonElement(Word.serializer(), raw) }
            .getOrElse { throw PayloadException("invalid word: ${it.message}", it) }
        if (word.hanzi.isBlank()) throw PayloadException("word hanzi is blank")
        if (word.pinyin.isBlank()) throw PayloadException("word pinyin is blank")
        return WordCardPayload(word)
    }

    override fun encodeResponse(response: Unit): JsonObject = JsonObject(emptyMap())

    override fun decodeResponse(json: JsonObject) = Unit

    @Composable
    override fun Content(payload: WordCardPayload, state: StepUiState<Unit>, host: StepHost) {
        val t = LocalTokens.current
        val word = payload.word
        val meaning = word.meaning[host.explainLang].trim()
        val partOfSpeech = word.partOfSpeech?.get(host.explainLang)?.trim().orEmpty()
        val hskLevel = word.hskLevel?.trim().orEmpty()
        val examples = word.examples.filter { it.chars.isNotEmpty() }
        val autoplay = LocalAutoplayAudio.current
        val audio = word.audio
        LaunchedEffect(audio) { autoplayAudioOnce(autoplay, host.audio, audio) }

        ECard(
            modifier = Modifier.fillMaxWidth(),
            raised = true,
            radius = t.radii.card,
            padding = PaddingValues(horizontal = t.spacing.xl, vertical = t.spacing.xxl),
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                EText(
                    text = word.hanzi,
                    style = TextStyles.HanziXL,
                    color = t.colors.ink,
                    align = TextAlign.Center,
                    maxLines = 1,
                )
                if (word.pinyin.isNotBlank()) {
                    EText(
                        text = word.pinyin,
                        modifier = Modifier.padding(top = t.spacing.xs),
                        style = WordPinyinStyle,
                        color = t.colors.brandInk,
                        align = TextAlign.Center,
                        maxLines = 1,
                    )
                }
                word.audio?.let { audio ->
                    SpeakButton(
                        audio = audio,
                        host = host,
                        modifier = Modifier.padding(top = t.spacing.md),
                    )
                }
                if (meaning.isNotEmpty() || partOfSpeech.isNotEmpty() || hskLevel.isNotEmpty()) {
                    DashedDivider(Modifier.padding(top = t.spacing.lg))
                    MeaningRow(
                        meaning = meaning,
                        partOfSpeech = partOfSpeech,
                        hskLevel = hskLevel,
                        modifier = Modifier.padding(top = t.spacing.lg),
                    )
                }
                if (examples.isNotEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = t.spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
                    ) {
                        examples.forEach { example -> ExampleBlock(example, host) }
                    }
                }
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

/** 释义行（原型 .vcard .vmean）：20sp 加粗，词性和 HSK 等级跟在后面。 */
private val MeaningStyle = TextStyles.H2.copy(fontSize = 20.sp, lineHeight = 26.sp)

/** 发音按钮（原型 .vcard .spk）：品牌色 52dp 方块 + 4dp 厚度，不用阴影。 */
@Composable
private fun SpeakButton(audio: MediaRef, host: StepHost, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.lg)
    val label = str("wordcard.play_audio")
    Box(
        modifier
            .size(52.dp)
            .clip(shape)
            .background(t.colors.brandDark)
            .semantics { contentDescription = label }
            .clickable(onClickLabel = label) { host.audio.play(audio, 1f) },
    ) {
        Box(
            Modifier.fillMaxWidth().height(48.dp).clip(shape).background(t.colors.brand),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = rememberVectorPainter(EIcons.Speaker),
                contentDescription = null,
                modifier = Modifier.size(26.dp),
                colorFilter = ColorFilter.tint(t.colors.onBrand),
            )
        }
    }
}

/** 释义 + 词性 + HSK 等级：内容数据，长度不定，放得下就一行，放不下自动换行。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MeaningRow(meaning: String, partOfSpeech: String, hskLevel: String, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        if (meaning.isNotEmpty()) {
            EText(
                text = meaning,
                style = MeaningStyle,
                color = t.colors.ink,
                maxLines = 2,
            )
        }
        if (partOfSpeech.isNotEmpty()) Chip(partOfSpeech, tone = ChipTone.Grey)
        if (hskLevel.isNotEmpty()) Chip(hskLevel, tone = ChipTone.Grey)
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

/** 例句（原型 .vcard .vex）：浅底圆角块，逐字拼音用 T-01 的 [HanziTextRow]，下面是讲解语言译文。 */
@Composable
private fun ExampleBlock(example: Example, host: StepHost) {
    val t = LocalTokens.current
    val chars = remember(example.chars) {
        example.chars.map { HanziTextChar(text = it.c, pinyin = it.pinyin, isNew = it.isNew) }
    }
    val translation = example.translation?.get(host.explainLang)?.trim().orEmpty()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.lg))
            .background(t.colors.bg)
            .padding(horizontal = t.spacing.lg, vertical = t.spacing.md),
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
            EText(
                text = translation,
                style = TextStyles.Small,
                color = t.colors.ink2,
            )
        }
    }
}
