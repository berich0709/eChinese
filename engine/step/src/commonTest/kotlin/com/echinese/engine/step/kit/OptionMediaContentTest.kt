package com.echinese.engine.step.kit

import com.echinese.core.model.Langs
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** CC-5 多模态内容项解析：文字 / 图片 / 音频 / imageAlt 全部识别，缺失字段不会崩。 */
class OptionMediaContentTest {
    @Test
    fun 解析文字图片音频与imageAlt() {
        val content = OptionMediaContent.from(
            buildJsonObject {
                put("id", "ct_1")
                put("render", "text")
                put("text", "米饭")
                put("pinyin", "mǐfàn")
                put("image", buildJsonObject { put("url", "https://cdn.test/media/rice.webp") })
                put("audio", buildJsonObject { put("url", "https://cdn.test/media/rice.wav") })
                put("imageAlt", "semangkuk nasi")
            },
        )
        assertEquals("米饭", content.text)
        assertEquals("mǐfàn", content.pinyin)
        assertEquals("https://cdn.test/media/rice.webp", content.image?.url)
        assertEquals("https://cdn.test/media/rice.wav", content.audio?.url)
        assertEquals("semangkuk nasi", content.imageAlt)
        assertTrue(content.hasImage)
        assertTrue(content.hasAudio)
        assertTrue(content.hasBody)
        assertFalse(content.isEmpty)
        assertEquals("semangkuk nasi", content.imageDescription(Langs.ID))
    }

    @Test
    fun 旧的alt按讲解语言取_优先于imageAlt() {
        val content = OptionMediaContent.from(
            buildJsonObject {
                put("image", buildJsonObject { put("url", "u/img") })
                put("alt", buildJsonObject { put("id", "gambar nasi"); put("zh", "米饭图") })
                put("imageAlt", "fallback")
            },
        )
        assertEquals("gambar nasi", content.imageDescription(Langs.ID))
        assertEquals("米饭图", content.imageDescription(Langs.ZH))
        // 旧的 alt 缺失该语言时按 Langs.FALLBACK 回退（先印尼语），再退 imageAlt。
        assertEquals("gambar nasi", content.imageDescription(Langs.EN))
    }

    @Test
    fun 只有音频或只有图片时都不是空内容_纯imageAlt也不算内容() {
        val audioOnly = OptionMediaContent.from(buildJsonObject { put("audio", buildJsonObject { put("url", "u/a") }) })
        assertEquals("u/a", audioOnly.audio?.url)
        assertNull(audioOnly.text)
        assertTrue(audioOnly.hasAudio)
        assertFalse(audioOnly.isEmpty)
        assertFalse(audioOnly.hasBody)

        val altOnly = OptionMediaContent.from(buildJsonObject { put("imageAlt", "只有替代说明") })
        assertTrue(altOnly.isEmpty)
        assertTrue(OptionMediaContent.from(JsonObject(emptyMap())).isEmpty)
    }

    @Test
    fun 音频也接受纯字符串写法_坏字段忽略() {
        val content = OptionMediaContent.from(
            buildJsonObject {
                put("text", "  茶  ")
                put("audio", JsonPrimitive("u/tea.wav"))
                put("image", buildJsonObject { put("url", " ") })
            },
        )
        assertEquals("茶", content.text)
        assertEquals("u/tea.wav", content.audio?.url)
        assertNull(content.image)
    }
}
