package com.echinese.interactions.objective.multichoice

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.kit.OptionCard
import com.echinese.engine.step.kit.OptionMediaContent
import com.echinese.engine.step.kit.OptionMediaStyle
import com.echinese.engine.step.kit.OptionMediaView
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/** 勾选角标边长（原型 .opts.multi .opt::after 18px）。 */
private val BadgeSize = 18.dp

/** 角标里的对勾（原型 14px）。 */
private val BadgeCheckSize = 14.dp

/** 列表布局下选项之间的间距（与单选列表一致）。 */
private val ListGap = 10.dp

/** 列表布局的内容左对齐；图 / 音布局沿用 CC-5 的默认规则。 */
private val ListOptionMediaStyle = OptionMediaStyle(textAlign = TextAlign.Start)

/**
 * 多选插件（原型 .opts.multi）：右上角勾选角标；每次切换都上报当前作答（可取消到空）。
 * 有 selectCount 时按它限选，并用 [pendingCheckCount] 告诉引擎检查前还差几项。
 *
 * 网格（layout=grid，缺省）：方块选项 + 右上角角标；
 * 列表（layout=list，XLG-FX-7）：一行一个选项，左侧勾选框、右侧内容左对齐，勾选框不压内容。
 *
 * 插件只负责选项区（勾选、选中态、检查后的对错标记）；判分、计时、反馈、按钮都由引擎负责。
 * 作答按判分约定编码为 {"answer": [...]}，由 engine:scoring 的 set 规则判分。
 */
object MultiChoicePlugin : StepPlugin<MultiChoicePayload, MultiChoiceResponse> {
    override val type = "multi_choice"
    override val answerable = true

    override fun decode(payload: JsonObject): MultiChoicePayload = MultiChoicePayload.from(payload)

    override fun encodeResponse(response: MultiChoiceResponse): JsonObject =
        JsonObject(mapOf("answer" to JsonArray(response.answer.map { JsonPrimitive(it) })))

    /** 检查前还差几项（selectCount − 已选数）；没有 selectCount 时返回 null（不限选，按普通检查处理）。 */
    override fun pendingCheckCount(payload: MultiChoicePayload, response: MultiChoiceResponse?): Int? =
        MultiChoiceLogic.remaining(response, payload.selectCount)

