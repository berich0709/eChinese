package com.echinese.interactions.objective.charcompose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 部首组字（char_compose）：按结构把字框分成左右 / 上下 / 外内槽位，
 * 点候选部件填入第一个空槽，点槽位把部件取回。拼对并检查通过后，字框显示完整汉字。
 *
 * 插件只维护作答顺序；判分、计时、按钮、反馈浮层都由引擎负责。
 * 作答编码为 {"order": [部件 id, ...]}，与组句共用 order 规则。
 */
object CharComposePlugin : StepPlugin<CharComposePayload, CharComposeResponse> {
    override val type = "char_compose"
    override val answerable = true

    override fun decode(payload: JsonObject): CharComposePayload {
        val structureKey = payload.string("structure") ?: throw PayloadException("missing structure")
        val structure = ComposeStructure.fromKey(structureKey)
            ?: throw PayloadException("unknown structure: $structureKey")
        val result = payload.string("result") ?: throw PayloadException("missing result")
        val rawParts = payload["parts"] as? JsonArray ?: throw PayloadException("missing parts")
        val parts = rawParts.mapIndexed { index, element ->
            val json = element as? JsonObject ?: throw PayloadException("part $index is not an object")
            val id = json.string("id") ?: throw PayloadException("part $index missing id")
            val text = json.string("text") ?: throw PayloadException("part $index missing text")
            ComposePart(id = id, text = text, pinyin = json.string("pinyin"))
        }
        if (parts.size < structure.slotCount) throw PayloadException("need at least ${structure.slotCount} parts")
        if (parts.distinctBy { it.id }.size != parts.size) throw PayloadException("duplicate part id")
        return CharComposePayload(structure = structure, result = result, target = targetOf(payload), parts = parts)
    }

    override fun encodeResponse(response: CharComposeResponse): JsonObject =
        JsonObject(mapOf("order" to JsonArray(response.order.map { JsonPrimitive(it) })))

    override fun decodeResponse(json: JsonObject): CharComposeResponse =
        CharComposeResponse((json["order"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.content })

    /** 标准答案文字就是 payload 里的目标汉字；expected（部件 id 顺序）不参与显示。 */
    override fun answerText(payload: CharComposePayload, expected: JsonElement): String? =
        payload.result.takeIf { it.isNotBlank() }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }

    private fun targetOf(payload: JsonObject): ComposeTarget? {
        val target = payload["target"] as? JsonObject ?: return null
        val pinyin = target.string("pinyin")
        val meaning = (target["meaning"] as? JsonObject).orEmpty().mapNotNull { (lang, value) ->
            (value as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }?.let { lang to it }
        }.toMap()
        if (pinyin == null && meaning.isEmpty()) return null
        return ComposeTarget(pinyin = pinyin, meaning = LocalizedText(meaning))
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    override fun Content(payload: CharComposePayload, state: StepUiState<CharComposeResponse>, host: StepHost) {
        val t = LocalTokens.current
        val answering = state.phase == StepPhase.Answering
        val composed = CharComposeLogic.showsComposed(state.phase, state.result, host.mode)
        // 槽位是插件的本地状态：引擎每题换 key，不会串题。未填满时上报 null。
        var localResponse by remember(payload) { mutableStateOf(state.response) }
        val shownResponse = if (answering) localResponse else state.response
        val slots = CharComposeLogic.slots(payload, shownResponse)
        val placeLabel = str("charcompose.place")
        val removeLabel = str("charcompose.remove")

        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            payload.target?.let { target ->
                TargetRow(target, host.explainLang)
                Spacer(Modifier.height(t.spacing.lg))
            }
            ComposeFrame(
                payload = payload,
                slots = slots,
                answering = answering,
                composed = composed,
                removeLabel = removeLabel,
                onSlotClick = { partId ->
                    val next = CharComposeLogic.remove(localResponse, partId)
                    localResponse = next
                    host.onResponse(CharComposeLogic.completeResponse(next, payload))
                },
            )
            Spacer(Modifier.height(t.spacing.sm))
            EText(
                str(structureKey(payload.structure)),
                style = TextStyles.Small,
                color = t.colors.muted,
                align = TextAlign.Center,
            )
            Spacer(Modifier.height(t.spacing.xl))
            PartBank(
                parts = CharComposeLogic.available(payload, shownResponse),
                enabled = answering && slots.any { it == null },
                placeLabel = placeLabel,
                onClick = { part ->
                    val next = CharComposeLogic.place(localResponse, payload, part.id)
                    localResponse = next
                    host.onResponse(CharComposeLogic.completeResponse(next, payload))
                },
            )
        }
    }

    private fun structureKey(structure: ComposeStructure): String = when (structure) {
        ComposeStructure.LeftRight -> "charcompose.structure.left_right"
        ComposeStructure.TopBottom -> "charcompose.structure.top_bottom"
        ComposeStructure.Enclose -> "charcompose.structure.enclose"
    }

    /** 目标行（原型 .rad-target）：拼音标签 + 讲解语言的释义。 */
    @Composable
    private fun TargetRow(target: ComposeTarget, lang: LangCode) {
        val t = LocalTokens.current
        val meaning = target.meaning[lang]
        Row(
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            target.pinyin?.let { Chip(it, tone = ChipTone.Brand) }
            if (meaning.isNotBlank()) EText(meaning, style = TextStyles.H2)
        }
    }

