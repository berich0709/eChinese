package com.echinese.feature.account.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.LineButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.input.ETextField
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.AuthProvider
import com.echinese.feature.account.login.providers.EmailProvider

/**
 * 移动端自适应注册 / 登录页：
 * - 支持软键盘避让（`imePadding` + `navigationBarsPadding`）与卡片化分层；
 * - 冷启动 `reason == "register_first"` 时「注册」标签排在首位；
 * - 提供显式免登录入口 [onGuestOnboarding] 直达四人群选择引导流。
 */
@Composable
fun LoginScreen(
    state: LoginUiState,
    providers: List<AuthProvider>,
    onClose: () -> Unit,
    onModeChange: (LoginMode) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onForgotPassword: () -> Unit,
    onExternal: (AuthProvider) -> Unit,
    onChannelChange: (LoginChannel) -> Unit = {},
    onCountryCodeChange: (String) -> Unit = {},
    onPhoneLocalChange: (String) -> Unit = {},
    onOtpCodeChange: (String) -> Unit = {},
    onSendOtp: () -> Unit = {},
    onVerifyOtp: () -> Unit = {},
    recoveryState: AccountRecoveryUiState? = null,
    recoveryActions: AccountRecoveryActions? = null,
    enforceLoginOptions: Boolean = false,
    onGuestOnboarding: (() -> Unit)? = null,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val externalProviders = remember(providers, state.loginOptions, enforceLoginOptions) {
        visibleExternalProviders(providers, state.loginOptions, enforceLoginOptions)
    }
    val enabled = state.emailProviderEnabled(providers)
    val showPhoneEntry = state.loginOptions.phone && state.channel != LoginChannel.Phone
    val registerFirst = state.reason == LoginFlow.REASON_REGISTER_FIRST

    Box(Modifier.fillMaxSize().background(t.colors.bg)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(EIcons.X, strings["account.login.close"], onClose)
                if (onGuestOnboarding != null) {
                    LearnerSoftTag(
                        text = strings["account.login.guest_badge"],
                        tone = LearnerTagTone.Brand,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                EText(
                    text = strings[state.titleKey],
                    style = TextStyles.H1.copy(fontSize = 23.sp, fontWeight = FontWeight.Bold, lineHeight = 29.sp),
                    color = t.colors.ink,
                )
                EText(
                    text = strings[state.subtitleKey],
                    style = TextStyles.Small.copy(lineHeight = 18.sp),
                    color = t.colors.muted,
                )
            }

            if (state.channel == LoginChannel.Phone && state.loginOptions.phone) {
                LearnerSurfaceCard(padding = PaddingValues(18.dp), gap = 14.dp) {
                    PhoneLoginForm(
                        state = state,
                        onCountryCodeChange = onCountryCodeChange,
                        onPhoneLocalChange = onPhoneLocalChange,
                        onOtpCodeChange = onOtpCodeChange,
                        onSendOtp = onSendOtp,
                        onVerifyOtp = onVerifyOtp,
                        onSwitchToEmail = { onChannelChange(LoginChannel.Email) },
                    )
                }
            } else if (enabled) {
                LearnerSurfaceCard(padding = PaddingValues(18.dp), gap = 12.dp) {
                    ModeSwitch(
                        selected = state.mode,
                        registerFirst = registerFirst,
                        onModeChange = onModeChange,
                    )
                    EmailForm(
                        state = state,
                        onEmailChange = onEmailChange,
                        onPasswordChange = onPasswordChange,
                        onNameChange = onNameChange,
                        onSubmit = onSubmit,
                        onForgotPassword = onForgotPassword,
                        onOpenResetPassword = recoveryActions?.onOpenResetPassword,
                    )
                }
            }

            if (onGuestOnboarding != null) {
                LearnerPillCta(
                    text = strings["account.login.skip_to_onboarding"],
                    style = LearnerPillStyle.Soft,
                    fullWidth = true,
                    onClick = { if (!state.busy) onGuestOnboarding() },
                )
            }

            if (showPhoneEntry || externalProviders.isNotEmpty()) {
                if (enabled || state.channel == LoginChannel.Phone) OrDivider()
                Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                    if (showPhoneEntry) {
                        LineButton(
                            text = strings["account.provider.phone"],
                            onClick = { if (!state.busy) onChannelChange(LoginChannel.Phone) },
                            leadingIcon = EIcons.Key,
                        )
                    }
                    externalProviders.forEach { provider ->
                        val loading = state.busyAction == provider.type
                        LineButton(
                            text = if (loading) strings["account.login.loading"] else strings[provider.labelKey],
                            onClick = { if (!state.busy) onExternal(provider) },
                            leadingIcon = providerIcon(provider.icon),
                        )
                    }
                }
            }

            if (recoveryActions != null) {
                GhostButton(
                    text = strings["account.recovery.cancel_del.entry"],
                    onClick = { if (!state.busy) recoveryActions.onOpenCancelDeletion() },
                    modifier = Modifier.fillMaxWidth(),
                    color = t.colors.muted,
                )
            }

            EText(
                text = strings["account.login.terms"],
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                style = TextStyles.Small.copy(fontSize = 12.sp),
                color = t.colors.muted,
                align = TextAlign.Center,
            )
        }
        if (recoveryState != null && recoveryActions != null) {
            AccountRecoveryOverlays(state = recoveryState, actions = recoveryActions)
        }
    }
}

