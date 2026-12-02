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
    fun 登录注册与错误文案都有三语() {
        val keys = listOf(
            "account.login.close",
            "account.login.loading",
            "account.login.or",
            "account.login.terms",
            "account.email.mode.signin",
            "account.email.mode.signup",
            "account.form.signin_title",
            "account.form.signup_title",
            "account.form.signin_hint",
            "account.form.signup_hint",
            "account.form.email_placeholder",
            "account.form.name_placeholder",
            "account.form.password_placeholder",
            "account.form.forgot",
            "account.form.submit_signin",
            "account.form.submit_signup",
            "account.provider.google",
            "account.provider.email",
            "account.error.email",
            "account.error.password",
            "account.error.password_required",
            "account.error.name",
            "account.error.invalid_credentials",
            "account.error.email_taken",
            "account.error.weak_password",
            "account.error.invalid_email",
            "account.error.wrong_password",
            "account.error.session_expired",
            "account.error.too_frequent",
            "account.error.network",
            "account.error.unsupported",
            "account.error.server",
            "account.error.generic",
            "account.error.cancelled",
            "account.reset.sent",
            "account.session.expired",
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
