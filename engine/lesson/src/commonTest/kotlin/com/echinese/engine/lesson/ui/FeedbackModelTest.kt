package com.echinese.engine.lesson.ui

import com.echinese.core.model.score.Grader
import com.echinese.core.model.score.ScoreResult
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FeedbackModelTest {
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
}
