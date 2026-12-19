package com.echinese.interactions.cards.sentence

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.ai.AiSlotSheetRequest
import com.echinese.core.designsystem.components.ai.LocalAiSlotSheet
import com.echinese.core.designsystem.slot.LocalAiSlotHost
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ai.AiSlots
import com.echinese.core.model.play.MediaRef
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.kit.PinyinLabel
import com.echinese.engine.step.kit.PinyinTextRules
import com.echinese.engine.step.stem.lookup.LocalLookupController
import com.echinese.engine.step.stem.text.HanziTextChar
import com.echinese.engine.step.stem.text.PinyinMode
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** 测试用的语义标记：句子里的每个字。 */
object SentenceTags {
    fun char(index: Int): String = "sentence.char.$index"
}

private val SentenceHanziStyle = TextStyles.HanziM.copy(
    fontSize = 32.sp,
    lineHeight = 37.sp,
    fontWeight = FontWeight.SemiBold,
)
/** 拼音字号为汉字 0.55 倍、全小写、默认 muted（规范第 4 节）；与 engine/step 的 HanziTextRow 保持一致。 */
internal val SentencePinyinStyle = PinyinTextRules.style(SentenceHanziStyle)
private val PinyinSlotHeight = SentencePinyinStyle.lineHeight.value.dp
private val SentenceCharMinWidth = 34.dp

/**
 * 句子卡片（原型 #s-l-sentence 的 .sent-card）：发音、逐字拼音、可点的句子、译文，下面是点字提示。
 * 被点的字用 `.tc.on`（brandSoft 底 + brandInk 字）高亮，面板由页面根部的 `LookupPanelHost` 渲染。
 */
@Composable
internal fun SentenceCard(payload: SentencePayload, host: StepHost) {
    val t = LocalTokens.current
    val lookup = LocalLookupController.current
    val selectedIndex = lookup?.state?.selection?.index
    val pinyinMode = PinyinMode.from(host.pinyinDisplay)
    val translation = payload.translation?.get(host.explainLang)?.trim().orEmpty()
    val hintChar = payload.chars.lastOrNull { !it.isPunctuation }?.text
    // 长按任意字 → 「解释这句」底部面板；面板由课时页根部画（插件自己画会被题干滚动裁剪）。
    val sheet = LocalAiSlotSheet.current
    val slotHost = LocalAiSlotHost.current
    val explainLabel = str("sentence.explain")
    val sentenceText = payload.chars.joinToString("") { it.text }
    fun explainSentence() {
        val controller = sheet ?: return
        if (slotHost == null) return
        controller.open(
            AiSlotSheetRequest(
                slot = AiSlots.TEXT_SENTENCE,
                payload = buildJsonObject {
                    put("sentence", sentenceText)
                    put("pinyin", payload.chars.joinToString(" ") { it.pinyin.orEmpty() })
                    put("translation", translation)
                },
                title = explainLabel,
                caption = sentenceText,
            ),
        )
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.md)) {
        ECard(
            modifier = Modifier.fillMaxWidth(),
            raised = true,
            radius = t.radii.card,
            padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.lg),
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.md)) {
                payload.audio?.let { audio -> SpeakButton(audio = audio, host = host) }
                SentenceRow(
                    chars = payload.chars,
                    pinyinMode = pinyinMode,
                    selectedIndex = selectedIndex,
                    explainLabel = explainLabel,
                    onExplain = ::explainSentence,
                    onCharTap = { index, char ->
                        if (lookup != null) {
                            lookup.onCharTap(host, index, char)
                        } else {
                            host.event("lookup", mapOf("char" to char.text))
                        }
                    },
                )
                if (translation.isNotEmpty()) {
                    EText(text = translation, style = TextStyles.Small, color = t.colors.muted)
                }
            }
        }
        if (hintChar != null) TapHint(hintChar)
    }
}

/** 整句发音按钮（原型 .sent-card .spk.sm）：42dp 品牌色方块 + 4dp 厚度，不用阴影。 */
@Composable
private fun SpeakButton(audio: MediaRef, host: StepHost, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.md)
    val label = str("sentence.play_audio")
    Box(
        modifier
            .size(42.dp)
            .clip(shape)
            .background(t.colors.brandDark)
            .semantics { contentDescription = label }
            .clickable(onClickLabel = label) { host.audio.play(audio, 1f) },
    ) {
        Box(
            Modifier.fillMaxWidth().height(38.dp).clip(shape).background(t.colors.brand),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = rememberVectorPainter(EIcons.Speaker),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                colorFilter = ColorFilter.tint(t.colors.onBrand),
            )
        }
    }
}

