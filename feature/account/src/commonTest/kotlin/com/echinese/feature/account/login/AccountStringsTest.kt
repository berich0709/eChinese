package com.echinese.feature.account.login

import com.echinese.core.designsystem.i18n.problems
import kotlin.test.Test
import kotlin.test.assertTrue

class AccountStringsTest {
    @Test
    fun 文案三语一致() {
        assertTrue(AccountStrings.problems().isEmpty(), AccountStrings.problems().toString())
    }

    @Test
    fun 登录错误与Provider文案都有三语() {
        val keys = listOf(
            "account.error.phone",
            "account.error.code",
            "account.error.email",
            "account.error.password",
            "account.error.org",
            "account.error.generic",
            "account.error.needs_action",
            "account.provider.whatsapp",
            "account.provider.sms",
            "account.provider.google",
            "account.provider.email",
            "account.provider.org",
            "account.code.sent_to",
            "account.code.resend_in",
            "account.login.title.save_progress",
            "account.login.title.class",
            "account.login.title.purchase",
        )
        keys.forEach { key ->
            assertTrue(AccountStrings.id.containsKey(key), "id 缺少 $key")
            assertTrue(AccountStrings.en.containsKey(key), "en 缺少 $key")
            assertTrue(AccountStrings.zh.containsKey(key), "zh 缺少 $key")
        }
    }
}