    override fun decodeResponse(json: JsonObject): MultiChoiceResponse {
        val raw = json["answer"] as? JsonArray ?: return MultiChoiceResponse()
        return MultiChoiceResponse(
            raw.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content?.takeIf(String::isNotBlank) }.distinct(),
        )
    }

    /** 标准答案（选项 id 集合）转成选项文字，用「、」连接；任一 id 找不到选项文字时返回 null。 */
    override fun answerText(payload: MultiChoicePayload, expected: JsonElement): String? {
        val ids = expected as? JsonArray ?: return null
        if (ids.isEmpty()) return null
        val texts = ids.map { element ->
            val id = element.stringOrNull() ?: return null
            val option = payload.options.firstOrNull { payload.idOf(it) == id } ?: return null
            optionText(option) ?: return null
        }
        return texts.joinToString("、")
    }

    @Composable
    override fun Content(payload: MultiChoicePayload, state: StepUiState<MultiChoiceResponse>, host: StepHost) {
        val limit = payload.selectCount
        val answering = state.phase == StepPhase.Answering
        val showResult = !answering && host.mode != StepMode.Exam
        if (payload.isList) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ListGap)) {
                payload.options.forEach { option ->
                    val id = payload.idOf(option)
                    val visual = MultiChoiceLogic.visualOf(id, state.response, state.phase, host.mode, state.result, limit)
                    OptionCard(
                        visual = visual,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (state.phase == StepPhase.Answering) {
                                host.onResponse(MultiChoiceLogic.toggle(state.response, id, limit))
                            }
                        },
                    ) {
                        ListOptionContent(
                            option = option,
                            visual = visual,
                            host = host,
                            showFeedback = showResult && MultiChoiceLogic.isSelected(state.response, id),
                        )
                    }
                }
            }
            return
        }
        val columns = payload.columns
        val gap = if (columns == 3) 10.dp else 12.dp
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
            payload.options.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { option ->
                        val id = payload.idOf(option)
                        val visual = MultiChoiceLogic.visualOf(id, state.response, state.phase, host.mode, state.result, limit)
                        OptionCard(
                            visual = visual,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (state.phase == StepPhase.Answering) {
                                    // 未选满也上报部分作答；引擎用 pendingCheckCount 禁用「检查」并提示还差几项。
                                    host.onResponse(MultiChoiceLogic.toggle(state.response, id, limit))
                                }
                            },
                        ) {
                            OptionContent(
                                option = option,
                                visual = visual,
                                columns = columns,
                                host = host,
                                showFeedback = showResult && MultiChoiceLogic.isSelected(state.response, id),
                            )
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }

    /** 列表选项：左侧勾选框独立占位，右侧内容可以换行；检查后 feedback 显示在整行下方。 */
    @Composable
    private fun ListOptionContent(
        option: JsonObject,
        visual: OptionVisual,
        host: StepHost,
        showFeedback: Boolean,
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CheckBadge(visual = visual)
                Spacer(Modifier.width(14.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    OptionBody(option, visual, host, alignStart = true)
                }
            }
            OptionFeedback(
                option = option,
                show = showFeedback,
                explainLang = host.explainLang,
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
            )
        }
    }

    /** 选项内容交给选项渲染器；右上角角标由多选插件自己画，不改变选项尺寸。 */
    @Composable
    private fun OptionContent(
        option: JsonObject,
        visual: OptionVisual,
        columns: Int,
        host: StepHost,
        showFeedback: Boolean,
    ) {
        val t = LocalTokens.current
        val vertical = if (columns == 3) 14.dp else 18.dp
        val horizontal = if (columns == 3) 4.dp else 8.dp
        Column(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth()) {
                Box(
                    Modifier.fillMaxWidth().padding(vertical = vertical, horizontal = horizontal),
                    contentAlignment = Alignment.Center,
                ) {
                    OptionBody(option, visual, host)
                }
                CheckBadge(
                    visual = visual,
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp),
                )
            }
            // 检查后，被选中的选项下方显示它的 feedback（CC-6）。
            OptionFeedback(
                option = option,
                show = showFeedback,
                explainLang = host.explainLang,
                modifier = Modifier.padding(start = horizontal, end = horizontal, bottom = t.spacing.sm),
            )
        }
    }

    /** 声调等特殊渲染类型先交给选项渲染器；其余内容项（文字 + 可选图片 + 可选音频）用多模态内容组件。 */
    @Composable
    private fun OptionBody(option: JsonObject, visual: OptionVisual, host: StepHost, alignStart: Boolean = false) {
        val render = option["render"]?.jsonPrimitive?.content ?: "text"
        if (render != "text" && render != "image") {
            val special = host.optionRenderer(render)
            if (special != null) {
                special.Render(option, visual, host)
                return
            }
        }
        val content = remember(option) { OptionMediaContent.from(option) }
        if (!content.isEmpty) {
            OptionMediaView(
                content = content,
                host = host,
                modifier = if (alignStart) Modifier.fillMaxWidth() else Modifier,
                style = if (alignStart) ListOptionMediaStyle else OptionMediaStyle(),
            )
            return
        }
        val renderer = host.optionRenderer(render)
        if (renderer != null) renderer.Render(option, visual, host)
        else EText(option["text"]?.jsonPrimitive?.content ?: option["id"]?.jsonPrimitive?.content.orEmpty(), style = TextStyles.HanziM)
    }

    /** 右上角勾选角标（原型 .opts.multi .opt::after）：未选白底描边，选中 / 应选 / 误选用对应底色 + 白色对勾。 */
    @Composable
    private fun CheckBadge(visual: OptionVisual, modifier: Modifier = Modifier) {
        val t = LocalTokens.current
        val checked = visual == OptionVisual.Selected || visual == OptionVisual.Right || visual == OptionVisual.Wrong
        val fill = when (visual) {
            OptionVisual.Selected -> t.colors.brand
            OptionVisual.Right -> t.colors.ok
            OptionVisual.Wrong -> t.colors.bad
            OptionVisual.Normal, OptionVisual.Disabled -> t.colors.card
        }
        val edge = when (visual) {
            OptionVisual.Normal, OptionVisual.Disabled -> t.colors.line
            else -> fill
        }
        val shape = RoundedCornerShape(t.radii.xs)
        val state = str(if (checked) "multichoice.checked" else "multichoice.unchecked")
        Box(
            modifier
                .size(BadgeSize)
                .semantics { stateDescription = state }
                .clip(shape)
                .background(fill, shape)
                .border(2.dp, edge, shape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Image(
                    painter = rememberVectorPainter(EIcons.Check),
                    contentDescription = null,
                    modifier = Modifier.size(BadgeCheckSize),
                    colorFilter = ColorFilter.tint(t.colors.onBrand),
                )
            }
        }
    }
}

/** 多选标准答案只拼接选项文字（不带拼音）；图片 / 声调选项退回 label / imageAlt / alt。 */
private fun optionText(option: JsonObject): String? =
    option.stringOrNull("text") ?: option.stringOrNull("label") ?: option.stringOrNull("imageAlt") ?: option.altText()

private fun JsonObject.stringOrNull(key: String): String? = this[key].stringOrNull()

/** alt 可以是纯文本，也可以是 {id, en, zh}；answerText 拿不到讲解语言，取第一个非空值。 */
private fun JsonObject.altText(): String? = when (val alt = this["alt"]) {
    is JsonObject -> alt.entries.firstNotNullOfOrNull { (_, value) -> value.stringOrNull() }
    else -> alt.stringOrNull()
}

private fun JsonElement?.stringOrNull(): String? =
    (this as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
