package com.echinese.engine.scoring.rules.pending

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** SP-01：Mock 逐字结果的声调字段与拼音回填。 */
class MockRemoteGradingTest {
    private fun detail(spec: String, seed: Int = 1, response: String = """{"audioRef":"a.m4a","durationMs":1200}"""): JsonObject =
        MockRemoteGrading.grade(
            Json.parseToJsonElement(spec) as JsonObject,
            Json.parseToJsonElement(response) as JsonObject,
            Random(seed),
        ).detail!!

    /** 多跑几个随机种子，收集所有 tone 问题（kind 是 1/4 概率，单次不保证命中）。 */
    private fun toneIssues(): List<JsonObject> = (0 until 80).flatMap { seed ->
        detail("""{"text":"你好中文"}""", seed)["issues"]!!.jsonArray
            .map { it.jsonObject }
            .filter { it["kind"]!!.jsonPrimitive.content == "tone" }
    }

    @Test
    fun tone问题带不同且合法的期望和听到声调() {
        val issues = toneIssues()
        assertTrue(issues.isNotEmpty(), "80 个种子里应该出现 tone 问题")
        issues.forEach { issue ->
            val expected = issue["expectedTone"]!!.jsonPrimitive.int
            val heard = issue["heardTone"]!!.jsonPrimitive.int
            assertTrue(expected in 1..4, "expectedTone=$expected")
            assertTrue(heard in 1..4, "heardTone=$heard")
            assertNotEquals(expected, heard)
        }
    }

    @Test
    fun 非tone问题不带声调字段() {
        val others = (0 until 40).flatMap { seed ->
            detail("""{"text":"你好中文"}""", seed)["issues"]!!.jsonArray
                .map { it.jsonObject }
                .filter { it["kind"]!!.jsonPrimitive.content != "tone" }
        }
        assertTrue(others.isNotEmpty())
        others.forEach { issue ->
            assertFalse(issue.containsKey("expectedTone"))
            assertFalse(issue.containsKey("heardTone"))
        }
    }

    @Test
    fun 逐字参考带拼音时每个字回填拼音() {
        val detail = detail(
            """{"sentence":[{"c":"请","pinyin":"qǐng"},{"c":"给","pinyin":"gěi"},{"c":"。"}]}""",
        )
        assertEquals("请给。", detail["expected"]!!.jsonPrimitive.content)
        val chars = detail["chars"]!!.jsonArray.map { it.jsonObject }
        assertEquals("qǐng", chars[0]["pinyin"]!!.jsonPrimitive.content)
        assertEquals("gěi", chars[1]["pinyin"]!!.jsonPrimitive.content)
        assertFalse(chars[2].containsKey("pinyin"), "没有拼音的字应该省略 pinyin 字段")
    }

    @Test
    fun 纯文本参考不带拼音时省略拼音() {
        val chars = detail("""{"text":"你好"}""")["chars"]!!.jsonArray.map { it.jsonObject }
        assertEquals(2, chars.size)
        chars.forEach { assertFalse(it.containsKey("pinyin")) }
    }

    @Test
    fun 拼音数组与文本逐字对齐() {
        val chars = detail("""{"text":"请给","pinyin":["qǐng","gěi"]}""")["chars"]!!.jsonArray.map { it.jsonObject }
        assertEquals("qǐng", chars[0]["pinyin"]!!.jsonPrimitive.content)
        assertEquals("gěi", chars[1]["pinyin"]!!.jsonPrimitive.content)
    }

    @Test
    fun 作答里的逐字参考也能回填拼音() {
        val detail = detail(
            spec = "{}",
            response = """{"audioRef":"a.m4a","durationMs":1200,"sentence":[{"c":"茶","pinyin":"chá"}]}""",
        )
        assertEquals("茶", detail["expected"]!!.jsonPrimitive.content)
        assertEquals("chá", detail["chars"]!!.jsonArray.single().jsonObject["pinyin"]!!.jsonPrimitive.content)
    }

    @Test
    fun 参考文本为空时照常出分但没有逐字结果() {
        val detail = detail("{}")
        assertEquals(0, detail["chars"]!!.jsonArray.size)
        assertEquals(0, detail["issues"]!!.jsonArray.size)
        assertFalse(detail.containsKey("expected"))
    }
}
