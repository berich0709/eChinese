package com.echinese.feature.commerce

import com.echinese.core.designsystem.i18n.problems
import kotlin.test.Test
import kotlin.test.assertTrue

class CommerceStringsTest {
    @Test
    fun 文案三语一致() {
        assertTrue(CommerceStrings.problems().isEmpty(), CommerceStrings.problems().toString())
    }

    @Test
    fun 兑换失败与成功文案都有三语() {
        val keys = listOf(
            "commerce.redeem_success",
            "commerce.redeem_invalid",
            "commerce.redeem_failed",
        )
        keys.forEach { key ->
            assertTrue(CommerceStrings.id.containsKey(key), "id 缺少 $key")
            assertTrue(CommerceStrings.en.containsKey(key), "en 缺少 $key")
            assertTrue(CommerceStrings.zh.containsKey(key), "zh 缺少 $key")
        }
    }
}
