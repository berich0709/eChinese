package com.echinese.feature.account.login.providers

import com.echinese.core.model.account.Session
import com.echinese.core.model.ext.AuthInput
import com.echinese.core.model.ext.AuthKind
import com.echinese.core.model.ext.AuthProvider
import com.echinese.core.model.ext.AuthResult
import com.echinese.core.model.ext.AuthStep

/**
 * 手机验证码登录（Mock）。[channel] 只决定验证码走 WhatsApp 还是短信：两种方式的 type、按钮文案和图标不同，
 * 校验与 Mock 验证码一致。
 *
 * start：校验印尼手机号（8 开头、9–12 位），通过后返回需要输入 6 位验证码；
 * complete：验证码为 [MOCK_CODE] 时成功，其余返回失败文案键。
 */
class PhoneOtpProvider(private val channel: String) : AuthProvider {
    init {
        require(channel == CHANNEL_WHATSAPP || channel == CHANNEL_SMS) { "unknown phone channel: $channel" }
    }

    override val type: String = when (channel) {
        CHANNEL_WHATSAPP -> TYPE_WHATSAPP
        else -> TYPE_SMS
    }
    override val kind: AuthKind = AuthKind.Otp
    override val labelKey: String = when (channel) {
        CHANNEL_WHATSAPP -> "account.provider.whatsapp"
        else -> "account.provider.sms"
    }
    override val icon: String = when (channel) {
        CHANNEL_WHATSAPP -> "wa"
        else -> "sms"
    }

    override suspend fun start(input: AuthInput): AuthStep {
        if (!isValidIndonesianPhone(input.fields["phone"].orEmpty())) {
            return AuthStep.Failed(ERROR_PHONE)
        }
        return AuthStep.NeedInput(HINT_CODE_SENT, listOf(FIELD_CODE))
    }

    override suspend fun complete(input: AuthInput): AuthResult {
        val phone = input.fields["phone"].orEmpty()
        if (!isValidIndonesianPhone(phone)) return AuthResult.Failed(ERROR_PHONE)
        val code = input.fields[FIELD_CODE].orEmpty().trim()
        if (code != MOCK_CODE) return AuthResult.Failed(ERROR_CODE)
        val normalized = normalizeIndonesianPhone(phone)
        return AuthResult.Success(
            Session(
                userId = "u-62$normalized",
                displayName = "+62$normalized",
                accessToken = "mock-phone-access",
            ),
        )
    }

    companion object {
        const val CHANNEL_WHATSAPP = "whatsapp"
        const val CHANNEL_SMS = "sms"
        const val TYPE_WHATSAPP = "phone_otp_whatsapp"
        const val TYPE_SMS = "phone_otp_sms"
        const val MOCK_CODE = "123456"

        private const val FIELD_CODE = "code"
        private const val HINT_CODE_SENT = "account.code.sent_to"
        private const val ERROR_PHONE = "account.error.phone"
        private const val ERROR_CODE = "account.error.code"
    }
}
