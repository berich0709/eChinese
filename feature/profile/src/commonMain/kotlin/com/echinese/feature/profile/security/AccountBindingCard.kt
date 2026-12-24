package com.echinese.feature.profile.security

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.BadgeTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.StatusBadge
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.button.SmallButton
import com.echinese.core.designsystem.components.input.ETextField
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens

/** 账号安全中心扩展动作集合，避免 Screen 参数列表过长。 */
internal data class AccountSecurityExtActions(
    val onRetryMe: () -> Unit = {},
    val onRetryCapabilities: () -> Unit = {},
    val onResendVerify: () -> Unit = {},
    val onToggleVerifyForm: () -> Unit = {},
    val onVerifyTokenChange: (String) -> Unit = {},
    val onSubmitVerifyEmail: () -> Unit = {},
    val onToggleEmailForm: () -> Unit = {},
    val onNewEmailChange: (String) -> Unit = {},
    val onBindPasswordChange: (String) -> Unit = {},
    val onSubmitEmailAction: () -> Unit = {},
    val onOpenUnbindConfirm: () -> Unit = {},
    val onCancelUnbindConfirm: () -> Unit = {},
    val onConfirmUnbindPhone: () -> Unit = {},
    val onOpenUnlinkSocialConfirm: (String) -> Unit = {},
    val onCancelUnlinkSocialConfirm: () -> Unit = {},
    val onConfirmUnlinkSocial: (String) -> Unit = {},
    val onExportData: () -> Unit = {},
    val onShareExported: () -> Unit = {},
    val onDismissExtToast: () -> Unit = {},
)

/**
 * 账号绑定与认证概览卡（REQ-017）：
 * - 展示登录邮箱与「已验证 / 未验证」状态，未验证时提供重发验证邮件与输入 token 验证入口；
 * - 有真实邮箱提供「更换邮箱」，纯手机占位邮箱账号提供「绑定邮箱设密」；
 * - 展示已绑定手机号并提供带二次确认的「解绑手机号」。
 */
@Composable
internal fun AccountBindingCard(
    state: AccountSecurityExtendedUiState,
    actions: AccountSecurityExtActions,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.md)) {
            EText(s["profile.sec.binding.title"], style = TextStyles.Title, color = t.colors.ink)
            when {
                state.meLoading -> {
                    EText(s["profile.security.loading"], style = TextStyles.Small, color = t.colors.muted)
                }

                state.meErrorKey != null -> {
                    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                        EText(s[state.meErrorKey], style = TextStyles.Small, color = t.colors.bad)
                        SmallButton(text = s["profile.security.retry"], onClick = actions.onRetryMe, primary = true)
                    }
                }

                else -> {
                    val me = state.accountMe
                    val email = me?.email
                    val phone = me?.phoneNumber

                    EmailBindingSection(
                        email = email,
                        emailVerified = me?.emailVerified == true,
                        state = state,
                        actions = actions,
                    )

                    Box(Modifier.fillMaxWidth().padding(vertical = t.spacing.xs).height(1.dp).background(t.colors.line))

                    PhoneBindingSection(
                        phone = phone,
                        state = state,
                        actions = actions,
                    )

                    val linkedProviders = me?.linkedProviders.orEmpty()
                    if (linkedProviders.isNotEmpty()) {
                        Box(Modifier.fillMaxWidth().padding(vertical = t.spacing.xs).height(1.dp).background(t.colors.line))
                        SocialBindingSection(
                            providers = linkedProviders,
                            state = state,
                            actions = actions,
                        )
                    }

                    state.bindingErrorKey?.let { key ->
                        EText(s[key], style = TextStyles.Small, color = t.colors.bad)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmailBindingSection(
    email: String?,
    emailVerified: Boolean,
    state: AccountSecurityExtendedUiState,
    actions: AccountSecurityExtActions,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val hasEmail = !email.isNullOrBlank()

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                EText(s["profile.sec.binding.email_label"], style = TextStyles.Micro, color = t.colors.muted)
                EText(
                    text = if (hasEmail) email else s["profile.sec.binding.email_unbound"],
                    style = TextStyles.Body,
                    color = if (hasEmail) t.colors.ink else t.colors.muted,
                    maxLines = 1,
                )
            }
            if (hasEmail) {
                StatusBadge(
                    text = s[if (emailVerified) "profile.sec.binding.email_verified" else "profile.sec.binding.email_unverified"],
                    tone = if (emailVerified) BadgeTone.Ok else BadgeTone.Gold,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            if (hasEmail && !emailVerified) {
                SmallButton(
                    text = if (state.resendBusy) s["profile.sec.binding.resending"] else s["profile.sec.binding.resend_verify"],
                    onClick = actions.onResendVerify,
                    primary = true,
                )
                SmallButton(
                    text = s["profile.sec.binding.verify_open"],
                    onClick = actions.onToggleVerifyForm,
                )
            }
            SmallButton(
                text = s[if (hasEmail) "profile.sec.binding.change_email_open" else "profile.sec.binding.bind_email_open"],
                onClick = actions.onToggleEmailForm,
                primary = !hasEmail,
            )
        }

        if (state.verifyFormOpen && hasEmail && !emailVerified) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                ETextField(
                    value = state.verifyToken,
                    onValueChange = actions.onVerifyTokenChange,
                    placeholder = s["profile.sec.binding.verify_placeholder"],
                    enabled = !state.verifyBusy,
                )
                PrimaryButton(
                    text = if (state.verifyBusy) s["profile.sec.binding.verifying"] else s["profile.sec.binding.verify_submit"],
                    onClick = actions.onSubmitVerifyEmail,
                    enabled = !state.verifyBusy && state.verifyToken.isNotBlank(),
                )
            }
        }

        if (state.emailFormOpen) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                if (!hasEmail) {
                    EText(s["profile.sec.binding.bind_email_hint"], style = TextStyles.Small, color = t.colors.muted)
                }
                ETextField(
                    value = state.newEmail,
                    onValueChange = actions.onNewEmailChange,
                    placeholder = s["profile.sec.binding.change_email_placeholder"],
                    enabled = !state.emailBusy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                )
                if (!hasEmail) {
                    ETextField(
                        value = state.bindPassword,
                        onValueChange = actions.onBindPasswordChange,
                        placeholder = s["profile.sec.binding.bind_password_placeholder"],
                        enabled = !state.emailBusy,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        password = true,
                    )
                }
                PrimaryButton(
                    text = if (state.emailBusy) {
                        s["profile.sec.binding.submitting"]
                    } else {
                        s[if (hasEmail) "profile.sec.binding.change_email_submit" else "profile.sec.binding.bind_email_submit"]
                    },
                    onClick = actions.onSubmitEmailAction,
                    enabled = !state.emailBusy && state.newEmail.isNotBlank(),
                )
            }
        }
    }
}

