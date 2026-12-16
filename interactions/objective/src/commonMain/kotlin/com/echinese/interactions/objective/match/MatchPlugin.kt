package com.echinese.interactions.objective.match

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.motion.shakeOn
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** 原型 .mi：高 70dp，底边 4dp（box-shadow），md 间距 12dp。 */
private val CellHeight = 70.dp
private val CellDepth = 4.dp
private const val DoneAlpha = 0.35f

/** 点错后两项保持红色并抖动的时间（原型 setTimeout 400ms）。 */
private const val WrongHighlightMillis = 400L

/** 配对单元在界面上的四种状态（原型 .mi / .mi.sel / .mi.done / .mi.wrong）。 */
private enum class MatchVisual { Normal, Selected, Done, Wrong }

/** 一个单元当前的视觉状态：颜色/透明度由 [visual] 决定，抖动触发由 [shake] 决定。 */
private data class MatchCellState(val visual: MatchVisual, val shake: Int)

/**
 * 配对插件（原型 #s-l-match）：左右两列，先点一边再点另一边。
 *
 * 学习模式且数据带 key（key 相同的两项是一对）时即时反馈：key 相同变淡，key 不同两项抖动并取消选择。
 * 考试模式或数据没有 key 时退回「点满即成对」，检查后按判分结果的 detail.expected 标对错。
 * 全部左列配对后自动提交（[StepHost.requestSubmit]）；作答是 {answer:[[l,r],…]}。插件不判分。
 * 单元内容复用选项渲染器（image / audio / tone …）；纯文字用配对卡片自己的紧凑字号。
 */
object MatchPlugin : StepPlugin<MatchPayload, MatchResponse> {
    override val type = "match"
    override val answerable = true

    override fun decode(payload: JsonObject): MatchPayload {
        val layout = (payload["layout"] as? JsonPrimitive)?.content ?: "pairs"
        return when (layout) {
            "pairs" -> {
                val left = decodeColumn(payload["left"], "left")
                val right = decodeColumn(payload["right"], "right")
                requireUniqueIds(left + right)
                MatchPayload(left, right)
            }
            "pool" -> {
                val questions = decodeColumn(payload["questions"], "questions")
                val options = decodeColumn(payload["options"], "options")
                requireUniqueIds(questions)
                requireUniqueIds(options)
                MatchPayload(questions, options, MatchLayout.Pool)
            }
            "rows" -> MatchRowsLogic.decodePayload(payload)
            else -> throw PayloadException("unsupported layout: $layout")
        }
    }

    /** pairs 的 id 全局唯一；pool 的问句和回答分属两个命名空间，各自唯一即可。 */
    private fun requireUniqueIds(items: List<MatchItem>) {
        val ids = items.map { it.id }
        if (ids.distinct().size != ids.size) throw PayloadException("duplicate item id")
    }

    private fun decodeColumn(element: JsonElement?, side: String): List<MatchItem> {
        val array = element as? JsonArray ?: throw PayloadException("missing $side")
        if (array.isEmpty()) throw PayloadException("empty $side")
        return array.mapIndexed { index, item ->
            val json = item as? JsonObject ?: throw PayloadException("$side[$index] is not an object")
            val id = json.string("id") ?: throw PayloadException("$side[$index] missing id")
            MatchItem(id, json)
        }
    }

    /** 作答编码。pairs 为 {answer:[[l,r],…]}（set 规则）；pool 为 {blanks:[…]}（per_blank 规则）；rows 为 {rows:{…}}（per_row 规则）。 */
    override fun encodeResponse(response: MatchResponse): JsonObject {
        if (response.isRows) return MatchRowsLogic.encodeResponse(response)
        if (response.isPool) {
            val blanks = JsonArray(
                response.blanks.map { blank -> blank?.let(::JsonPrimitive) ?: JsonNull },
            )
            return JsonObject(mapOf("blanks" to blanks))
        }
        val pairs = JsonArray(
            response.pairs.map { pair -> JsonArray(listOf(JsonPrimitive(pair.left), JsonPrimitive(pair.right))) },
        )
        return JsonObject(mapOf("answer" to pairs))
    }

