package com.echinese.core.designsystem.components.seal

import com.echinese.core.designsystem.tokens.Skins
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * 印章语义色（规范第 5 节）：通过 / 完成用绿（seal），未通过用朱砂（sealFail），
 * 任何皮肤都不能拿红色去画通过章。
 */
class SealToneTest {

    @Test
    fun `Pass 取皮肤的 seal 色，Fail 取 sealFail 色`() {
        for (skin in Skins.all) {
            assertEquals(
                skin.colors.seal,
                sealColor(SealTone.Pass, skin.colors),
                "${skin.skinId} 的通过章应取 seal 色",
            )
            assertEquals(
                skin.colors.sealFail,
                sealColor(SealTone.Fail, skin.colors),
                "${skin.skinId} 的未通过章应取 sealFail 色",
            )
        }
    }

    @Test
    fun `每套皮肤的通过色和未通过色是两种语义`() {
        for (skin in Skins.all) {
            assertNotEquals(
                sealColor(SealTone.Pass, skin.colors),
                sealColor(SealTone.Fail, skin.colors),
                "${skin.skinId} 的通过章和未通过章不能同色",
            )
        }
    }

    @Test
    fun `通过色默认跟随 ok，未通过色默认跟随 bad`() {
        for (skin in Skins.all) {
            assertEquals(skin.colors.ok, skin.colors.seal, "${skin.skinId} seal 默认取 ok")
            assertEquals(skin.colors.bad, skin.colors.sealFail, "${skin.skinId} sealFail 默认取 bad")
        }
    }

    @Test
    fun `短印章文案保持一行，长文案才折行`() {
        assertEquals(1, sealMaxLines("课成"))
        assertEquals(1, sealMaxLines("通过"))
        assertEquals(1, sealMaxLines("未通过"))
        assertEquals(1, sealMaxLines("SELESAI"))
        assertEquals(1, sealMaxLines("HSK 3"))
        assertEquals(2, sealMaxLines("LESSON DONE"))
        assertEquals(2, sealMaxLines("BELUM LULUS"))
    }
}
