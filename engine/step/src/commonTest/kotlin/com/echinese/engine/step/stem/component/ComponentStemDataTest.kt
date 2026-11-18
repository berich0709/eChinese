package com.echinese.engine.step.stem.component

import com.echinese.core.model.Langs
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ComponentStemDataTest {
    @Test
    fun 解码完整部件题干() {
        val data = ComponentStemFixtures.data()

        assertEquals("氵", data.component)
        assertEquals("sān diǎn shuǐ", data.name)
        assertEquals("air · 三点水", data.meaning?.get(Langs.ID))
        assertEquals("water · 三点水", data.meaning?.get(Langs.EN))
        assertEquals("水 · 三点水", data.meaning?.get(Langs.ZH))
    }

    @Test
    fun 缺少部件字时返回null() {
        assertNull(ComponentStemData.from(JsonObject(emptyMap())))
        assertNull(ComponentStemData.from(buildJsonObject { put("component", "") }))
        assertNull(ComponentStemData.from(buildJsonObject { put("component", "   ") }))
    }

    @Test
    fun 名称或释义缺失时仍保留部件() {
        val noName = ComponentStemData.from(buildJsonObject { put("component", "口") })
        assertEquals("口", noName?.component)
        assertNull(noName?.name)
        assertNull(noName?.meaning)

        val blankName = ComponentStemData.from(
            buildJsonObject {
                put("component", "口")
                put("name", "  ")
            },
        )
        assertNull(blankName?.name)
    }

    @Test
    fun 释义格式错误时忽略该字段() {
        val data = ComponentStemData.from(
            buildJsonObject {
                put("component", "氵")
                put("meaning", "air")
            },
        )

        assertEquals("氵", data?.component)
        assertNull(data?.meaning)
    }

    @Test
    fun 释义缺少讲解语言时按回退顺序取() {
        val data = ComponentStemData.from(
            buildJsonObject {
                put("component", "氵")
                put("meaning", buildJsonObject { put("en", "water") })
            },
        )

        assertEquals("water", data?.meaning?.get(Langs.ID))
        assertEquals("water", data?.meaning?.get(Langs.ZH))
    }
}
