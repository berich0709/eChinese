package com.echinese.feature.account.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.LineButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.input.ETextField
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.AuthKind
import com.echinese.core.model.ext.AuthProvider
import com.echinese.feature.account.login.providers.PhoneOtpProvider

/**
 * 登录页（原型 #s-login）。只读 [LoginUiState]，所有事件通过回调往上送。
 *
 * 手机号步骤：+62 输入框、WhatsApp 主按钮、短信次按钮、「或」分隔线、其余 Provider 的描边按钮、条款小字。
 * 验证码步骤同页切换；邮箱 / 机构账号在「或用其他方式」列表里点开后，同页展开对应表单。
 */
@Composable
fun LoginScreen(
    state: LoginUiState,
    providers: List<AuthProvider>,
    onClose: () -> Unit,
    onPhoneChange: (String) -> Unit,
    onSendCode: (AuthProvider) -> Unit,
    onCodeChange: (String) -> Unit,
    onVerifyCode: () -> Unit,
    onResend: () -> Unit,
    onOpenPassword: (AuthProvider) -> Unit,
    onIdentifierChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmitPassword: () -> Unit,
    onExternal: (AuthProvider) -> Unit,
    onBack: () -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    // 平台 / 配置不可用的方式（没配 GOOGLE_WEB_CLIENT_ID、设备没有 Play 服务）整行不显示。
    val visibleProviders = remember(providers) { providers.filter { it.enabled } }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = t.spacing.page)
            .padding(top = t.spacing.xs, bottom = t.spacing.xxl),
    ) {
        IconButton(EIcons.X, strings["account.login.close"], onClose)
        EText(
            text = strings[state.titleKey],
            modifier = Modifier.padding(top = t.spacing.xs),
            style = TextStyles.PageTitle,
            color = t.colors.ink,
        )
        EText(
            text = strings[state.subtitleKey],
            modifier = Modifier.padding(top = t.spacing.sm, bottom = t.spacing.xxl),
            style = TextStyles.Body,
            color = t.colors.muted,
        )

        when (state.stage) {
            LoginStage.Phone -> PhoneSection(
                state = state,
                providers = visibleProviders,
                onPhoneChange = onPhoneChange,
                onSendCode = onSendCode,
            )

            LoginStage.Code -> CodeSection(
                state = state,
                onCodeChange = onCodeChange,
                onVerifyCode = onVerifyCode,
                onResend = onResend,
                onBack = onBack,
            )

            LoginStage.Password -> PasswordSection(
                state = state,
                onIdentifierChange = onIdentifierChange,
                onPasswordChange = onPasswordChange,
                onSubmit = onSubmitPassword,
                onBack = onBack,
            )
        }

        if (state.stage == LoginStage.Phone) {
            OrDivider()
            OtherProviders(
                state = state,
                providers = visibleProviders,
                onOpenPassword = onOpenPassword,
                onExternal = onExternal,
            )
        }

        EText(
            text = strings["account.login.terms"],
            modifier = Modifier.fillMaxWidth().padding(top = t.spacing.xxl),
            style = TextStyles.Small,
            color = t.colors.muted,
            align = TextAlign.Center,
        )
    }
}

