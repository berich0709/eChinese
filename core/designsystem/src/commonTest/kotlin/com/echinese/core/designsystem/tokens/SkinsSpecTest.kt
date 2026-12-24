package com.echinese.core.designsystem.tokens

import androidx.compose.ui.graphics.Color
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.config.SkinSpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Y-02：服务端 SkinSpec → Tokens 的解析、回退与可选皮肤列表。 */
class SkinsSpecTest {

    @Test
    fun `解析 RRGGBB 与 AARRGGBB`() {
        val tokens = assertNotNull(
            Skins.fromSpec(
                SkinSpec(
                    id = "sunset",
                    colors = mapOf(
                        "brand" to "#E8702A",
                        "brandDark" to "#80C2541A",
                        "brandSoft" to " #FDEBDF ",
                    ),
                ),
            ),
        )

        assertEquals("sunset", tokens.skinId)
        assertEquals(Color(0xFFE8702A), tokens.colors.brand)
        assertEquals(Color(0x80C2541A), tokens.colors.brandDark)
        assertEquals(Color(0xFFFDEBDF), tokens.colors.brandSoft)
    }

    @Test
    fun `Palette 的每个字段都能被服务端覆盖`() {
        for ((key, read) in paletteFields) {
            val tokens = Skins.fromSpec(SkinSpec("x", colors = mapOf(key to "#0A0B0C")), base = Skins.porcelain)
            assertEquals(Color(0xFF0A0B0C), read(assertNotNull(tokens, key).colors), key)
        }
    }

    @Test
    fun `非法值和未知键跳过，有效项照常生效`() {
        val base = Skins.celadon
        val tokens = assertNotNull(
            Skins.fromSpec(
                SkinSpec(
                    id = "partial",
                    colors = mapOf(
                        "brand" to "#E8702A",
                        "brandDark" to "E8702A",
                        "brandSoft" to "#12345",
                        "brandInk" to "#GGGGGG",
                        "unknown" to "#FFFFFF",
                        "gold" to "#80123456",
                    ),
                ),
                base = base,
            ),
        )

        assertEquals(Color(0xFFE8702A), tokens.colors.brand)
        assertEquals(Color(0x80123456), tokens.colors.gold)
        assertEquals(base.colors.brandDark, tokens.colors.brandDark)
        assertEquals(base.colors.brandSoft, tokens.colors.brandSoft)
        assertEquals(base.colors.brandInk, tokens.colors.brandInk)
    }

    @Test
    fun `一个颜色都解析不出来返回 null`() {
        assertNull(Skins.fromSpec(SkinSpec("empty")))
        assertNull(
            Skins.fromSpec(
                SkinSpec(
                    id = "bad",
                    colors = mapOf("brand" to "red", "brandDark" to "#123", "nope" to "#FFFFFF"),
                ),
            ),
        )
    }

    @Test
    fun `没给的字段沿用 base`() {
        val base = Skins.celadon
        val tokens = assertNotNull(
            Skins.fromSpec(
                SkinSpec("sunset", name = "Sunset", colors = mapOf("brand" to "#E8702A")),
                base = base,
            ),
        )

        assertEquals(base.colors.copy(brand = Color(0xFFE8702A)), tokens.colors)
        assertEquals(base.radii, tokens.radii)
        assertEquals(base.spacing, tokens.spacing)
        assertEquals(base.buttonDepth, tokens.buttonDepth)
        assertEquals(base.buttonHeight, tokens.buttonHeight)
    }

    @Test
    fun `未知 id 回默认皮肤`() {
        assertSame(Skins.default, Skins.resolve("nope", emptyList()))
        assertSame(Skins.default, Skins.resolve(null, listOf(SkinSpec("sunset", colors = mapOf("brand" to "#E8702A")))))
        // 有定义但颜色全部非法：回退 byId（未知 id → 默认）。
        assertSame(Skins.default, Skins.resolve("broken", listOf(SkinSpec("broken", colors = mapOf("brand" to "nope")))))
    }

    @Test
    fun `服务端皮肤按 id 生效`() {
        val spec = SkinSpec("sunset", "Sunset", mapOf("brand" to "#E8702A"))
        val tokens = Skins.resolve("sunset", listOf(spec))

        assertEquals("sunset", tokens.skinId)
        assertEquals(Color(0xFFE8702A), tokens.colors.brand)
        assertEquals(Skins.default.colors.brandDark, tokens.colors.brandDark)
    }

    @Test
    fun `服务端定义可以覆盖内置皮肤`() {
        val spec = SkinSpec("porcelain", "Emerald", mapOf("brand" to "#E8702A"))
        val tokens = Skins.resolve("porcelain", listOf(spec))

        assertEquals("porcelain", tokens.skinId)
        assertEquals(Color(0xFFE8702A), tokens.colors.brand)
        assertEquals(Skins.porcelain.colors.brandDark, tokens.colors.brandDark)
        assertNotEquals(Skins.porcelain.colors, tokens.colors)
        // 内置皮肤本身不被修改。
        assertEquals(Color(0xFF2E5382), Skins.porcelain.colors.brand)
    }

    @Test
    fun `可选皮肤列表来自配置并保留内置与显示名规则`() {
        val config = AppConfig(
            skins = listOf("porcelain", "sunset", "night", "ghost", "celadon"),
            skinThemes = listOf(
                SkinSpec("sunset", "Sunset", mapOf("brand" to "#E8702A")),
                SkinSpec("night", "", mapOf("brand" to "#101820")),
                SkinSpec("unused", "Unused", mapOf("brand" to "#123456")),
            ),
        )

        val expected: List<Pair<String, String?>> = listOf(
            "porcelain" to null,
            "sunset" to "Sunset",
            "night" to "night",
            "celadon" to null,
        )
        assertEquals(expected, Skins.available(config))
    }

