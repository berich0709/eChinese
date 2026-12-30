package com.echinese.interactions.objective.choice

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
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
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
import kotlinx.serialization.json.jsonObject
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

/** 单选 payload：options 是原样的 JSON（由选项渲染器解释）。旧数据的 layout / columns 忽略，统一按列表画。 */
data class ChoicePayload(val options: List<JsonObject>) {
    fun idOf(option: JsonObject): String = option["id"]?.jsonPrimitive?.content.orEmpty()
}

/**
 * ★ 样板插件：单选（听音选字、看字选图、声调、短文阅读都用它，区别只在题干块和选项渲染器）。
 * 作答是选项 id，编码成 {"answer": id}，由 exact 规则判分。
 * 选项统一为纵向卡片列表（对齐网页 choice.tsx）：左侧 A/B/C 字母徽章，右侧文字 / 图片 / 音频，
 * 提交后按对错标「你的答案 / 正确答案」（考试模式只标「你的答案」）。
 * 插件只负责选项区：点选、选中态、检查后的对错标记。其余（按钮、反馈、计分）都由引擎负责。
 */
object SingleChoice : StepPlugin<ChoicePayload, String> {
    override val type = "single_choice"
    override val answerable = true

    /** 选一个就是最终答案，学习 / 复习模式点选后立即判分。 */
    override val submitOnSelect = true

    override fun decode(payload: JsonObject): ChoicePayload {
        val options = (payload["options"] as? JsonArray)?.map { it.jsonObject } ?: throw PayloadException("missing options")
        if (options.size < 2) throw PayloadException("need at least 2 options")
        return ChoicePayload(options)
    }

    override fun encodeResponse(response: String) = JsonObject(mapOf("answer" to JsonPrimitive(response)))
    override fun decodeResponse(json: JsonObject): String = json["answer"]?.jsonPrimitive?.content.orEmpty()

    /**
     * 标准答案（选项 id）转成给人看的文字：文字选项「汉字 拼音」，图片 / 声调选项用 label / alt。
     * 找不到对应选项或选项没有可显示的文字时返回 null，由引擎回退到通用显示。
     */
    override fun answerText(payload: ChoicePayload, expected: JsonElement): String? {
        val id = expected.stringOrNull() ?: return null
        val option = payload.options.firstOrNull { payload.idOf(it) == id } ?: return null
        return optionText(option)
    }

    @Composable
    override fun Content(payload: ChoicePayload, state: StepUiState<String>, host: StepHost) {
        val expected = ChoiceLogic.expectedId(state.result)
        val showResult = state.phase != StepPhase.Answering && host.mode != StepMode.Exam
        fun visualOf(id: String): OptionVisual = when {
            !showResult -> if (id == state.response) OptionVisual.Selected else OptionVisual.Normal
            id == expected -> OptionVisual.Right
            id == state.response -> OptionVisual.Wrong
            else -> OptionVisual.Disabled
        }
        val select = { id: String -> if (state.phase == StepPhase.Answering) host.onResponse(id) }
        val forceLong = remember(payload.options) {
            payload.options.any { (it.stringOrNull("text")?.length ?: 0) > 6 }
        }
        CompositionLocalProvider(LocalForceLongOptions provides forceLong) {
            Column(verticalArrangement = Arrangement.spacedBy(OptionListGap)) {
                payload.options.forEachIndexed { index, option ->
                    val id = payload.idOf(option)
                    val visual = visualOf(id)
                    val mark = ChoiceLogic.markOf(id, state.response, state.phase, host.mode, state.result)
                    OptionCard(visual, onClick = { select(id) }) {
                        Column(Modifier.fillMaxWidth()) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = OptionRowMinHeight)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OptionLetterBadge(index = index, visual = visual)
                                Spacer(Modifier.width(14.dp))
                                Column(
                                    Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    OptionBody(option, visual, host)
                                    ChoiceAnswerMark(mark)
                                }
                            }
                            // 检查后，被选中的选项下方显示它的 feedback（CC-6）。
                            OptionFeedback(
                                option = option,
                                show = showResult && id == state.response,
                                explainLang = host.explainLang,
                                modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * 选项内容：声调等特殊渲染类型先交给选项渲染器（tone ……）；
     * 其余内容项（文字 + 可选图片 + 可选音频）统一用多模态内容组件，没有可呈现内容时退回旧渲染器。
     */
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

/** 选项里给人看的文字：文字选项带拼音；图片 / 声调选项退回 label / imageAlt / alt。 */
private fun optionText(option: JsonObject): String? {
    val text = option.stringOrNull("text")
    if (text != null) {
        val pinyin = option.stringOrNull("pinyin")
        return if (pinyin != null) "$text $pinyin" else text
    }
    return option.stringOrNull("label") ?: option.stringOrNull("imageAlt") ?: option.altText()
}

private fun JsonObject.stringOrNull(key: String): String? = this[key].stringOrNull()

/** alt 可以是纯文本，也可以是 {id, en, zh}；answerText 拿不到讲解语言，取第一个非空值。 */
private fun JsonObject.altText(): String? = when (val alt = this["alt"]) {
    is JsonObject -> alt.entries.firstNotNullOfOrNull { (_, value) -> value.stringOrNull() }
    else -> alt.stringOrNull()
}

private fun JsonElement?.stringOrNull(): String? =
    (this as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