/** 逐字排版：上方拼音、下方汉字、可点的字带虚线底边；标点不占拼音行也不可点。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SentenceRow(
    chars: List<HanziTextChar>,
    pinyinMode: PinyinMode,
    selectedIndex: Int?,
    explainLabel: String,
    onExplain: () -> Unit,
    onCharTap: (Int, HanziTextChar) -> Unit,
) {
    val t = LocalTokens.current
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs, Alignment.Start),
        verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
        itemVerticalAlignment = Alignment.Bottom,
    ) {
        chars.forEachIndexed { index, char ->
            SentenceChar(
                char = char,
                index = index,
                pinyinMode = pinyinMode,
                selected = selectedIndex == index,
                explainLabel = explainLabel,
                onExplain = onExplain,
                onCharTap = onCharTap,
            )
        }
    }
}

@Composable
private fun SentenceChar(
    char: HanziTextChar,
    index: Int,
    pinyinMode: PinyinMode,
    selected: Boolean,
    explainLabel: String,
    onExplain: () -> Unit,
    onCharTap: (Int, HanziTextChar) -> Unit,
) {
    val t = LocalTokens.current
    val pinyin = pinyinOf(char, pinyinMode)
    val reserve = reservesPinyinLine(char, pinyinMode)
    val shape = RoundedCornerShape(t.radii.sm)
    val lookupLabel = str("sentence.lookup")
    val highlight = if (selected) Modifier.clip(shape).background(t.colors.brandSoft) else Modifier
    val source = remember { MutableInteractionSource() }
    // 长按任意字（含标点）解释整句；短按仍然只查这个字。
    val tap = Modifier.combinedClickable(
        interactionSource = source,
        indication = null,
        role = if (char.isPunctuation) null else Role.Button,
        onClickLabel = if (char.isPunctuation) null else lookupLabel,
        onLongClickLabel = explainLabel,
        onLongClick = onExplain,
        onClick = { if (!char.isPunctuation) onCharTap(index, char) },
    )
    Column(
        modifier = Modifier
            .widthIn(min = if (char.isPunctuation) 0.dp else SentenceCharMinWidth)
            .then(highlight)
            .semantics {
                this.selected = selected
                if (!char.isPunctuation) role = Role.Button
            }
            .testTag(SentenceTags.char(index))
            .then(tap),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (reserve) {
            Box(Modifier.height(PinyinSlotHeight), contentAlignment = Alignment.BottomCenter) {
                if (pinyin != null) {
                    PinyinLabel(
                        text = pinyin,
                        style = SentencePinyinStyle,
                        color = t.colors.muted,
                        fitWidth = SentenceCharMinWidth + t.spacing.xs,
                    )
                }
            }
        }
        EText(
            text = char.text,
            modifier = if (char.isPunctuation) Modifier else Modifier.dottedUnderline(if (selected) t.colors.brand else t.colors.line),
            style = SentenceHanziStyle,
            color = if (selected) t.colors.brandInk else t.colors.ink,
            align = TextAlign.Center,
            maxLines = 1,
        )
    }
}

/** 可点字符的虚线底边（原型 .tc 的 border-bottom:2px dotted），绘制在汉字自身的宽度上。 */
private fun Modifier.dottedUnderline(color: Color): Modifier = drawBehind {
    val y = size.height - 1.dp.toPx()
    drawLine(
        color = color,
        start = Offset(0f, y),
        end = Offset(size.width, y),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx())),
    )
}

/** 点字提示（原型 .tap-hint）：告诉学习者可以点任意汉字查读音和组词。 */
@Composable
private fun TapHint(char: String) {
    val t = LocalTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = rememberVectorPainter(EIcons.Spark),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            colorFilter = ColorFilter.tint(t.colors.brandInk),
        )
        Spacer(Modifier.width(t.spacing.xs))
        EText(
            text = LocalStrings.current.format("sentence.tap_hint", char),
            style = TextStyles.Small,
            color = t.colors.brandInk,
        )
    }
}

/** 当前拼音档位下这个字是否显示拼音；全小写、与 T-01 的规则一致。 */
internal fun pinyinOf(char: HanziTextChar, mode: PinyinMode): String? = when {
    char.isPunctuation -> null
    mode == PinyinMode.Off -> null
    mode == PinyinMode.NewWords && !char.isNew -> null
    else -> PinyinTextRules.display(char.pinyin)
}

/** 非标点且拼音档位不是 off 时保留拼音槽，保证每个字的汉字基线对齐。 */
private fun reservesPinyinLine(char: HanziTextChar, mode: PinyinMode): Boolean =
    !char.isPunctuation && mode != PinyinMode.Off
