package com.echinese.app.push

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * PU-1：极光自定义消息 / 通知的附加字段（JSON 字符串）→ 统一消息 Map（type / title / body / route），
 * 与 shell 的 parsePushMessage 对齐；异常输入降级为空 Map，不崩溃。
 */
class JPushExtrasTest {

    @Test
    fun `extras 的四个统一字段原样转成 Map`() {
        val extras =
            """{"type":"review_due","title":"Waktunya review","body":"5 kata lagi","route":"echinese://lesson/hsk2/u1/l1"}"""

        assertEquals(
            mapOf(
                "type" to "review_due",
                "title" to "Waktunya review",
                "body" to "5 kata lagi",
                "route" to "echinese://lesson/hsk2/u1/l1",
            ),
            pushExtrasToMap(extras),
        )
    }

    @Test
    fun `空串或非 JSON 对象降级为空 Map`() {
        assertEquals(emptyMap<String, String>(), pushExtrasToMap(null))
        assertEquals(emptyMap<String, String>(), pushExtrasToMap(""))
        assertEquals(emptyMap<String, String>(), pushExtrasToMap("   "))
        assertEquals(emptyMap<String, String>(), pushExtrasToMap("bukan json"))
        assertEquals(emptyMap<String, String>(), pushExtrasToMap("[1,2,3]"))
    }

    @Test
    fun `数字与布尔值按文本保留，嵌套对象与数组跳过`() {
        val extras = """{"type":"notice","badge":3,"silent":true,"extra":{"a":1},"list":[1,2]}"""

        assertEquals(
            mapOf("type" to "notice", "badge" to "3", "silent" to "true"),
            pushExtrasToMap(extras),
        )
    }
}
