package com.echinese.engine.lesson.ui

import androidx.compose.runtime.Composable
import com.echinese.core.designsystem.i18n.StringTable
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.content.Step
import com.echinese.core.model.score.Grader
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.lesson.LessonStrings
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FeedbackModelTest {
    private val zhStrings = Strings("zh", listOf(LessonStrings))
    private val idStrings = Strings("id", listOf(LessonStrings))
    private val enStrings = Strings("en", listOf(LessonStrings))

    @Test fun 已出分按对错区分() {
        assertEquals(FeedbackTone.Ok, feedbackTone(ScoreResult.Graded(1.0)))
        assertEquals(FeedbackTone.Bad, feedbackTone(ScoreResult.Graded(0.0)))
    }

    @Test fun 待出分是中性语义() {
        assertEquals(FeedbackTone.Pending, feedbackTone(ScoreResult.Pending(Grader.Remote, "t1")))
        assertEquals(FeedbackTone.Pending, feedbackTone(ScoreResult.Pending(Grader.Teacher)))
    }

    @Test fun 展示类和不支持的结果不弹浮层() {
        assertNull(feedbackTone(null))
        assertNull(feedbackTone(ScoreResult.Ungraded))
    }

    @Test fun 正确答案可以是字符串() {
        assertEquals("菜单", expectedAnswerText(JsonPrimitive("菜单")))
    }

    @Test fun 正确答案是数组时逐项连接() {
        assertEquals(
            "bei, C",
            expectedAnswerText(JsonArray(listOf(JsonPrimitive("bei"), JsonPrimitive("C")))),
        )
    }

    @Test fun 每空答案的嵌套数组也能显示() {
        assertEquals(
            "bei, C",
            expectedAnswerText(JsonArray(listOf(JsonArray(listOf(JsonPrimitive("bei"))), JsonArray(listOf(JsonPrimitive("C")))))),
        )
    }

    @Test fun 带文本字段的对象显示文本() {
        assertEquals("你好", expectedAnswerText(buildJsonObject { put("text", "你好") }))
    }

    @Test fun 纯坐标数据不显示() {
        assertNull(expectedAnswerText(buildJsonObject { put("strokes", JsonArray(emptyList())) }))
    }

    @Test fun 缺失或空白答案不显示() {
        assertNull(expectedAnswerText(null))
        assertNull(expectedAnswerText(JsonNull))
        assertNull(expectedAnswerText(JsonPrimitive("  ")))
        assertNull(expectedAnswerText(JsonObject(emptyMap())))
        assertNull(expectedAnswerText(JsonArray(emptyList())))
    }

    @Test fun 答对标题按步骤序号在三条里轮换() {
        assertEquals("lesson.feedback.ok.1", feedbackTitleKey(FeedbackTone.Ok, 0))
        assertEquals("lesson.feedback.ok.2", feedbackTitleKey(FeedbackTone.Ok, 1))
        assertEquals("lesson.feedback.ok.3", feedbackTitleKey(FeedbackTone.Ok, 2))
        assertEquals("lesson.feedback.ok.1", feedbackTitleKey(FeedbackTone.Ok, 3))
        assertEquals("lesson.feedback.ok.2", feedbackTitleKey(FeedbackTone.Ok, 4))
    }

    @Test fun 答错标题按步骤序号在两条里轮换() {
        assertEquals("lesson.feedback.bad.1", feedbackTitleKey(FeedbackTone.Bad, 0))
        assertEquals("lesson.feedback.bad.2", feedbackTitleKey(FeedbackTone.Bad, 1))
        assertEquals("lesson.feedback.bad.1", feedbackTitleKey(FeedbackTone.Bad, 2))
    }

    @Test fun 待出分标题不轮换() {
        assertEquals("lesson.pending", feedbackTitleKey(FeedbackTone.Pending, 5))
    }

    @Test fun 标题按轮换的key取对应语言的文案() {
        val strings = Strings("id", listOf(FeedbackTitleStrings))
        assertEquals("OK-1", feedbackTitle(strings, FeedbackTone.Ok, 0))
        assertEquals("OK-2", feedbackTitle(strings, FeedbackTone.Ok, 1))
        assertEquals("OK-3", feedbackTitle(strings, FeedbackTone.Ok, 2))
        assertEquals("BAD-2", feedbackTitle(strings, FeedbackTone.Bad, 1))
    }

    @Test fun 新标题还没合入文案表时退回旧标题() {
        val strings = Strings("id", listOf(LegacyTitleStrings))
        assertEquals("Lama-ok", feedbackTitle(strings, FeedbackTone.Ok, 0))
        assertEquals("Lama-bad", feedbackTitle(strings, FeedbackTone.Bad, 1))
        assertEquals("Lama-pending", feedbackTitle(strings, FeedbackTone.Pending, 2))
    }

    @Test fun 插件不提供答案文字时用通用显示() {
        assertEquals("菜单", answerTextFor(playable(PlainAnswer), JsonPrimitive("菜单"), zhStrings))
        assertEquals("菜单", answerTextFor(null, JsonPrimitive("菜单"), zhStrings))
    }

    @Test fun 插件提供答案文字时优先用插件并保留多行() {
        assertEquals("菜单 càidān\nbaris kedua", answerTextFor(playable(ChoiceAnswer), JsonPrimitive("菜单"), zhStrings))
    }

    @Test fun 插件转换抛异常时退回通用显示() {
        assertEquals("菜单", answerTextFor(playable(BrokenAnswer), JsonPrimitive("菜单"), zhStrings))
    }

    @Test fun 插件返回空白时退回通用显示() {
        assertEquals("菜单", answerTextFor(playable(BlankAnswer), JsonPrimitive("菜单"), zhStrings))
    }

    @Test fun 布尔答案用对错文案而不是原始JSON() {
        assertEquals("对", answerTextFor(playable(PlainAnswer), JsonPrimitive(true), zhStrings))
        assertEquals("错", answerTextFor(playable(PlainAnswer), JsonPrimitive(false), zhStrings))
        assertEquals("Benar", answerTextFor(playable(PlainAnswer), JsonPrimitive(true), idStrings))
        assertEquals("Salah", answerTextFor(playable(PlainAnswer), JsonPrimitive(false), idStrings))
        assertEquals("True", answerTextFor(playable(PlainAnswer), JsonPrimitive(true), enStrings))
        assertEquals("False", answerTextFor(playable(PlainAnswer), JsonPrimitive(false), enStrings))
    }

    @Test fun 插件提供答案文字时优先于布尔兜底() {
        assertEquals("菜单 càidān\nbaris kedua", answerTextFor(playable(ChoiceAnswer), JsonPrimitive(false), zhStrings))
    }

    @Test fun 字符串形式的布尔不当作布尔答案() {
        assertEquals("false", answerTextFor(playable(PlainAnswer), JsonPrimitive("false"), zhStrings))
    }

    @Test fun 文案表三种语言键完整() {
        assertTrue(LessonStrings.problems().isEmpty(), LessonStrings.problems().joinToString())
    }
}