@Composable
private fun PhoneSection(
    state: LoginUiState,
    providers: List<AuthProvider>,
    onPhoneChange: (String) -> Unit,
    onSendCode: (AuthProvider) -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val phoneProviders = providers.filter { it.kind == AuthKind.Otp }
    val whatsapp = phoneProviders.firstOrNull { it.type == PhoneOtpProvider.TYPE_WHATSAPP }
        ?: phoneProviders.firstOrNull()
    val sms = phoneProviders.firstOrNull { it.type == PhoneOtpProvider.TYPE_SMS }
        ?: phoneProviders.firstOrNull { it.type != whatsapp?.type }

    ETextField(
        value = state.phone,
        onValueChange = onPhoneChange,
        placeholder = strings["account.login.phone_placeholder"],
        prefix = "+62",
        isError = state.errorKey != null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
    )
    state.errorKey?.let { ErrorText(it) }

    whatsapp?.let { provider ->
        Spacer(Modifier.height(t.spacing.md))
        PrimaryButton(
            text = if (state.busyAction == provider.type) strings["account.login.loading"] else strings[provider.labelKey],
            onClick = { onSendCode(provider) },
            enabled = !state.busy,
            icon = EIcons.WhatsApp,
        )
    }
    sms?.let { provider ->
        Spacer(Modifier.height(t.spacing.xs))
        GhostButton(
            text = if (state.busyAction == provider.type) strings["account.login.loading"] else strings[provider.labelKey],
            onClick = { if (!state.busy) onSendCode(provider) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun CodeSection(
    state: LoginUiState,
    onCodeChange: (String) -> Unit,
    onVerifyCode: () -> Unit,
    onResend: () -> Unit,
    onBack: () -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val hint = strings.format(state.codeHintKey ?: "account.code.sent_to", state.codeSentTo.orEmpty())
    EText(text = hint, style = TextStyles.Body, color = t.colors.ink2)
    Spacer(Modifier.height(t.spacing.md))
    ETextField(
        value = state.code,
        onValueChange = onCodeChange,
        placeholder = strings["account.code.placeholder"],
        isError = state.errorKey != null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
    )
    state.errorKey?.let { ErrorText(it) }
    Spacer(Modifier.height(t.spacing.md))
    PrimaryButton(
        text = if (state.busyAction == LoginFlow.VERIFY_ACTION) {
            strings["account.login.loading"]
        } else {
            strings["account.code.verify"]
        },
        onClick = onVerifyCode,
        enabled = !state.busy && state.code.length == LoginFlow.CODE_LENGTH,
    )
    if (state.resendSec > 0) {
        EText(
            text = strings.format("account.code.resend_in", state.resendSec),
            modifier = Modifier.fillMaxWidth().padding(vertical = t.spacing.md),
            style = TextStyles.Small,
            color = t.colors.muted,
            align = TextAlign.Center,
        )
    } else {
        GhostButton(
            text = strings["account.code.resend"],
            onClick = { if (!state.busy) onResend() },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    GhostButton(
        text = strings["account.login.back"],
        onClick = { if (!state.busy) onBack() },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PasswordSection(
    state: LoginUiState,
    onIdentifierChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val form = state.form ?: LoginForm.Email
    EText(text = strings[form.titleKey], style = TextStyles.H2, color = t.colors.ink)
    Spacer(Modifier.height(t.spacing.md))
    ETextField(
        value = state.identifier,
        onValueChange = onIdentifierChange,
        placeholder = strings[form.identifierPlaceholderKey],
        isError = state.errorKey != null,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (form == LoginForm.Email) KeyboardType.Email else KeyboardType.Text,
        ),
    )
    Spacer(Modifier.height(t.spacing.sm))
    ETextField(
        value = state.password,
        onValueChange = onPasswordChange,
        placeholder = strings["account.form.password_placeholder"],
        isError = state.errorKey != null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        password = true,
    )
    state.errorKey?.let { ErrorText(it) }
    Spacer(Modifier.height(t.spacing.md))
    PrimaryButton(
        text = if (state.busy) strings["account.login.loading"] else strings["account.form.submit"],
        onClick = onSubmit,
        enabled = !state.busy && state.identifier.isNotBlank() && state.password.isNotBlank(),
    )
    GhostButton(
        text = strings["account.login.back"],
        onClick = { if (!state.busy) onBack() },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun OrDivider() {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = t.spacing.xl),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        Box(Modifier.weight(1f).height(2.dp).background(t.colors.line))
        EText(text = strings["account.login.or"], style = TextStyles.Label, color = t.colors.muted)
        Box(Modifier.weight(1f).height(2.dp).background(t.colors.line))
    }
}

@Composable
private fun OtherProviders(
    state: LoginUiState,
    providers: List<AuthProvider>,
    onOpenPassword: (AuthProvider) -> Unit,
    onExternal: (AuthProvider) -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val others = providers.filter { it.kind != AuthKind.Otp }
    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
        others.forEach { provider ->
            val loading = state.busyAction == provider.type
            LineButton(
                text = if (loading) strings["account.login.loading"] else strings[provider.labelKey],
                onClick = {
                    if (!state.busy) {
                        when (provider.kind) {
                            AuthKind.External -> onExternal(provider)
                            AuthKind.Password -> onOpenPassword(provider)
                            AuthKind.Otp -> Unit
                        }
                    }
                },
                leadingIcon = providerIcon(provider.icon),
            )
        }
    }
}

@Composable
private fun ErrorText(key: String) {
    val t = LocalTokens.current
    EText(
        text = LocalStrings.current[key],
        modifier = Modifier.padding(top = t.spacing.sm),
        style = TextStyles.Small,
        color = t.colors.bad,
    )
}

/** Provider 只声明图标名；未知图标退回地球，避免新增 Provider 时登录页崩溃。 */
private fun providerIcon(name: String): ImageVector = when (name) {
    "wa", "whatsapp" -> EIcons.Wa
    "mail", "email" -> EIcons.Mail
    "building", "org" -> EIcons.Building
    else -> EIcons.Globe
}
