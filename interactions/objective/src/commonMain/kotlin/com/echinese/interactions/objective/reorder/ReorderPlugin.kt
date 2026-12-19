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
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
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

/**
 * 组句（排序）插件（对齐网页 order.tsx）：上方答案框 + 下方词块池。
 *
 * 点候选词飞入答案线（按现有动效分级 [MotionSpec.stepSwap] 做飞入），点答案线上的词放回候选区。
 * 已选词块在池里原位留下同尺寸虚线空影，其它词块不重排；点答案区的词块回到原位。
 * 插件只维护顺序本身；判分、计时、反馈、按钮都由引擎负责。答案线为空时上报 null，
 * 引擎据此禁用「检查」。候选词里可以有干扰项，插件不替用户过滤，是否用了干扰词由 order 规则判。
 * 检查后按 order 结果的 detail.expected 给答案线逐槽标对错；考试模式不标。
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
        val showResult = !answering && host.mode != StepMode.Exam
        val expected = remember(state.result, showResult) {
            if (showResult) ReorderLogic.expectedOrder(state.result) else emptyList()
        }
        val tokens = ReorderLogic.selected(payload, state.response)
        val placeLabel = str("reorder.place")
        val removeLabel = str("reorder.remove")
        val t = LocalTokens.current
        val tracker = remember { ReorderFlyTracker() }
        val motion = LocalMotion.current
        val motionSpec = remember(motion) { MotionSpec.of(motion) }
        val marks = remember(tokens, expected) {
            tokens.mapIndexed { index, token -> ReorderLogic.mark(index, token.id, expected) }
        }

        Column(Modifier.fillMaxWidth()) {
            AnswerSlots(
                tokens = tokens,
                marks = marks,
                answering = answering,
                removeLabel = removeLabel,
                host = host,
                tracker = tracker,
                motionSpec = motionSpec,
                onRemove = { token -> host.onResponse(ReorderLogic.remove(state.response, token.id)) },
            )
            Spacer(Modifier.height(t.spacing.xxl))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ReorderLogic.pool(payload, state.response).forEach { slot ->
                    key(slot.token.id) {
                        ReorderTokenChip(
                            token = slot.token,
                            ghost = slot.selected,
                            enabled = answering && !slot.selected,
                            clickLabel = placeLabel,
                            host = host,
                            modifier = Modifier.onGloballyPositioned {
                                tracker.poolPositions[slot.token.id] = it.positionInRoot()
                            },
                            onClick = {
                                tracker.start(
                                    tokenId = slot.token.id,
                                    from = tracker.poolPositions[slot.token.id],
                                    spec = motionSpec,
                                )
                                host.onResponse(ReorderLogic.place(state.response, payload, slot.token.id))
                            },
                        )
                    }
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
        marks: List<ReorderMark>,
        answering: Boolean,
        removeLabel: String,
        host: StepHost,
        tracker: ReorderFlyTracker,
        motionSpec: MotionSpec,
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
            tokens.forEachIndexed { index, token ->
                key(token.id) {
                    FlyInAnswerToken(
                        token = token,
                        enabled = answering,
                        clickLabel = removeLabel,
                        mark = marks.getOrNull(index) ?: ReorderMark.None,
                        host = host,
                        tracker = tracker,
                        spec = motionSpec,
                        onClick = { onRemove(token) },
                    )
                }
            }
        }
    }
}

/**
 * 候选词 / 答案词卡片（原型 .wchip）：白底、2dp 描边、3dp 底边、md 圆角，内容交给多模态内容组件。
 * [ghost] 是已选词块在原位留下的同尺寸虚线空影：内容照常排版但不可见、不可点、不参与无障碍语义。
 * [mark] 是检查后答案线词块的对错色；候选池里的词块不标记。
 */
@Composable
internal fun ReorderTokenChip(
    token: ReorderToken,
    enabled: Boolean,
    clickLabel: String,
    host: StepHost,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    mark: ReorderMark = ReorderMark.None,
    ghost: Boolean = false,
) {
    val t = LocalTokens.current
    val radius = t.radii.md
    val shape = RoundedCornerShape(radius)
    val borderColor = when (mark) {
        ReorderMark.Right -> t.colors.ok
        ReorderMark.Wrong -> t.colors.bad
        ReorderMark.None -> t.colors.line
    }
    val backgroundColor = when (mark) {
        ReorderMark.Right -> t.colors.okBg
        ReorderMark.Wrong -> t.colors.badBg
        ReorderMark.None -> t.colors.card
    }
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
                    color = borderColor,
                    topLeft = Offset(0f, 3.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(radius.toPx()),
                )
            }
            .clip(shape)
            .background(backgroundColor, shape)
            .border(2.dp, borderColor, shape)
            .clickable(enabled = enabled, onClickLabel = clickLabel, onClick = onClick)
    }
    Box(
        modifier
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

private fun JsonElement?.primitiveText(): String? =
    (this as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
