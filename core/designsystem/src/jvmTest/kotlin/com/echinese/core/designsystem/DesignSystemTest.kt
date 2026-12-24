package com.echinese.core.designsystem

import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.StringTable
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.designsystem.tokens.SealStyle
import com.echinese.core.designsystem.tokens.Skins
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesignSystemTest {
    @Test
    fun 设计系统文案三语完整() = assertEquals(emptyList(), DesignStrings.problems())

    @Test
    fun 文案缺失时回退印尼语再回退键名() {
        val partial = object : StringTable {
            override val prefix = "x."
            override val id = mapOf("x.a" to "A-id", "x.b" to "B-id")
            override val en = mapOf("x.a" to "A-en")
            override val zh = mapOf("x.a" to "A-zh", "x.b" to "B-zh")
        }
        val en = Strings("en", listOf(partial))
        assertEquals("A-en", en["x.a"])
        assertEquals("B-id", en["x.b"])
        assertEquals("x.none", en["x.none"])
        assertEquals(listOf("en 缺少 x.b"), partial.problems())
        assertEquals("3 hari", Strings("id", listOf(object : StringTable {
            override val prefix = "y."
            override val id = mapOf("y.d" to "{0} hari")
            override val en = id
            override val zh = id
        })).format("y.d", 3))
    }

    @Test
    fun 皮肤清单与默认皮肤() {
        assertEquals(
            listOf(
                "porcelain",
                "celadon",
                "indigo",
                "paper",
                "coral",
                "tangerine-pop",
                "matcha-soda",
                "berry-cream",
                "terracotta-clay",
                "neo-ink-lime",
                "dark",
                "dark-pop",
            ),
            Skins.all.map { it.skinId },
        )
        assertEquals("porcelain", Skins.default.skinId)
        assertTrue(Skins.all.none { it.skinId in setOf("jade", "sky", "batik") })
        assertEquals(SealStyle.JadeGold, Skins.porcelain.sealStyle)
        assertEquals(SealStyle.CarvedInk, Skins.paper.sealStyle)
        assertTrue(Skins.byId("nope") === Skins.default)
    }
}
