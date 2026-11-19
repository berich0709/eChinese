package com.echinese.interactions.objective.stroketrace

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.algo.StrokeMatch
import com.echinese.core.model.algo.StrokeMatch.Point
import com.echinese.engine.step.api.HapticKind
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/**
 * 描红（stroke_trace）：在田字格里按笔顺沿模板描写。
 *
 * 插件只负责书写区、笔迹、工具按钮和即时反馈（描对变墨色，描错红闪 + 提示起笔点）；
 * 判分、计时、进度、底部按钮、反馈浮层都由引擎负责。
 * 每一笔抬笔时调用 [StrokeMatch.judge]，全部笔画完成后才上报完整的 {"strokes":[...]} 并请求提交。
 */
object StrokeTracePlugin : StepPlugin<StrokeTracePayload, StrokeTraceResponse> {
    override val type = "stroke_trace"
    override val answerable = true

    override fun decode(payload: JsonObject): StrokeTracePayload {
        val char = payload.string("char") ?: throw PayloadException("missing char")
        val rawStrokes = payload["strokes"] as? JsonArray ?: throw PayloadException("missing strokes")
        if (rawStrokes.isEmpty()) throw PayloadException("need at least one stroke")
        val strokes = rawStrokes.mapIndexed { index, element ->
            val json = element as? JsonObject ?: throw PayloadException("stroke $index is not an object")
            val median = points(json["median"]) ?: throw PayloadException("stroke $index missing median")
            if (median.size < 2) throw PayloadException("stroke $index needs at least 2 median points")
            TraceStroke(
                name = json.string("name").orEmpty(),
                path = json.string("path"),
                median = median,
            )
        }
        return StrokeTracePayload(
            char = char,
            pinyin = payload.string("pinyin"),
            meaning = payload.meaningOf("meaning"),
            showTemplate = payload.boolean("showTemplate") ?: true,
            strokes = strokes,
        )
    }

    override fun encodeResponse(response: StrokeTraceResponse): JsonObject =
        JsonObject(
            mapOf(
                "strokes" to JsonArray(
                    response.strokes.map { track ->
                        JsonObject(
                            mapOf(
                                "points" to JsonArray(
                                    track.points.map { point ->
                                        JsonArray(listOf(JsonPrimitive(point.x), JsonPrimitive(point.y)))
                                    },
                                ),
                            ),
                        )
                    },
                ),
            ),
        )

    override fun decodeResponse(json: JsonObject): StrokeTraceResponse =
        StrokeTraceResponse(
            (json["strokes"] as? JsonArray).orEmpty().map { element ->
                StrokeTraceTrack(points((element as? JsonObject)?.get("points")).orEmpty())
            },
        )

    /** 标准答案文字就是 payload 里的目标汉字；expected（标准笔画）不参与显示。 */
    override fun answerText(payload: StrokeTracePayload, expected: JsonElement): String? =
        payload.char.takeIf { it.isNotBlank() }

