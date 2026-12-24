package com.echinese.feature.account.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.LineButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.input.ETextField
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.feature.account.login.providers.EmailProvider

/**
 * 手机号验证码登录表单（REQ-005）：
 * 仅在后端 `GET /v1/login-options` 返回 `phone == true` 且用户选择手机号登录时渲染。
 * 支持快捷区号（+62 / +86 / +65 / +60）与自定义国际区号 → 发验证码 60s 倒计时 → 6 位验证码登录。
 */
@Composable
internal fun PhoneLoginForm(
    state: LoginUiState,
    onCountryCodeChange: (String) -> Unit,
    onPhoneLocalChange: (String) -> Unit,
    onOtpCodeChange: (String) -> Unit,
    onSendOtp: () -> Unit,
    onVerifyOtp: () -> Unit,
    onSwitchToEmail: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val sending = state.busyAction == LoginFlow.PHONE_SEND_ACTION
    val verifying = state.busyAction == LoginFlow.PHONE_VERIFY_ACTION
    val sent = state.otpSentTo != null

    EText(text = s["account.phone.title"], style = TextStyles.H2, color = t.colors.ink)
    EText(
        text = s["account.phone.hint"],
        modifier = Modifier.padding(top = t.spacing.xs),
        style = TextStyles.Small,
        color = t.colors.muted,
    )
    Spacer(Modifier.height(t.spacing.md))

    // 快捷区号选择，同时保留下方可编辑区号框以兼容所有国际号码。
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        COMMON_COUNTRY_CODES.forEach { code ->
            val selected = state.countryCode == code
            Chip(
                text = code,
                tone = if (selected) ChipTone.Brand else ChipTone.Grey,
                onClick = { if (!state.busy) onCountryCodeChange(code) },
            )
        }
    }
    Spacer(Modifier.height(t.spacing.sm))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        ETextField(
            value = state.countryCode,
            onValueChange = onCountryCodeChange,
            placeholder = s["account.phone.code_placeholder"],
            modifier = Modifier.weight(COUNTRY_CODE_WEIGHT),
            enabled = !state.busy,
            isError = state.errorKey != null && !sent,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        )
        ETextField(
            value = state.phoneLocal,
            onValueChange = onPhoneLocalChange,
            placeholder = s["account.phone.number_placeholder"],
            modifier = Modifier.weight(PHONE_LOCAL_WEIGHT),
            enabled = !state.busy,
            isError = state.errorKey != null && !sent,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        )
    }

    if (sent) {
        Spacer(Modifier.height(t.spacing.sm))
        ETextField(
            value = state.otpCode,
            onValueChange = onOtpCodeChange,
            placeholder = s["account.phone.otp_placeholder"],
            enabled = !state.busy,
            isError = state.errorKey != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }

    state.errorKey?.let { key ->
        EText(
            text = s[key],
            modifier = Modifier.padding(top = t.spacing.sm),
            style = TextStyles.Small,
            color = t.colors.bad,
        )
    }
    state.noticeKey?.let { key ->
        val text = if (key == LoginFlow.NOTICE_OTP_SENT && state.otpSentTo != null) {
            s.format(key, state.otpSentTo)
        } else {
            s[key]
        }
        EText(
            text = text,
            modifier = Modifier.padding(top = t.spacing.sm),
            style = TextStyles.Small,
            color = t.colors.okDark,
        )
    }

    Spacer(Modifier.height(t.spacing.md))

    if (!sent) {
        PrimaryButton(
            text = if (sending) s["account.login.loading"] else s["account.phone.send_otp"],
            onClick = onSendOtp,
            enabled = !state.busy && state.phoneLocal.any { it.isDigit() },
        )
    } else {
        PrimaryButton(
            text = if (verifying) s["account.login.loading"] else s["account.phone.verify_submit"],
            onClick = onVerifyOtp,
            enabled = !state.busy && state.otpCode.length == LoginFlow.OTP_LENGTH,
        )
        Spacer(Modifier.height(t.spacing.sm))
        val resendLabel = when {
            sending -> s["account.login.loading"]
            state.resendSeconds > 0 -> s.format("account.phone.resend_wait", state.resendSeconds)
            else -> s["account.phone.resend"]
        }
        LineButton(
            text = resendLabel,
            onClick = { if (!state.busy && state.resendSeconds == 0) onSendOtp() },
        )
    }

    Spacer(Modifier.height(t.spacing.sm))
    GhostButton(
        text = s["account.phone.use_email"],
        onClick = { if (!state.busy) onSwitchToEmail() },
        modifier = Modifier.fillMaxWidth(),
        color = t.colors.brandInk,
    )
}

/**
 * 把区号 + 本地号码组装成 E.164（`^\+[1-9]\d{6,14}$`）：
 * - 去掉空格、横线等分隔符；
 * - 印尼 / 中国等本地号码前导 `0` 自动去掉（例如 `+62` + `08123456789` → `+628123456789`）；
 * - 校验不通过返回 null。
 */
internal fun normalizeE164(countryCode: String, localNumber: String): String? {
    val ccDigits = countryCode.filter { it.isDigit() }
    val localRaw = localNumber.filter { it.isDigit() }
    val localDigits = localRaw.trimStart('0')
    if (ccDigits.isEmpty() || localDigits.isEmpty()) return null
    val e164 = "+$ccDigits$localDigits"
    return e164.takeIf { E164_PATTERN.matches(it) }
}

/** 手机号发码 / 验证接口的错误映射（优先按后端 `AuthException.code` 映射到精准三语文案）。 */
internal fun phoneAuthErrorKey(failure: AuthException): String = when (failure.code) {
    "INVALID_PHONE_NUMBER" -> "account.error.phone_invalid"
    "PHONE_REGION_UNAVAILABLE" -> "account.error.phone_region_unavailable"
    "PHONE_OTP_RATE_LIMITED" -> "account.error.too_frequent"
    "PHONE_LOGIN_UNAVAILABLE" -> "account.error.phone_unavailable"
    "INVALID_OTP" -> "account.error.otp_invalid"
    "OTP_EXPIRED" -> "account.error.otp_expired"
    "OTP_NOT_FOUND" -> "account.error.otp_not_found"
    "TOO_MANY_ATTEMPTS" -> "account.error.otp_too_many_attempts"
    "ACCOUNT_DELETION_PENDING" -> "account.error.deletion_pending"
    else -> when (failure.error) {
        AuthError.TooFrequent -> "account.error.too_frequent"
        AuthError.Network -> "account.error.network"
        else -> EmailProvider.authErrorKey(failure.error)
    }
}

internal val COMMON_COUNTRY_CODES: List<String> = listOf("+62", "+86", "+65", "+60")

private val E164_PATTERN = Regex("^\\+[1-9]\\d{6,14}$")
private const val COUNTRY_CODE_WEIGHT = 0.34f
private const val PHONE_LOCAL_WEIGHT = 0.66f
