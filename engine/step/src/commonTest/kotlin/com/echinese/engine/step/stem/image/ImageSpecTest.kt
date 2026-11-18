package com.echinese.engine.step.stem.image

import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.designsystem.icons.Illustrations
import com.echinese.core.model.Langs
import com.echinese.core.model.content.MediaRef
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ImageSpecTest {
    @Test
    fun 解码选项里的嵌套图片() {
        val spec = ImageSpec.from(
            buildJsonObject {
                put("id", "a")
                put("render", "image")
                put(
                    "image",
                    buildJsonObject {
                        put("url", "media/img/rice.webp")
                        put("hash", "abc")
                    },
                )
            },
        )

        assertEquals("media/img/rice.webp", spec?.ref?.url)
        assertEquals("abc", spec?.ref?.hash)
        assertEquals(ImageSpec.DEFAULT_ASPECT, spec?.aspect)
    }

    @Test
    fun 解码题干直链图片与多语言说明() {
        val spec = ImageSpec.from(
            buildJsonObject {
                put("url", "media/img/noodle.webp")
                put("aspect", 2)
                put("art", "noodle")
                put("alt", buildJsonObject { put("id", "Gambar mi"); put("en", "Noodle picture") })
                put("caption", "mi")
            },
        )

        assertEquals("media/img/noodle.webp", spec?.ref?.url)
        assertEquals(2f, spec?.aspect)
        assertEquals("noodle", spec?.art)
        assertEquals("Noodle picture", spec?.alt?.get(Langs.EN))
        assertEquals("mi", spec?.caption?.get(Langs.ID))
    }

    @Test
    fun 缺少图片地址返回null() {
        assertNull(ImageSpec.from(JsonObject(emptyMap())))
        assertNull(
            ImageSpec.from(
                buildJsonObject {
                    put("image", buildJsonObject { put("url", "") })
                },
            ),
        )
    }

    @Test
    fun 非法宽高比回退默认值并限制范围() {
        val negative = ImageSpec.from(buildJsonObject { put("url", "media/img/rice.webp"); put("aspect", -2) })
        assertEquals(ImageSpec.DEFAULT_ASPECT, negative?.aspect)

        val tooWide = ImageSpec.from(buildJsonObject { put("url", "media/img/rice.webp"); put("aspect", 9) })
        assertEquals(3f, tooWide?.aspect)
    }

    @Test
    fun 内置插画按URL文件名匹配() {
        assertSame(Illustrations.Rice, ImageArtwork.resolve(ImageSpec(MediaRef("media/img/rice.webp"))))
        assertSame(Illustrations.Noodle, ImageArtwork.resolve(ImageSpec(MediaRef("media/img/noodle.webp"))))
        assertSame(Illustrations.Tea, ImageArtwork.resolve(ImageSpec(MediaRef("media/img/tea.webp"))))
        assertSame(Illustrations.Coffee, ImageArtwork.resolve(ImageSpec(MediaRef("media/img/coffee.webp"))))
        assertNull(ImageArtwork.resolve(ImageSpec(MediaRef("media/img/unknown.webp"))))
    }

    @Test
    fun 显式art优先于URL() {
        assertSame(
            Illustrations.Noodle,
            ImageArtwork.resolve(ImageSpec(MediaRef("media/img/rice.webp"), art = "noodle")),
        )
    }

    @Test
    fun 文案表三种语言键完整() {
        assertTrue(ImageStrings.problems().isEmpty(), ImageStrings.problems().joinToString())
    }
}