    @Test
    fun `覆盖内置 id 时显示名仍用内置文案键`() {
        val config = AppConfig(
            skins = listOf("porcelain"),
            skinThemes = listOf(SkinSpec("porcelain", "Emerald", mapOf("brand" to "#123456"))),
        )

        val expected: List<Pair<String, String?>> = listOf("porcelain" to null)
        assertEquals(expected, Skins.available(config))
    }

    @Test
    fun `旧皮肤 id 映射到景德青花`() {
        for (legacy in listOf("jade", "sky", "batik")) {
            assertSame(Skins.porcelain, Skins.byId(legacy), legacy)
            assertSame(Skins.porcelain, Skins.resolve(legacy, emptyList()), legacy)
        }
        assertTrue(Skins.all.none { it.skinId in setOf("jade", "sky", "batik") })
    }

    @Test
    fun `SkinSpec 覆盖印章与立体底边新字段`() {
        val tokens = assertNotNull(
            Skins.fromSpec(
                SkinSpec(
                    id = "stamp",
                    colors = mapOf("seal" to "#112233", "sealFail" to "#445566", "lip" to "#778899"),
                ),
            ),
        )

        assertEquals(Color(0xFF112233), tokens.colors.seal)
        assertEquals(Color(0xFF445566), tokens.colors.sealFail)
        assertEquals(Color(0xFF778899), tokens.colors.lip)
    }

    @Test
    fun `印章色默认跟随 ok 与 bad，立体底边跟随品牌深色`() {
        for (skin in Skins.all) {
            assertEquals(skin.colors.ok, skin.colors.seal, skin.skinId)
            assertEquals(skin.colors.bad, skin.colors.sealFail, skin.skinId)
            assertEquals(skin.colors.brandDark, skin.colors.lip, skin.skinId)
        }
    }

    @Test
    fun `深色模式独立于亮色皮肤并按主题家族联动`() {
        assertEquals("dark", Skins.effectiveSkinId("paper", Skins.DARK_MODE_DARK, systemDark = false))
        assertEquals("paper", Skins.effectiveSkinId("paper", Skins.DARK_MODE_LIGHT, systemDark = true))
        assertEquals("paper", Skins.effectiveSkinId("paper", Skins.DARK_MODE_SYSTEM, systemDark = false))
        assertEquals("dark", Skins.effectiveSkinId("paper", Skins.DARK_MODE_SYSTEM, systemDark = true))
        assertEquals("porcelain", Skins.effectiveSkinId("jade", Skins.DARK_MODE_LIGHT, systemDark = false))
        assertEquals("dark", Skins.effectiveSkinId("jade", Skins.DARK_MODE_DARK, systemDark = false))
        assertEquals("dark-pop", Skins.effectiveSkinId("tangerine-pop", Skins.DARK_MODE_DARK, systemDark = false))
        assertEquals("tangerine-pop", Skins.effectiveSkinId("tangerine-pop", Skins.DARK_MODE_LIGHT, systemDark = true))
        // 未知的深色模式取值按跟随系统处理。
        assertEquals("dark", Skins.effectiveSkinId("paper", "auto", systemDark = true))
        assertSame(Skins.dark, Skins.resolve("paper", emptyList(), darkMode = Skins.DARK_MODE_DARK))
        assertSame(Skins.darkPop, Skins.resolve("tangerine-pop", emptyList(), darkMode = Skins.DARK_MODE_DARK))
        assertSame(Skins.paper, Skins.resolve("paper", emptyList(), darkMode = Skins.DARK_MODE_LIGHT, systemDark = true))
    }

    private companion object {
        /** Palette 的全部字段名 → 读取该字段；漏一个服务端就改不了那个颜色。 */
        val paletteFields: List<Pair<String, (Palette) -> Color>> = listOf(
            "brand" to { it.brand },
            "brandDark" to { it.brandDark },
            "brandSoft" to { it.brandSoft },
            "brandInk" to { it.brandInk },
            "gold" to { it.gold },
            "goldDark" to { it.goldDark },
            "goldSoft" to { it.goldSoft },
            "flame" to { it.flame },
            "blue" to { it.blue },
            "blueDark" to { it.blueDark },
            "blueSoft" to { it.blueSoft },
            "bg" to { it.bg },
            "card" to { it.card },
            "ink" to { it.ink },
            "ink2" to { it.ink2 },
            "muted" to { it.muted },
            "line" to { it.line },
            "ok" to { it.ok },
            "okDark" to { it.okDark },
            "okBg" to { it.okBg },
            "bad" to { it.bad },
            "badDark" to { it.badDark },
            "badBg" to { it.badBg },
            "exam" to { it.exam },
            "exam2" to { it.exam2 },
            "examSoft" to { it.examSoft },
            "lock" to { it.lock },
            "lockDark" to { it.lockDark },
            "lockInk" to { it.lockInk },
            "gridBorder" to { it.gridBorder },
            "gridLine" to { it.gridLine },
            "gridPaper" to { it.gridPaper },
            "onBrand" to { it.onBrand },
            "scrim" to { it.scrim },
            "ai" to { it.ai },
            "aiSoft" to { it.aiSoft },
            "sunken" to { it.sunken },
            "lineSubtle" to { it.lineSubtle },
            "infoBorder" to { it.infoBorder },
            "warningBorder" to { it.warningBorder },
            "successBorder" to { it.successBorder },
            "dangerBorder" to { it.dangerBorder },
            "seal" to { it.seal },
            "sealFail" to { it.sealFail },
            "lip" to { it.lip },
        )
    }
}