@Composable
private fun PhoneBindingSection(
    phone: String?,
    state: AccountSecurityExtendedUiState,
    actions: AccountSecurityExtActions,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val hasPhone = !phone.isNullOrBlank()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                EText(s["profile.sec.binding.phone_label"], style = TextStyles.Micro, color = t.colors.muted)
                EText(
                    text = if (hasPhone) phone else s["profile.sec.binding.phone_unbound"],
                    style = TextStyles.Body,
                    color = if (hasPhone) t.colors.ink else t.colors.muted,
                    maxLines = 1,
                )
            }
            if (hasPhone && !state.unbindConfirmOpen) {
                SmallButton(
                    text = if (state.unbindBusy) s["profile.sec.binding.unbinding"] else s["profile.sec.binding.unbind_phone"],
                    onClick = { if (!state.unbindBusy) actions.onOpenUnbindConfirm() },
                )
            }
        }
        if (hasPhone && state.unbindConfirmOpen) {
            EText(s["profile.sec.binding.unbind_confirm_hint"], style = TextStyles.Small, color = t.colors.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                SmallButton(
                    text = if (state.unbindBusy) s["profile.sec.binding.unbinding"] else s["profile.sec.binding.unbind_confirm"],
                    onClick = { if (!state.unbindBusy) actions.onConfirmUnbindPhone() },
                    primary = true,
                )
                SmallButton(
                    text = s["profile.sec.binding.cancel"],
                    onClick = { if (!state.unbindBusy) actions.onCancelUnbindConfirm() },
                )
            }
        }
    }
}

@Composable
private fun SocialBindingSection(
    providers: List<String>,
    state: AccountSecurityExtendedUiState,
    actions: AccountSecurityExtActions,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
        EText(s["profile.sec.binding.social_label"], style = TextStyles.Micro, color = t.colors.muted)
        providers.forEach { provider ->
            val label = socialProviderLabel(provider, s)
            val isConfirming = state.unlinkProviderConfirm == provider
            val isBusy = state.unlinkProviderBusy == provider
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
                    ) {
                        EText(text = label, style = TextStyles.Body, color = t.colors.ink, maxLines = 1)
                        StatusBadge(text = s["profile.sec.binding.social_linked"], tone = BadgeTone.Ok)
                    }
                    if (!isConfirming) {
                        SmallButton(
                            text = if (isBusy) s["profile.sec.binding.unbinding"] else s["profile.sec.binding.social_unlink"],
                            onClick = { if (state.unlinkProviderBusy == null) actions.onOpenUnlinkSocialConfirm(provider) },
                        )
                    }
                }
                if (isConfirming) {
                    EText(
                        text = s.format("profile.sec.binding.social_unlink_hint", label),
                        style = TextStyles.Small,
                        color = t.colors.muted,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                        SmallButton(
                            text = if (isBusy) s["profile.sec.binding.unbinding"] else s["profile.sec.binding.unbind_confirm"],
                            onClick = { if (state.unlinkProviderBusy == null) actions.onConfirmUnlinkSocial(provider) },
                            primary = true,
                        )
                        SmallButton(
                            text = s["profile.sec.binding.cancel"],
                            onClick = { if (state.unlinkProviderBusy == null) actions.onCancelUnlinkSocialConfirm() },
                        )
                    }
                }
            }
        }
    }
}

internal fun socialProviderLabel(provider: String, s: com.echinese.core.designsystem.i18n.Strings): String =
    when (provider.trim().lowercase()) {
        "google" -> s["profile.sec.binding.social.google"]
        "wechat" -> s["profile.sec.binding.social.wechat"]
        "apple" -> s["profile.sec.binding.social.apple"]
        else -> provider
    }
