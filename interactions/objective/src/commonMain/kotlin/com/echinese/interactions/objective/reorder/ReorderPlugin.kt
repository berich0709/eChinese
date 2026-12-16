package com.echinese.interactions.objective.reorder

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.MediaRef
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.kit.OptionMediaContent
import com.echinese.engine.step.kit.OptionMediaStyle
import com.echinese.engine.step.kit.OptionMediaView
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** 组句的一个候选词：文字（可带拼音）+ 可选图片 + 可选音频（后端 ContentItem）。 */
data class ReorderToken(
    val id: String,
    val text: String? = null,
    val pinyin: String? = null,
    val image: MediaRef? = null,
    val imageAlt: String? = null,
    val alt: LocalizedText? = null,
    val audio: MediaRef? = null,
) {
    /** 标准答案转文字用的标签：文字优先，其次图片替代说明，最后 id。 */
    val label: String? get() = text ?: imageAlt ?: alt?.values?.values?.firstOrNull()

    fun content(): OptionMediaContent =
        OptionMediaContent(text, pinyin, image, imageAlt, alt, audio)
}

/** 组句 payload：候选词按原顺序排列，是否干扰词由 scoring.answers 决定，插件不需要知道。 */
data class ReorderPayload(val tokens: List<ReorderToken>)

/** 组句作答：答案线里 token 的顺序，编码为 {"order": [...]}，交给 order 规则判分。 */
data class ReorderResponse(val order: List<String>)

/** 候选区的一个位置：词块还在原位，或被选走留下虚线空影（不重排）。 */
data class ReorderPoolSlot(val token: ReorderToken, val selected: Boolean)

/**
 * 组句（排序）插件：点候选词进入答案线，点答案线上的词放回候选区。
 *
 * 已选词块在池里原位留下同尺寸虚线空影，其它词块不重排；点答案区的词块回到原位。
 * 插件只维护顺序本身；判分、计时、反馈、按钮都由引擎负责。答案线为空时上报 null，
 * 引擎据此禁用「检查」。候选词里可以有干扰项，插件不替用户过滤，是否用了干扰词由 order 规则判。
 */
object ReorderPlugin : StepPlugin<ReorderPayload, ReorderResponse> {
    override val type = "reorder"
    override val answerable = true

    override fun decode(payload: JsonObject): ReorderPayload {
        val raw = payload["tokens"] as? JsonArray ?: throw PayloadException("missing tokens")
        val tokens = raw.mapIndexed { index, element ->
            val json = element as? JsonObject ?: throw PayloadException("token $index is not an object")
            val id = json.string("id") ?: throw PayloadException("token $index missing id")
            val content = OptionMediaContent.from(json)
            if (content.isEmpty) throw PayloadException("token $index missing content")
            ReorderToken(
                id = id,
                text = content.text,
                pinyin = content.pinyin,
                image = content.image,
                imageAlt = content.imageAlt,
                alt = content.alt,
                audio = content.audio,
            )
        }
        if (tokens.size < 2) throw PayloadException("need at least 2 tokens")
        if (tokens.distinctBy { it.id }.size != tokens.size) throw PayloadException("duplicate token id")
        return ReorderPayload(tokens)
    }

    override fun encodeResponse(response: ReorderResponse): JsonObject =
        JsonObject(mapOf("order" to JsonArray(response.order.map { JsonPrimitive(it) })))

