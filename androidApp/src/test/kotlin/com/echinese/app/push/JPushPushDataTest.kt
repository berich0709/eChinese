package com.echinese.app.push

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * PU-2 ②：极光消息的 extras → 统一消息 Map（title / body / type / route）的兜底规则。
 *
 * 极光的自定义消息、通知可能只在通知栏文案里带标题 / 正文，附加字段里没有；
 * 这里覆盖「extras 优先、通知栏文案兜底、都为空时不产生空 Toast」三种情况。
 * 转换函数在 main 里（[pushData]），所以默认 fcm 变体的单测也能覆盖。
 */
class JPushPushDataTest {

    @Test
    fun `extras 的四个统一字段原样保留`() {
        val extras =
            """{"type":"review_due","title":"Waktunya review","body":"5 kata lagi","route":"echinese://lesson/hsk2/u1/l1"}"""

        assertEquals(
            mapOf(
                "type" to "review_due",
                "title" to "Waktunya review",
                "body" to "5 kata lagi",
                "route" to "echinese://lesson/hsk2/u1/l1",
            ),
            pushData(extras, fallbackTitle = "通知栏标题", fallbackBody = "通知栏正文"),
        )
    }

    @Test
    fun `extras 没有标题正文时用通知栏文案兜底`() {
        assertEquals(
            mapOf("type" to "notice", "title" to "Judul", "body" to "Isi"),
            pushData("""{"type":"notice"}""", fallbackTitle = " Judul ", fallbackBody = " Isi "),
        )
    }

    @Test
    fun `extras 的标题正文为空串时也用通知栏文案兜底`() {
        assertEquals(
            mapOf("title" to "通知栏标题", "body" to "通知栏正文"),
            pushData("""{"title":"","body":"   "}""", fallbackTitle = "通知栏标题", fallbackBody = "通知栏正文"),
        )
    }

    @Test
    fun `extras 不是 JSON 时退回通知栏文案`() {
        assertEquals(
            mapOf("title" to "通知栏标题", "body" to "通知栏正文"),
            pushData("bukan json", fallbackTitle = "通知栏标题", fallbackBody = "通知栏正文"),
        )
        assertEquals(
            mapOf("title" to "通知栏标题", "body" to "通知栏正文"),
            pushData(null, fallbackTitle = "通知栏标题", fallbackBody = "通知栏正文"),
        )
    }

    @Test
    fun `extras 和通知栏文案都没有标题正文时不写空字段`() {
        val data = pushData("""{"type":"notice","route":"echinese://home"}""", fallbackTitle = null, fallbackBody = null)

        assertEquals(mapOf("type" to "notice", "route" to "echinese://home"), data)
        assertFalse("title" in data)
        assertFalse("body" in data)
    }
}