@Composable
private fun ModeSwitch(
    selected: LoginMode,
    registerFirst: Boolean,
    onModeChange: (LoginMode) -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val orderedModes = if (registerFirst) {
        listOf(LoginMode.SignUp, LoginMode.SignIn)
    } else {
        listOf(LoginMode.SignIn, LoginMode.SignUp)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        orderedModes.forEach { mode ->
            val isSelected = mode == selected
            ECard(
                modifier = Modifier.weight(1f).height(ModeHeight),
                onClick = { if (!isSelected) onModeChange(mode) },
                borderColor = if (isSelected) t.colors.brand else t.colors.line,
                background = if (isSelected) t.colors.brandSoft else t.colors.sunken,
                radius = t.radii.md,
                padding = PaddingValues(0.dp),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EText(
                        text = s[mode.labelKey],
                        style = TextStyles.Title,
                        color = if (isSelected) t.colors.brandInk else t.colors.ink,
                        align = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmailForm(
    state: LoginUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onForgotPassword: () -> Unit,
    onOpenResetPassword: (() -> Unit)? = null,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val signUp = state.mode == LoginMode.SignUp
    val submitBusy = state.busy && state.busyAction != LoginFlow.RESET_ACTION
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EText(
            text = s[state.mode.titleKey],
            style = TextStyles.H2.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
            color = t.colors.ink,
        )
        EText(
            text = s[state.mode.hintKey],
            style = TextStyles.Small,
            color = t.colors.muted,
        )
        Spacer(Modifier.height(2.dp))
        if (signUp) {
            ETextField(
                value = state.name,
                onValueChange = onNameChange,
                placeholder = s["account.form.name_placeholder"],
                isError = state.errorKey != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            )
        }
        ETextField(
            value = state.email,
            onValueChange = onEmailChange,
            placeholder = s["account.form.email_placeholder"],
            isError = state.errorKey != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        )
        ETextField(
            value = state.password,
            onValueChange = onPasswordChange,
            placeholder = s["account.form.password_placeholder"],
            isError = state.errorKey != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            password = true,
        )
        state.errorKey?.let { FeedbackText(it, isError = true) }
        state.noticeKey?.let { FeedbackText(it, isError = false) }
        Spacer(Modifier.height(4.dp))
        PrimaryButton(
            text = if (submitBusy) s["account.login.loading"] else s[state.mode.submitKey],
            onClick = onSubmit,
            enabled = !state.busy,
        )
        if (!signUp) {
            GhostButton(
                text = if (state.busyAction == LoginFlow.RESET_ACTION) {
                    s["account.login.loading"]
                } else {
                    s["account.form.forgot"]
                },
                onClick = { if (!state.busy) onForgotPassword() },
                modifier = Modifier.fillMaxWidth(),
                color = t.colors.brandInk,
            )
            if (onOpenResetPassword != null) {
                GhostButton(
                    text = s["account.recovery.reset.entry"],
                    onClick = { if (!state.busy) onOpenResetPassword() },
                    modifier = Modifier.fillMaxWidth(),
                    color = t.colors.muted,
                )
            }
        }
    }
}

@Composable
private fun FeedbackText(key: String, isError: Boolean) {
    val t = LocalTokens.current
    EText(
        text = LocalStrings.current[key],
        style = TextStyles.Small,
        color = if (isError) t.colors.bad else t.colors.okDark,
    )
}

@Composable
private fun OrDivider() {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        Box(Modifier.weight(1f).height(1.dp).background(t.colors.line))
        EText(text = strings["account.login.or"], style = TextStyles.Label, color = t.colors.muted)
        Box(Modifier.weight(1f).height(1.dp).background(t.colors.line))
    }
}

private fun LoginUiState.emailProviderEnabled(providers: List<AuthProvider>): Boolean =
    providers.any { it.enabled && it.type == EmailProvider.TYPE }

private fun providerIcon(name: String) = when (name) {
    "mail", "email" -> EIcons.Mail
    "wa", "whatsapp" -> EIcons.Wa
    "building", "org" -> EIcons.Building
    else -> EIcons.Globe
}

private val ModeHeight = 44.dp
