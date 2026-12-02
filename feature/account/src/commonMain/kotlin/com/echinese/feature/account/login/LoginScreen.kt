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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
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
import com.echinese.feature.account.login.providers.EmailProvider

/**
 * 登录页（原型 #s-login 的邮箱形态）：邮箱登录 / 注册 / 忘记密码，外加启用的第三方登录（Google）。
 *
 * 只读 [LoginUiState]，所有事件通过回调往上送；不判分、不导航。手机号、机构账号已下线
 * （后端没有这些登录方式，2026-12-02 产品负责人），以后接时按 AuthProvider 恢复。
 * 文案全部来自 LocalStrings，颜色与尺寸全部来自 LocalTokens。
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
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    // 平台 / 配置不可用的方式（没配 GOOGLE_WEB_CLIENT_ID、设备没有 Play 服务）整行不显示。
    val externalProviders = remember(providers) {
        providers.filter { it.enabled && it.kind == AuthKind.External }
    }
    val enabled = state.emailProviderEnabled(providers)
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
            modifier = Modifier.padding(top = t.spacing.sm, bottom = t.spacing.xl),
            style = TextStyles.Body,
            color = t.colors.muted,
        )

        if (enabled) {
            ModeSwitch(state.mode, onModeChange)
            Spacer(Modifier.height(t.spacing.lg))
            EmailForm(
                state = state,
                onEmailChange = onEmailChange,
                onPasswordChange = onPasswordChange,
                onNameChange = onNameChange,
                onSubmit = onSubmit,
                onForgotPassword = onForgotPassword,
            )
        }

        if (externalProviders.isNotEmpty()) {
            if (enabled) OrDivider()
            Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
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

        EText(
            text = strings["account.login.terms"],
            modifier = Modifier.fillMaxWidth().padding(top = t.spacing.xxl),
            style = TextStyles.Small,
            color = t.colors.muted,
            align = TextAlign.Center,
        )
    }
}

/** 登录 / 注册两个分段按钮；选中态用品牌浅底 + 品牌描边。 */
@Composable
private fun ModeSwitch(selected: LoginMode, onModeChange: (LoginMode) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        LoginMode.entries.forEach { mode ->
            val isSelected = mode == selected
            ECard(
                modifier = Modifier.weight(1f).height(ModeHeight),
                onClick = { if (!isSelected) onModeChange(mode) },
                borderColor = if (isSelected) t.colors.brand else t.colors.line,
                background = if (isSelected) t.colors.brandSoft else t.colors.card,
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
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val signUp = state.mode == LoginMode.SignUp
    val submitBusy = state.busy && state.busyAction != LoginFlow.RESET_ACTION
    EText(
        text = s[state.mode.titleKey],
        style = TextStyles.H2,
        color = t.colors.ink,
    )
    EText(
        text = s[state.mode.hintKey],
        modifier = Modifier.padding(top = t.spacing.xs),
        style = TextStyles.Small,
        color = t.colors.muted,
    )
    Spacer(Modifier.height(t.spacing.md))
    if (signUp) {
        ETextField(
            value = state.name,
            onValueChange = onNameChange,
            placeholder = s["account.form.name_placeholder"],
            isError = state.errorKey != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        )
        Spacer(Modifier.height(t.spacing.sm))
    }
    ETextField(
        value = state.email,
        onValueChange = onEmailChange,
        placeholder = s["account.form.email_placeholder"],
        isError = state.errorKey != null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
    )
    Spacer(Modifier.height(t.spacing.sm))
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
    Spacer(Modifier.height(t.spacing.md))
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
    }
}

@Composable
private fun FeedbackText(key: String, isError: Boolean) {
    val t = LocalTokens.current
    EText(
        text = LocalStrings.current[key],
        modifier = Modifier.padding(top = t.spacing.sm),
        style = TextStyles.Small,
        color = if (isError) t.colors.bad else t.colors.okDark,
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

/** 有邮箱 Provider 时才显示邮箱表单；没有时页面只保留第三方登录。 */
private fun LoginUiState.emailProviderEnabled(providers: List<AuthProvider>): Boolean =
    providers.any { it.enabled && it.type == EmailProvider.TYPE }

/** Provider 只声明图标名；未知图标退回地球，避免新增 Provider 时登录页崩溃。 */
private fun providerIcon(name: String) = when (name) {
    "mail", "email" -> EIcons.Mail
    "wa", "whatsapp" -> EIcons.Wa
    "building", "org" -> EIcons.Building
    else -> EIcons.Globe
}

private val ModeHeight = 46.dp
