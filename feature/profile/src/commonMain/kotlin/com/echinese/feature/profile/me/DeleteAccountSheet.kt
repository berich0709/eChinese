package com.echinese.feature.profile.me

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.input.ETextField
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 注销账号面板（设置 → 账号与安全）：说明后果 + 输入当前密码 + 确认 / 取消（sop/22）。
 *
 * 密码只用于这一次 `POST /v1/me/deletion-request`，不落盘、不打印；错误文案键由页面传入。
 * 成功后由调用方本地登出并显示计划删除日期，本面板只负责收集密码与显示忙碌 / 错误。
 */
@Composable
internal fun DeleteAccountSheet(
    visible: Boolean,
    password: String,
    onPasswordChange: (String) -> Unit,
    busy: Boolean,
    errorKey: String?,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
) {
    if (!visible) return
    val t = LocalTokens.current
    val s = LocalStrings.current
    BottomSheet(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            EText(
                text = s["profile.settings.account.delete_title"],
                style = TextStyles.H2,
                color = t.colors.ink,
                maxLines = 1,
            )
            Spacer(Modifier.height(t.spacing.sm))
            EText(
                text = s["profile.settings.account.delete_message"],
                style = TextStyles.Body,
                color = t.colors.muted,
            )
            Spacer(Modifier.height(t.spacing.lg))
            ETextField(
                value = password,
                onValueChange = onPasswordChange,
                placeholder = s["profile.settings.account.delete_password"],
                enabled = !busy,
                isError = errorKey != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                password = true,
            )
            errorKey?.let { key ->
                EText(
                    text = s[key],
                    modifier = Modifier.padding(top = t.spacing.sm),
                    style = TextStyles.Small,
                    color = t.colors.bad,
                )
            }
            Spacer(Modifier.height(t.spacing.xl))
            PrimaryButton(
                text = if (busy) s["profile.settings.account.delete_working"] else s["profile.settings.account.delete_confirm"],
                onClick = onSubmit,
                enabled = !busy && password.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            )
            GhostButton(
                text = s["profile.settings.account.delete_cancel"],
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                color = t.colors.muted,
            )
        }
    }
}