    @Composable
    override fun Content(payload: StrokeTracePayload, state: StepUiState<StrokeTraceResponse>, host: StepHost) {
        val t = LocalTokens.current
        val strings = LocalStrings.current
        val motion = LocalMotion.current
        val answering = state.phase == StepPhase.Answering

        // 插件本地状态：已完成笔画、正在画的轨迹、错笔红闪、模板 / 提示开关、笔顺演示进度。
        // 引擎每题换 key，不会串题；草稿恢复时从 state.response 初始化。
        var completed by remember(payload) { mutableStateOf(state.response?.strokes.orEmpty()) }
        var pen by remember(payload) { mutableStateOf<List<Point>>(emptyList()) }
        var penWrong by remember(payload) { mutableStateOf(false) }
        var templateVisible by remember(payload) { mutableStateOf(payload.showTemplate) }
        var hintVisible by remember(payload) { mutableStateOf(false) }
        var flashTick by remember(payload) { mutableIntStateOf(0) }
        var hintTick by remember(payload) { mutableIntStateOf(0) }
        var demoTick by remember(payload) { mutableIntStateOf(0) }
        var demoPlaying by remember(payload) { mutableStateOf(false) }
        var demoCount by remember(payload) { mutableIntStateOf(0) }

        // 描错时轨迹变红 450ms，然后清掉；下一笔开始时取消这个待清理动作。
        LaunchedEffect(flashTick) {
            if (flashTick == 0) return@LaunchedEffect
            delay(450)
            if (penWrong) {
                pen = emptyList()
                penWrong = false
            }
        }

        // 提示 / 描错后高亮起笔点 1.8 秒。
        LaunchedEffect(hintTick) {
            if (hintTick == 0) return@LaunchedEffect
            hintVisible = true
            delay(1800)
            hintVisible = false
        }

        // 笔顺演示：按笔画依次在模板上叠一层品牌色，播完自动消失；Off 档位直接显示全笔顺。
        LaunchedEffect(demoTick) {
            if (demoTick == 0) return@LaunchedEffect
            demoCount = 0
            val animated = motion != MotionLevel.Off
            for (index in payload.strokes.indices) {
                if (!demoPlaying) return@LaunchedEffect
                if (animated) delay(550)
                if (!demoPlaying) return@LaunchedEffect
                demoCount = index + 1
            }
            delay(if (animated) 700 else 900)
            demoCount = 0
            demoPlaying = false
        }

        fun showHint() {
            hintVisible = true
            hintTick++
        }

        fun beginStroke(point: Point) {
            if (!answering) return
            flashTick++
            penWrong = false
            pen = listOf(point)
            hintVisible = false
            demoPlaying = false
            demoCount = 0
        }

        fun sampleStroke(point: Point) {
            val last = pen.lastOrNull()
            if (last == null || StrokeMatch.distance(last, point) >= 0.5f) pen = pen + point
        }

        fun finishStroke() {
            if (!answering) {
                pen = emptyList()
                return
            }
            val track = pen
            val next = StrokeTraceLogic.accept(completed, payload, track)
            if (next == null) {
                // 乱序 / 方向反 / 偏离太远：保留轨迹闪红，并把起笔点提示亮出来。
                pen = track
                penWrong = true
                showHint()
                host.haptic(HapticKind.Error)
                flashTick++
                return
            }
            completed = next
            pen = emptyList()
            penWrong = false
            hintVisible = false
            host.haptic(HapticKind.Success)
            val response = StrokeTraceLogic.complete(payload, next)
            if (response != null) {
                host.onResponse(response)
                host.requestSubmit()
            } else {
                host.onResponse(null)
            }
        }

        fun cancelStroke() {
            pen = emptyList()
            penWrong = false
        }

        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Header(payload, completed.size, host)
            Spacer(Modifier.height(t.spacing.md))
            TraceCanvas(
                payload = payload,
                completed = completed,
                pen = pen,
                penWrong = penWrong,
                showTemplate = templateVisible,
                hintActive = hintVisible,
                demoCount = demoCount,
                enabled = answering,
                input = TraceInput(
                    start = { beginStroke(it) },
                    sample = { sampleStroke(it) },
                    end = { finishStroke() },
                    cancel = { cancelStroke() },
                ),
            )
            Spacer(Modifier.height(t.spacing.lg))
            TraceTools(
                answering = answering,
                templateVisible = templateVisible,
                hintVisible = hintVisible,
                onDemo = {
                    demoPlaying = true
                    demoTick++
                },
                onHint = { showHint() },
                onTemplate = { templateVisible = !templateVisible },
            )
            Box(Modifier.height(18.dp), contentAlignment = Alignment.Center) {
                if (hintVisible) {
                    EText(
                        strings["stroketrace.hint.start"],
                        style = TextStyles.Small,
                        color = t.colors.bad,
                        maxLines = 1,
                    )
                }
            }
        }
    }

    /** 字形头（原型 .trace-head）：汉字 + 拼音 / 释义 + 已完成笔数。 */
    @Composable
    private fun Header(payload: StrokeTracePayload, completed: Int, host: StepHost) {
        val t = LocalTokens.current
        val subtitle = listOfNotNull(
            payload.pinyin,
            payload.meaning?.get(host.explainLang)?.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            EText(payload.char, style = TextStyles.H1, maxLines = 1)
            if (subtitle.isNotEmpty()) {
                Spacer(Modifier.width(t.spacing.md))
                EText(
                    subtitle,
                    modifier = Modifier.weight(1f),
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 1,
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.width(t.spacing.sm))
            EText(
                LocalStrings.current.format("stroketrace.count", completed, payload.strokes.size),
                style = TextStyles.Label,
                color = t.colors.brandInk,
                maxLines = 1,
            )
        }
    }
}

private fun JsonObject.string(key: String): String? =
    (this[key] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }

private fun JsonObject.boolean(key: String): Boolean? =
    (this[key] as? JsonPrimitive)?.booleanOrNull

private fun JsonObject.meaningOf(key: String): LocalizedText? {
    val raw = this[key] as? JsonObject ?: return null
    val values = raw.mapNotNull { (lang, value) ->
        (value as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }?.let { lang to it }
    }.toMap()
    return values.takeIf { it.isNotEmpty() }?.let(::LocalizedText)
}

private fun points(raw: JsonElement?): List<Point>? {
    val array = raw as? JsonArray ?: return null
    return array.map { element ->
        val pair = element as? JsonArray ?: return null
        if (pair.size != 2) return null
        val x = pair[0].finiteFloat() ?: return null
        val y = pair[1].finiteFloat() ?: return null
        Point(x, y)
    }
}

private fun JsonElement.finiteFloat(): Float? =
    (this as? JsonPrimitive)?.content?.toFloatOrNull()?.takeIf { it.isFinite() }