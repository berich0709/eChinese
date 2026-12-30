package com.echinese.engine.step.stem.passage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.play.StemBlock
import com.echinese.engine.step.api.StemRenderer
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.kit.PinyinTextRules
import com.echinese.engine.step.stem.lookup.LocalLookupController
import com.echinese.engine.step.stem.text.HanziSmallCellGap
import com.echinese.engine.step.stem.text.HanziSmallLineGap
import com.echinese.engine.step.stem.text.HanziTextRow
import com.echinese.engine.step.stem.text.HanziTextSize
import com.echinese.engine.step.stem.text.PinyinMode

/** 拼音开关文案 13sp（原型 .pytoggle 的 font-size:13px / font-weight:800）。 */
private val ToggleStyle = TextStyles.Label.copy(letterSpacing = 0.sp)

/** 与 T-01 的 HanziTextSize.Small 排版一致，仅用于命中测试时测量字格宽度。 */
private val HanziSmallStyle = TextStyles.HanziS.copy(fontSize = 19.sp, lineHeight = 26.sp, fontWeight = FontWeight.Normal)
private val PinyinSmallStyle = PinyinTextRules.style(HanziSmallStyle)

/** 短文里每个字的水平最小宽度（与 T-01 Small 档一致）。 */
private val CellMinWidth = 20.dp


/** 拼音槽固定高度（与 T-01 Small 档一致）。 */
private val PinyinSlotHeight = PinyinSmallStyle.lineHeight.value.dp


/**
 * passage 题干块（原型 #s-l-passage 的 .passage）：多句短文 + 自己的拼音开关。
 *
 * - 整段连续排版：所有句子的字连成一个 [HanziTextRow]（小号、左对齐），句子首尾相接自动换行；
 * - 每个字保留所属句子的下标；标点盖透明热区、行尾空白由外层 Box 接管，点击朗读该句；
 * - 汉字点击交给宿主记录 lookup 事件，真正的查词面板由 T-02 在 stem/lookup 里提供。
 */
object PassageStem : StemRenderer {
    override val type = "passage"

    @Composable
    override fun Render(block: StemBlock, host: StepHost) {
        // 解析和组合函数里的重计算解耦：同一份 block 数据只解析一次。
        val data = remember(block.data) { PassageData.from(block.data) } ?: return
        PassageStemContent(data = data, host = host)
    }
}

/** 单独的题干内容，便于截图测试和后续复用。 */
@Composable
fun PassageStemContent(
    data: PassageData,
    host: StepHost,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val hasPinyin = remember(data) {
        data.sentences.any { s -> s.chars.any { !it.pinyin.isNullOrBlank() } }
    }
    val lineByLine = remember(data) {
        data.sentences.size > 1 && (
            data.sentences.all { it.audio == null } ||
                data.sentences.any { s -> s.chars.take(6).any { it.text == "：" || it.text == ":" } }
            )
    }
    var showPinyin by remember(data, hasPinyin) {
        mutableStateOf(hasPinyin && initialPinyinOn(host.pinyinDisplay))
    }
    val pinyinMode = if (hasPinyin) pinyinModeFor(showPinyin, host.pinyinDisplay) else PinyinMode.Off
    val passageChars = remember(data) { data.flatChars() }

    Column(modifier.fillMaxWidth()) {
        if (hasPinyin) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                PinyinToggle(
                    checked = showPinyin,
                    label = str("passage.pinyin_toggle"),
                    onClick = { showPinyin = !showPinyin },
                )
            }
            Spacer(Modifier.height(t.spacing.md))
        }
        ECard(
            modifier = Modifier.fillMaxWidth(),
            radius = t.radii.xl,
            padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.lg),
        ) {
            if (lineByLine) {
                PassageLines(
                    sentences = data.sentences,
                    pinyinMode = pinyinMode,
                    host = host,
                )
            } else {
                PassageParagraph(
                    chars = passageChars,
                    sentences = data.sentences,
                    pinyinMode = pinyinMode,
                    host = host,
                )
            }
        }
    }
}

/**
 * 多行对话 / 分段短文：每句独立成行，保留逐字查词；有音频时点句朗读。
 */
@Composable
private fun PassageLines(
    sentences: List<PassageSentence>,
    pinyinMode: PinyinMode,
    host: StepHost,
) {
    val t = LocalTokens.current
    val lookupController = LocalLookupController.current
    val readLabel = str("passage.read_sentence")
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        sentences.forEach { sentence ->
            val displayChars = remember(sentence.chars) {
                sentence.chars.map { c -> c.copy(pinyin = PinyinTextRules.display(c.pinyin)) }
            }
            val rowModifier = if (sentence.audio != null) {
                Modifier.fillMaxWidth().clickable(onClickLabel = readLabel) { host.audio.play(sentence.audio, 1f) }
            } else {
                Modifier.fillMaxWidth()
            }
            Box(rowModifier) {
                HanziTextRow(
                    chars = displayChars,
                    pinyinMode = pinyinMode,
                    onCharTap = { char ->
                        val lookup = lookupController
                        if (lookup != null) {
                            lookup.onCharTap(host, displayChars.indexOfFirst { it === char }, char)
                        } else {
                            host.event("lookup", mapOf("char" to char.text))
                        }
                    },
                    size = HanziTextSize.Small,
                    align = Alignment.Start,
                )
            }
        }
    }
}