    override fun decodeResponse(json: JsonObject): MatchResponse {
        (json["rows"] as? JsonObject)?.let { raw -> return MatchRowsLogic.decodeResponse(raw) }
        (json["blanks"] as? JsonArray)?.let { raw ->
            return MatchResponse(
                blanks = raw.map { element ->
                    (element as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                },
            )
        }
        val raw = json["answer"] as? JsonArray ?: return MatchResponse()
        return MatchResponse(raw.mapNotNull { it.toMatchPair() }.distinct())
    }

    /**
     * 标准答案转文字：pairs 布局每对一行「左 — 右」；
     * pool 布局按问句顺序每行「问句 — 回答」。数据不完整时返回 null。
     */
    override fun answerText(payload: MatchPayload, expected: JsonElement): String? =
        MatchLogic.answerText(payload, expected)

    @Composable
    override fun Content(payload: MatchPayload, state: StepUiState<MatchResponse>, host: StepHost) {
        if (payload.isPool) {
            MatchPoolContent(payload, state, host)
            return
        }
        if (payload.isRows) {
            MatchRowsContent(payload, state, host)
            return
        }
        val t = LocalTokens.current
        val answering = state.phase == StepPhase.Answering
        // 考试不即时判对错；学习 / 复习模式在数据带 key 时即时反馈。
        val immediate = payload.keyed && host.mode != StepMode.Exam
        val showResult = !answering && host.mode != StepMode.Exam
        val expected = remember(state.result, showResult) {
            if (showResult) MatchLogic.expectedPairs(state.result) else emptySet()
        }
        val response = state.response ?: MatchResponse()
        val leftPairs = remember(response) { response.pairs.associateBy { it.left } }
        val rightPairs = remember(response) { response.pairs.associateBy { it.right } }
        val paired = remember(response) { MatchLogic.pairedIds(response) }
        var ui by remember { mutableStateOf(MatchUiState()) }
        val selectLabel = str("match.select")

        // 点错的两项只红一小会儿；新的点错会重启计时。
        LaunchedEffect(ui.shakeTick) {
            if (ui.wrong.isNotEmpty()) {
                delay(WrongHighlightMillis)
                ui = ui.copy(wrong = emptySet())
            }
        }

        fun stateOf(side: MatchSide, item: MatchItem): MatchCellState {
            val pair = if (side == MatchSide.Left) leftPairs[item.id] else rightPairs[item.id]
            val checkedWrong = pair != null && showResult && MatchLogic.isWrong(pair, expected)
            val immediateWrong = item.id in ui.wrong
            val visual = when {
                checkedWrong -> MatchVisual.Wrong
                pair != null -> MatchVisual.Done
                immediateWrong -> MatchVisual.Wrong
                answering && ui.selected == MatchSelection(side, item.id) -> MatchVisual.Selected
                else -> MatchVisual.Normal
            }
            val shake = when {
                checkedWrong -> 1
                immediateWrong -> ui.shakeTick
                else -> 0
            }
            return MatchCellState(visual, shake)
        }

        val onTap: (MatchSide, MatchItem) -> Unit = { side, item ->
            if (answering) {
                val tapped = MatchSelection(side, item.id)
                when (val outcome = MatchLogic.tap(payload, response, ui.selected, tapped, immediate)) {
                    is MatchOutcome.Select -> ui = ui.copy(selected = outcome.selection, wrong = emptySet())
                    is MatchOutcome.Connect -> {
                        ui = ui.copy(selected = null, wrong = emptySet())
                        host.onResponse(outcome.response)
                        if (MatchLogic.isComplete(payload, outcome.response)) host.requestSubmit()
                    }
                    is MatchOutcome.Reject -> ui = ui.copy(
                        selected = null,
                        wrong = setOf(outcome.first.id, outcome.second.id),
                        shakeTick = ui.shakeTick + 1,
                    )
                    MatchOutcome.Ignore -> Unit
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(t.spacing.md)) {
            MatchColumn(
                items = payload.left,
                side = MatchSide.Left,
                modifier = Modifier.weight(1f),
                stateOf = ::stateOf,
                enabled = { answering && it.id !in paired },
                clickLabel = selectLabel,
                host = host,
                onTap = onTap,
            )
            MatchColumn(
                items = payload.right,
                side = MatchSide.Right,
                modifier = Modifier.weight(1f),
                stateOf = ::stateOf,
                enabled = { answering && it.id !in paired },
                clickLabel = selectLabel,
                host = host,
                onTap = onTap,
            )
        }
    }

    @Composable
    private fun MatchColumn(
        items: List<MatchItem>,
        side: MatchSide,
        modifier: Modifier,
        stateOf: (MatchSide, MatchItem) -> MatchCellState,
        enabled: (MatchItem) -> Boolean,
        clickLabel: String,
        host: StepHost,
        onTap: (MatchSide, MatchItem) -> Unit,
    ) {
        val t = LocalTokens.current
        Column(modifier, verticalArrangement = Arrangement.spacedBy(t.spacing.md)) {
            items.forEach { item ->
                val state = stateOf(side, item)
                MatchCell(
                    item = item,
                    visual = state.visual,
                    shakeTrigger = state.shake,
                    enabled = enabled(item),
                    clickLabel = clickLabel,
                    host = host,
                    onClick = { onTap(side, item) },
                )
            }
        }
    }

    /** 配对卡片：白底 2dp 描边 + 4dp 底边；选中蓝色、配对变淡、错配红色并抖动。 */
    @Composable
    private fun MatchCell(
        item: MatchItem,
        visual: MatchVisual,
        shakeTrigger: Int,
        enabled: Boolean,
        clickLabel: String,
        host: StepHost,
        onClick: () -> Unit,
    ) {
        val t = LocalTokens.current
        val c = t.colors
        val shape = RoundedCornerShape(t.radii.xl)
        val border = when (visual) {
            MatchVisual.Normal -> c.line
            MatchVisual.Selected -> c.blue
            MatchVisual.Done -> c.ok
            MatchVisual.Wrong -> c.bad
        }
        val background = when (visual) {
            MatchVisual.Normal, MatchVisual.Done -> c.card
            MatchVisual.Selected -> c.blueSoft
            MatchVisual.Wrong -> c.badBg
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(CellHeight + CellDepth)
                .padding(bottom = CellDepth)
                .alpha(if (visual == MatchVisual.Done) DoneAlpha else 1f)
                .shakeOn(shakeTrigger)
                .drawBehind {
                    drawRoundRect(
                        color = border,
                        topLeft = Offset(0f, CellDepth.toPx()),
                        size = size,
                        cornerRadius = CornerRadius(t.radii.xl.toPx()),
                    )
                }
                .clip(shape)
                .background(background, shape)
                .border(2.dp, border, shape)
                .clickable(enabled = enabled, onClickLabel = clickLabel, onClick = onClick)
                .padding(horizontal = t.spacing.sm),
            contentAlignment = Alignment.Center,
        ) {
            MatchBody(item, visual, host)
        }
    }

    /** 文字用配对卡片自己的字号（原型 .mi .hz 24px / small 11.5px / 右侧 17px）；其余类型交给选项渲染器。 */
    @Composable
    private fun MatchBody(item: MatchItem, visual: MatchVisual, host: StepHost) {
        val renderer = if (item.render == "text") null else host.optionRenderer(item.render)
        if (renderer != null) {
            renderer.Render(item.raw, visual.optionVisual(), host)
            return
        }
        val c = LocalTokens.current.colors
        val text = item.text ?: return
        val pinyin = item.pinyin
        if (pinyin != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                EText(text, style = TextStyles.HanziS, color = c.ink, maxLines = 1)
                if (host.pinyinDisplay != "off") {
                    EText(pinyin, style = TextStyles.Micro, color = c.muted, maxLines = 1)
                }
            }
        } else {
            EText(text, style = TextStyles.Title, color = c.ink, align = TextAlign.Center, maxLines = 2)
        }
    }

    private fun MatchVisual.optionVisual(): OptionVisual = when (this) {
        MatchVisual.Normal -> OptionVisual.Normal
        MatchVisual.Selected -> OptionVisual.Selected
        MatchVisual.Done -> OptionVisual.Right
        MatchVisual.Wrong -> OptionVisual.Wrong
    }
}
