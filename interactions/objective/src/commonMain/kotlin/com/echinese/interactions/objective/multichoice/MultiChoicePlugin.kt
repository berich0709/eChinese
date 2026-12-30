package com.echinese.interactions.objective.multichoice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.kit.AnswerMarkSpec
import com.echinese.engine.step.kit.ChoiceAnswerMark
import com.echinese.engine.step.kit.LocalForceLongOptions
import com.echinese.engine.step.kit.OptionCard
import com.echinese.engine.step.kit.OptionLetterBadge
import com.echinese.engine.step.kit.OptionMediaContent
import com.echinese.engine.step.kit.OptionMediaStyle
import com.echinese.engine.step.kit.OptionMediaView
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/** 列表选项之间的间距（对齐网页 .ak-options gap: 12px）。 */
private val OptionListGap = 12.dp

/** 每个选项的触控热区下限（规范：≥ 44dp）。 */
private val OptionRowMinHeight = 48.dp

/** 列表选项内容左对齐；音频钮 44dp 独立点击区，点它不触发选中。 */
private val ListOptionMediaStyle = OptionMediaStyle(
    textAlign = TextAlign.Start,
    columnAlignment = Alignment.Start,
    audioButtonSize = 44.dp,
)

/**
 * 多选插件（原型 .opts.multi）：选项统一为纵向卡片列表（对齐网页 choice.tsx）：
 * 左侧 A/B/C 字母徽章（选中态画在徽章上，不再用右上角勾选框），右侧内容（文字 / 图片 / 音频，
 * 音频钮独立点击不冒泡）。每次切换都上报当前作答（可取消到空）。
 * 有 selectCount 时按它限选，并用 [pendingCheckCount] 告诉引擎检查前还差几项。
 * 提交后按对错标「你的答案 / 正确答案」（考试模式只标「你的答案」）。旧数据的 layout / columns 忽略。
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
        val showFeedback = state.phase != StepPhase.Answering && host.mode != StepMode.Exam
        val forceLong = remember(payload.options) {
            payload.options.any { (it.stringOrNull("text")?.length ?: 0) > 6 }
        }
        CompositionLocalProvider(LocalForceLongOptions provides forceLong) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(OptionListGap)) {
                payload.options.forEachIndexed { index, option ->
                    val id = payload.idOf(option)
                    val visual = MultiChoiceLogic.visualOf(id, state.response, state.phase, host.mode, state.result, limit)
                    val mark = MultiChoiceLogic.markOf(id, state.response, state.phase, host.mode, state.result)
                    OptionCard(
                        visual = visual,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (answering) {
                                // 未选满也上报部分作答；引擎用 pendingCheckCount 禁用「检查」并提示还差几项。
                                host.onResponse(MultiChoiceLogic.toggle(state.response, id, limit))
                            }
                        },
                    ) {
                        OptionRowContent(
                            option = option,
                            visual = visual,
                            index = index,
                            mark = mark,
                            host = host,
                            showFeedback = showFeedback && MultiChoiceLogic.isSelected(state.response, id),
                        )
                    }
                }
            }
        }
    }

    /** 列表选项：左侧字母徽章独立占位，右侧内容可以换行；答案标签在内容下方，检查后 feedback 在整行下方。 */
    @Composable
    private fun OptionRowContent(
        option: JsonObject,
        visual: OptionVisual,
        index: Int,
        mark: AnswerMarkSpec?,
        host: StepHost,
        showFeedback: Boolean,
    ) {
        val checked = visual == OptionVisual.Selected || visual == OptionVisual.Right || visual == OptionVisual.Wrong
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = OptionRowMinHeight)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OptionLetterBadge(
                    index = index,
                    visual = visual,
                    stateText = str(if (checked) "multichoice.checked" else "multichoice.unchecked"),
                )
                Spacer(Modifier.width(14.dp))
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OptionBody(option, visual, host)
                    ChoiceAnswerMark(mark)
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

    /** 声调等特殊渲染类型先交给选项渲染器；其余内容项（文字 + 可选图片 + 可选音频）用多模态内容组件。 */
    @Composable
    private fun OptionBody(option: JsonObject, visual: OptionVisual, host: StepHost) {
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
                modifier = Modifier.fillMaxWidth(),
                style = ListOptionMediaStyle,
            )
            return
        }
        val renderer = host.optionRenderer(render)
        if (renderer != null) renderer.Render(option, visual, host)
        else EText(option["text"]?.jsonPrimitive?.content ?: option["id"]?.jsonPrimitive?.content.orEmpty(), style = TextStyles.HanziM)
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