/** 轮换用的假文案表：key 与 LessonStrings 需要新增的三语条目一致。 */
private object FeedbackTitleStrings : StringTable {
    override val prefix = "lesson."
    override val id = mapOf(
        "lesson.ok" to "Lama-ok", "lesson.bad" to "Lama-bad", "lesson.pending" to "Lama-pending",
        "lesson.feedback.ok.1" to "OK-1", "lesson.feedback.ok.2" to "OK-2", "lesson.feedback.ok.3" to "OK-3",
        "lesson.feedback.bad.1" to "BAD-1", "lesson.feedback.bad.2" to "BAD-2",
    )
    override val en = id
    override val zh = id
}

/** 只有旧标题的文案表：模拟新 key 还没合入。 */
private object LegacyTitleStrings : StringTable {
    override val prefix = "lesson."
    override val id = mapOf("lesson.ok" to "Lama-ok", "lesson.bad" to "Lama-bad", "lesson.pending" to "Lama-pending")
    override val en = id
    override val zh = id
}

private fun playable(plugin: StepPlugin<*, *>) =
    Resolution.Playable(Step(id = "s1", type = plugin.type), plugin, Unit, degraded = false)

/** 保持默认 answerText：引擎必须走通用显示。 */
private object PlainAnswer : StepPlugin<Unit, String> {
    override val type = "plain_answer"
    override val answerable = true
    override fun decode(payload: JsonObject) = Unit
    override fun encodeResponse(response: String) = JsonObject(mapOf("answer" to JsonPrimitive(response)))
    override fun decodeResponse(json: JsonObject) = (json["answer"] as JsonPrimitive).content
    @Composable override fun Content(payload: Unit, state: StepUiState<String>, host: StepHost) {}
}

/** 把选项 id 换成选项文字（含换行）的插件。 */
private object ChoiceAnswer : StepPlugin<Unit, String> {
    override val type = "choice_answer"
    override val answerable = true
    override fun decode(payload: JsonObject) = Unit
    override fun encodeResponse(response: String) = JsonObject(mapOf("answer" to JsonPrimitive(response)))
    override fun decodeResponse(json: JsonObject) = (json["answer"] as JsonPrimitive).content
    override fun answerText(payload: Unit, expected: JsonElement) = "菜单 càidān\nbaris kedua"
    @Composable override fun Content(payload: Unit, state: StepUiState<String>, host: StepHost) {}
}

/** 坏插件：转换答案文字时抛异常，引擎不能跟着崩。 */
private object BrokenAnswer : StepPlugin<Unit, String> {
    override val type = "broken_answer"
    override val answerable = true
    override fun decode(payload: JsonObject) = Unit
    override fun encodeResponse(response: String) = JsonObject(mapOf("answer" to JsonPrimitive(response)))
    override fun decodeResponse(json: JsonObject) = (json["answer"] as JsonPrimitive).content
    override fun answerText(payload: Unit, expected: JsonElement): String? = error("bad expected")
    @Composable override fun Content(payload: Unit, state: StepUiState<String>, host: StepHost) {}
}

/** 插件给了空白答案文字：等同于没有，退回通用显示。 */
private object BlankAnswer : StepPlugin<Unit, String> {
    override val type = "blank_answer"
    override val answerable = true
    override fun decode(payload: JsonObject) = Unit
    override fun encodeResponse(response: String) = JsonObject(mapOf("answer" to JsonPrimitive(response)))
    override fun decodeResponse(json: JsonObject) = (json["answer"] as JsonPrimitive).content
    override fun answerText(payload: Unit, expected: JsonElement) = "  "
    @Composable override fun Content(payload: Unit, state: StepUiState<String>, host: StepHost) {}
}
