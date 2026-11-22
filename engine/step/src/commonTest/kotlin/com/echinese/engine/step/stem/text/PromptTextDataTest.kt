package com.echinese.engine.step.stem.text

import com.echinese.core.model.EJson
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PromptTextDataTest {
    @Test
    fun type是text() {
        assertEquals("text", PromptTextStem.type)
    }

    @Test
    fun 取文优先用讲解语言() {
        val data = parse("""{"text":{"id":"Halo.","en":"Hello.","vi":"Xin chào."}}""")!!
        assertEquals("Xin chào.", data.textFor("vi"))
        assertEquals("Halo.", data.textFor("id"))
        assertEquals("Hello.", data.textFor("en"))
    }

    @Test
    fun 讲解语言缺失时回退id再en() {
        val idAndEn = parse("""{"text":{"id":"Saya murid.","en":"I am a student."}}""")!!
        assertEquals("Saya murid.", idAndEn.textFor("vi"))
        val enOnly = parse("""{"text":{"en":"I am a student."}}""")!!
        assertEquals("I am a student.", enOnly.textFor("vi"))
    }

    @Test
    fun 永远不取zh() {
        val data = parse("""{"text":{"id":"Saya murid.","en":"I am a student.","zh":"我是学生。"}}""")!!
        assertEquals("Saya murid.", data.textFor("zh"))
        // 即使没有 id，也宁可取 en，不取 zh。
        val enAndZh = parse("""{"text":{"en":"I am a student.","zh":"我是学生。"}}""")!!
        assertEquals("I am a student.", enAndZh.textFor("zh"))
    }

    @Test
    fun 只有zh时解析为null不渲染() {
        assertNull(parse("""{"text":{"zh":"我要一碗面条。"},"audio":{"url":"tts:我要一碗面条"},"bubble":true}"""))
    }

    @Test
    fun 缺text或text不是对象时解析为null() {
        assertNull(parse("{}"))
        assertNull(parse("""{"bubble":true}"""))
        assertNull(parse("""{"text":"Halo."}"""))
        assertNull(parse("""{"text":[]}"""))
        assertNull(parse("""{"text":{}}"""))
    }

    @Test
    fun 空串和空白不算有值() {
        val blankId = parse("""{"text":{"id":"   ","en":"I am a student."}}""")!!
        assertEquals("I am a student.", blankId.textFor("id"))
        val padded = parse("""{"text":{"id":"  Halo.  "}}""")!!
        assertEquals("Halo.", padded.textFor("id"))
        assertNull(parse("""{"text":{"id":" ","en":"\n"}}"""))
    }

    @Test
    fun 解析audio和bubble() {
        val data = parse("""{"text":{"id":"Halo."},"audio":{"url":"tts:Halo."},"bubble":true}""")!!
        assertEquals("tts:Halo.", data.audio?.url)
        assertTrue(data.bubble)
        assertEquals("Halo.", data.textFor("id"))
    }

    @Test
    fun audio坏了不影响原句() {
        val notAnObject = parse("""{"text":{"id":"Halo."},"audio":"boom"}""")!!
        assertNull(notAnObject.audio)
        assertEquals("Halo.", notAnObject.textFor("id"))
        val blankUrl = parse("""{"text":{"id":"Halo."},"audio":{"url":" "}}""")!!
        assertNull(blankUrl.audio)
    }

    @Test
    fun bubble缺失或非法时按false() {
        assertFalse(parse("""{"text":{"id":"Halo."}}""")!!.bubble)
        assertFalse(parse("""{"text":{"id":"Halo."},"bubble":"yes"}""")!!.bubble)
    }

    private fun parse(json: String): PromptTextData? =
        PromptTextData.from(EJson.parseToJsonElement(json).jsonObject)
}
