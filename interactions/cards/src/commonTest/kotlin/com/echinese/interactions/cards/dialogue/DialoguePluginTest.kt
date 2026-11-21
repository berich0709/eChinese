package com.echinese.interactions.cards.dialogue

import com.echinese.core.designsystem.i18n.problems
import com.echinese.engine.step.api.PayloadException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DialoguePluginTest {
    private fun line(
        sentenceText: String = "茶。",
        chars: List<JsonObject> = listOf(DialogueFixtures.char("茶", "chá")),
        speaker: JsonObject? = DialogueFixtures.localized("Pelayan", "Waiter", "服务员"),
        translation: JsonObject? = DialogueFixtures.localized("teh", "tea", "茶"),
        audio: String? = "media/audio/dialogue/cha.m4a",
    ): JsonObject = buildJsonObject {
        if (speaker != null) put("speaker", speaker)
        put(
            "sentence",
            buildJsonObject {
                put("text", sentenceText)
                put("chars", buildJsonArray { chars.forEach { add(it) } })
                if (translation != null) put("translation", translation)
                if (audio != null) put("audio", buildJsonObject { put("url", audio) })
            },
        )
    }

    private fun payload(vararg lines: JsonObject, kind: String = "dialogue"): JsonObject = buildJsonObject {
        put("kind", kind)
        put("lines", buildJsonArray { lines.forEach { add(it) } })
    }

    @Test
    fun 情景对话是展示类步骤_不需要作答() {
        assertEquals("dialogue", DialoguePlugin.type)
        assertFalse(DialoguePlugin.answerable)
    }

    @Test
    fun 解码保留说话人逐字拼音考点译文和音频() {
        val material = DialogueFixtures.sample
        assertEquals(5, material.lines.size)
        assertEquals("dialogue", material.kind)

        val first = material.lines.first()
        assertEquals("Pelayan", first.speaker["id"])
        assertEquals("Waiter", first.speaker["en"])
        assertEquals("您好，请问几位？", first.sentence.text)
        assertEquals(listOf("您", "好", "，", "请", "问", "几", "位", "？"), first.sentence.chars.map { it.c })
        assertEquals("nín", first.sentence.chars.first().pinyin)
        assertEquals("W-您", first.sentence.chars.first().pointId)
        assertNull(first.sentence.chars[1].pointId)
        assertEquals("Halo, berapa orang?", first.sentence.translation["id"])
        assertEquals("media/audio/dialogue/s1-1.m4a", first.sentence.audio?.url)
    }

    @Test
    fun 缺少可选字段时使用默认值() {
        val material = DialoguePlugin.decode(
            buildJsonObject {
                put("lines", buildJsonArray { add(line(speaker = null, translation = null, audio = null, chars = listOf(DialogueFixtures.char("茶")))) })
            },
        )
        val decoded = material.lines.single()
        assertEquals("dialogue", material.kind)
        assertTrue(decoded.speaker.values.isEmpty())
        assertTrue(decoded.sentence.translation.values.isEmpty())
        assertNull(decoded.sentence.audio)
        assertEquals("", decoded.sentence.chars.single().pinyin)
        assertNull(decoded.sentence.chars.single().pointId)
    }

    @Test
    fun 坏行和坏字被丢弃_其余内容照常显示() {
        val good = line()
        val missingSentence = buildJsonObject { put("speaker", DialogueFixtures.localized("X", "X", "X")) }
        val missingText = buildJsonObject {
            put(
                "sentence",
                buildJsonObject { put("chars", buildJsonArray { add(DialogueFixtures.char("茶")) }) },
            )
        }
        val brokenChar = line(
            sentenceText = "茶",
            chars = listOf(
                buildJsonObject { put("pinyin", "chá") },
                DialogueFixtures.char("茶", "chá"),
            ),
        )
        val material = DialoguePlugin.decode(payload(good, missingSentence, missingText, brokenChar))
        assertEquals(2, material.lines.size)
        assertEquals(listOf("茶"), material.lines[0].sentence.chars.map { it.c })
        assertEquals(listOf("茶"), material.lines[1].sentence.chars.map { it.c })
    }

    @Test
    fun 未知kind保留并照常显示可用行() {
        val material = DialoguePlugin.decode(
            payload(line(), kind = "video"),
        )
        assertEquals("video", material.kind)
        assertEquals(1, material.lines.size)
    }

    @Test
    fun 坏音频和坏译文不影响其余内容() {
        val material = DialoguePlugin.decode(
            buildJsonObject {
                put(
                    "lines",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("speaker", "plain string")
                                put(
                                    "sentence",
                                    buildJsonObject {
                                        put("text", "茶。")
                                        put("chars", buildJsonArray { add(DialogueFixtures.char("茶", "chá")) })
                                        put("translation", "plain string")
                                        put("audio", buildJsonObject { })
                                    },
                                )
                            },
                        )
                    },
                )
            },
        )
        val decoded = material.lines.single()
        assertTrue(decoded.speaker.values.isEmpty())
        assertTrue(decoded.sentence.translation.values.isEmpty())
        assertNull(decoded.sentence.audio)
    }

    @Test
    fun 缺少lines或全部不可用时抛PayloadException由引擎降级() {
        assertFailsWith<PayloadException> { DialoguePlugin.decode(JsonObject(emptyMap())) }
        assertFailsWith<PayloadException> {
            DialoguePlugin.decode(buildJsonObject { put("kind", "dialogue") })
        }
        assertFailsWith<PayloadException> {
            DialoguePlugin.decode(buildJsonObject { put("kind", "dialogue"); put("lines", buildJsonArray { }) })
        }
        assertFailsWith<PayloadException> {
            DialoguePlugin.decode(
                payload(
                    line(sentenceText = "。", chars = listOf(DialogueFixtures.char("。"))),
                    line(sentenceText = "？", chars = listOf(DialogueFixtures.char("？"))),
                ),
            )
        }
    }

    @Test
    fun 作答编码解码往返为空对象() {
        assertEquals(JsonObject(emptyMap()), DialoguePlugin.encodeResponse(Unit))
        assertEquals(Unit, DialoguePlugin.decodeResponse(JsonObject(emptyMap())))
    }

    @Test
    fun 拼音开关初值跟随宿主设置() {
        assertTrue(initialPinyinVisible("all"))
        assertTrue(initialPinyinVisible("new_words"))
        assertFalse(initialPinyinVisible("off"))
        assertTrue(initialPinyinVisible("unknown"))
    }

    @Test
    fun 慢速档位是0点6倍() {
        assertEquals(1f, playbackSpeed(slow = false))
        assertEquals(0.6f, playbackSpeed(slow = true))
    }

    @Test
    fun 文案表三种语言完整() {
        assertTrue(DialogueStrings.problems().isEmpty(), DialogueStrings.problems().toString())
    }
}