    /**
     * 字框（原型 .cframe）：200dp 白底、3dp 描边、22dp 圆角、4dp 底边。
     * 参考线的位置与原型一致：横向 50%、纵向 50% 是浅色虚线，左右结构的槽位分界在 40% 处。
     */
    @Composable
    private fun ComposeFrame(
        payload: CharComposePayload,
        slots: List<ComposePart?>,
        answering: Boolean,
        composed: Boolean,
        removeLabel: String,
        onSlotClick: (String) -> Unit,
    ) {
        val t = LocalTokens.current
        val shape = RoundedCornerShape(t.radii.xxl)
        Box(
            Modifier
                .width(200.dp)
                .height(200.dp)
                .padding(bottom = 4.dp)
                .drawBehind {
                    drawRoundRect(
                        color = t.colors.line,
                        topLeft = Offset(0f, 4.dp.toPx()),
                        size = size,
                        cornerRadius = CornerRadius(t.radii.xxl.toPx()),
                    )
                }
                .clip(shape)
                .background(t.colors.card, shape)
                .frameGuides(payload.structure, t.colors.brand, t.colors.line)
                .border(3.dp, t.colors.line, shape),
        ) {
            when (payload.structure) {
                ComposeStructure.LeftRight -> Row(Modifier.fillMaxSize()) {
                    Slot(slots.getOrNull(0), Modifier.weight(2f), answering, removeLabel, onSlotClick)
                    Slot(slots.getOrNull(1), Modifier.weight(3f), answering, removeLabel, onSlotClick)
                }
                ComposeStructure.TopBottom -> Column(Modifier.fillMaxSize()) {
                    Slot(slots.getOrNull(0), Modifier.weight(1f), answering, removeLabel, onSlotClick)
                    Slot(slots.getOrNull(1), Modifier.weight(1f), answering, removeLabel, onSlotClick)
                }
                ComposeStructure.Enclose -> Box(Modifier.fillMaxSize()) {
                    Slot(slots.getOrNull(0), Modifier.fillMaxSize(), answering, removeLabel, onSlotClick)
                    Box(Modifier.fillMaxSize(0.55f).align(Alignment.Center)) {
                        Slot(slots.getOrNull(1), Modifier.fillMaxSize(), answering, removeLabel, onSlotClick)
                    }
                }
            }
            if (composed) ComposedResult(payload.result)
        }
    }

    @Composable
    private fun Slot(
        part: ComposePart?,
        modifier: Modifier,
        answering: Boolean,
        removeLabel: String,
        onRemove: (String) -> Unit,
    ) {
        val t = LocalTokens.current
        Box(
            modifier
                .fillMaxSize()
                .clickable(
                    enabled = answering && part != null,
                    onClickLabel = removeLabel,
                    onClick = { part?.id?.let(onRemove) },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (part != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    EText(part.text, style = TextStyles.HanziXL, color = t.colors.ink2, maxLines = 1)
                    part.pinyin?.let { EText(it, style = TextStyles.Micro, color = t.colors.muted, maxLines = 1) }
                }
            }
        }
    }

    /** 拼对后盖在字框上的完整汉字（原型 .composed）。 */
    @Composable
    private fun ComposedResult(result: String) {
        val t = LocalTokens.current
        Box(
            Modifier.fillMaxSize().background(t.colors.okBg),
            contentAlignment = Alignment.Center,
        ) {
            EText(result, style = TextStyles.HanziXL, color = t.colors.okDark, maxLines = 1)
        }
    }

    /** 候选部件（原型 .wchip .comp）：白底、2dp 描边、3dp 底边、md 圆角。 */
    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun PartBank(
        parts: List<ComposePart>,
        enabled: Boolean,
        placeLabel: String,
        onClick: (ComposePart) -> Unit,
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            parts.forEach { part ->
                PartChip(part, enabled, placeLabel) { onClick(part) }
            }
        }
    }

    @Composable
    private fun PartChip(
        part: ComposePart,
        enabled: Boolean,
        placeLabel: String,
        onClick: () -> Unit,
    ) {
        val t = LocalTokens.current
        val radius = t.radii.md
        val shape = RoundedCornerShape(radius)
        Box(
            Modifier
                .padding(bottom = 3.dp)
                .drawBehind {
                    drawRoundRect(
                        color = t.colors.line,
                        topLeft = Offset(0f, 3.dp.toPx()),
                        size = size,
                        cornerRadius = CornerRadius(radius.toPx()),
                    )
                }
                .clip(shape)
                .background(t.colors.card, shape)
                .border(2.dp, t.colors.line, shape)
                .clickable(enabled = enabled, onClickLabel = placeLabel, onClick = onClick)
                .widthIn(min = 54.dp)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                EText(part.text, style = TextStyles.HanziM, color = t.colors.ink2, maxLines = 1)
                part.pinyin?.let { EText(it, style = TextStyles.Micro, color = t.colors.muted, maxLines = 1) }
            }
        }
    }
}

/** 字框参考线：浅色横向 / 纵向 50% 虚线，结构分界用品牌色虚线。 */
private fun Modifier.frameGuides(structure: ComposeStructure, brand: Color, line: Color): Modifier = drawBehind {
    val thin = 2.dp.toPx()
    val strong = 3.dp.toPx()
    val lightDash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx()))
    val brandDash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
    drawLine(line, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), thin, pathEffect = lightDash)
    drawLine(line, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), thin, pathEffect = lightDash)
    when (structure) {
        ComposeStructure.LeftRight ->
            drawLine(brand, Offset(size.width * 0.4f, 0f), Offset(size.width * 0.4f, size.height), strong, pathEffect = brandDash)
        ComposeStructure.TopBottom ->
            drawLine(brand, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strong, pathEffect = brandDash)
        ComposeStructure.Enclose -> Unit
    }
}
