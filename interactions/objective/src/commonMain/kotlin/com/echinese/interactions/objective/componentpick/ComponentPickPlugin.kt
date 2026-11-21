package com.echinese.interactions.objective.componentpick

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.kit.OptionCard
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** 部件卡里的大字（原型 44px）。 */
private val ComponentStyle = TextStyles.HanziL.copy(fontSize = 44.sp, lineHeight = 48.sp)

/** 部件卡里「拼音 · 意思」的字号（原型内联 14px / 700）。 */
private val ComponentLineStyle = TextStyles.Small.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp)

/** 字格每行 4 个、间距 10dp（原型四列网格 .grid2）。 */
private const val GridColumns = 4
private val GridGap = 10.dp

/**
 * 汉字部件课（component_pick，原型 S16）：插件自己画题干（部件大字 + 拼音 + 意思），
 * 下方是 4×2 字格，选出所有含该部件的字。
 *
 * 插件只负责部件卡、字格和作答状态；判分、计时、「检查」按钮、反馈浮层都由引擎负责。
 * 作答按判分约定编码为 {"answer":[...]}，由 engine:scoring 的 set 规则判分。
 */
object ComponentPickPlugin : StepPlugin<ComponentPickPayload, ComponentPickResponse> {
    override val type = "component_pick"
    override val answerable = true

    /** 多选要等学习者选完再点「检查」，不点选即交。 */
    override val submitOnSelect = false

    override fun decode(payload: JsonObject): ComponentPickPayload = ComponentPickPayload.from(payload)

    override fun encodeResponse(response: ComponentPickResponse): JsonObject =
        JsonObject(mapOf("answer" to JsonArray(response.answer.map { JsonPrimitive(it) })))

    override fun decodeResponse(json: JsonObject): ComponentPickResponse {
        val raw = json["answer"] as? JsonArray ?: return ComponentPickResponse()
        return ComponentPickResponse(
            raw.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content?.takeIf(String::isNotBlank) }
                .distinct(),
        )
    }

    /** 标准答案（选项 id 集合）转成正确的字，用「、」连接；任一 id 找不到字时返回 null。 */
    override fun answerText(payload: ComponentPickPayload, expected: JsonElement): String? {
        val ids = expected as? JsonArray ?: return null
        if (ids.isEmpty()) return null
        val chars = ids.map { element ->
            val id = (element as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf(String::isNotBlank)
                ?: return null
            payload.options.firstOrNull { it.id == id }?.char ?: return null
        }
        return chars.joinToString("、")
    }

    @Composable
    override fun Content(payload: ComponentPickPayload, state: StepUiState<ComponentPickResponse>, host: StepHost) {
        val t = LocalTokens.current
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            ComponentCard(payload, host)
            CharGrid(payload, state, host)
        }
    }

    /** 部件卡（原型 S16 紫色卡）：大写部件 + 拼音与意思。释义跟随讲解语言。 */
    @Composable
    private fun ComponentCard(payload: ComponentPickPayload, host: StepHost) {
        val t = LocalTokens.current
        val meaning = payload.meaning?.get(host.explainLang)?.trim().orEmpty()
        val line = listOfNotNull(payload.pinyin, meaning.takeIf { it.isNotEmpty() }).joinToString(" · ")
        ECard(
            modifier = Modifier.fillMaxWidth(),
            background = t.colors.brandSoft,
            borderColor = t.colors.brandSoft,
            radius = t.radii.lg,
            padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(t.spacing.lg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EText(payload.component, style = ComponentStyle, color = t.colors.brandInk, maxLines = 1)
                if (line.isNotEmpty()) {
                    EText(line, Modifier.weight(1f), style = ComponentLineStyle, color = t.colors.brandInk)
                }
            }
        }
    }

    /** 4×2 字格：每行四个，最后一行不足时用等宽空白占位，保证列宽一致。 */
    @Composable
    private fun CharGrid(payload: ComponentPickPayload, state: StepUiState<ComponentPickResponse>, host: StepHost) {
        val selectedLabel = str("componentpick.selected")
        val unselectedLabel = str("componentpick.unselected")
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GridGap)) {
            payload.options.chunked(GridColumns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GridGap)) {
                    row.forEach { option ->
                        val selected = ComponentPickLogic.isSelected(state.response, option.id)
                        val visual = ComponentPickLogic.visualOf(
                            option.id, state.response, state.phase, host.mode, state.result,
                        )
                        OptionCard(
                            visual = visual,
                            modifier = Modifier
                                .weight(1f)
                                .semantics { stateDescription = if (selected) selectedLabel else unselectedLabel },
                            onClick = {
                                if (state.phase == StepPhase.Answering) {
                                    host.onResponse(ComponentPickLogic.toggle(state.response, option.id))
                                }
                            },
                        ) {
                            OptionContent(option, visual, host)
                        }
                    }
                    repeat(GridColumns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }

    /** 字格内容：大字 + 可选拼音；拼音遵守宿主的显示设置。 */
    @Composable
    private fun OptionContent(option: ComponentPickOption, visual: OptionVisual, host: StepHost) {
        val t = LocalTokens.current
        val color = when (visual) {
            OptionVisual.Selected -> t.colors.brandInk
            OptionVisual.Right -> t.colors.okDark
            OptionVisual.Wrong -> t.colors.badDark
            OptionVisual.Disabled -> t.colors.muted
            OptionVisual.Normal -> t.colors.ink
        }
        Column(
            Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            EText(option.char, style = TextStyles.HanziM, color = color, align = TextAlign.Center, maxLines = 1)
            if (option.pinyin != null && host.pinyinDisplay != "off") {
                EText(
                    option.pinyin,
                    style = TextStyles.Pinyin,
                    color = t.colors.muted,
                    align = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}