    override fun decodeResponse(json: JsonObject): ReorderResponse =
        ReorderResponse((json["order"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.content })

    /** 标准答案（token id 顺序）转成整句：词块文字直接相连；任一 id 找不到对应词块时返回 null。 */
    override fun answerText(payload: ReorderPayload, expected: JsonElement): String? {
        val order = expected as? JsonArray ?: return null
        if (order.isEmpty()) return null
        val byId = payload.tokens.associateBy { it.id }
        return buildString {
            order.forEach { element ->
                val id = element.primitiveText() ?: return null
                append(byId[id]?.label ?: return null)
            }
        }.takeIf { it.isNotEmpty() }
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    override fun Content(payload: ReorderPayload, state: StepUiState<ReorderResponse>, host: StepHost) {
        val answering = state.phase == StepPhase.Answering
        val placeLabel = str("reorder.place")
        val removeLabel = str("reorder.remove")

        val t = LocalTokens.current
        Column(Modifier.fillMaxWidth()) {
            AnswerSlots(
                tokens = ReorderLogic.selected(payload, state.response),
                answering = answering,
                removeLabel = removeLabel,
                host = host,
                onRemove = { token -> host.onResponse(ReorderLogic.remove(state.response, token.id)) },
            )
            Spacer(Modifier.height(t.spacing.xxl))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ReorderLogic.pool(payload, state.response).forEach { slot ->
                    TokenChip(
                        token = slot.token,
                        ghost = slot.selected,
                        enabled = answering && !slot.selected,
                        clickLabel = placeLabel,
                        host = host,
                        onClick = { host.onResponse(ReorderLogic.place(state.response, payload, slot.token.id)) },
                    )
                }
            }
        }
    }

    /**
     * 答案线（原型 .slots）：至少两行高，横线画在原型 62–64 / 126–128px 的位置。
     * 候选词按点击顺序从左到右排，超出宽度自动换行。
     */
    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun AnswerSlots(
        tokens: List<ReorderToken>,
        answering: Boolean,
        removeLabel: String,
        host: StepHost,
        onRemove: (ReorderToken) -> Unit,
    ) {
        val t = LocalTokens.current
        val line = t.colors.line
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = t.spacing.xxl)
                .heightIn(min = 128.dp)
                .drawBehind {
                    val stroke = 2.dp.toPx()
                    listOf(63.dp, 127.dp).forEach { y ->
                        drawLine(line, Offset(0f, y.toPx()), Offset(size.width, y.toPx()), stroke)
                    }
                }
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            tokens.forEach { token ->
                TokenChip(
                    token = token,
                    enabled = answering,
                    clickLabel = removeLabel,
                    host = host,
                    onClick = { onRemove(token) },
                )
            }
        }
    }

    /**
     * 候选词卡片（原型 .wchip）：白底、2dp 描边、3dp 底边、md 圆角，内容交给多模态内容组件。
     * [ghost] 是已选词块在原位留下的同尺寸虚线空影：内容照常排版但不可见、不可点、不参与无障碍语义。
     */
    @Composable
    private fun TokenChip(
        token: ReorderToken,
        enabled: Boolean,
        clickLabel: String,
        host: StepHost,
        onClick: () -> Unit,
        ghost: Boolean = false,
    ) {
        val t = LocalTokens.current
        val radius = t.radii.md
        val shape = RoundedCornerShape(radius)
        val surface = if (ghost) {
            Modifier.drawBehind {
                val stroke = 2.dp.toPx()
                drawRoundRect(
                    color = t.colors.line,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(radius.toPx()),
                    style = Stroke(
                        width = stroke,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
                    ),
                )
            }
        } else {
            Modifier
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
                .clickable(enabled = enabled, onClickLabel = clickLabel, onClick = onClick)
        }
        Box(
            Modifier
                .padding(bottom = 3.dp)
                .then(surface)
                .widthIn(min = 54.dp)
                .padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (ghost) {
                Box(Modifier.alpha(0f).clearAndSetSemantics {}) {
                    OptionMediaView(token.content(), host, style = TokenContentStyle, audioEnabled = false)
                }
            } else {
                OptionMediaView(token.content(), host, style = TokenContentStyle)
            }
        }
    }
}

/** 词块内容：汉字 + 拼音两行、紧凑尺寸；有图音时也按这个紧凑尺寸显示。 */
private val TokenContentStyle = OptionMediaStyle(
    textStyle = TextStyles.HanziS,
    pinyinStyle = TextStyles.Micro,
    maxLines = 1,
    imageSize = 36.dp,
    audioButtonSize = 26.dp,
    dividerHeight = 22.dp,
    spacing = 6.dp,
)

/**
 * 组句的纯逻辑（不依赖 Compose，单测直接覆盖）：
 * 放进答案线、放回候选区、以及把 response 里的 id 映射回候选词。
 * 未知 id、重复放入都原样返回，不产生非法作答。
 */
internal object ReorderLogic {
    fun place(current: ReorderResponse?, payload: ReorderPayload, tokenId: String): ReorderResponse? {
        if (payload.tokens.none { it.id == tokenId }) return current
        val order = current?.order.orEmpty()
        if (tokenId in order) return current
        return ReorderResponse(order + tokenId)
    }

    fun remove(current: ReorderResponse?, tokenId: String): ReorderResponse? {
        val next = current?.order.orEmpty().filterNot { it == tokenId }
        return next.takeIf { it.isNotEmpty() }?.let(::ReorderResponse)
    }

    fun selected(payload: ReorderPayload, current: ReorderResponse?): List<ReorderToken> {
        val byId = payload.tokens.associateBy { it.id }
        return current?.order.orEmpty().distinct().mapNotNull { byId[it] }
    }

    fun available(payload: ReorderPayload, current: ReorderResponse?): List<ReorderToken> {
        val picked = current?.order.orEmpty().toSet()
        return payload.tokens.filterNot { it.id in picked }
    }

    /** 候选区的完整原位列表：已选词块仍在原位置（界面画虚线空影），其它词块不重排。 */
    fun pool(payload: ReorderPayload, current: ReorderResponse?): List<ReorderPoolSlot> {
        val picked = current?.order.orEmpty().toSet()
        return payload.tokens.map { ReorderPoolSlot(it, it.id in picked) }
    }
}

private fun JsonElement?.primitiveText(): String? =
    (this as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