/**
 * 一段连续排版的短文：一个 HanziTextRow 画出所有句子的字。
 * 汉字点击由 HanziTextRow 的每个字格消费；标点有透明热区，行尾空白落到外层 Box，
 * 用 [PassageFlowLayout] 把坐标换算成句子下标后朗读该句。
 */
@Composable
private fun PassageParagraph(
    chars: List<PassageChar>,
    sentences: List<PassageSentence>,
    pinyinMode: PinyinMode,
    host: StepHost,
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val pinyinOn = pinyinMode != PinyinMode.Off
    val minWidthPx = with(density) { CellMinWidth.toPx() }
    val pinyinSlotPx = with(density) { PinyinSlotHeight.toPx() }
    val hanziLinePx = with(density) { HanziSmallStyle.lineHeight.toPx() }
    val lineHeightPx = if (pinyinOn) pinyinSlotPx + hanziLinePx else hanziLinePx
    val lineStepPx = lineHeightPx + with(density) { HanziSmallLineGap.toPx() }
    val readLabel = str("passage.read_sentence")
    val downTracker = remember { DownTracker() }
    val lookupController = LocalLookupController.current
    val displayChars = remember(chars) {
        chars.map { entry ->
            entry.char.copy(pinyin = PinyinTextRules.display(entry.char.pinyin))
        }
    }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val flow = remember(chars, pinyinMode, maxWidthPx, density.density, density.fontScale) {
            val cells = chars.mapIndexed { index, entry ->
                val char = displayChars[index]
                val hanziWidth = measurer.measure(char.text, HanziSmallStyle, maxLines = 1).size.width.toFloat()
                // 汉字格宽度固定，拼音不参与字格宽度（拼音叠在字上方，可借相邻空白）。
                PassageCell(
                    charIndex = index,
                    sentenceIndex = entry.sentenceIndex,
                    widthPx = if (char.isPunctuation) hanziWidth else minWidthPx,
                )
            }
            layoutPassage(cells, maxWidthPx, lineStepPx, gapPx = with(density) { HanziSmallCellGap.toPx() })
        }
        val punctuationOverlays = remember(flow, chars, sentences) {
            chars.mapIndexedNotNull { index, entry ->
                if (!entry.char.isPunctuation) return@mapIndexedNotNull null
                val audio = sentences.getOrNull(entry.sentenceIndex)?.audio ?: return@mapIndexedNotNull null
                val placed = flow.cells.firstOrNull { it.charIndex == index } ?: return@mapIndexedNotNull null
                placed to audio
            }
        }
        Box(
            Modifier.fillMaxWidth()
                // 在 Initial 阶段记下按下的位置；汉字字格稍后消费点击，标点 / 空白会落到 clickable。
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            event.changes.firstOrNull()?.let { downTracker.position = it.position }
                        }
                    }
                }
                .clickable(onClickLabel = readLabel) {
                    val placed = flow.cellAt(downTracker.position.x, downTracker.position.y) ?: return@clickable
                    val audio = sentences.getOrNull(placed.sentenceIndex)?.audio ?: return@clickable
                    host.audio.play(audio, 1f)
                },
        ) {
            HanziTextRow(
                chars = displayChars,
                pinyinMode = pinyinMode,
                onCharTap = { char ->
                    val lookup = lookupController
                    if (lookup != null) {
                        lookup.onCharTap(host, displayChars.indexOfFirst { it === char }, char)
                    } else {
                        host.event("lookup", mapOf("char" to char.text))
                    }
                },
                size = HanziTextSize.Small,
                align = Alignment.Start,
            )
            // 汉字字格的点击热区会盖住标点；给每个句号盖一个透明热区，点句子末尾可靠地朗读该句。
            punctuationOverlays.forEach { (placed, audio) ->
                val left = with(density) { (placed.leftPx - 2.dp.toPx()).toDp() }
                val top = with(density) { (placed.line * lineStepPx).toDp() }
                val width = with(density) { (placed.widthPx + 4.dp.toPx()).toDp() }
                val height = with(density) { lineHeightPx.toDp() }
                Box(
                    Modifier
                        .zIndex(1f)
                        .offset(x = left, y = top)
                        .size(width = width, height = height)
                        .clickable(onClickLabel = readLabel) { host.audio.play(audio, 1f) },
                )
            }
        }
    }
}

/**
 * 拼音开关（原型 .pytoggle）：13sp 加粗、10dp 圆角、2dp 描边；打开时品牌色描边 + 品牌浅底。
 * 设计系统的小按钮没有「选中」底色，所以这里按原型 token 画一个小控件。
 */
@Composable
private fun PinyinToggle(checked: Boolean, label: String, onClick: () -> Unit) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.sm)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (checked) t.colors.brandSoft else t.colors.card, shape)
            .border(2.dp, if (checked) t.colors.brand else t.colors.line, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = t.spacing.sm + 2.dp, vertical = 5.dp),
    ) {
        EText(
            text = label,
            style = ToggleStyle,
            color = if (checked) t.colors.brandInk else t.colors.muted,
            maxLines = 1,
        )
    }
}

/** Initial 阶段记录的手指位置，用于把标点 / 空白的点击映射到句子。 */
private class DownTracker {
    var position: Offset = Offset.Zero
}
